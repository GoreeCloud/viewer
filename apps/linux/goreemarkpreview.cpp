// SPDX-License-Identifier: GPL-3.0-or-later
#include "goreemarkpreview.h"
#include <QFileInfo>
#ifdef VIEWER_GOREEMARK
#include "controller.h"
#endif
namespace {
bool regular(const QUrl &url){
 if(!url.isLocalFile()||!url.host().isEmpty()||url.hasQuery()||url.hasFragment())return false;
 const QFileInfo f(url.toLocalFile());
 return f.isAbsolute()&&f.isFile()&&!f.isSymLink()&&!f.filePath().contains(QChar::Null);
}
bool hasSignature(const QString &path){
 QStringList candidates{path+".sig"};
 if(path.endsWith(".age",Qt::CaseInsensitive))candidates<<path.chopped(4)+".sig";
 for(const auto &name:candidates){const QFileInfo f(name);if(f.exists()||f.isSymLink())return true;}
 return false;
}
QString mode(const QUrl &url){
 const auto path=url.path().toLower();
 if(path.endsWith(".gmdx.age")||path.endsWith(".gmdx.sig"))return "locked";
 if(path.endsWith(".gmdx"))return "viewer-package-host";
 if(path.endsWith(".gmd"))return "viewer-host";
 return {};
}
}
bool GoreeMarkPreview::available()const{
#ifdef VIEWER_GOREEMARK
 return true;
#else
 return false;
#endif
}
bool GoreeMarkPreview::recognizes(const QUrl &url)const{return !mode(url).isEmpty();}
void GoreeMarkPreview::clear(){
 auto *old=current;current=nullptr;message.clear();filename.clear();emit changed();
 if(old)old->deleteLater();
}
void GoreeMarkPreview::open(const QUrl &url){
 clear();
 const auto selection=mode(url);
 if(!url.isLocalFile()||!url.host().isEmpty()||url.hasQuery()||url.hasFragment()||selection.isEmpty()){
  message="Select a local GoreeMark file.";emit changed();return;
 }
 const QFileInfo f(url.toLocalFile());
 if(!f.isAbsolute()||!f.isFile()||f.isSymLink()||f.filePath().contains(QChar::Null)){
  message="Select a trusted regular local file.";emit changed();return;
 }
 filename=f.fileName();
 if(selection=="locked"){
  message="Explicit identity or signature selection is required. Use Open protected for explicit trust and identity selection.";emit changed();return;
 }
 if(selection=="viewer-package-host"&&hasSignature(f.filePath())){
  message="A detached signature is present. Use an explicit trusted-signer opening workflow.";emit changed();return;
 }
 launch({selection,f.absoluteFilePath()});
}
void GoreeMarkPreview::openProtected(const QUrl &document,const QUrl &identity,const QUrl &signature,const QUrl &publicKey,bool authenticate){
 clear();
 const auto path=document.toLocalFile();
 const bool encrypted=path.endsWith(".gmdx.age",Qt::CaseInsensitive);
 const bool packaged=path.endsWith(".gmdx",Qt::CaseInsensitive);
 if(!regular(document)||(!encrypted&&!packaged)){
  message="Select a trusted local GMDX package.";emit changed();return;
 }
 filename=QFileInfo(path).fileName();
 if(!authenticate&&(!encrypted||hasSignature(path)||!signature.isEmpty()||!publicKey.isEmpty())){
  message="Signer authentication is required for this selection.";emit changed();return;
 }
 if((encrypted&&!regular(identity))||(!encrypted&&!identity.isEmpty())||
    (authenticate&&(!regular(signature)||!regular(publicKey)))){
  message="Select all required trusted regular identity and signer files.";emit changed();return;
 }
 QStringList args{encrypted?(authenticate?"viewer-decrypt-auth-host":"viewer-decrypt-host"):"viewer-auth-host",path};
 if(encrypted)args<<identity.toLocalFile();
 if(authenticate)args<<signature.toLocalFile()<<publicKey.toLocalFile();
 launch(args);
}
void GoreeMarkPreview::launch(const QStringList &args){
#ifdef VIEWER_GOREEMARK
 auto *c=new Controller(this);current=c;emit changed();
 c->startViewer(QString::fromUtf8(VIEWER_GOREEMARK_ENGINE),args);
#else
 Q_UNUSED(args);
 message="This build does not include the native GoreeMark adapter.";emit changed();
#endif
}
