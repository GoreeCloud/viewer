// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <QObject>
#include <QUrl>
#include <QString>
#include <QTemporaryDir>
#include <QProcess>
#include <QTimer>
#include <QVariantList>
#include <functional>
#include <memory>
class PdfPreview final : public QObject {
    Q_OBJECT
    Q_PROPERTY(bool ready READ ready NOTIFY changed)
    Q_PROPERTY(bool busy READ busy NOTIFY changed)
    Q_PROPERTY(int page READ page NOTIFY changed)
    Q_PROPERTY(int pages READ pages NOTIFY changed)
    Q_PROPERTY(QUrl image READ image NOTIFY changed)
    Q_PROPERTY(QString name READ name NOTIFY changed)
    Q_PROPERTY(QString status READ status NOTIFY changed)
    Q_PROPERTY(QVariantList thumbnails READ thumbnails NOTIFY changed)
    Q_PROPERTY(int thumbnailStart READ thumbnailStart NOTIFY changed)
    Q_PROPERTY(bool thumbnailLoading READ thumbnailLoading NOTIFY changed)
    Q_PROPERTY(bool readingGroup READ readingGroup NOTIFY changed)
    Q_PROPERTY(bool sharp READ sharp NOTIFY changed)
public:
    explicit PdfPreview(QObject *parent = nullptr);
    ~PdfPreview() override;
    bool ready() const { return !image_.isEmpty(); }
    bool busy() const { return job_ != nullptr; }
    int page() const { return page_; }
    int pages() const { return pages_; }
    QUrl image() const { return image_; }
    QString name() const { return name_; }
    QString status() const { return status_; }
    QVariantList thumbnails() const { return thumbnails_; }
    int thumbnailStart() const { return thumbnailStart_; }
    bool thumbnailLoading() const { return thumbnailLoading_; }
    bool readingGroup() const { return groupSide_ == 1600; }
    Q_INVOKABLE void loadThumbnails(int anchor);
    Q_INVOKABLE void loadReadingGroup(int anchor);
    Q_INVOKABLE void loadReadingWindow(int anchor);
    Q_INVOKABLE void clearThumbnails();
    Q_INVOKABLE void open(const QUrl &url);
    bool sharp() const { return rasterSide_ == 2400; }
    Q_INVOKABLE void setSharp(bool enabled);
    Q_INVOKABLE void go(int page);
    Q_INVOKABLE void clear();
signals:
    void changed();
private:
    std::unique_ptr<QTemporaryDir> directory_;
    QProcess *job_ = nullptr;
    QTimer timer_;
    bool timedOut_ = false;
    int pages_ = 0, page_ = 0, serial_ = 0;
    QUrl image_;
    QVariantList thumbnails_;
    int thumbnailStart_ = 0;
    int groupSide_ = 240;
    void loadGroup(int anchor, int count, int side);
    bool thumbnailLoading_ = false;
    QString thumbnailOutput_;
    void renderThumbnail(int offset);
    void resetThumbnails();
    QString name_, status_ = "Select a trusted PDF.";
    void fail(const QString &message);
    void stop();
    void start(const QString &program, const QStringList &args, const QString &output, int timeout,
               std::function<void(bool)> done);
    int rasterSide_ = 1600;
    void render(int page, int side = 1600);
};
