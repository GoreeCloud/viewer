// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <QObject>
#include <QUrl>
#include <QString>
#include <QTemporaryDir>
#include <memory>
class PdfPreview final : public QObject {
    Q_OBJECT
    Q_PROPERTY(bool ready READ ready NOTIFY changed)
    Q_PROPERTY(int page READ page NOTIFY changed)
    Q_PROPERTY(int pages READ pages NOTIFY changed)
    Q_PROPERTY(QUrl image READ image NOTIFY changed)
    Q_PROPERTY(QString name READ name NOTIFY changed)
    Q_PROPERTY(QString status READ status NOTIFY changed)
public:
    explicit PdfPreview(QObject *parent = nullptr);
    ~PdfPreview() override;
    bool ready() const { return !image_.isEmpty(); }
    int page() const { return page_; }
    int pages() const { return pages_; }
    QUrl image() const { return image_; }
    QString name() const { return name_; }
    QString status() const { return status_; }
    Q_INVOKABLE void open(const QUrl &url);
    Q_INVOKABLE void go(int page);
    Q_INVOKABLE void clear();
signals:
    void changed();
private:
    std::unique_ptr<QTemporaryDir> directory_;
    int pages_ = 0, page_ = 0, serial_ = 0;
    QUrl image_;
    QString name_, status_ = "Select a trusted PDF.";
    void fail(const QString &message);
    bool render(int page);
};
