// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.accessibilityservice.AccessibilityService
import android.app.Activity
import android.app.Instrumentation
import android.content.ContentValues
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.os.Process
import android.os.SystemClock
import android.provider.MediaStore
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowInsetsController
import android.view.accessibility.AccessibilityNodeInfo
import java.io.File
import java.nio.ByteBuffer

/** Synthetic isolation, model parity, refusal and on-screen checks. No personal documents. */
private const val HOME = "Files up to 256 KB"

internal class GoreeMarkChecks(private val host: Instrumentation) {
    private var step = "start"
    private val targetContext = host.targetContext
    private val uiAutomation = host.uiAutomation
    private val night = targetContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    private val large = targetContext.resources.configuration.fontScale > 1.2f

    private fun frame(length: Int, body: ByteArray, flags: Int = PdfProtocol.REQUIRED_FLAGS): Result<IsolatedGoreeMarkClient.Model> {
        val header = ByteBuffer.allocate(20)
        intArrayOf(GoreeMarkProtocol.MAGIC, length, Process.myUid() + 1, Process.myPid() + 1, flags).forEach { header.putInt(it) }
        val pipe = ParcelFileDescriptor.createPipe()
        return pipe[0].use { read ->
            ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { it.write(header.array() + body) }
            runCatching { IsolatedGoreeMarkClient.readFrame(read.fileDescriptor, 1000) }
        }
    }
    // Compose does not implement the framework text search, so walk the exposed nodes.
    private fun first(node: AccessibilityNodeInfo?, match: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (node == null || match(node)) return node
        for (i in 0 until node.childCount) first(node.getChild(i), match)?.let { return it }
        return null
    }
    private fun find(text: String): AccessibilityNodeInfo? = first(uiAutomation.rootInActiveWindow) {
        it.isVisibleToUser && (it.text?.contains(text) == true || it.contentDescription?.contains(text) == true)
    }
    private fun await(text: String): AccessibilityNodeInfo {
        val end = SystemClock.elapsedRealtime() + 15000
        while (SystemClock.elapsedRealtime() < end) { find(text)?.let { return it }; SystemClock.sleep(200) }
        error("Not on screen: $text")
    }
    /** What is on screen and where, read fresh from the app rather than from the cache. */
    private fun screen(): String {
        uiAutomation.clearCache()
        val out = StringBuilder()
        first(uiAutomation.rootInActiveWindow) { node ->
            if (node.isVisibleToUser) {
                val bounds = Rect().also(node::getBoundsInScreen)
                out.append(node.text).append(node.contentDescription).append(bounds.toShortString()).append('\n')
            }
            false
        }
        return out.toString()
    }
    /** Slow machines scroll slowly. Wait until several readings in a row are identical. */
    private fun settled(): String {
        val end = SystemClock.elapsedRealtime() + 20000
        var last = screen()
        var same = 0
        while (SystemClock.elapsedRealtime() < end) {
            SystemClock.sleep(250)
            val now = screen()
            if (now == last && now.isNotEmpty()) { if (++same == 3) return now } else { same = 0; last = now }
        }
        error("The screen never settled.")
    }
    /** Page through the document, turning back only when a scroll no longer moves it. */
    private fun scrollTo(text: String): AccessibilityNodeInfo {
        var forward = true
        var before = settled()
        repeat(40) {
            find(text)?.let { return it }
            first(uiAutomation.rootInActiveWindow) { it.isScrollable }
                ?.performAction(if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
            val after = settled()
            if (after == before) forward = !forward
            before = after
        }
        error("Not found by scrolling: $text")
    }
    private fun press(text: String) {
        await(text); settled()
        val button = generateSequence(checkNotNull(find(text)) { "Moved off screen: $text" }) { it.parent }.first { it.isClickable }
        check(button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { "Could not press: $text" }
    }
    /** Real touches: [path] gives the finger positions from 0 to 1. The fingers rest at the end, so nothing is flung. */
    private fun touch(path: (Float) -> List<Pair<Float, Float>>) {
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, at: Float, count: Int) {
            val points = path(at).take(count)
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, points.size,
                Array(points.size) { i -> MotionEvent.PointerProperties().apply { id = i; toolType = MotionEvent.TOOL_TYPE_FINGER } },
                Array(points.size) { i -> MotionEvent.PointerCoords().apply { x = points[i].first; y = points[i].second; pressure = 1f; size = 1f } },
                0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
            check(uiAutomation.injectInputEvent(event, true)) { "Touch was not delivered." }
            event.recycle()
        }
        val fingers = path(0f).size
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        send(MotionEvent.ACTION_DOWN, 0f, 1)
        if (fingers == 2) send(MotionEvent.ACTION_POINTER_DOWN or second, 0f, 2)
        for (i in 1..30) { SystemClock.sleep(16); send(MotionEvent.ACTION_MOVE, i / 30f, fingers) }
        repeat(10) { SystemClock.sleep(16); send(MotionEvent.ACTION_MOVE, 1f, fingers) }
        if (fingers == 2) send(MotionEvent.ACTION_POINTER_UP or second, 1f, 2)
        send(MotionEvent.ACTION_UP, 1f, 1)
        settled()
    }
    /** Where the colored area of the test page starts on row [y], searching left from its middle. */
    private fun coloredFrom(y: Int): Int {
        host.waitForIdleSync(); SystemClock.sleep(500)
        val shot = checkNotNull(uiAutomation.takeScreenshot()).copy(Bitmap.Config.ARGB_8888, false)
        fun white(x: Int) = shot.getPixel(x, y).let { Color.red(it) > 200 && Color.green(it) > 200 && Color.blue(it) > 200 }
        var x = shot.width / 2
        check(!white(x)) { "Test page is not where it should be." }
        while (x > 0 && !white(x)) x--
        shot.recycle()
        return x + 1
    }
    private fun zoomLevel(): Int {
        press("Reading options")
        val level = checkNotNull(Regex("Zoom (\\d+)%").find(await("Zoom 1").contentDescription)).groupValues[1].toInt()
        uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        await("viewer-pages"); settled()
        return level
    }
    /** Waits until the switch named [label] is on or off. The label can be a part of the switch. */
    @Suppress("DEPRECATION") // The replacement needs a newer Android than the hosted one.
    private fun awaitSwitch(label: String, on: Boolean) {
        val end = SystemClock.elapsedRealtime() + 15000
        while (SystemClock.elapsedRealtime() < end) {
            uiAutomation.clearCache()
            generateSequence(find(label)) { it.parent }.firstOrNull { it.isCheckable }?.let { if (it.isEnabled && it.isChecked == on) return }
            SystemClock.sleep(200)
        }
        error("$label did not turn " + if (on) "on." else "off.")
    }
    private fun lightBar(activity: MainActivity): Boolean {
        var look = 0
        host.runOnMainSync { look = checkNotNull(activity.window.insetsController).systemBarsAppearance }
        val clock = look and WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS != 0
        check(clock == (look and WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS != 0)) { "The clock and the navigation buttons differ." }
        return clock
    }
    private val stored = mutableListOf<Uri>()
    private fun store(name: String, bytes: ByteArray): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name); put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
        }
        val uri = checkNotNull(targetContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
        stored += uri
        checkNotNull(targetContext.contentResolver.openOutputStream(uri)).use { it.write(bytes) }
        return uri
    }
    private fun clean() { stored.forEach { targetContext.contentResolver.delete(it, null, null) }; stored.clear() }
    private fun capture(name: String) {
        host.waitForIdleSync(); SystemClock.sleep(500)
        val shot = checkNotNull(uiAutomation.takeScreenshot())
        File(targetContext.filesDir, (if (night) "dark-" else "") + name).outputStream().use { shot.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shot.recycle()
    }
    fun run() {
        val result = Bundle()
        try {
            step = "worker and parity"
            val source = host.context.assets.open("goreemark.gmd").use { it.readBytes() }
            val expected = host.context.assets.open("goreemark.json").use { it.readBytes() }
            val before = source.copyOf()
            val first = IsolatedGoreeMarkClient.preview(targetContext, source)
            check(first.bytes.contentEquals(expected)) { "Model differs from desktop." }
            check(first.workerUid != Process.myUid() && first.workerPid != Process.myPid())
            check(first.workerUid % 100000 in 90000..99999) { "Worker is not isolated." } // Android isolated UID ranges
            step = "refusal and recovery"
            for (bad in listOf("# Markdown", "<!-- goreemark:9.9 -->\n", "<!-- goreemark:0.1 -->\n```gmd:unknown\nx\n```\n"))
                check(runCatching { IsolatedGoreeMarkClient.preview(targetContext, bad.toByteArray()) }.exceptionOrNull() is IsolatedGoreeMarkClient.Refused)
            check(runCatching { IsolatedGoreeMarkClient.preview(targetContext, source + 0xff.toByte()) }.exceptionOrNull() is IsolatedGoreeMarkClient.Refused)
            check(runCatching { IsolatedGoreeMarkClient.preview(targetContext, ByteArray(GoreeMarkProtocol.MAX_SOURCE + 1)) }.exceptionOrNull() is IllegalArgumentException)
            val again = IsolatedGoreeMarkClient.preview(targetContext, source)
            check(again.bytes.contentEquals(expected) && again.workerPid != first.workerPid) { "Worker was reused." }
            step = "frame faults"
            check(frame(3, byteArrayOf(1, 2, 3)).getOrThrow().bytes.size == 3)
            check(frame(0, byteArrayOf()).exceptionOrNull() is IsolatedGoreeMarkClient.Refused)
            check(frame(3, byteArrayOf(1)).exceptionOrNull()?.message == "Incomplete renderer response.")
            check(frame(1, byteArrayOf(1, 2)).exceptionOrNull()?.message == "Unexpected renderer data.")
            check(frame(Int.MAX_VALUE, byteArrayOf()).exceptionOrNull() is IllegalArgumentException)
            check(frame(1, byteArrayOf(1), flags = 0).exceptionOrNull() is IllegalArgumentException)
            step = "app process stays clean"
            check(File("/proc/self/maps").readText().contains("viewer_goreemark").not()) { "Engine loaded in the app process." }
            check(source.contentEquals(before))
            check(targetContext.cacheDir.listFiles()?.none { it.name.startsWith("viewer-gmd-") } == true)
            step = "home screen"
            val activity = host.startActivitySync(Intent(targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
            await(HOME); await("Plain text up to"); await("Files you trust"); capture("home.png")
            check(!lightBar(activity)) { "Status bar icons are not readable on the indigo page." }
            step = "opening through the button"
            // Real stored files behind content URIs. Only the system picker screen is answered for the user.
            var next = store("viewer-synthetic.gmd", source)
            val picker = object : Instrumentation.ActivityMonitor() {
                override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? =
                    if (intent.action == Intent.ACTION_OPEN_DOCUMENT) Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(next)) else null
            }
            host.addMonitor(picker)
            press(HOME)
            await("not authenticated"); await("Read only"); await("viewer-synthetic")
            val heading = await("Family learning")
            check(heading.isHeading) { "Heading is not announced as a heading." }
            check(lightBar(activity) == !night) { "Status bar icons are not readable on this theme." }
            capture("document-1.png")
            step = "checklist"
            check(scrollTo("Read the introduction").text?.contains("[x]") != true) { "The checklist shows its source marks." }
            step = "tables"
            scrollTo("Column Later")
            fun bounds(text: String) = Rect().also(scrollTo(text)::getBoundsInScreen)
            // A blank value is announced instead of being silent.
            scrollTo("Status: empty")
            val (first3, last3) = bounds("Topic: Reading") to bounds("Pages: 12")
            if (large) check(last3.top > first3.bottom - 1) { "Large text should label each value." }
            else {
                check(first3.top == last3.top && last3.left > first3.right) { "Table is not a grid." }
                scrollTo("Column Pages")
            }
            capture("table.png")
            step = "scrolling"
            scrollTo("Science: 20"); capture("document-2.png")
            step = "quiz"
            check(find("Answer: Second") == null)
            scrollTo("Show answer"); press("Show answer")
            scrollTo("Answer: Second")
            step = "end"
            scrollTo("Not available in this Android preview"); scrollTo("The end."); capture("document-3.png")
            step = "refused file clears the screen"
            next = store("viewer-synthetic.txt", "# Not GoreeMark".toByteArray())
            press("Close the document"); await(HOME)
            check(find("The end.") == null) { "Closed document is still shown." }
            press(HOME)
            await("That GoreeMark file won’t open"); await("It isn’t a valid GoreeMark document.")
            check(find("The end.") == null) { "Previous document is still shown." }
            capture("refused.png")
            step = "text document"
            next = store("viewer-notes.txt", ("Garden notes\n\n" + "Water the herbs each morning. ".repeat(60) + "\n\nThe pear tree is next door.\n").toByteArray())
            press("Text")
            await("Garden notes"); await("Find exact text"); await("viewer-notes"); capture("text.png")
            check(find("won’t open") == null) { "Old message is still shown." }
            fun search(words: String) = check(checkNotNull(first(uiAutomation.rootInActiveWindow) { it.isEditable }).performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,
                Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, words) })) { "Could not type." }
            search("herbs each"); await("First match"); settled(); capture("text-found.png")
            search("pear tree"); await("First match"); settled(); capture("text-found-far.png")
            search("Pear tree"); await("No match"); press("Clear the search")
            step = "turning the device keeps the document"
            uiAutomation.setRotation(android.app.UiAutomation.ROTATION_FREEZE_90)
            await("Garden notes"); settled(); capture("text-wide.png")
            press("Close the document"); await(HOME); settled(); capture("home-wide.png")
            uiAutomation.setRotation(android.app.UiAutomation.ROTATION_FREEZE_0); await(HOME); settled()
            check(!lightBar(activity) && !activity.window.isNavigationBarContrastEnforced) { "Turning the device changed the system bars." }
            step = "PDF document"
            next = store("viewer-pages.pdf", host.context.assets.open("synthetic.pdf").use { it.readBytes() })
            press("Files you trust"); await("Only open PDFs you trust"); settled(); capture("trust.png"); press("Choose a PDF")
            await("Page 1 of 2"); await("viewer-pages"); capture("pdf.png")
            press("Next page"); await("Page 2 of 2")
            step = "PDF controls"
            fun bar(word: String) = Rect().also(checkNotNull(first(uiAutomation.rootInActiveWindow) { it.contentDescription?.toString() == word }) { "Missing control: $word" }::getBoundsInScreen)
            settled()
            val bars = listOf("Previous page", "Next page", "Reading options").map(::bar)
            val least = 48 * targetContext.resources.displayMetrics.density - 1
            check(bars.all { it.top == bars[0].top && it.width() >= least && it.height() >= least }) { "The page controls are not one row of full-size buttons." }
            press("Go to page"); await("Page 1 to 2"); settled(); capture("pdf-page.png"); press("Cancel"); await("Reading options"); settled()
            press("Reading options"); await("Zoom 100%"); await("Fit to width"); await("Sharper page")
            settled(); capture("pdf-options.png")
            press("Zoom in"); await("Zoom 125%"); press("Zoom in"); await("Zoom 150%")
            press("Reset zoom"); await("Zoom 100%")
            uiAutomation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK); await("viewer-pages"); settled()
            step = "two-finger zoom"
            val row = Rect().also(await("PDF page 2 of 2")::getBoundsInScreen).centerY()
            val edge = coloredFrom(row)
            fun pinch(from: Float, to: Float) = touch { t -> (from + (to - from) * t).let { gap -> listOf(edge.toFloat() to row - gap / 2, edge.toFloat() to row + gap / 2) } }
            pinch(300f, 480f)
            val zoomed = coloredFrom(row)
            check(kotlin.math.abs(zoomed - edge) <= 6) { "The page moved away from the fingers: $edge to $zoomed." }
            capture("pdf-zoomed.png")
            val level = zoomLevel()
            check(level in 155..165) { "Zoom is $level% instead of about 160%." }
            // One finger still scrolls, here toward the right edge of the page.
            touch { t -> listOf(targetContext.resources.displayMetrics.widthPixels / 2f - 150f * t to row.toFloat()) }
            val scrolled = coloredFrom(row)
            check(scrolled < zoomed - 40) { "One finger does not scroll: $zoomed to $scrolled." }
            pinch(480f, 200f)
            check(zoomLevel() == 100) { "Pinching in does not return to the whole page." }
            check(kotlin.math.abs(coloredFrom(row) - edge) <= 2) { "The whole page is not back in place." }
            step = "PDF controls"
            press("Reading options"); press("Hide everything but the page"); settled(); capture("pdf-focus.png")
            check(find("viewer-pages") == null && find("Next page") == null) { "Something is left beside the page." }
            press("PDF page 2 of 2"); await("viewer-pages")
            press("Reading options"); press("Sharper page"); awaitSwitch("Sharper page", true)
            press("Sharper page"); awaitSwitch("Sharper page", false)
            scrollTo("Scroll through pages"); press("Scroll through pages"); await("Reading options"); settled(); capture("pdf-scroll.png")
            check(find("Go to page") == null) { "The scrolling view did not open." }
            press("Reading options"); press("on its own"); await("Go to page"); await("Page 2 of 2")
            press("Reading options"); scrollTo("All pages")
            press("All pages"); await("current page"); await("1 to 2 of 2"); settled(); capture("pdf-pages.png")
            press("Close all pages"); await("Reading options")
            step = "back returns home"
            settled()
            host.runOnMainSync { activity.onBackPressedDispatcher.onBackPressed() }
            await(HOME)
            check(!activity.isFinishing) { "Back closed the app instead of the document." }
            host.removeMonitor(picker)
            host.runOnMainSync { activity.finish() }
            clean()
            result.putString("stream", "PASS: isolated worker, desktop model parity, refusal and recovery, frame faults, no engine in app process, unchanged source, cleanup, opening a stored file from the button, heading semantics, tables, scrolling, quiz, refused file, text and PDF screens, and back.\n")
            host.finish(Activity.RESULT_OK, result)
        } catch (e: Throwable) {
            runCatching { capture("failure.png") }
            runCatching { clean() }
            result.putString("stream", "FAIL at $step: " + e.javaClass.simpleName + ": " + (e.message ?: "") + "\n")
            host.finish(Activity.RESULT_CANCELED, result)
        }
    }
}
