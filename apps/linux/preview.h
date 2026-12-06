// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <QObject>
#include <QString>
#include <QUrl>
#include <QVariantMap>
class Preview final : public QObject {
    Q_OBJECT
    Q_PROPERTY(QString content READ content NOTIFY changed)
    Q_PROPERTY(QString name READ name NOTIFY changed)
    Q_PROPERTY(QString status READ status NOTIFY changed)
    Q_PROPERTY(bool ready READ ready NOTIFY changed)
    Q_PROPERTY(QVariantMap palette READ palette CONSTANT)
public:
    using QObject::QObject;
    QString content() const { return content_; }
    QString name() const { return name_; }
    QString status() const { return status_; }
    bool ready() const { return ready_; }
    QVariantMap palette() const;
    Q_INVOKABLE void open(const QUrl &url);
    Q_INVOKABLE void clear();
signals:
    void changed();
private:
    QString content_, name_, status_ = QStringLiteral("Open a local UTF-8 text document.");
    bool ready_ = false;
    void fail(const QString &message);
};
