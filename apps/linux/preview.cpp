// SPDX-License-Identifier: GPL-3.0-or-later
#include "preview.h"
#include "viewer_core.h"
#include <QFile>
#include <QFileInfo>
#include <QJsonDocument>
#include <QJsonObject>
#include <QByteArray>
#include <fcntl.h>
#include <sys/stat.h>
#include <unistd.h>
#include <cerrno>

namespace { constexpr qsizetype limit = 2 * 1024 * 1024;
struct Fd { int value; ~Fd() { if (value >= 0) ::close(value); } };
}
void Preview::fail(const QString &message) {
    content_.clear(); name_.clear(); ready_ = false; status_ = message; emit changed();
}
void Preview::clear() { fail(QStringLiteral("Open a local UTF-8 text document.")); }
QVariantMap Preview::palette() const {
    QFile f(":/viewer/gc.tokens.json");
    if (!f.open(QIODevice::ReadOnly)) return {};
    const auto doc = QJsonDocument::fromJson(f.readAll()).object();
    return doc.value("semantic").toObject().toVariantMap();
}
void Preview::open(const QUrl &url) {
    if (!url.isLocalFile() || !url.host().isEmpty() || url.hasQuery() || url.hasFragment()) {
        fail(QStringLiteral("Only explicitly selected local files are supported.")); return;
    }
    const QString path = url.toLocalFile();
    if (!path.startsWith('/') || path.contains(QChar::Null)) { fail("Invalid file path."); return; }
    const QByteArray encoded = QFile::encodeName(path);
    Fd fd{::open(encoded.constData(), O_RDONLY | O_CLOEXEC | O_NOFOLLOW | O_NONBLOCK)};
    struct stat st{};
    if (fd.value < 0 || ::fstat(fd.value, &st) != 0 || !S_ISREG(st.st_mode)) {
        fail("Could not open a regular local file. Symbolic links and special files are unsupported."); return;
    }
    if (st.st_size > limit) { fail("This preview supports files up to 2 MiB."); return; }
    QByteArray bytes;
    char buf[16384];
    while (bytes.size() <= limit) {
        const size_t want = static_cast<size_t>(qMin<qsizetype>(sizeof(buf), limit + 1 - bytes.size()));
        const ssize_t n = ::read(fd.value, buf, want);
        if (n < 0 && errno == EINTR) continue;
        if (n < 0) { fail("Could not read this file."); return; }
        if (n == 0) break;
        bytes.append(buf, n);
    }
    switch (viewer_validate_utf8(reinterpret_cast<const uint8_t *>(bytes.constData()), static_cast<size_t>(bytes.size()))) {
        case 0: break;
        case 1: fail("This preview supports files up to 2 MiB."); return;
        case 2: fail("This format is not supported yet. Open plain UTF-8 text."); return;
        default: fail("The document is not valid UTF-8 text."); return;
    }
    content_ = QString::fromUtf8(bytes);
    name_ = QFileInfo(path).fileName();
    ready_ = true;
    status_ = QStringLiteral("%1 bytes · Read only").arg(bytes.size());
    emit changed();
}
