// SPDX-License-Identifier: GPL-3.0-or-later
import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Dialogs
ApplicationWindow {
    id: window
    width: 980; height: 700; minimumWidth: 390; minimumHeight: 360; visible: true
    title: opened && documentName ? documentName + " — Viewer" : "Viewer"
    property bool pdfMode: false
    property bool gmdMode: false
    property bool gmdProtected: false
    // The engine ends when it refuses a file. Say what that means for the reader.
    function gmdProblem(error) {
        if (error !== "Document engine stopped.") return error
        return gmdProtected ? "This package was not opened. It is damaged, or the selected key or signature does not match." : "This is not a valid GoreeMark document."
    }
    // A refused GoreeMark file goes back to the start screen with its reason.
    readonly property bool gmdRefused: !!gmdPreview.controller && !gmdPreview.controller.ready && !gmdPreview.controller.busy && gmdPreview.controller.error !== ""
    readonly property bool gmdOpen: gmdMode && !!gmdPreview.controller && !gmdRefused
    readonly property bool textOpen: !gmdMode && !pdfMode && documentPreview.ready
    readonly property bool pdfOpen: !gmdMode && pdfMode && (pdfPreview.ready || pdfPreview.busy)
    readonly property bool opened: gmdOpen || textOpen || pdfOpen
    readonly property string documentName: gmdOpen ? gmdPreview.name : pdfOpen ? pdfPreview.name : documentPreview.name
    readonly property string notice: {
        const text = gmdMode ? (gmdRefused ? gmdProblem(gmdPreview.controller.error) : gmdPreview.status) : pdfMode ? pdfPreview.status : documentPreview.status
        return ["Open a local UTF-8 text document.", "Select a trusted PDF."].includes(text) ? "" : text
    }
    function openSelected(url) {
        window.scrollMode=false; window.focusMode=false; window.pagesOpen=false; window.pdfMode=false
        pdfPreview.clear(); documentPreview.clear(); gmdPreview.clear()
        window.gmdMode=gmdPreview.recognizes(url); window.gmdProtected=false
        if(window.gmdMode) gmdPreview.open(url); else documentPreview.open(url)
    }
    function openProtectedDocument(doc, identity, signature, key, authenticate) {
        window.scrollMode=false; window.focusMode=false; window.pagesOpen=false; window.pdfMode=false
        pdfPreview.clear(); documentPreview.clear(); window.gmdMode=true; window.gmdProtected=true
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
    function zoomBy(step) {
        zoom = Math.max(1, Math.min(2, zoom + step))
        pdfCanvas.returnToBounds()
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
    // Follows the desktop. Text sizes follow the desktop font.
    property bool dark: Application.styleHints.colorScheme === Qt.Dark
    property var roles: documentPreview.palette[dark ? "dark" : "light"]
    readonly property color accent: dark ? "#AEBBF2" : "#4457A0"
    readonly property color tint: dark ? "#262B3D" : "#E4E8F6"
    readonly property color line: roles["outline-soft"]
    readonly property real em: probe.fontInfo.pixelSize
    Label { id: probe; visible: false }
    color: roles.canvas
    palette.window: roles.surface
    palette.base: roles.surface
    palette.text: roles.text
    palette.windowText: roles.text
    palette.buttonText: roles.text
    palette.button: roles["surface-tonal"]
    palette.light: tint
    palette.midlight: tint
    palette.mid: roles.outline
    palette.dark: accent
    palette.highlight: accent
    palette.highlightedText: roles.canvas
    palette.placeholderText: roles["text-soft"]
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
            FlatButton { text: "Go"; enabled: jumpField.acceptableInput && pdfPreview.ready && !pdfPreview.busy; onClicked: pageDialog.jump() }
        }
    }
    Shortcut { sequences: [StandardKey.Open]; onActivated: picker.open() }
    Shortcut { sequences: [StandardKey.Find]; enabled: !window.pdfMode && !window.gmdMode; onActivated: query.forceActiveFocus() }
    Shortcut { sequence: "Ctrl+0"; enabled: window.pdfMode && pdfPreview.ready && !window.scrollMode; onActivated: window.setFit(false) }
    Shortcut { sequence: "Ctrl+1"; enabled: window.pdfMode && pdfPreview.ready && !window.scrollMode; onActivated: window.setFit(true) }
    Shortcut { sequence: "Ctrl+2"; enabled: window.pdfMode && pdfPreview.ready && !window.scrollMode && !pdfPreview.busy; onActivated: pdfPreview.setSharp(!pdfPreview.sharp) }
    Shortcut { sequence: "F11"; enabled: window.pdfMode && pdfPreview.ready && !pdfPreview.busy && !window.scrollMode; onActivated: window.toggleFocus() }
    Shortcut { sequence: "Escape"; enabled: window.focusMode; onActivated: window.focusMode = false }
    component FlatButton: Button {
        id: flat
        property bool plain: false // Shown as text while it cannot be pressed.
        font.pixelSize: window.em * 1.05
        implicitHeight: Math.max(40, flatText.implicitHeight + 16); leftPadding: 12; rightPadding: 12
        contentItem: Text {
            id: flatText
            text: flat.text; font: flat.font; opacity: flat.enabled || flat.plain ? 1 : 0.45
            color: flat.enabled ? window.accent : flat.plain ? window.roles.text : window.roles["text-soft"]
            horizontalAlignment: Text.AlignHCenter; verticalAlignment: Text.AlignVCenter; elide: Text.ElideRight
        }
        background: Rectangle {
            radius: 8; color: flat.down || flat.checked ? window.tint : flat.hovered && flat.enabled ? window.roles["surface-tonal"] : "transparent"
            border.width: flat.visualFocus ? 2 : 0; border.color: window.accent
        }
    }
    component OptionItem: MenuItem {
        id: option
        leftPadding: 16; rightPadding: 16; height: visible ? implicitHeight : 0
        contentItem: Text { text: option.text; font.pixelSize: window.em * 1.05; color: window.roles.text; opacity: option.enabled ? 1 : 0.45; verticalAlignment: Text.AlignVCenter; elide: Text.ElideRight }
        background: Rectangle { implicitHeight: Math.max(40, window.em * 2.6); color: option.highlighted && option.enabled ? window.tint : "transparent" }
    }
    component Hairline: Rectangle { implicitHeight: 1; Layout.fillWidth: true; color: window.line }
    // An original page symbol. The marks on the page tell the types apart, not the color alone.
    component PageGlyph: Canvas {
        property string format
        readonly property color page: format === "gmd" || format === "protected" ? window.accent : window.tint
        readonly property color marks: format === "gmd" || format === "protected" ? window.roles.canvas : window.accent
        implicitWidth: 34; implicitHeight: 44
        onPageChanged: requestPaint()
        onMarksChanged: requestPaint()
        onPaint: {
            const c = getContext("2d"), u = width / 36
            c.reset(); c.scale(u, u)
            c.fillStyle = page
            c.beginPath(); c.moveTo(6, 0); c.lineTo(24, 0); c.lineTo(36, 12); c.lineTo(36, 40); c.quadraticCurveTo(36, 46, 30, 46)
            c.lineTo(6, 46); c.quadraticCurveTo(0, 46, 0, 40); c.lineTo(0, 6); c.quadraticCurveTo(0, 0, 6, 0); c.closePath(); c.fill()
            c.fillStyle = marks
            c.globalAlpha = 0.45
            c.beginPath(); c.moveTo(24, 0); c.lineTo(24, 8); c.quadraticCurveTo(24, 12, 28, 12); c.lineTo(36, 12); c.closePath(); c.fill()
            c.globalAlpha = 1
            const bar = (x, y, w, h) => { c.beginPath(); c.roundedRect(x, y, w, h, 1.3, 1.3); c.fill() }
            if (format === "gmd") { bar(7, 10, 12, 3); for (let r = 0; r < 2; r++) for (let k = 0; k < 2; k++) bar(7 + k * 12, 19 + r * 7, 10, 5); bar(7, 35, 15, 3) }
            else if (format === "protected") { bar(10, 23, 16, 13); c.strokeStyle = marks; c.lineWidth = 2.6; c.beginPath(); c.moveTo(13, 24); c.lineTo(13, 20); c.quadraticCurveTo(13, 15, 18, 15); c.quadraticCurveTo(23, 15, 23, 20); c.lineTo(23, 24); c.stroke() }
            else if (format === "text") [12, 22, 22, 22, 14].forEach((w, i) => bar(7, 10 + i * 6.5, w, 2.6))
            else { bar(7, 17, 22, 13); bar(7, 34, 22, 2.6); bar(7, 39, 13, 2.6) }
        }
    }
    component FormatRow: AbstractButton {
        id: row
        property string format
        property string detail
        Layout.fillWidth: true; padding: 12; leftPadding: 4
        Accessible.name: text + ". " + detail
        contentItem: RowLayout {
            spacing: 18; opacity: row.enabled ? 1 : 0.5
            PageGlyph { format: row.format }
            ColumnLayout {
                spacing: 2; Layout.fillWidth: true
                Label { text: row.text; font.pixelSize: window.em * 1.5; Layout.fillWidth: true; wrapMode: Text.Wrap }
                Label { text: row.detail; color: window.roles["text-soft"]; Layout.fillWidth: true; wrapMode: Text.Wrap }
            }
        }
        background: Rectangle {
            color: row.down ? window.tint : row.hovered && row.enabled ? window.roles["surface-tonal"] : "transparent"
            border.width: row.visualFocus ? 2 : 0; border.color: window.accent
        }
    }
    function closeDocument() {
        gmdMode = false; gmdPreview.clear(); documentPreview.clear(); pdfPreview.clear()
        scrollMode = false; focusMode = false; pagesOpen = false; pdfMode = false
    }
    function choose(filters) { picker.nameFilters = filters.concat(["All files (*)"]); picker.open() }
    ColumnLayout {
        anchors.fill: parent; spacing: 0
        // Start screen: one flat list, no cards.
        Flickable {
            id: home
            objectName: "home"
            visible: !window.opened
            Layout.fillWidth: true; Layout.fillHeight: true; clip: true
            contentHeight: homeColumn.implicitHeight + 64; boundsBehavior: Flickable.StopAtBounds
            ColumnLayout {
                id: homeColumn
                width: Math.min(home.width - 48, 640); x: (home.width - width) / 2; y: 32; spacing: 0
                Label { text: "Viewer"; font.pixelSize: window.em * 3.2; Accessible.role: Accessible.StaticText }
                Label { text: "Read only. Files stay on this computer."; color: window.roles["text-soft"]; font.pixelSize: window.em * 1.15; wrapMode: Text.Wrap; Layout.fillWidth: true; Layout.topMargin: 4 }
                Label {
                    objectName: "notice"
                    visible: text !== ""; text: window.notice; textFormat: Text.PlainText; wrapMode: Text.Wrap
                    color: window.roles.negative; font.pixelSize: window.em * 1.15; Layout.fillWidth: true; Layout.topMargin: 24
                    Accessible.role: Accessible.AlertMessage; Accessible.name: text
                }
                Label { text: "Open a document"; color: window.accent; font.pixelSize: window.em * 1.2; font.bold: true; Layout.topMargin: 36; Layout.bottomMargin: 8 }
                Hairline {}
                FormatRow {
                    objectName: "openGoreeMark"
                    text: "GoreeMark"; format: "gmd"; enabled: gmdPreview.available
                    detail: gmdPreview.available ? ".gmd documents and .gmdx packages" : "Not included in this build"
                    onClicked: window.choose(["GoreeMark documents (*.gmd *.gmdx *.gmdx.age)"])
                }
                Hairline { visible: gmdPreview.available }
                FormatRow {
                    objectName: "openProtected"; visible: gmdPreview.available
                    text: "Protected GoreeMark"; format: "protected"; detail: "Signed or encrypted packages, with keys you choose"
                    onClicked: protectedPicker.open()
                }
                Hairline {}
                FormatRow {
                    objectName: "openText"
                    text: "Text"; format: "text"; detail: "Plain text up to 2 MB"
                    onClicked: window.choose(["Text documents (*.txt *.md *.markdown *.log)"])
                }
                Hairline {}
                FormatRow { objectName: "openPdf"; text: "PDF"; format: "pdf"; detail: "Files you trust, up to 16 MB"; onClicked: trustDialog.open() }
            }
            ScrollBar.vertical: ScrollBar {}
        }
        // An open document fills the window under one slim bar.
        ColumnLayout {
            objectName: "openToolbar"
            visible: window.opened && !window.focusMode
            Layout.fillWidth: true; spacing: 0
            RowLayout {
                Layout.fillWidth: true; Layout.leftMargin: 16; Layout.rightMargin: 6; Layout.topMargin: 5; Layout.bottomMargin: 5; spacing: 8
                ColumnLayout {
                    spacing: 0; Layout.fillWidth: true
                    Label { text: window.documentName || "Document"; textFormat: Text.PlainText; font.bold: true; font.pixelSize: window.em * 1.15; elide: Text.ElideMiddle; Layout.fillWidth: true }
                    Label { text: "Read only"; color: window.roles["text-soft"]; font.pixelSize: window.em * 0.9 }
                }
                FlatButton { objectName: "closeDocument"; text: "Close"; onClicked: window.closeDocument() }
            }
            Hairline {}
        }
        Item {
            visible: window.opened
            Layout.fillWidth: true; Layout.fillHeight: true
            ScrollView {
                anchors.fill: parent; clip: true
                visible: window.textOpen
                TextArea {
                    id: reader; text: documentPreview.content; readOnly: true; selectByMouse: true
                    textFormat: TextEdit.PlainText; wrapMode: TextEdit.Wrap; padding: 20
                    font.pixelSize: window.em * 1.25; color: window.roles.text
                    selectionColor: window.accent; selectedTextColor: window.roles.canvas
                    Accessible.name: "Document text, read only"
                    background: null
                }
            }
            Loader {
                id: gmdLoader
                objectName: "embeddedGoreeMark"
                anchors.fill: parent
                visible: window.gmdOpen
                onLoaded: item.dark = Qt.binding(() => window.dark)
            }
            Connections {
                target: gmdPreview
                function onChanged() {
                    gmdLoader.source = ""
                    if (gmdPreview.controller)
                        gmdLoader.setSource("qrc:/goreemark/DocumentView.qml", {controller: gmdPreview.controller})
                }
            }
            Rectangle {
                id: pageRail
                objectName: "pageRail"
                visible: !window.scrollMode && !window.focusMode && window.pagesOpen && window.pdfMode && pdfPreview.ready
                anchors.left: parent.left; anchors.top: parent.top; anchors.bottom: parent.bottom
                width: window.width < 560 ? 116 : 168
                color: "transparent"
                Rectangle { anchors.right: parent.right; width: 1; height: parent.height; color: window.line }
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
                        delegate: FlatButton {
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
                                    font.pixelSize: window.em * 0.85; Layout.alignment: Qt.AlignHCenter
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
                        FlatButton { text: "‹"; Layout.fillWidth: true; Accessible.name: "Previous page group"; enabled: !pdfPreview.busy && pdfPreview.thumbnailStart > 1; onClicked: pdfPreview.loadThumbnails(pdfPreview.thumbnailStart - 1) }
                        FlatButton { text: "›"; Layout.fillWidth: true; Accessible.name: "Next page group"; enabled: !pdfPreview.busy && pdfPreview.thumbnailStart > 0 && pdfPreview.thumbnailStart + 5 <= pdfPreview.pages; onClicked: pdfPreview.loadThumbnails(pdfPreview.thumbnailStart + 5) }
                    }
                    FlatButton {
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
                anchors.margins: window.focusMode ? 2 : 8; clip: true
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
                    FlatButton {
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
                            color: window.roles["surface-tonal"]
                            Label { anchors.centerIn: parent; text: entry.failed ? "Page unavailable" : "Loading when visible…"; color: window.roles.text }
                        }
                    }
                }
                ScrollBar.vertical: ScrollBar {}
            }
            BusyIndicator { anchors.centerIn: parent; running: visible; visible: window.pdfOpen && !pdfPreview.ready; Accessible.name: "Opening" }
        }
        // One flat row of controls. Less used PDF controls are in Options.
        ColumnLayout {
            objectName: "bottomBar"
            visible: window.textOpen || window.pdfOpen && pdfPreview.ready
            Layout.fillWidth: true; spacing: 0
            Hairline {}
            RowLayout {
                visible: window.textOpen
                Layout.fillWidth: true; Layout.margins: 8; spacing: 8
                TextField {
                    id: query; Layout.fillWidth: true; Layout.leftMargin: 8; placeholderText: "Find exact text"
                    font.pixelSize: window.em * 1.05; implicitHeight: Math.max(40, contentHeight + 16)
                    enabled: documentPreview.ready; Accessible.name: "Find exact text in document"
                    background: Rectangle { color: "transparent"; Rectangle { anchors.bottom: parent.bottom; width: parent.width; height: query.activeFocus ? 2 : 1; color: query.activeFocus ? window.accent : window.roles.outline } }
                    onTextChanged: { window.searchOffset = 0; searchStatus.text = "" }
                    onAccepted: window.nextMatch()
                }
                Label { id: searchStatus; color: window.roles["text-soft"]; visible: text.length > 0; Accessible.name: text }
                FlatButton { text: "Next"; Accessible.name: "Next match"; enabled: documentPreview.ready && query.text.length > 0; onClicked: window.nextMatch() }
            }
            RowLayout {
                visible: window.pdfOpen
                Layout.fillWidth: true; Layout.leftMargin: 4; Layout.rightMargin: 4; Layout.topMargin: 4; Layout.bottomMargin: 4; spacing: 2
                readonly property int page: window.scrollMode ? window.visiblePage : pdfPreview.page
                id: pageBar
                FlatButton {
                    text: "Previous"; Accessible.name: "Previous page"
                    enabled: pageBar.page > 1 && (window.scrollMode || !pdfPreview.busy)
                    onClicked: if (window.scrollMode) readingList.positionViewAtIndex(window.visiblePage - 2, ListView.Beginning); else { pdfPreview.go(pdfPreview.page - 1); pdfCanvas.contentY = 0 }
                }
                FlatButton {
                    objectName: "pageNumber"
                    text: pageBar.page + " / " + pdfPreview.pages; Accessible.name: "Page " + pageBar.page + " of " + pdfPreview.pages + ". Go to page"
                    enabled: !window.scrollMode && !pdfPreview.busy; plain: window.scrollMode
                    onClicked: { jumpField.text = String(pdfPreview.page); pageDialog.open(); jumpField.forceActiveFocus(); jumpField.selectAll() }
                }
                FlatButton {
                    text: "Next"; Accessible.name: "Next page"
                    enabled: pageBar.page < pdfPreview.pages && (window.scrollMode || !pdfPreview.busy)
                    onClicked: if (window.scrollMode) readingList.positionViewAtIndex(window.visiblePage, ListView.Beginning); else { pdfPreview.go(pdfPreview.page + 1); pdfCanvas.contentY = 0 }
                }
                Label {
                    readonly property bool useful: !pdfPreview.status.startsWith("Read only")
                    text: useful ? pdfPreview.status : ""; color: window.roles["text-soft"]; textFormat: Text.PlainText
                    Layout.fillWidth: true; Layout.leftMargin: 8; elide: Text.ElideRight; Accessible.name: text
                }
                RowLayout {
                    visible: !window.scrollMode && window.width >= window.em * 46; spacing: 0
                    FlatButton { text: "\u2212"; Accessible.name: "Zoom out"; enabled: window.zoom > 1; onClicked: window.zoomBy(-0.25) }
                    Label { text: Math.round(window.zoom * 100) + "%"; font.pixelSize: window.em * 1.05; Accessible.name: "Zoom " + text }
                    FlatButton { text: "+"; Accessible.name: "Zoom in"; enabled: window.zoom < 2.0; onClicked: window.zoomBy(0.25) }
                }
                FlatButton {
                    id: optionsButton
                    objectName: "optionsButton"
                    text: "Options"; Accessible.name: "PDF options"; onClicked: options.open()
                    Menu {
                        id: options
                        objectName: "pdfOptions"
                        y: -height - 6; x: optionsButton.width - width; topPadding: 6; bottomPadding: 6; width: Math.max(230, window.em * 17)
                        background: Rectangle { color: window.roles.surface; radius: 10; border.color: window.line }
                        // Room for these on the bar is limited on a narrow window, so the menu always has them.
                        OptionItem { text: "Zoom in"; enabled: !window.scrollMode && window.zoom < 2.0; onTriggered: window.zoomBy(0.25) }
                        OptionItem { text: "Zoom out"; enabled: !window.scrollMode && window.zoom > 1; onTriggered: window.zoomBy(-0.25) }
                        OptionItem { text: window.fitWidth ? "Fit page" : "Fit width"; enabled: !window.scrollMode; onTriggered: window.setFit(!window.fitWidth) }
                        OptionItem {
                            objectName: "qualityButton"
                            text: pdfPreview.sharp ? "Standard page" : "Sharper page"; enabled: !window.scrollMode && !pdfPreview.busy
                            onTriggered: pdfPreview.setSharp(!pdfPreview.sharp)
                        }
                        MenuSeparator { topPadding: 4; bottomPadding: 4; leftPadding: 0; rightPadding: 0; contentItem: Rectangle { implicitHeight: 1; color: window.line } }
                        OptionItem {
                            text: window.pagesOpen ? "Hide pages" : "Pages"
                            enabled: !window.scrollMode && !window.focusMode && (!pdfPreview.busy || pdfPreview.thumbnailLoading)
                            onTriggered: {
                                window.pagesOpen = !window.pagesOpen
                                if (window.pagesOpen) pdfPreview.loadThumbnails(pdfPreview.page)
                                else pdfPreview.clearThumbnails()
                            }
                        }
                        OptionItem {
                            text: window.scrollMode ? "Single page" : "Scroll pages"; enabled: !pdfPreview.busy && !window.focusMode
                            onTriggered: window.scrollMode ? window.selectReadingPage(window.visiblePage) : window.loadReadingGroup(pdfPreview.page)
                        }
                        OptionItem { text: "Back to page " + pdfPreview.page; visible: window.scrollMode; onTriggered: window.exitScroll() }
                        OptionItem { text: window.focusMode ? "Exit focus" : "Focus"; enabled: window.focusMode || !window.scrollMode && !pdfPreview.busy; onTriggered: window.toggleFocus() }
                    }
                }
            }
        }
    }
}
