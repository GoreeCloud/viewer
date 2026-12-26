// SPDX-License-Identifier: GPL-3.0-or-later
#include "preview.h"
#include "goreemarkpreview.h"
#include "pdfpreview.h"
#include "pdfsandbox.h"
#include <QEventLoop>
#include <QImage>
#include <QQuickWindow>
#include <QQuickItem>
#include <QDebug>
static QQuickItem *findVisual(QQuickItem *item,const QString &name){
 if(!item)return nullptr;
 if(item->objectName()==name)return item;
 for(auto *child:item->childItems())if(auto *found=findVisual(child,name))return found;
 return nullptr;
}
#include <QCryptographicHash>
#include <QGuiApplication>
#include <QQmlApplicationEngine>
#include <QQmlContext>
#include <QQuickStyle>
#include <QTemporaryDir>
#include <QFile>
#include <QTimer>
#include <QDir>
#include <QIcon>
#include <QJsonDocument>
#include <QJsonObject>
#include <QFont>
#include <cmath>
#include <functional>
#include <unistd.h>

// Tests wait for a state, not for a fixed time. Slow machines need longer.
// The first look also waits for the event loop, because exit() before it starts is ignored.
static void when(QObject *context,std::function<bool()> ready,std::function<void(bool)> then,int tries=150){
 QTimer::singleShot(tries==150?0:100,context,[=]{
  if(ready())then(true);
  else if(tries<=0)then(false);
  else when(context,ready,then,tries-1);
 });
}
static bool iconDrawn(){
 const auto image=QGuiApplication::windowIcon().pixmap(128,128).toImage();
 if(image.isNull()||image.width()<128)return false;
 const double s=image.width()/128.0;
 // The blue page and the dark line being read.
 return image.pixelColor(int(10*s),int(70*s)).name()=="#5367ac"&&image.pixelColor(int(60*s),int(54*s)).name()=="#22242b";
}
static double luminance(const QColor &c){
 const auto f=[](double v){return v<=.03928?v/12.92:std::pow((v+.055)/1.055,2.4);};
 return .2126*f(c.redF())+.7152*f(c.greenF())+.0722*f(c.blueF());
}
static double contrast(const QColor &a,const QColor &b){
 const double x=luminance(a),y=luminance(b);
 return (qMax(x,y)+.05)/(qMin(x,y)+.05);
}
// Every visible button lies inside the window and has room for its whole label. Longer rows wrap instead.
static bool buttonsFit(QQuickItem *item,double width){
 if(!item->isVisible())return true;
 if(item->inherits("QQuickButton")&&!item->property("text").toString().isEmpty()){
  const auto left=item->mapToScene(QPointF(0,0)).x();
  if(left<-.5||left+item->width()>width+.5||item->width()+.5<item->implicitWidth()){qWarning()<<"Does not fit:"<<item->property("text").toString()<<left<<item->width()<<item->implicitWidth()<<width;return false;}
 }
 for(auto *child:item->childItems())if(!buttonsFit(child,width))return false;
 return true;
}
static bool awaitPdf(PdfPreview &pdf) {
    if (!pdf.busy()) return true;
    QEventLoop loop;
    QTimer watchdog;
    watchdog.setSingleShot(true);
    QObject::connect(&watchdog, &QTimer::timeout, &loop, &QEventLoop::quit);
    QObject::connect(&pdf, &PdfPreview::changed, &loop, [&] { if (!pdf.busy()) loop.quit(); });
    watchdog.start(26000);
    loop.exec();
    return !pdf.busy();
}
int main(int argc, char **argv) {
    QGuiApplication app(argc, argv);
    app.setApplicationName("GoreeCloud Viewer"); // Names the data folders. People see the display name.
    app.setApplicationDisplayName("Viewer");
    // Wayland takes the icon from the desktop entry with this name, X11 from the window.
    app.setDesktopFileName("com.goreecloud.viewer");
    app.setWindowIcon(QIcon(":/viewer/com.goreecloud.viewer.svg"));
    QQuickStyle::setStyle("Basic");
    if (app.arguments().contains("--large-text")) { QFont font = app.font(); font.setPointSizeF(font.pointSizeF() * 1.5); app.setFont(font); }
    Preview preview;
    GoreeMarkPreview gmd;
    PdfPreview pdf;
    if (app.arguments().contains("--sandbox-self-test")) {
        const auto args = app.arguments();
        const int index = args.indexOf("--sandbox-self-test");
        return index + 1 < args.size() && PdfSandbox::selfTest(args.at(index + 1)) ? 0 : 50;
    }
    if (app.arguments().contains("--reading-self-test")) {
        const auto args = app.arguments();
        const int index = args.indexOf("--reading-self-test");
        if (index + 1 >= args.size()) return 75;
        QFile original(args.at(index + 1));
        if (!original.open(QIODevice::ReadOnly)) return 76;
        const QByteArray hash = QCryptographicHash::hash(original.readAll(), QCryptographicHash::Sha256);
        original.close();
        pdf.open(QUrl::fromLocalFile(args.at(index + 1)));
        if (!awaitPdf(pdf) || !pdf.ready() || pdf.pages() != 7) return 77;
        QStringList oldFiles;
        for (int anchor : {2, 4, 7, 1}) {
            pdf.loadReadingGroup(anchor);
            if (!awaitPdf(pdf) || !pdf.readingGroup()) return 78;
            for (const auto &file : oldFiles) if (QFile::exists(file)) return 79;
            oldFiles.clear();
            const int start = (anchor - 1) / 3 * 3 + 1;
            const int count = qMin(3, 8 - start);
            if (pdf.thumbnailStart() != start || pdf.thumbnails().size() != count || pdf.page() != 1) return 80;
            for (int i = 0; i < count; ++i) {
                const auto entry = pdf.thumbnails().at(i).toMap();
                const QString path = entry.value("image").toUrl().toLocalFile();
                QImage image(path);
                if (image.isNull() || qMax(image.width(), image.height()) != 1600 || entry.value("page").toInt() != start + i) return 81;
                const QColor pixel = image.pixelColor(image.width()/2, image.height()/2);
                const int color = (start + i - 1) % 3;
                if ((color == 0 && (pixel.red() < 240 || pixel.blue() > 15)) ||
                    (color == 1 && (pixel.blue() < 240 || pixel.red() > 15)) ||
                    (color == 2 && (pixel.green() < 240 || pixel.red() > 15))) return 82;
                oldFiles.append(path);
            }
        }
        pdf.clearThumbnails();
        for (const auto &file : oldFiles) if (QFile::exists(file)) return 83;
        pdf.loadReadingWindow(2);
        if (!awaitPdf(pdf) || pdf.thumbnails().size() != 3) return 86;
        const auto old = pdf.thumbnails();
        const auto evicted = old.at(0).toMap().value("image").toUrl().toLocalFile();
        pdf.loadReadingWindow(3);
        if (!awaitPdf(pdf) || pdf.thumbnailStart() != 2 || pdf.thumbnails().size() != 3 || QFile::exists(evicted)) return 87;
        if (pdf.thumbnails().at(0).toMap().value("image") != old.at(1).toMap().value("image") ||
            pdf.thumbnails().at(1).toMap().value("image") != old.at(2).toMap().value("image")) return 88;
        pdf.loadReadingWindow(7);
        if (!awaitPdf(pdf) || pdf.thumbnailStart() != 6 || pdf.thumbnails().size() != 2) return 89;
        pdf.clearThumbnails();
        if (!original.open(QIODevice::ReadOnly) || QCryptographicHash::hash(original.readAll(), QCryptographicHash::Sha256) != hash) return 84;
        return pdf.ready() && pdf.page() == 1 && !pdf.readingGroup() ? 0 : 85;
    }
    if (app.arguments().contains("--pdf-self-test")) {
        const auto args = app.arguments();
        const int index = args.indexOf("--pdf-self-test");
        if (index + 1 >= args.size()) return 20;
        const QString path = args.at(index + 1);
        QFile f(path);
        if (!f.open(QIODevice::ReadOnly)) return 21;
        const QByteArray before = QCryptographicHash::hash(f.readAll(), QCryptographicHash::Sha256);
        f.close();
        pdf.open(QUrl::fromLocalFile(path));
        if (!pdf.busy()) return 34;
        pdf.clear();
        QCoreApplication::processEvents();
        if (pdf.busy() || pdf.ready()) return 35;
        pdf.open(QUrl::fromLocalFile(path));
        if (!pdf.busy() || !awaitPdf(pdf)) return 36;
        if (!pdf.ready() || pdf.pages() != 2 || pdf.page() != 1) return 22;
        const QString firstPath = pdf.image().toLocalFile();
        const QImage first(firstPath);
        if (first.isNull() || first.width() > 1600 || first.height() > 1600) return 23;
        const QColor red = first.pixelColor(first.width()/2, first.height()/2);
        if (red.red() < 240 || red.blue() > 15) return 24;
        pdf.setSharp(true);
        if (!pdf.busy() || !awaitPdf(pdf) || !pdf.sharp() || pdf.page() != 1) return 100;
        const QString sharpPath = pdf.image().toLocalFile();
        const QImage sharp(sharpPath);
        if (sharp.isNull() || qMax(sharp.width(), sharp.height()) != 2400 || QFile::exists(firstPath)) return 101;
        const QColor sharpRed = sharp.pixelColor(sharp.width()/2, sharp.height()/2);
        if (sharpRed.red() < 240 || sharpRed.blue() > 15) return 102;
        pdf.go(2);
        if (!awaitPdf(pdf) || !pdf.sharp() || pdf.page() != 2 || QFile::exists(sharpPath)) return 103;
        const QString sharpSecondPath = pdf.image().toLocalFile();
        const QImage sharpSecond(sharpSecondPath);
        if (sharpSecond.isNull() || qMax(sharpSecond.width(), sharpSecond.height()) != 2400 ||
            sharpSecond.pixelColor(sharpSecond.width()/2, sharpSecond.height()/2).blue() < 240) return 104;
        pdf.setSharp(false);
        if (!awaitPdf(pdf) || pdf.sharp() || pdf.page() != 2 || QFile::exists(sharpSecondPath)) return 105;
        const QImage normal(pdf.image().toLocalFile());
        if (normal.isNull() || qMax(normal.width(), normal.height()) != 1600) return 106;
        pdf.go(1);
        if (!awaitPdf(pdf) || pdf.page() != 1) return 107;
        pdf.loadThumbnails(1);
        if (!awaitPdf(pdf) || pdf.thumbnailStart() != 1 || pdf.thumbnails().size() != 2 || pdf.page() != 1) return 51;
        QStringList thumbnailFiles;
        for (int i = 0; i < 2; ++i) {
            const auto entry = pdf.thumbnails().at(i).toMap();
            const auto path = entry.value("image").toUrl().toLocalFile();
            QImage thumb(path);
            if (entry.value("page").toInt() != i + 1 || thumb.isNull() || thumb.width() > 240 || thumb.height() > 240) return 52;
            const QColor pixel = thumb.pixelColor(thumb.width()/2, thumb.height()/2);
            if (i == 0 ? (pixel.red() < 240 || pixel.blue() > 15) : (pixel.blue() < 240 || pixel.red() > 15)) return 53;
            thumbnailFiles.append(path);
        }
        pdf.clearThumbnails();
        if (!pdf.thumbnails().isEmpty() || pdf.thumbnailStart() != 0) return 54;
        for (const auto &thumb : thumbnailFiles) if (QFile::exists(thumb)) return 55;
        pdf.loadThumbnails(1); pdf.clearThumbnails(); QCoreApplication::processEvents();
        if (pdf.busy() || pdf.thumbnailLoading() || !pdf.thumbnails().isEmpty() || !pdf.ready()) return 56;
        pdf.loadReadingGroup(2);
        if (!awaitPdf(pdf) || !pdf.readingGroup() || pdf.thumbnails().size() != 2 || pdf.thumbnailStart() != 1) return 66;
        QStringList readingFiles;
        for (int i = 0; i < 2; ++i) {
            auto entry = pdf.thumbnails().at(i).toMap();
            QString path = entry.value("image").toUrl().toLocalFile();
            QImage raster(path);
            if (raster.isNull() || qMax(raster.width(), raster.height()) != 1600 || entry.value("page").toInt() != i + 1) return 67;
            const QColor pixel = raster.pixelColor(raster.width()/2, raster.height()/2);
            if (i == 0 ? pixel.red() < 240 : pixel.blue() < 240) return 68;
            readingFiles.append(path);
        }
        pdf.clearThumbnails();
        for (const auto &file : readingFiles) if (QFile::exists(file)) return 69;
        if (pdf.readingGroup() || !pdf.ready() || pdf.page() != 1) return 70;
        pdf.loadReadingGroup(1); pdf.clearThumbnails(); QCoreApplication::processEvents();
        if (pdf.busy() || pdf.readingGroup() || !pdf.thumbnails().isEmpty()) return 71;
        pdf.go(0); pdf.go(3);
        if (pdf.page() != 1) return 25;
        pdf.go(2);
        if (!pdf.busy() || !awaitPdf(pdf)) return 37;
        const QString secondPath = pdf.image().toLocalFile();
        const QImage second(secondPath);
        if (pdf.page() != 2 || second.isNull() || QFile::exists(firstPath)) return 26;
        const QColor blue = second.pixelColor(second.width()/2, second.height()/2);
        if (blue.blue() < 240 || blue.red() > 15) return 27;
        pdf.go(1);
        if (!awaitPdf(pdf)) return 38;
        if (pdf.page() != 1) return 28;
        pdf.clear();
        if (pdf.ready() || QFile::exists(secondPath)) return 29;
        pdf.open(QUrl("https://example.invalid/document.pdf"));
        if (pdf.ready()) return 30;
        QTemporaryDir badDir;
        QFile bad(badDir.filePath("bad.pdf"));
        if (!bad.open(QIODevice::WriteOnly) || bad.write("%PDF-bad") != 8) return 31;
        bad.close(); pdf.open(QUrl::fromLocalFile(bad.fileName()));
        if (!awaitPdf(pdf)) return 39;
        if (pdf.ready()) return 32;
        if (!f.open(QIODevice::ReadOnly) || QCryptographicHash::hash(f.readAll(), QCryptographicHash::Sha256) != before) return 33;
        return 0;
    }
    if (app.arguments().contains("--self-test")) {
        QTemporaryDir dir;
        if (!dir.isValid()) return 1;
        if (!iconDrawn()) return 10;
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
    engine.rootContext()->setContextProperty("gmdPreview", &gmd);
    engine.rootContext()->setContextProperty("pdfPreview", &pdf);
    engine.loadFromModule("GoreeCloud.Viewer", "Main");
    if (engine.rootObjects().isEmpty()) return 9;
    if (app.arguments().contains("--goreemark-ui-test")) {
        const auto args=app.arguments();const int index=args.indexOf("--goreemark-ui-test");
        if(index+1>=args.size()||!gmd.available())return 120;
        auto *window=qobject_cast<QQuickWindow*>(engine.rootObjects().first());
        if(!window||!QMetaObject::invokeMethod(window,"openSelected",Q_ARG(QVariant,QVariant(QUrl::fromLocalFile(args[index+1])))))return 121;
        when(&app,[&gmd,window]{auto *c=gmd.controller();auto *b=findVisual(window->contentItem(),"openForm_1");return c&&c->property("ready").toBool()&&b&&b->isVisible();},[&app,&gmd,window](bool){
            auto *c=gmd.controller();
            if(!c||!c->property("ready").toBool()||!window->property("gmdMode").toBool()) {app.exit(122);return;}
            auto *view=findVisual(window->contentItem(),"embeddedGoreeMark");
            auto *button=findVisual(window->contentItem(),"openForm_1");
            if(!view||!view->isVisible()||!button||window->grabWindow().isNull()){qWarning()<<"Embedding visual check"<<view<<(view&&view->isVisible())<<button<<window->grabWindow().size();app.exit(123);return;}
            const auto model=c->property("documentModel").toMap();
            if(model.value("form_count").toInt()!=2){app.exit(132);return;}
            const auto blocks=model.value("blocks").toList();
            QStringList images;
            for(qsizetype i=0;i<blocks.size();++i){
                const auto block=blocks[i].toMap();
                if(block.value("kind").toString()=="image"&&!block.value("data").toString().isEmpty())images<<QString("image_%1").arg(i);
            }
            when(&app,[window,images]{for(const auto &name:images){auto *image=findVisual(window->contentItem(),name);if(!image||image->property("status").toInt()!=1)return false;}return true;},[&app,&gmd,c](bool drawn){
                if(!drawn){app.exit(133);return;}
                if(!QMetaObject::invokeMethod(c,"selectForm",Q_ARG(int,1))){app.exit(124);return;}
                when(&app,[c]{return !c->property("busy").toBool()&&c->property("selected").toInt()==1&&!c->property("outputs").toList().isEmpty();},[&app,&gmd,c](bool selected){
                    if(!selected){app.exit(125);return;}
                    if(!QMetaObject::invokeMethod(c,"setValue",Q_ARG(QString,QStringLiteral("x")),Q_ARG(QString,QStringLiteral("5")))){app.exit(134);return;}
                    when(&app,[c]{return c->property("outputs").toList().value(0).toMap().value("value").toString()=="10";},[&app,&gmd](bool updated){
                        if(!updated){app.exit(135);return;}
                        gmd.clear();app.exit(gmd.controller()?126:0);
                    });
                });
            });
        });
    } else if (app.arguments().contains("--screens-test")) {
        // Walks through every screen with synthetic files: DIRECTORY TEXT PDF GMD light|dark
        const auto args=app.arguments();const int at=args.indexOf("--screens-test");
        if(at+5>=args.size()||!gmd.available())return 160;
        auto *window=qobject_cast<QQuickWindow*>(engine.rootObjects().first());
        auto *files=new QTemporaryDir;QObject::connect(&app,&QCoreApplication::aboutToQuit,[files]{delete files;});
        QFile bad(files->filePath("refused.gmd"));
        if(!window||!bad.open(QIODevice::WriteOnly)||bad.write("<!-- goreemark:9.9 -->\n")<1)return 161;
        bad.close();
        const QString dir=args[at+1]+"/"+args[at+5]+"-";
        window->setProperty("dark",args[at+5]=="dark");
        const auto item=[window](const QString &name){return findVisual(window->contentItem(),name);};
        const auto open=[window](const QString &path){return QMetaObject::invokeMethod(window,"openSelected",Q_ARG(QVariant,QVariant(QUrl::fromLocalFile(path))));};
        const auto on=[window](const char *name){return window->property(name).toBool();};
        const auto atHome=[item,on]{auto *home=item("home");return home&&home->isVisible()&&!on("opened");};
        struct Step{QString picture;std::function<bool()> act;std::function<bool()> done;};
        auto *menu=window->findChild<QObject*>("pdfOptions");
        const QString text=args[at+2],pdfFile=args[at+3],document=args[at+4];
        auto steps=std::make_shared<QList<Step>>(QList<Step>{
            {"home",[]{return true;},[atHome,item]{return atHome()&&item("openGoreeMark")->isVisible()&&item("openText")->isVisible()&&item("openPdf")->isVisible()&&!item("notice")->isVisible();}},
            {"refused",[open,&bad,files]{return open(files->filePath("refused.gmd"));},[atHome,item]{return atHome()&&item("notice")->isVisible()&&item("notice")->property("text").toString()=="This is not a valid GoreeMark document.";}},
            {"text",[open,text]{return open(text);},[on]{return on("textOpen");}},
            {"goreemark",[open,document]{return open(document);},[on,item,&gmd]{auto *t=item("table_5");return on("gmdOpen")&&gmd.controller()->property("ready").toBool()&&t&&t->isVisible()&&!item("bottomBar")->isVisible();}},
            {"pdf",[window,&gmd,&pdf,pdfFile]{gmd.clear();window->setProperty("gmdMode",false);window->setProperty("pdfMode",true);pdf.open(QUrl::fromLocalFile(pdfFile));return true;},[on,&pdf]{return on("pdfOpen")&&pdf.ready()&&!pdf.busy();}},
            {"pdf-options",[item]{return QMetaObject::invokeMethod(item("optionsButton"),"click");},[menu]{return menu&&menu->property("opened").toBool();}},
            {"pdf-pages",[window,menu,&pdf]{QMetaObject::invokeMethod(menu,"close");window->setProperty("pagesOpen",true);pdf.loadThumbnails(1);return true;},[item,menu,&pdf]{return !menu->property("visible").toBool()&&item("pageRail")->isVisible()&&!pdf.busy()&&pdf.thumbnails().size()==5;}},
            {"pdf-scroll",[window]{return QMetaObject::invokeMethod(window,"loadReadingGroup",Q_ARG(QVariant,QVariant(2)));},[on,&pdf]{return on("scrollMode")&&!pdf.busy()&&pdf.thumbnails().size()==3;}},
            {"pdf-narrow",[window]{window->resize(430,820);return QMetaObject::invokeMethod(window,"exitScroll");},[on,window,&pdf]{return !on("scrollMode")&&window->width()==430&&!pdf.busy();}},
            {"home-narrow",[item]{return QMetaObject::invokeMethod(item("closeDocument"),"click");},[atHome,item,&pdf]{return atHome()&&!pdf.ready()&&!item("notice")->isVisible();}}});
        const auto roles=window->property("roles").toMap();
        const QColor canvas(roles.value("canvas").toString()),accent=window->property("accent").value<QColor>(),tint=window->property("tint").value<QColor>();
        if(contrast(accent,canvas)<4.5||contrast(accent,tint)<4.5||contrast(QColor(roles.value("text-soft").toString()),canvas)<4.5||contrast(QColor(roles.value("negative").toString()),canvas)<4.5)return 162;
        auto next=std::make_shared<std::function<void(int)>>();
        *next=[&app,steps,next,window,dir](int n){
            if(n==steps->size()){app.exit(0);return;}
            const auto &step=(*steps)[n];
            if(!step.act()){qWarning()<<"Could not start"<<step.picture;app.exit(163);return;}
            when(&app,step.done,[&app,steps,next,window,dir,n](bool ok){
                const auto name=(*steps)[n].picture;
                if(!ok){qWarning()<<"Never reached"<<name;app.exit(164);return;}
                QTimer::singleShot(250,&app,[&app,next,window,dir,n,name]{ // Layout and pictures settle.
                    if(!window->grabWindow().save(dir+name+".png","PNG")){app.exit(165);return;}
                    if(!buttonsFit(window->contentItem(),window->width())){qWarning()<<"On screen"<<name;app.exit(166);return;}
                    (*next)(n+1);
                });
            });
        };
        QTimer::singleShot(0,&app,[next]{(*next)(0);});
    } else if (app.arguments().contains("--goreemark-document-test")) {
        // Compares the whole document model with the committed one and checks that its tables are drawn.
        const auto args=app.arguments();const int index=args.indexOf("--goreemark-document-test");
        if(index+2>=args.size()||!gmd.available())return 142;
        QFile file(args[index+2]);
        if(!file.open(QIODevice::ReadOnly))return 143;
        const auto expected=QJsonDocument::fromJson(file.readAll()).object();
        const QString shot=args.value(index+3);
        auto *window=qobject_cast<QQuickWindow*>(engine.rootObjects().first());
        if(!window||expected.isEmpty()||!QMetaObject::invokeMethod(window,"openSelected",Q_ARG(QVariant,QVariant(QUrl::fromLocalFile(args[index+1])))))return 144;
        QStringList tables;
        const auto blocks=expected.value("document").toObject().toVariantMap().value("blocks").toList();
        for(qsizetype i=0;i<blocks.size();++i)if(blocks[i].toMap().value("kind").toString()=="table")tables<<QString("table_%1").arg(i);
        if(tables.size()<3)return 145;
        when(&app,[&gmd,window,tables]{auto *c=gmd.controller();if(!c||!c->property("ready").toBool())return false;
            for(const auto &name:tables){auto *t=findVisual(window->contentItem(),name);if(!t||!t->isVisible()||t->height()<20)return false;}return true;},[&app,&gmd,window,expected,shot](bool drawn){
            auto *c=gmd.controller();
            if(!c||!c->property("ready").toBool()){app.exit(146);return;}
            if(QJsonObject::fromVariantMap(c->property("documentModel").toMap())!=expected.value("document").toObject()){app.exit(147);return;}
            if(c->property("trust").toString()!=expected.value("trust").toString()){app.exit(148);return;}
            const auto image=window->grabWindow();
            if(!drawn||image.isNull()){app.exit(149);return;}
            auto *bar=findVisual(window->contentItem(),"bottomBar");
            if(!bar||bar->isVisible()){app.exit(151);return;}
            if(!shot.isEmpty()&&!image.save(shot,"PNG")){app.exit(150);return;}
            app.exit(0);
        });
    } else if (app.arguments().contains("--goreemark-protected-test")) {
        const auto args=app.arguments();
        if(args.size()!=8||!gmd.available())return 136;
        auto *window=qobject_cast<QQuickWindow*>(engine.rootObjects().first());
        auto url=[](const QString &p){return p=="-"?QUrl():QUrl::fromLocalFile(p);};
        const bool authenticate=args[6]=="auth";
        const bool expect=args[7]=="pass";
        if(!window||!QMetaObject::invokeMethod(window,"openProtectedDocument",
          Q_ARG(QVariant,QVariant(url(args[2]))),Q_ARG(QVariant,QVariant(url(args[3]))),
          Q_ARG(QVariant,QVariant(url(args[4]))),Q_ARG(QVariant,QVariant(url(args[5]))),
          Q_ARG(QVariant,QVariant(authenticate))))return 137;
        const auto denied=[&gmd]{
            auto *c=gmd.controller();
            return !c?!gmd.status().isEmpty():!c->property("ready").toBool()&&!c->property("busy").toBool()&&c->property("documentModel").toMap().isEmpty()&&!c->property("error").toString().isEmpty();
        };
        const auto opened=[&gmd,window]{auto *c=gmd.controller();return c&&c->property("ready").toBool()&&findVisual(window->contentItem(),"openForm_1");};
        when(&app,[denied,opened]{return denied()||opened();},[&app,&gmd,window,expect,authenticate,denied](bool){
            auto *c=gmd.controller();
            if(!expect){app.exit(denied()?0:138);return;}
            if(!c||!c->property("ready").toBool()||!window->property("gmdMode").toBool()){app.exit(139);return;}
            const auto trust=c->property("trust").toString();
            if(authenticate?!trust.contains("Authenticated signer SHA256:"):!trust.contains("sender not authenticated")){app.exit(140);return;}
            if(!findVisual(window->contentItem(),"openForm_1")||window->grabWindow().isNull()){app.exit(141);return;}
            gmd.clear();app.exit(0);
        });
    } else if (app.arguments().contains("--goreemark-denial-test")) {
        const auto args=app.arguments();
        const int i=args.indexOf("--goreemark-denial-test");
        if(i+1>=args.size()||!gmd.available())return 127;
        gmd.open(QUrl::fromLocalFile(args[i+1]));
        return !gmd.controller()&&!gmd.status().isEmpty()?0:128;
    } else if (app.arguments().contains("--open-goreemark")) {
        const auto args=app.arguments();
        if(args.size()!=3||args[1]!="--open-goreemark"||!args[2].startsWith('/'))return 129;
        const auto url=QUrl::fromLocalFile(args[2]);
        if(!gmd.recognizes(url))return 130;
        auto *window=qobject_cast<QQuickWindow*>(engine.rootObjects().first());
        if(!window||!QMetaObject::invokeMethod(window,"openSelected",Q_ARG(QVariant,QVariant(url))))return 131;
    } else if (app.arguments().contains("--scroll-ui-smoke")) {
        const auto args = app.arguments();
        const int index = args.indexOf("--scroll-ui-smoke");
        if (index + 1 >= args.size()) return 91;
        auto *window = qobject_cast<QQuickWindow *>(engine.rootObjects().first());
        if (!window) return 92;
        pdf.open(QUrl::fromLocalFile(args.at(index + 1)));
        if (!awaitPdf(pdf) || pdf.pages() != 7 || !window->setProperty("pdfMode", true)) return 93;
        if (!QMetaObject::invokeMethod(window, "loadReadingGroup", Q_ARG(QVariant, QVariant(1))) || !awaitPdf(pdf)) return 94;
        auto *list = window->findChild<QQuickItem *>("readingList");
        QTimer::singleShot(300, &app, [&app, &pdf, window, list] {
            if (!list || list->property("count").toInt() != 7 || pdf.thumbnails().size() != 2) { app.exit(95); return; }
            const QString evicted = pdf.thumbnails().first().toMap().value("image").toUrl().toLocalFile();
            const double stride = list->property("slotHeight").toDouble() + list->property("spacing").toDouble();
            list->setProperty("contentY", stride * 3);
            QTimer::singleShot(800, &app, [&app, &pdf, window, list, evicted] {
                if (!awaitPdf(pdf) || window->property("visiblePage").toInt() != 4 ||
                    pdf.thumbnailStart() != 3 || pdf.thumbnails().size() != 3 || QFile::exists(evicted)) { app.exit(96); return; }
                list->setProperty("contentY", list->property("contentHeight").toDouble() - list->height());
                QTimer::singleShot(800, &app, [&app, &pdf, window] {
                    if (!awaitPdf(pdf) || window->property("visiblePage").toInt() != 7 ||
                        pdf.thumbnailStart() != 6 || pdf.thumbnails().size() != 2) { app.exit(97); return; }
                    if (!QMetaObject::invokeMethod(window, "selectReadingPage", Q_ARG(QVariant, QVariant(7))) ||
                        !awaitPdf(pdf) || pdf.page() != 7 || pdf.readingGroup()) { app.exit(98); return; }
                    app.exit(0);
                });
            });
        });
    } else if (app.arguments().contains("--pdf-ui-smoke")) {
        const auto args = app.arguments();
        const int index = args.indexOf("--pdf-ui-smoke");
        if (index + 1 >= args.size()) return 40;
        auto *window = qobject_cast<QQuickWindow *>(engine.rootObjects().first());
        if (!window) return 41;
        pdf.open(QUrl::fromLocalFile(args.at(index + 1)));
        if (!awaitPdf(pdf) || !pdf.ready() || !window->setProperty("pdfMode", true)) return 42;
        if (!window->setProperty("pagesOpen", true)) return 57;
        pdf.loadThumbnails(1);
        if (!awaitPdf(pdf) || pdf.thumbnails().size() != 2) return 58;
        QTimer::singleShot(600, &app, [&app, &pdf, window] {
            const QImage shot = window->grabWindow();
            if (shot.isNull()) { app.exit(43); return; }
            int reds = 0, blues = 0;
            for (int y = 0; y < shot.height(); y += 4)
                for (int x = 0; x < shot.width(); x += 4) {
                    const QColor pixel = shot.pixelColor(x,y);
                    if (pixel.red() > 235 && pixel.green() < 20 && pixel.blue() < 20) ++reds;
                    if (pixel.blue() > 235 && pixel.green() < 20 && pixel.red() < 20) ++blues;
                }
            if (reds <= 500 || blues <= 10) { app.exit(44); return; }
            auto *canvas = window->findChild<QQuickItem *>("pdfCanvas");
            auto *image = window->findChild<QQuickItem *>("pageImage");
            auto *rail = window->findChild<QQuickItem *>("pageRail");
            auto *toolbar = window->findChild<QQuickItem *>("openToolbar");
            if (!canvas || !image || !rail || !toolbar || !rail->isVisible()) { app.exit(59); return; }
            if (image->width() > canvas->width() + 1 || image->height() > canvas->height() + 1) { app.exit(60); return; }
            window->setProperty("fitWidth", true);
            QTimer::singleShot(150, &app, [&app, &pdf, window, canvas, image, rail, toolbar] {
                if (qAbs(image->width() - canvas->width()) > 1) { app.exit(61); return; }
                if (!QMetaObject::invokeMethod(window, "toggleFocus")) { app.exit(64); return; }
                window->setProperty("fitWidth", false);
                window->resize(540, 800);
                QTimer::singleShot(150, &app, [&app, &pdf, window, canvas, image, rail, toolbar] {
                    if (rail->isVisible() || toolbar->isVisible() || !pdf.thumbnails().isEmpty() || !window->property("focusMode").toBool() || image->height() > canvas->height() + 1 ||
                        image->width() > canvas->width() + 1) { app.exit(62); return; }
                    if (!QMetaObject::invokeMethod(window, "toggleFocus")) { app.exit(65); return; }
                    QTimer::singleShot(100, &app, [&app, &pdf, window, toolbar] {
                        if (!toolbar->isVisible()) { app.exit(63); return; }
                        if (!QMetaObject::invokeMethod(window, "loadReadingGroup", Q_ARG(QVariant, QVariant(1))) || !awaitPdf(pdf)) { app.exit(72); return; }
                        auto *list = window->findChild<QQuickItem *>("readingList");
                        QTimer::singleShot(200, &app, [&app, &pdf, window, list] {
                            if (!list || !list->isVisible() || list->property("count").toInt() != 2 ||
                                list->property("contentHeight").toDouble() <= list->height()) { app.exit(73); return; }
                            list->setProperty("contentY", list->property("contentHeight").toDouble() - list->height());
                            QTimer::singleShot(350, &app, [&app, &pdf, window] {
                                if (window->property("visiblePage").toInt() != 2) { app.exit(90); return; }
                                if (!QMetaObject::invokeMethod(window, "exitScroll") || pdf.readingGroup() || !pdf.thumbnails().isEmpty()) { app.exit(74); return; }
                                app.exit(0);
                            });
                        });
                    });
                });
            });
        });
    } else if (app.arguments().contains("--smoke-test")) QTimer::singleShot(500, &app, &QCoreApplication::quit);
    return app.exec();
}
