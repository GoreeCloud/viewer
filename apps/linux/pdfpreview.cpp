// SPDX-License-Identifier: GPL-3.0-or-later
#include "pdfpreview.h"
#include "pdfsandbox.h"
#include <QFile>
#include <QFileInfo>
#include <QProcessEnvironment>
#include <QRegularExpression>
#include <QImageReader>
#include <QStandardPaths>
#include <QDir>
#include <fcntl.h>
#include <sys/stat.h>
#include <unistd.h>
#include <cerrno>
#include <utility>
#include <QVariantMap>
namespace {
constexpr qint64 maxBytes = 16 * 1024 * 1024;
constexpr int maxPages = 10000, maxSide = 1600, sharpSide = 2400;
struct Fd { int value; ~Fd() { if (value >= 0) ::close(value); } };
}
PdfPreview::PdfPreview(QObject *parent) : QObject(parent) {
    timer_.setSingleShot(true);
    connect(&timer_, &QTimer::timeout, this, [this] {
        if (job_) { timedOut_ = true; job_->kill(); }
    });
}
PdfPreview::~PdfPreview() { stop(); }
void PdfPreview::stop() {
    timer_.stop();
    if (!job_) return;
    auto *old = job_;
    job_ = nullptr;
    old->disconnect(this);
    if (old->state() != QProcess::NotRunning) { old->kill(); old->waitForFinished(1500); }
    // Keep the process owned until Qt destroys it. No completion can publish after close.
    delete old;
}
void PdfPreview::fail(const QString &message) {
    stop(); resetThumbnails(); image_.clear(); name_.clear(); pages_ = 0; page_ = 0; rasterSide_ = maxSide; directory_.reset();
    status_ = message; emit changed();
}
void PdfPreview::clear() { fail("Select a trusted PDF."); }
void PdfPreview::start(const QString &program, const QStringList &args, const QString &output,
                       int timeout, std::function<void(bool)> done) {
    Q_ASSERT(!job_ && directory_);
    auto *p = new QProcess(this);
    job_ = p; timedOut_ = false;
    p->setProcessEnvironment(QProcessEnvironment());
    p->setWorkingDirectory(directory_->path());
    p->setStandardInputFile(QProcess::nullDevice());
    p->setStandardErrorFile(QProcess::nullDevice());
    p->setStandardOutputFile(output);
    const auto complete = [this, p, done](bool ok) {
        if (job_ != p) return;
        timer_.stop();
        job_ = nullptr;
        p->disconnect(this); p->deleteLater();
        done(ok && !timedOut_);
    };
    connect(p, &QProcess::finished, this, [complete](int code, QProcess::ExitStatus status) {
        complete(code == 0 && status == QProcess::NormalExit);
    });
    connect(p, &QProcess::errorOccurred, this, [complete](QProcess::ProcessError error) {
        if (error == QProcess::FailedToStart) complete(false);
    });
    const auto sandbox = PdfSandbox::arguments(directory_->filePath("document.pdf")) +
        QStringList{"/usr/bin/prlimit"} + PdfSandbox::limits() + QStringList{program} + args;
    timer_.start(timeout);
    p->start("/usr/bin/bwrap", sandbox);
    emit changed();
}
void PdfPreview::open(const QUrl &url) {
    clear();
    if (!url.isLocalFile() || !url.host().isEmpty() || url.hasQuery() || url.hasFragment()) { fail("Only selected local files are supported."); return; }
    const QString source = url.toLocalFile();
    if (!source.startsWith('/') || source.contains(QChar::Null)) { fail("Invalid file path."); return; }
    Fd fd{::open(QFile::encodeName(source).constData(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW | O_NONBLOCK)};
    struct stat st{};
    if (fd.value < 0 || ::fstat(fd.value, &st) != 0 || !S_ISREG(st.st_mode) || st.st_size < 5 || st.st_size > maxBytes) { fail("Select a regular PDF up to 16 MiB; final symlinks are unsupported."); return; }
    const QString runtime = QStandardPaths::writableLocation(QStandardPaths::RuntimeLocation);
    if (runtime.isEmpty()) { fail("Private runtime storage unavailable."); return; }
    directory_ = std::make_unique<QTemporaryDir>(QDir(runtime).filePath("viewer-pdf-XXXXXX"));
    if (!directory_->isValid() || !QFile::setPermissions(directory_->path(), QFileDevice::ReadOwner | QFileDevice::WriteOwner | QFileDevice::ExeOwner)) { fail("Private preview directory unavailable."); return; }
    const QString path = directory_->filePath("document.pdf");
    QFile snapshot(path);
    if (!snapshot.open(QIODevice::WriteOnly | QIODevice::NewOnly) || !snapshot.setPermissions(QFileDevice::ReadOwner | QFileDevice::WriteOwner)) { fail("Could not stage PDF."); return; }
    QByteArray header; qint64 total = 0; char buffer[16384];
    while (true) {
        const ssize_t n = ::read(fd.value, buffer, sizeof(buffer));
        if (n < 0 && errno == EINTR) continue;
        if (n < 0 || total + n > maxBytes) { snapshot.close(); fail("PDF read failed or exceeded 16 MiB."); return; }
        if (n == 0) break;
        if (header.size() < 5) header.append(buffer, qMin<qsizetype>(5-header.size(), n));
        if (snapshot.write(buffer, n) != n) { snapshot.close(); fail("Could not stage PDF."); return; }
        total += n;
    }
    const bool flushed = snapshot.flush(); snapshot.close();
    if (!flushed || header != "%PDF-") { fail("Not a supported PDF header."); return; }
    name_ = QFileInfo(source).fileName();
    status_ = "Inspecting PDF in isolated renderer…";
    const QString infoPath = directory_->filePath("info.txt");
    start("/usr/bin/pdfinfo", {"/document.pdf"}, infoPath, 10000, [this, infoPath](bool ok) {
        if (!ok) { fail("PDF inspection failed or sandbox unavailable. No unsafe fallback."); return; }
        QFile info(infoPath);
        if (!info.open(QIODevice::ReadOnly) || info.size() > 65536) { fail("PDF metadata exceeded preview bounds."); return; }
        const QString text = QString::fromLatin1(info.readAll()); info.close(); QFile::remove(infoPath);
        const auto match = QRegularExpression("(?m)^Pages:[ \\t]+([0-9]{1,5})[ \\t]*$").match(text);
        const auto encrypted = QRegularExpression("(?m)^Encrypted:[ \\t]+no[ \\t]*$").match(text);
        if (!match.hasMatch() || !encrypted.hasMatch()) { fail("Encrypted or unsupported PDF."); return; }
        pages_ = match.captured(1).toInt();
        if (pages_ < 1 || pages_ > maxPages) { fail("PDF exceeds the 10,000-page preview bound."); return; }
        render(1);
    });
}
void PdfPreview::render(int target, int side) {
    if (!directory_ || busy() || target < 1 || target > pages_ || (side != maxSide && side != sharpSide)) return;
    const QString output = directory_->filePath(QStringLiteral("page-%1.png").arg(++serial_));
    const QString n = QString::number(target);
    status_ = side == sharpSide ? QStringLiteral("Rendering sharp page %1…").arg(target) : QStringLiteral("Rendering page %1…").arg(target);
    start("/usr/bin/pdftoppm", {"-f", n, "-l", n, "-singlefile", "-scale-to", QString::number(side), "-png", "/document.pdf"}, output, 12000,
        [this, output, target, side](bool ok) {
        QImageReader reader(output, "png");
        const QSize size = ok ? reader.size() : QSize();
        if (!ok || !size.isValid() || size.width() > side || size.height() > side || qMax(size.width(), size.height()) != side || QFileInfo(output).size() > maxBytes || reader.read().isNull()) {
            QFile::remove(output);
            if (!ready()) { fail("Could not render PDF or sandbox unavailable. No unsafe fallback."); return; }
            status_ = "Page render failed; previous page retained."; emit changed(); return;
        }
        const QString old = image_.toLocalFile(); image_ = QUrl::fromLocalFile(output); page_ = target; rasterSide_ = side;
        status_ = QStringLiteral("Read only · Page %1 of %2").arg(page_).arg(pages_);
        emit changed(); if (!old.isEmpty()) QFile::remove(old);
    });
}
void PdfPreview::go(int target) {
    if (busy() || !ready() || target == page_ || target < 1 || target > pages_) return;
    render(target, rasterSide_);
}
void PdfPreview::setSharp(bool enabled) {
    if (busy() || !ready() || enabled == sharp()) return;
    render(page_, enabled ? sharpSide : maxSide);
}

// A user-requested group of at most five small pages. Never parse a PDF in the UI process.
void PdfPreview::resetThumbnails() {
    if (!thumbnailOutput_.isEmpty()) QFile::remove(thumbnailOutput_);
    thumbnailOutput_.clear();
    for (const QVariant &entry : std::as_const(thumbnails_)) {
        const QUrl url = entry.toMap().value("image").toUrl();
        if (url.isLocalFile()) QFile::remove(url.toLocalFile());
    }
    thumbnails_.clear(); thumbnailStart_ = 0; thumbnailLoading_ = false; groupSide_ = 240;
}
void PdfPreview::clearThumbnails() {
    if (thumbnailLoading_) stop();
    resetThumbnails();
    if (ready() && !busy()) status_ = QStringLiteral("Read only · Page %1 of %2").arg(page_).arg(pages_);
    emit changed();
}
void PdfPreview::loadThumbnails(int anchor) { loadGroup(anchor, 5, 240); }
void PdfPreview::loadReadingGroup(int anchor) { loadGroup(anchor, 3, maxSide); }
// Stable page indices in the virtual list; keep only the visible page and adjacent pages.
void PdfPreview::loadReadingWindow(int anchor) {
    if (!ready() || busy() || anchor < 1 || anchor > pages_) return;
    const int first = qMax(1, anchor - 1), last = qMin(pages_, anchor + 1);
    QVariantList next;
    for (int n = first; n <= last; ++n) {
        QVariantMap entry{{"page", n}, {"image", QUrl()}, {"failed", false}};
        if (readingGroup()) {
            for (const auto &old : std::as_const(thumbnails_)) {
                auto previous = old.toMap();
                if (previous.value("page").toInt() == n) { entry = previous; break; }
            }
        }
        next.append(entry);
    }
    for (const auto &old : std::as_const(thumbnails_)) {
        const auto entry = old.toMap();
        const int n = entry.value("page").toInt();
        const auto url = entry.value("image").toUrl();
        if ((!readingGroup() || n < first || n > last) && url.isLocalFile()) QFile::remove(url.toLocalFile());
    }
    thumbnails_ = next; groupSide_ = maxSide; thumbnailStart_ = first;
    thumbnailLoading_ = true;
    // Prioritize the visible page, then its neighbors; already loaded/failed entries are skipped.
    renderThumbnail(anchor - first);
}
void PdfPreview::loadGroup(int anchor, int count, int side) {
    if (!ready() || busy() || anchor < 1 || anchor > pages_) return;
    resetThumbnails();
    groupSide_ = side;
    thumbnailStart_ = ((anchor - 1) / count) * count + 1;
    for (int n = thumbnailStart_; n <= qMin(pages_, thumbnailStart_ + count - 1); ++n)
        thumbnails_.append(QVariantMap{{"page", n}, {"image", QUrl()}, {"failed", false}});
    thumbnailLoading_ = true;
    renderThumbnail(0);
}
void PdfPreview::renderThumbnail(int offset) {
    if (offset >= thumbnails_.size()) offset = 0;
    int pending = -1;
    for (int n = 0; n < thumbnails_.size(); ++n) {
        const int i = (offset + n) % thumbnails_.size();
        const auto item = thumbnails_.at(i).toMap();
        if (item.value("image").toUrl().isEmpty() && !item.value("failed").toBool()) { pending = i; break; }
    }
    if (pending < 0) {
        thumbnailLoading_ = false;
        status_ = readingGroup() ? QStringLiteral("Read only · Scroll reading") : QStringLiteral("Read only · Page %1 of %2").arg(page_).arg(pages_);
        emit changed(); return;
    }
    offset = pending;
    auto entry = thumbnails_.at(offset).toMap();
    const int target = entry.value("page").toInt();
    const QString n = QString::number(target);
    const QString output = directory_->filePath(QStringLiteral("thumb-%1-%2.png").arg(++serial_).arg(target));
    thumbnailOutput_ = output;
    const int side = groupSide_;
    status_ = QStringLiteral("Loading %1 · %2/%3").arg(readingGroup() ? "reading pages" : "page previews").arg(offset + 1).arg(thumbnails_.size());
    start("/usr/bin/pdftoppm", {"-f", n, "-l", n, "-singlefile", "-scale-to", QString::number(side), "-png", "/document.pdf"}, output, 12000,
        [this, output, entry, offset, side](bool ok) mutable {
            thumbnailOutput_.clear();
            QImageReader reader(output, "png");
            const QSize size = ok ? reader.size() : QSize();
            if (ok && size.isValid() && size.width() <= side && size.height() <= side &&
                QFileInfo(output).size() <= (side == 240 ? 262144 : maxBytes) && !reader.read().isNull()) {
                entry["image"] = QUrl::fromLocalFile(output);
            } else {
                QFile::remove(output); entry["failed"] = true;
            }
            thumbnails_[offset] = entry;
            renderThumbnail(offset + 1);
        });
}
