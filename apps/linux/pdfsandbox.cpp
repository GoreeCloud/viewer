// SPDX-License-Identifier: GPL-3.0-or-later
#include "pdfsandbox.h"
#include <QFile>
#include <QProcess>
#include <QProcessEnvironment>
#include <QTemporaryDir>
#include <unistd.h>
namespace PdfSandbox {
QStringList arguments(const QString &snapshot) {
    return {
        "--unshare-all", "--unshare-user", "--unshare-net", "--disable-userns", "--assert-userns-disabled", "--die-with-parent",
        "--new-session", "--cap-drop", "ALL",
        "--ro-bind", "/usr/lib", "/usr/lib", "--ro-bind", "/usr/lib64", "/usr/lib64",
        "--symlink", "usr/lib", "/lib", "--symlink", "usr/lib64", "/lib64",
        "--ro-bind", "/usr/bin/prlimit", "/usr/bin/prlimit",
        "--ro-bind", "/usr/bin/pdfinfo", "/usr/bin/pdfinfo",
        "--ro-bind", "/usr/bin/pdftoppm", "/usr/bin/pdftoppm",
        "--ro-bind", "/usr/share/fonts", "/usr/share/fonts",
        "--ro-bind", "/usr/share/fontconfig", "/usr/share/fontconfig",
        "--ro-bind", "/usr/share/poppler", "/usr/share/poppler",
        "--ro-bind", "/etc/fonts", "/etc/fonts",
        "--proc", "/proc", "--dev", "/dev", "--size", "33554432", "--tmpfs", "/tmp",
        "--ro-bind", snapshot, "/document.pdf",
        "--remount-ro", "/", "--chdir", "/tmp",
        "--clearenv", "--setenv", "HOME", "/tmp",
        "--setenv", "XDG_CACHE_HOME", "/tmp", "--setenv", "TMPDIR", "/tmp",
        "--setenv", "LC_ALL", "C"
    };
}
QStringList limits() {
    return {"--as=805306368", "--cpu=8", "--fsize=16777216", "--core=0", "--nofile=64", "--"};
}
bool selfTest(const QString &fixture) {
    QTemporaryDir outside;
    if (!outside.isValid()) return false;
    QFile marker(outside.filePath("viewer-sandbox-marker"));
    if (!marker.open(QIODevice::WriteOnly) || marker.write("synthetic-marker") != 16) return false;
    marker.close();
    char net[256];
    const auto count = ::readlink("/proc/self/ns/net", net, sizeof(net));
    if (count <= 0 || count >= ssize_t(sizeof(net))) return false;
    // The probe alone adds a Python executable. Production commands never mount it.
    auto args = arguments(fixture);
    const int remount = args.indexOf("--remount-ro");
    if (remount < 0) return false;
    args.insert(remount, "/probe-python");
    args.insert(remount, "/usr/bin/python3.12");
    args.insert(remount, "--ro-bind");
    const QString probe = QStringLiteral(R"PY(
import os, sys, errno
assert not os.path.exists(sys.argv[1])
assert not os.path.exists('/home')
assert not os.path.exists('/run/user')
assert not os.path.exists('/etc/passwd')
assert os.readlink('/proc/self/ns/net') != sys.argv[2]
assert {line.split(':')[0].strip() for line in open('/proc/net/dev').readlines()[2:]} <= {'lo'}
assert open('/document.pdf','rb').read(5) == b'%PDF-'
try:
    fd = os.open('/document.pdf', os.O_WRONLY)
except OSError as e:
    assert e.errno in (errno.EROFS, errno.EACCES, errno.EPERM)
else:
    os.close(fd)
    raise AssertionError('document writable')
assert os.statvfs('/tmp').f_blocks * os.statvfs('/tmp').f_frsize <= 33554432
with open('/tmp/probe','w') as f: f.write('private')
assert 'HOME' in os.environ and os.environ['HOME'] == '/tmp'
)PY");
    args += QStringList{"/usr/bin/prlimit"} + limits() + QStringList{
        "/probe-python", "-I", "-B", "-S", "-c", probe, marker.fileName(), QString::fromLatin1(net, count)};
    QProcess p;
    p.setProcessEnvironment(QProcessEnvironment());
    p.setStandardInputFile(QProcess::nullDevice());
    p.setStandardOutputFile(QProcess::nullDevice());
    p.setStandardErrorFile(QProcess::nullDevice());
    p.start("/usr/bin/bwrap", args);
    if (!p.waitForStarted(1500) || !p.waitForFinished(12000)) { p.kill(); p.waitForFinished(1500); return false; }
    return p.exitStatus() == QProcess::NormalExit && p.exitCode() == 0;
}
}
