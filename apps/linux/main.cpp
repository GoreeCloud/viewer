// SPDX-License-Identifier: GPL-3.0-or-later
#include "preview.h"
#include <QGuiApplication>
#include <QQmlApplicationEngine>
#include <QQmlContext>
#include <QQuickStyle>
#include <QTemporaryDir>
#include <QFile>
#include <QTimer>
#include <QDir>
#include <unistd.h>

int main(int argc, char **argv) {
    QGuiApplication app(argc, argv);
    app.setApplicationName("GoreeCloud Viewer");
    QQuickStyle::setStyle("Basic");
    Preview preview;
    if (app.arguments().contains("--self-test")) {
        QTemporaryDir dir;
        if (!dir.isValid()) return 1;
        QString path = dir.filePath("example.txt");
        QFile file(path);
        if (!file.open(QIODevice::WriteOnly) || file.write("hello\n") != 6) return 2;
        file.close();
        preview.open(QUrl::fromLocalFile(path));
        if (!preview.ready() || preview.content() != "hello\n" || preview.palette().isEmpty()) return 3;
        preview.open(QUrl("https://example.invalid/document"));
        if (preview.ready() || !preview.content().isEmpty()) return 4;
        if (!QFile::link(path, dir.filePath("link"))) return 5;
        preview.open(QUrl::fromLocalFile(dir.filePath("link")));
        if (preview.ready()) return 6;
        preview.open(QUrl::fromLocalFile(dir.path()));
        if (preview.ready()) return 7;
        preview.clear();
        if (!file.open(QIODevice::ReadOnly) || file.readAll() != "hello\n") return 8;
        return 0;
    }
    QQmlApplicationEngine engine;
    engine.rootContext()->setContextProperty("documentPreview", &preview);
    engine.loadFromModule("GoreeCloud.Viewer", "Main");
    if (engine.rootObjects().isEmpty()) return 9;
    if (app.arguments().contains("--smoke-test")) QTimer::singleShot(500, &app, &QCoreApplication::quit);
    return app.exec();
}
