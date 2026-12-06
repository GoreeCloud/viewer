// SPDX-License-Identifier: GPL-3.0-or-later
#include "pdfpreview.h"
#include <QFile>
#include <QFileInfo>
#include <QProcess>
#include <QProcessEnvironment>
#include <QRegularExpression>
#include <QImageReader>
#include <QStandardPaths>
#include <QDir>
#include <fcntl.h>
#include <sys/stat.h>
#include <unistd.h>
#include <cerrno>
namespace {
constexpr qint64 maxBytes = 16 * 1024 * 1024;
constexpr int maxPages = 10000, maxSide = 1600;
struct Fd { int value; ~Fd() { if (value >= 0) ::close(value); } };
// Absolute executable paths, fixed arguments, bounded disk output and CPU/address space.
// The child still has the user's filesystem/network permissions; not a sandbox.
bool run(const QString &program, const QStringList &arguments, const QString &dir, const QString &output, int timeout) {
    QProcess p;
    QProcessEnvironment env;
    env.insert("PATH", "/usr/bin:/bin"); env.insert("LC_ALL", "C");
    env.insert("HOME", dir); env.insert("XDG_CACHE_HOME", dir); env.insert("TMPDIR", dir);
    p.setProcessEnvironment(env); p.setWorkingDirectory(dir);
    p.setStandardInputFile(QProcess::nullDevice());
    p.setStandardErrorFile(QProcess::nullDevice());
    p.setStandardOutputFile(output);
    p.start("/usr/bin/prlimit", QStringList{"--as=805306368", "--cpu=8", "--fsize=16777216", "--core=0", "--nofile=64", "--", program} + arguments);
    if (!p.waitForStarted(1500)) return false;
    if (!p.waitForFinished(timeout)) { p.kill(); p.waitForFinished(1500); return false; }
    return p.exitStatus() == QProcess::NormalExit && p.exitCode() == 0;
}
}
PdfPreview::PdfPreview(QObject *parent) : QObject(parent) {}
PdfPreview::~PdfPreview() = default;
void PdfPreview::fail(const QString &message) {
    image_.clear(); name_.clear(); pages_ = 0; page_ = 0; directory_.reset();
    status_ = message; emit changed();
}
void PdfPreview::clear() { fail("Select a trusted PDF."); }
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
    const QString infoPath = directory_->filePath("info.txt");
    if (!run("/usr/bin/pdfinfo", {path}, directory_->path(), infoPath, 10000)) { fail("PDF information unavailable. Encrypted or malformed documents are unsupported."); return; }
    QFile info(infoPath);
    if (!info.open(QIODevice::ReadOnly) || info.size() > 65536) { fail("PDF metadata exceeded preview bounds."); return; }
    const QString text = QString::fromLatin1(info.readAll()); info.close(); QFile::remove(infoPath);
    const auto match = QRegularExpression("(?m)^Pages:[ \\t]+([0-9]{1,5})[ \\t]*$").match(text);
    const auto encrypted = QRegularExpression("(?m)^Encrypted:[ \\t]+no[ \\t]*$").match(text);
    if (!match.hasMatch() || !encrypted.hasMatch()) { fail("Encrypted or unsupported PDF."); return; }
    pages_ = match.captured(1).toInt();
    if (pages_ < 1 || pages_ > maxPages) { fail("PDF exceeds the 10,000-page preview bound."); return; }
    name_ = QFileInfo(source).fileName();
    if (!render(1)) fail("Could not render first PDF page.");
}
bool PdfPreview::render(int target) {
    if (!directory_ || target < 1 || target > pages_) return false;
    const QString stem = directory_->filePath(QStringLiteral("page-%1").arg(++serial_));
    const QString n = QString::number(target);
    const QString output = stem + ".png";
    if (!run("/usr/bin/pdftoppm", {"-f", n, "-l", n, "-singlefile", "-scale-to", QString::number(maxSide), "-png", directory_->filePath("document.pdf"), stem}, directory_->path(), QProcess::nullDevice(), 12000)) { QFile::remove(output); return false; }
    QImageReader reader(output, "png");
    const QSize size = reader.size();
    if (!size.isValid() || size.width() > maxSide || size.height() > maxSide || QFileInfo(output).size() > maxBytes || reader.read().isNull()) { QFile::remove(output); return false; }
    const QString old = image_.toLocalFile(); image_ = QUrl::fromLocalFile(output); page_ = target;
    status_ = QStringLiteral("Read only · Page %1 of %2").arg(page_).arg(pages_);
    emit changed(); if (!old.isEmpty()) QFile::remove(old); return true;
}
void PdfPreview::go(int target) {
    if (!ready() || target == page_ || target < 1 || target > pages_) return;
    if (!render(target)) { status_ = "Page render failed; previous page retained."; emit changed(); }
}
