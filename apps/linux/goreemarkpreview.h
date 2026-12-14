// SPDX-License-Identifier: GPL-3.0-or-later
#pragma once
#include <QObject>
#include <QUrl>
#include <QString>
#include <QStringList>
class GoreeMarkPreview final:public QObject{
 Q_OBJECT
 Q_PROPERTY(bool available READ available CONSTANT)
 Q_PROPERTY(QObject* controller READ controller NOTIFY changed)
 Q_PROPERTY(QString status READ status NOTIFY changed)
 Q_PROPERTY(QString name READ name NOTIFY changed)
public:
 using QObject::QObject;
 bool available() const;
 QObject* controller()const{return current;}
 QString status()const{return message;}
 QString name()const{return filename;}
 Q_INVOKABLE bool recognizes(const QUrl &url)const;
 Q_INVOKABLE void open(const QUrl &url);
 Q_INVOKABLE void clear();
 Q_INVOKABLE void openProtected(const QUrl &document,const QUrl &identity,const QUrl &signature,const QUrl &publicKey,bool authenticate);
signals:
 void changed();
private:
 void launch(const QStringList &args);
 QObject* current=nullptr;
 QString message,filename;
};
