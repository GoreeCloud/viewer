// SPDX-License-Identifier: GPL-3.0-or-later
import QtQuick
import QtQuick.Controls
import QtQuick.Layouts
import QtQuick.Dialogs
ApplicationWindow {
    id: window
    width: 980; height: 700; minimumWidth: 390; minimumHeight: 360; visible: true
    title: documentPreview.ready ? documentPreview.name + " — Viewer" : "GoreeCloud Viewer"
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
        nameFilters: ["Text documents (*.txt *.md *.markdown *.log)", "All files (*)"]
        onAccepted: documentPreview.open(selectedFile)
    }
    Shortcut { sequences: [StandardKey.Open]; onActivated: picker.open() }
    Shortcut { sequences: [StandardKey.Find]; onActivated: query.forceActiveFocus() }
    component RoundedButton: Button {
        background: Rectangle {
            radius: 12
            color: parent.down ? window.roles["outline-soft"] : window.roles["surface-tonal"]
            border.color: parent.activeFocus ? window.roles["focus-ring"] : window.roles["outline-soft"]
        }
    }
    ColumnLayout {
        anchors.fill: parent; anchors.margins: 16; spacing: 12
        Rectangle {
            Layout.fillWidth: true; implicitHeight: toolbar.implicitHeight + 20
            radius: 18; color: window.roles.surface; border.color: window.roles["outline-soft"]
            RowLayout {
                id: toolbar; anchors.fill: parent; anchors.margins: 10; spacing: 8
                RoundedButton { text: "Open"; Accessible.name: "Open local document"; onClicked: picker.open() }
                Label { text: documentPreview.ready ? documentPreview.name : "Viewer"; font.bold: true; elide: Text.ElideRight; Layout.fillWidth: true; color: window.roles.text }
                RoundedButton { text: "Close"; enabled: documentPreview.ready; onClicked: documentPreview.clear() }
            }
        }
        Rectangle {
            Layout.fillWidth: true; Layout.fillHeight: true; radius: 18; color: window.roles.surface
            border.color: window.roles["outline-soft"]
            ScrollView {
                anchors.fill: parent; anchors.margins: 14; clip: true
                visible: documentPreview.ready
                TextArea {
                    id: reader; text: documentPreview.content; readOnly: true; selectByMouse: true
                    textFormat: TextEdit.PlainText; wrapMode: TextEdit.Wrap
                    font.pixelSize: 16; color: window.roles.text
                    Accessible.name: "Document text, read only"
                    background: null
                }
            }
            ColumnLayout {
                anchors.centerIn: parent; width: Math.min(parent.width - 40, 380)
                visible: !documentPreview.ready; spacing: 12
                Label { text: "Read without distractions"; color: window.roles.text; font.pixelSize: 24; font.bold: true; wrapMode: Text.WordWrap; Layout.fillWidth: true }
                Label { text: documentPreview.status; color: window.roles["text-soft"]; wrapMode: Text.WordWrap; Layout.fillWidth: true }
                Label { text: "Text preview · PDF and other formats are planned"; color: window.roles["text-soft"]; wrapMode: Text.WordWrap; Layout.fillWidth: true }
                RoundedButton { text: "Open document"; onClicked: picker.open() }
            }
        }
        Rectangle {
            Layout.fillWidth: true; implicitHeight: controls.implicitHeight + 20; radius: 18
            color: window.roles["lens-solid"]; border.color: window.roles["outline-soft"]
            RowLayout {
                id: controls; anchors.fill: parent; anchors.margins: 10; spacing: 8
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
        }
    }
}
