// SPDX-License-Identifier: GPL-3.0-or-later
import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Dialogs
ApplicationWindow {
    id: window
    width: 980; height: 700; minimumWidth: 390; minimumHeight: 360; visible: true
    title: gmdMode && gmdPreview.name ? gmdPreview.name + " — Viewer" : pdfMode && pdfPreview.ready ? pdfPreview.name + " — Viewer" : documentPreview.ready ? documentPreview.name + " — Viewer" : "GoreeCloud Viewer"
    property bool pdfMode: false
    property bool gmdMode: false
    function openSelected(url) {
        window.scrollMode=false; window.focusMode=false; window.pagesOpen=false; window.pdfMode=false
        pdfPreview.clear(); documentPreview.clear(); gmdPreview.clear()
        window.gmdMode=gmdPreview.recognizes(url)
        if(window.gmdMode) gmdPreview.open(url); else documentPreview.open(url)
    }
    function openProtectedDocument(doc, identity, signature, key, authenticate) {
        window.scrollMode=false; window.focusMode=false; window.pagesOpen=false; window.pdfMode=false
        pdfPreview.clear(); documentPreview.clear(); window.gmdMode=true
        gmdPreview.openProtected(doc, identity, signature, key, authenticate)
    }
    property real zoom: 1.0
    property bool pagesOpen: false
    property bool focusMode: false
    property bool fitWidth: false
    property bool scrollMode: false
    property int visiblePage: 1
    property int requestedPage: 0
    function loadReadingGroup(anchor) {
        if (!pdfPreview.ready || pdfPreview.busy) return
        if (pagesOpen) { pagesOpen = false; pdfPreview.clearThumbnails() }
        scrollMode = true
        visiblePage = anchor
        requestedPage = anchor
        pdfPreview.loadReadingWindow(anchor)
        readingList.positionViewAtIndex(anchor - 1, ListView.Beginning)
    }
    function updateVisiblePage() {
        if (!scrollMode || readingList.count === 0) return
        let index = Math.floor((readingList.contentY - readingList.originY + readingList.height / 2) / (readingList.slotHeight + readingList.spacing))
        visiblePage = Math.max(1, Math.min(pdfPreview.pages, index + 1))
        if (requestedPage !== visiblePage) readingDelay.restart()
    }
    function exitScroll() {
        scrollMode = false
        readingDelay.stop()
        requestedPage = 0
        pdfPreview.clearThumbnails()
    }
    function selectReadingPage(page) {
        if (pdfPreview.busy) return
        exitScroll()
        pdfPreview.go(page)
        pdfCanvas.contentX = 0; pdfCanvas.contentY = 0
    }
    Timer {
        id: readingDelay; interval: 180; repeat: false
        onTriggered: {
            if (!window.scrollMode || pdfPreview.busy || window.requestedPage === window.visiblePage) return
            window.requestedPage = window.visiblePage
            pdfPreview.loadReadingWindow(window.visiblePage)
        }
    }
    Connections {
        target: pdfPreview
        function onChanged() {
            if (window.scrollMode && !pdfPreview.busy && window.requestedPage !== window.visiblePage)
                readingDelay.restart()
        }
    }
    function resetView() {
        zoom = 1.0; fitWidth = false
        pdfCanvas.contentX = 0; pdfCanvas.contentY = 0
    }
    function setFit(widthMode) {
        fitWidth = widthMode; zoom = 1.0
        pdfCanvas.contentX = 0; pdfCanvas.contentY = 0
    }
    function toggleFocus() {
        if (focusMode) { focusMode = false; return }
        if (!pdfMode || !pdfPreview.ready || pdfPreview.busy || scrollMode) return
        if (pagesOpen) { pagesOpen = false; pdfPreview.clearThumbnails() }
        focusMode = true
    }
    property bool dark: Application.styleHints.colorScheme === Qt.Dark
    property var roles: documentPreview.palette[dark ? "dark" : "light"]
    color: roles.canvas
    palette.window: roles.canvas
    palette.base: roles.surface
    palette.text: roles.text
    palette.windowText: roles.text
    palette.buttonText: roles.text
    palette.button: roles["surface-tonal"]
    property int searchOffset: 0
    function nextMatch() {
        if (!documentPreview.ready || query.text.length === 0) return
        let pos = reader.text.indexOf(query.text, searchOffset)
        if (pos < 0 && searchOffset !== 0) pos = reader.text.indexOf(query.text, 0)
        if (pos < 0) { searchStatus.text = "No match"; return }
        reader.forceActiveFocus()
        reader.select(pos, pos + query.text.length)
        searchOffset = pos + query.text.length
        searchStatus.text = "Match found"
    }
    Connections {
        target: documentPreview
        function onChanged() { window.searchOffset = 0; searchStatus.text = ""; query.text = "" }
    }
    FileDialog {
        id: picker; title: "Open document"; fileMode: FileDialog.OpenFile
        nameFilters: ["GoreeMark documents (*.gmd *.gmdx *.gmdx.age)", "Text documents (*.txt *.md *.markdown *.log)", "All files (*)"]
        onAccepted: window.openSelected(selectedFile)
    }
    FileDialog {
        id: protectedPicker; title: "Choose protected GoreeMark package"; fileMode: FileDialog.OpenFile
        nameFilters: ["GoreeMark packages (*.gmdx *.gmdx.age)"]
        onAccepted: {
            protectedDialog.document = selectedFile
            protectedDialog.identity = ""; protectedDialog.signature = ""; protectedDialog.publicKey = ""
            requireSigner.checked = true
            protectedDialog.open()
        }
    }
    FileDialog { id: identityPicker; title: "Select private age identity file"; onAccepted: protectedDialog.identity=selectedFile }
    FileDialog { id: signaturePicker; title: "Select detached signature"; onAccepted: protectedDialog.signature=selectedFile }
    FileDialog { id: keyPicker; title: "Select independently trusted signer public key"; onAccepted: protectedDialog.publicKey=selectedFile }
    Dialog {
        id: protectedDialog; objectName: "gmdProtectedDialog"; title: "Open protected GoreeMark"; anchors.centerIn: parent; modal: true
        property url document: ""
        property url identity: ""
        property url signature: ""
        property url publicKey: ""
        readonly property bool encrypted: document.toString().toLowerCase().endsWith(".gmdx.age")
        standardButtons: Dialog.Cancel
        onClosed: { identity=""; signature=""; publicKey=""; document="" }
        ColumnLayout {
            width: Math.min(window.width-90,450)
            Label { text: "Choose only keys you independently trust. Encryption does not establish sender identity."; wrapMode: Text.Wrap; textFormat: Text.PlainText; Layout.fillWidth:true }
            CheckBox { id: requireSigner; objectName:"requireSigner"; text:"Require signer authentication"; enabled:protectedDialog.encrypted; checked:true }
            Button { visible: protectedDialog.encrypted; text: protectedDialog.identity.toString() ? "Identity selected · change" : "Choose age identity"; Layout.fillWidth:true; onClicked:identityPicker.open() }
            Button { visible: requireSigner.checked; text: protectedDialog.signature.toString() ? "Signature selected · change" : "Choose signature"; Layout.fillWidth:true; onClicked:signaturePicker.open() }
            Button { visible: requireSigner.checked; text: protectedDialog.publicKey.toString() ? "Trusted public key selected · change" : "Choose trusted public key"; Layout.fillWidth:true; onClicked:keyPicker.open() }
            Label { visible: !requireSigner.checked; text:"Sender will not be authenticated. Packages with known signature sidecars cannot use this mode."; wrapMode:Text.Wrap; Layout.fillWidth:true }
            Button {
                objectName:"confirmProtected"; text:"Verify and open"; Layout.fillWidth:true
                enabled:(!protectedDialog.encrypted||protectedDialog.identity.toString()!=="")&&(!requireSigner.checked||(protectedDialog.signature.toString()!==""&&protectedDialog.publicKey.toString()!==""))
                onClicked:{
                    window.openProtectedDocument(protectedDialog.document,protectedDialog.identity,requireSigner.checked?protectedDialog.signature:"",requireSigner.checked?protectedDialog.publicKey:"",requireSigner.checked)
                    protectedDialog.close()
                }
            }
        }
    }
    FileDialog {
        id: pdfPicker; title: "Open trusted PDF"; fileMode: FileDialog.OpenFile
        nameFilters: ["PDF documents (*.pdf)"]
        onAccepted: { gmdPreview.clear(); window.gmdMode=false; documentPreview.clear(); window.scrollMode = false; window.focusMode = false; window.pagesOpen = false; window.pdfMode = true; window.resetView(); pdfPreview.open(selectedFile) }
    }
    Dialog {
        id: trustDialog; title: "Trusted PDF preview"
        anchors.centerIn: parent; modal: true; standardButtons: Dialog.Open | Dialog.Cancel
        onAccepted: pdfPicker.open()
        Label { width: Math.min(window.width - 90, 390); wrapMode: Text.WordWrap; text: "Development preview. Only open documents you created or trust. Linux namespace isolation is enabled, but hostile-document qualification is incomplete. PDFs up to 16 MiB; encrypted files unsupported." }
    }
    Dialog {
        id: pageDialog; title: "Go to page"; anchors.centerIn: parent; modal: true
        standardButtons: Dialog.Cancel
        function jump() {
            if (!jumpField.acceptableInput || pdfPreview.busy || !pdfPreview.ready) return
            pdfPreview.go(Number(jumpField.text))
            pdfCanvas.contentY = 0
            close()
        }
        ColumnLayout {
            Label { text: "Page 1–" + pdfPreview.pages }
            TextField {
                id: jumpField; Layout.fillWidth: true; Accessible.name: "Page number"
                inputMethodHints: Qt.ImhDigitsOnly
                validator: IntValidator { bottom: 1; top: Math.max(1, pdfPreview.pages) }
                onAccepted: pageDialog.jump()
            }
            RoundedButton { text: "Go"; enabled: jumpField.acceptableInput && pdfPreview.ready && !pdfPreview.busy; onClicked: pageDialog.jump() }
        }
    }
    Shortcut { sequences: [StandardKey.Open]; onActivated: picker.open() }
    Shortcut { sequences: [StandardKey.Find]; enabled: !window.pdfMode && !window.gmdMode; onActivated: query.forceActiveFocus() }
    Shortcut { sequence: "Ctrl+0"; enabled: window.pdfMode && pdfPreview.ready && !window.scrollMode; onActivated: window.setFit(false) }
    Shortcut { sequence: "Ctrl+1"; enabled: window.pdfMode && pdfPreview.ready && !window.scrollMode; onActivated: window.setFit(true) }
    Shortcut { sequence: "Ctrl+2"; enabled: window.pdfMode && pdfPreview.ready && !window.scrollMode && !pdfPreview.busy; onActivated: pdfPreview.setSharp(!pdfPreview.sharp) }
    Shortcut { sequence: "F11"; enabled: window.pdfMode && pdfPreview.ready && !pdfPreview.busy && !window.scrollMode; onActivated: window.toggleFocus() }
    Shortcut { sequence: "Escape"; enabled: window.focusMode; onActivated: window.focusMode = false }
    component RoundedButton: Button {
        background: Rectangle {
            radius: 12
            color: parent.down || parent.checked ? window.roles["outline-soft"] : window.roles["surface-tonal"]
            border.color: parent.activeFocus ? window.roles["focus-ring"] : window.roles["outline-soft"]
        }
    }
    ColumnLayout {
        anchors.fill: parent; anchors.margins: window.focusMode ? 6 : 16; spacing: window.focusMode ? 6 : 12
        Rectangle {
            visible: !window.focusMode
            objectName: "openToolbar"
            Layout.fillWidth: true; implicitHeight: toolbar.implicitHeight + 20
            radius: 18; color: window.roles.surface; border.color: window.roles["outline-soft"]
            RowLayout {
                id: toolbar; anchors.fill: parent; anchors.margins: 10; spacing: 8
                RoundedButton { text: "Open document"; Accessible.name: "Open local text or GoreeMark document"; onClicked: picker.open() }
                RoundedButton { text: "Protected"; Accessible.name: "Open signed or encrypted GoreeMark"; visible:gmdPreview.available; onClicked:protectedPicker.open() }
                RoundedButton { text: "Open PDF"; Accessible.name: "Open trusted PDF"; onClicked: trustDialog.open() }
                Label { text: window.gmdMode && gmdPreview.name ? gmdPreview.name : window.pdfMode && pdfPreview.ready ? pdfPreview.name : documentPreview.ready ? documentPreview.name : "Viewer"; font.bold: true; elide: Text.ElideRight; Layout.fillWidth: true; color: window.roles.text }
                RoundedButton { text: "Close"; enabled: window.gmdMode || documentPreview.ready || pdfPreview.ready || pdfPreview.busy; onClicked: { window.gmdMode=false; gmdPreview.clear(); documentPreview.clear(); pdfPreview.clear(); window.scrollMode = false; window.focusMode = false; window.pagesOpen = false; window.pdfMode = false } }
            }
        }
        Rectangle {
            Layout.fillWidth: true; Layout.fillHeight: true; radius: 18; color: window.roles.surface
            border.color: window.roles["outline-soft"]
            ScrollView {
                anchors.fill: parent; anchors.margins: 14; clip: true
                visible: documentPreview.ready && !window.pdfMode && !window.gmdMode
                TextArea {
                    id: reader; text: documentPreview.content; readOnly: true; selectByMouse: true
                    textFormat: TextEdit.PlainText; wrapMode: TextEdit.Wrap
                    font.pixelSize: 16; color: window.roles.text
                    Accessible.name: "Document text, read only"
                    background: null
                }
            }
            Loader {
                id: gmdLoader
                objectName: "embeddedGoreeMark"
                anchors.fill: parent
                visible: window.gmdMode && !!gmdPreview.controller
            }
            Connections {
                target: gmdPreview
                function onChanged() {
                    gmdLoader.source = ""
                    if (gmdPreview.controller)
                        gmdLoader.setSource("qrc:/goreemark/DocumentView.qml", {controller: gmdPreview.controller})
                }
            }
            Label {
                anchors.centerIn: parent; width: parent.width-32
                visible: window.gmdMode && !gmdPreview.controller
                text: gmdPreview.status; textFormat: Text.PlainText; wrapMode: Text.Wrap
            }
            Rectangle {
                id: pageRail
                objectName: "pageRail"
                visible: !window.scrollMode && !window.focusMode && window.pagesOpen && window.pdfMode && pdfPreview.ready
                anchors.left: parent.left; anchors.top: parent.top; anchors.bottom: parent.bottom
                anchors.margins: 8; width: window.width < 560 ? 108 : 158
                radius: 14; color: window.roles["surface-tonal"]
                ColumnLayout {
                    anchors.fill: parent; anchors.margins: 8; spacing: 5
                    Label { text: "Pages"; font.bold: true; color: window.roles.text }
                    Label {
                        text: pdfPreview.thumbnailStart > 0 ? pdfPreview.thumbnailStart + "–" + Math.min(pdfPreview.pages, pdfPreview.thumbnailStart + 4) : "—"
                        color: window.roles["text-soft"]
                    }
                    ListView {
                        id: thumbList
                        objectName: "thumbList"
                        Layout.fillWidth: true; Layout.fillHeight: true; clip: true
                        spacing: 6; model: pdfPreview.thumbnails
                        delegate: RoundedButton {
                            required property var modelData
                            width: thumbList.width; height: 112
                            enabled: !pdfPreview.busy
                            Accessible.name: "Go to page " + modelData.page
                            checked: pdfPreview.page === modelData.page
                            onClicked: { pdfPreview.go(modelData.page); pdfCanvas.contentY = 0 }
                            contentItem: ColumnLayout {
                                spacing: 3
                                Image {
                                    Layout.fillWidth: true; Layout.fillHeight: true
                                    source: modelData.image; cache: false; fillMode: Image.PreserveAspectFit
                                    visible: source.toString().length > 0
                                }
                                Label {
                                    visible: modelData.image.toString().length === 0
                                    text: modelData.failed ? "Unavailable" : "Loading…"
                                    font.pixelSize: 10; Layout.alignment: Qt.AlignHCenter
                                }
                                Label {
                                    text: (pdfPreview.page === modelData.page ? "• " : "") + "Page " + modelData.page
                                    color: window.roles.text; Layout.alignment: Qt.AlignHCenter
                                }
                            }
                        }
                        ScrollBar.vertical: ScrollBar {}
                    }
                    RowLayout {
                        Layout.fillWidth: true
                        RoundedButton { text: "‹"; Layout.fillWidth: true; Accessible.name: "Previous page group"; enabled: !pdfPreview.busy && pdfPreview.thumbnailStart > 1; onClicked: pdfPreview.loadThumbnails(pdfPreview.thumbnailStart - 1) }
                        RoundedButton { text: "›"; Layout.fillWidth: true; Accessible.name: "Next page group"; enabled: !pdfPreview.busy && pdfPreview.thumbnailStart > 0 && pdfPreview.thumbnailStart + 5 <= pdfPreview.pages; onClicked: pdfPreview.loadThumbnails(pdfPreview.thumbnailStart + 5) }
                    }
                    RoundedButton {
                        text: "Current"; Layout.fillWidth: true
                        Accessible.name: "Show previews around current page"
                        enabled: !pdfPreview.busy; onClicked: pdfPreview.loadThumbnails(pdfPreview.page)
                    }
                }
            }
            Flickable {
                id: pdfCanvas
                objectName: "pdfCanvas"
                anchors.left: pageRail.visible ? pageRail.right : parent.left
                anchors.right: parent.right; anchors.top: parent.top; anchors.bottom: parent.bottom
                anchors.margins: window.focusMode ? 4 : 14; clip: true
                visible: !window.scrollMode && window.pdfMode && pdfPreview.ready
                contentWidth: Math.max(width, pageImage.width)
                contentHeight: Math.max(height, pageImage.height)
                boundsBehavior: Flickable.StopAtBounds
                Image {
                    id: pageImage
                    objectName: "pageImage"
                    source: pdfPreview.image; cache: false
                    fillMode: Image.PreserveAspectFit
                    readonly property real aspect: sourceSize.width > 0 && sourceSize.height > 0 ? sourceSize.width / sourceSize.height : 1
                    readonly property real baseWidth: window.fitWidth ? pdfCanvas.width : Math.min(pdfCanvas.width, pdfCanvas.height * aspect)
                    width: Math.max(1, Math.min(baseWidth * window.zoom, 8192, 8192 * aspect))
                    height: Math.max(1, width / aspect)
                    x: Math.max(0, (pdfCanvas.width - width) / 2)
                    y: Math.max(0, (pdfCanvas.height - height) / 2)
                    Accessible.name: "PDF page " + pdfPreview.page + " of " + pdfPreview.pages
                    Accessible.role: Accessible.Graphic
                }
                ScrollBar.vertical: ScrollBar {}
                ScrollBar.horizontal: ScrollBar {}
            }
            ListView {
                id: readingList
                objectName: "readingList"
                anchors.fill: parent; anchors.margins: 12
                visible: window.scrollMode && pdfPreview.ready
                clip: true; spacing: 14; boundsBehavior: Flickable.StopAtBounds
                readonly property real slotHeight: Math.max(220, height * 0.94)
                model: window.scrollMode && pdfPreview.ready ? pdfPreview.pages : 0
                cacheBuffer: 0
                onContentYChanged: window.updateVisiblePage()
                onMovementEnded: window.updateVisiblePage()
                delegate: Column {
                    required property int index
                    readonly property int pageNumber: index + 1
                    readonly property var entry: {
                        let entries = pdfPreview.thumbnails
                        if (pdfPreview.readingGroup)
                            for (let i = 0; i < entries.length; i++)
                                if (entries[i].page === pageNumber) return entries[i]
                        return { image: "", failed: false }
                    }
                    width: readingList.width; height: readingList.slotHeight; spacing: 5
                    RoundedButton {
                        id: pageButton
                        anchors.horizontalCenter: parent.horizontalCenter
                        text: "Page " + pageNumber + " · Open single"
                        enabled: !pdfPreview.busy
                        Accessible.name: "Open page " + pageNumber + " in single-page view"
                        onClicked: window.selectReadingPage(pageNumber)
                    }
                    Image {
                        anchors.horizontalCenter: parent.horizontalCenter
                        source: entry.image; cache: false
                        fillMode: Image.PreserveAspectFit
                        width: Math.max(1, Math.min(readingList.width - 12, 1600))
                        height: Math.max(1, parent.height - pageButton.height - parent.spacing)
                        Accessible.name: "PDF page " + pageNumber
                        Accessible.role: Accessible.Graphic
                        Rectangle {
                            anchors.fill: parent; visible: parent.status !== Image.Ready
                            color: window.roles["surface-tonal"]; radius: 8
                            Label { anchors.centerIn: parent; text: entry.failed ? "Page unavailable" : "Loading when visible…"; color: window.roles.text }
                        }
                    }
                }
                ScrollBar.vertical: ScrollBar {}
            }
            ColumnLayout {
                anchors.centerIn: parent; width: Math.min(parent.width - 40, 380)
                visible: !window.gmdMode && (window.pdfMode ? !pdfPreview.ready : !documentPreview.ready); spacing: 12
                Label { text: "Read without distractions"; color: window.roles.text; font.pixelSize: 24; font.bold: true; wrapMode: Text.WordWrap; Layout.fillWidth: true }
                Label { text: window.pdfMode ? pdfPreview.status : documentPreview.status; color: window.roles["text-soft"]; wrapMode: Text.WordWrap; Layout.fillWidth: true }
                Label { text: "Text and trusted PDF preview · More formats planned"; color: window.roles["text-soft"]; wrapMode: Text.WordWrap; Layout.fillWidth: true }
                BusyIndicator { running: pdfPreview.busy; visible: running }
                RoundedButton { text: "Open document"; onClicked: picker.open() }
            }
        }
        Rectangle {
            objectName: "bottomBar"
            visible: !window.gmdMode // GoreeMark documents have no controls here.
            Layout.fillWidth: true; implicitHeight: Math.max(controls.implicitHeight, pdfControls.implicitHeight) + 20; radius: 18
            color: window.roles["lens-solid"]; border.color: window.roles["outline-soft"]
            RowLayout {
                id: controls; anchors.fill: parent; anchors.margins: 10; spacing: 8
                visible: !window.pdfMode && !window.gmdMode
                TextField {
                    id: query; Layout.fillWidth: true; placeholderText: "Find exact text"
                    enabled: documentPreview.ready; Accessible.name: "Find exact text in document"
                    background: Rectangle { radius: 12; color: window.roles.surface; border.color: query.activeFocus ? window.roles["focus-ring"] : window.roles["outline-soft"] }
                    onTextChanged: { window.searchOffset = 0; searchStatus.text = "" }
                    onAccepted: window.nextMatch()
                }
                RoundedButton { text: "Next"; enabled: documentPreview.ready && query.text.length > 0; onClicked: window.nextMatch() }
                Label { id: searchStatus; color: window.roles["text-soft"]; visible: text.length > 0 }
                Label { text: documentPreview.ready ? documentPreview.status : "Local only"; color: window.roles["text-soft"]; visible: window.width > 650 }
            }
            RowLayout {
                id: pdfControls; anchors.fill: parent; anchors.margins: 10; spacing: 6
                visible: window.pdfMode && !window.scrollMode
                RoundedButton { text: "‹"; Accessible.name: "Previous page"; enabled: pdfPreview.ready && !pdfPreview.busy && pdfPreview.page > 1; onClicked: { pdfPreview.go(pdfPreview.page - 1); pdfCanvas.contentY = 0 } }
                RoundedButton {
                    text: pdfPreview.ready ? pdfPreview.page + " / " + pdfPreview.pages : "—"
                    Accessible.name: "Go to page"
                    enabled: pdfPreview.ready && !pdfPreview.busy
                    onClicked: { jumpField.text = String(pdfPreview.page); pageDialog.open(); jumpField.forceActiveFocus(); jumpField.selectAll() }
                }
                RoundedButton { text: "›"; Accessible.name: "Next page"; enabled: pdfPreview.ready && !pdfPreview.busy && pdfPreview.page < pdfPreview.pages; onClicked: { pdfPreview.go(pdfPreview.page + 1); pdfCanvas.contentY = 0 } }
                Item { Layout.fillWidth: true }
                RoundedButton { text: "−"; Accessible.name: "Zoom out"; enabled: pdfPreview.ready && window.zoom > 1; onClicked: { window.zoom = Math.max(1, window.zoom - 0.25); pdfCanvas.returnToBounds() } }
                Label { text: Math.round(window.zoom * 100) + "%"; color: window.roles.text }
                RoundedButton { text: "+"; Accessible.name: "Zoom in"; enabled: pdfPreview.ready && window.zoom < 2.0; onClicked: window.zoom = Math.min(2.0, window.zoom + 0.25) }
            }
            RowLayout {
                id: readingControls
                anchors.fill: parent; anchors.margins: 10; spacing: 6
                visible: window.pdfMode && window.scrollMode
                RoundedButton { text: "‹"; Accessible.name: "Previous reading page"; enabled: window.visiblePage > 1; onClicked: readingList.positionViewAtIndex(window.visiblePage - 2, ListView.Beginning) }
                Label {
                    objectName: "visiblePageLabel"
                    text: "Page " + window.visiblePage + " / " + pdfPreview.pages
                    color: window.roles.text; Layout.fillWidth: true; elide: Text.ElideRight
                }
                RoundedButton { text: "›"; Accessible.name: "Next reading page"; enabled: window.visiblePage < pdfPreview.pages; onClicked: readingList.positionViewAtIndex(window.visiblePage, ListView.Beginning) }
                RoundedButton { text: "Single"; Accessible.name: "Open visible page"; enabled: !pdfPreview.busy; onClicked: window.selectReadingPage(window.visiblePage) }
                RoundedButton { text: "Exit"; Accessible.name: "Exit scroll reading"; onClicked: window.exitScroll() }
            }
        }
        RowLayout {
            visible: window.pdfMode
            Layout.fillWidth: true
            spacing: 4
            RoundedButton {
                visible: !window.scrollMode
                text: window.focusMode ? "Exit focus" : "Focus"
                Accessible.name: window.focusMode ? "Exit focus reading mode" : "Enter focus reading mode"
                enabled: window.focusMode || (pdfPreview.ready && !pdfPreview.busy)
                onClicked: window.toggleFocus()
            }
            RoundedButton {
                visible: !window.scrollMode
                text: "Fit page"; Accessible.name: "Fit whole page"
                enabled: pdfPreview.ready; checked: !window.fitWidth && window.zoom === 1
                onClicked: window.setFit(false)
            }
            RoundedButton {
                visible: !window.scrollMode
                text: "Fit width"; Accessible.name: "Fit page width"
                enabled: pdfPreview.ready; checked: window.fitWidth && window.zoom === 1
                onClicked: window.setFit(true)
            }
            RoundedButton {
                visible: !window.focusMode && !window.scrollMode
                text: window.pagesOpen ? "Hide pages" : "Pages"
                Accessible.name: window.pagesOpen ? "Hide page previews" : "Show page previews"
                enabled: pdfPreview.ready && (!pdfPreview.busy || pdfPreview.thumbnailLoading)
                onClicked: {
                    window.pagesOpen = !window.pagesOpen
                    if (window.pagesOpen) pdfPreview.loadThumbnails(pdfPreview.page)
                    else pdfPreview.clearThumbnails()
                }
            }
            RoundedButton {
                visible: !window.scrollMode && !window.focusMode
                text: "Scroll"; Accessible.name: "Read consecutive pages"
                enabled: pdfPreview.ready && !pdfPreview.busy
                onClicked: window.loadReadingGroup(pdfPreview.page)
            }
            Label {
                visible: !window.focusMode || pdfPreview.busy || !pdfPreview.status.startsWith("Read only")
                text: pdfPreview.status; color: window.roles["text-soft"]
                Layout.fillWidth: true; wrapMode: Text.WordWrap; Accessible.name: text
            }
        }
        RowLayout {
            visible: window.pdfMode && pdfPreview.ready && !window.scrollMode
            Layout.fillWidth: true; spacing: 6
            RoundedButton {
                objectName: "qualityButton"
                text: pdfPreview.sharp ? "Sharp · 2400" : "Standard · 1600"
                checked: pdfPreview.sharp
                enabled: !pdfPreview.busy
                Accessible.name: pdfPreview.sharp ? "Switch to standard rendering" : "Render sharper page"
                onClicked: pdfPreview.setSharp(!pdfPreview.sharp)
            }
            Label {
                Layout.fillWidth: true; elide: Text.ElideRight
                text: pdfPreview.sharp ? "Higher detail · more memory" : "Read-only raster · Ctrl+2 for sharp"
                color: window.roles["text-soft"]
            }
        }
    }
}
