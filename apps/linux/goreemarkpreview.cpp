// SPDX-License-Identifier: GPL-3.0-or-later
#include "goreemarkpreview.h"
#include <QFileInfo>
#ifdef VIEWER_GOREEMARK
#include "controller.h"
#endif
namespace {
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
  message="Explicit identity or signature selection is required. This integrated preview does not open encrypted files or signatures.";emit changed();return;
 }
 const QFileInfo sidecar(f.filePath()+".sig");
 if(selection=="viewer-package-host"&&(sidecar.exists()||sidecar.isSymLink())){
  message="A detached signature is present. Use an explicit trusted-signer opening workflow.";emit changed();return;
 }
#ifdef VIEWER_GOREEMARK
 auto *c=new Controller(this);current=c;emit changed();
 c->startViewer(QString::fromUtf8(VIEWER_GOREEMARK_ENGINE),{selection,f.absoluteFilePath()});
#else
 message="This build does not include the native GoreeMark adapter.";emit changed();
#endif
}
