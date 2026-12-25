// SPDX-License-Identifier: GPL-3.0-or-later
package com.goreecloud.viewer

import android.graphics.Color.TRANSPARENT
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.goreecloud.ui.material3.GoreeAccent
import com.goreecloud.ui.material3.GoreeCloudExpressiveTheme

/*
 * The look the founder approved on December 24, 2026. The approved icon becomes the screen: an
 * indigo page with a turned corner, and the line being read is the one you press.
 */

private val Indigo = Color(0xFF5367AC)
private val DeepIndigo = Color(0xFF2E3B70)
private val Porcelain = Color(0xFFF6F7FA)
private val Graphite = Color(0xFF22242B)
private val Tint = Color(0xFFC9D2F2)
private val Night = Color(0xFF15171E)

/** Colors that the Material roles do not name. */
@Immutable
internal class Look(
    val home: Color, val deep: Color, val fold: Color, val desk: Color,
    val warning: Color, val onWarning: Color, val tip: Color, val onTip: Color
) {
    val onHome = Porcelain
    val lit = Porcelain
    val onLit = Graphite
    val onLitSoft = Color(0xFF4C5163)
    val onLitAccent = Color(0xFF45579A)
    val onLitTrack = Color(0xFFD9DEEB)
}
private val Day = Look(Indigo, DeepIndigo, Tint, Color(0xFFDEE2EE),
    Color(0xFFFBE0A8), Color(0xFF3A2600), Color(0xFFCDEBD6), Color(0xFF10301C))
private val Dark = Look(DeepIndigo, Night, Color(0xFF8E9CD6), Color(0xFF0D0E13),
    Color(0xFF56400F), Color(0xFFFFEBC2), Color(0xFF1F4A33), Color(0xFFDCF5E5))
internal val look: Look @Composable get() = if (isSystemInDarkTheme()) Dark else Day

private fun colors(dark: Boolean) = if (dark) darkColorScheme(
    primary = Color(0xFFAAB9F0), onPrimary = Night,
    primaryContainer = Color(0xFF3D4D8F), onPrimaryContainer = Porcelain,
    secondary = Color(0xFFAAB9F0), onSecondary = Night,
    secondaryContainer = Color(0xFF3D4D8F), onSecondaryContainer = Porcelain,
    background = Night, onBackground = Color(0xFFECEEF5), surface = Night, onSurface = Color(0xFFECEEF5),
    surfaceVariant = Color(0xFF2C303D), onSurfaceVariant = Color(0xFFABB2C9),
    surfaceContainerLowest = Night, surfaceContainerLow = Color(0xFF252934),
    surfaceContainer = Color(0xFF252934), surfaceContainerHigh = Color(0xFF252934), surfaceContainerHighest = Night,
    outline = Color(0xFF8A91A8), outlineVariant = Color(0xFF2C303D),
    error = Color(0xFFFFB4A3), onError = Color(0xFF3B1D17), surfaceTint = Color(0xFFAAB9F0)
) else lightColorScheme(
    primary = Color(0xFF45579A), onPrimary = Porcelain,
    primaryContainer = Tint, onPrimaryContainer = Graphite,
    secondary = Color(0xFF45579A), onSecondary = Porcelain,
    secondaryContainer = Tint, onSecondaryContainer = Graphite,
    background = Porcelain, onBackground = Graphite, surface = Porcelain, onSurface = Graphite,
    surfaceVariant = Color(0xFFD9DEEB), onSurfaceVariant = Color(0xFF4C5163),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Porcelain,
    outline = Color(0xFF666D82), outlineVariant = Color(0xFFD9DEEB),
    error = Color(0xFFA3331C), onError = Color.White, surfaceTint = Color(0xFF45579A))

private fun role(base: TextStyle, size: Int, leading: Int, weight: Int) =
    base.copy(fontSize = size.sp, lineHeight = leading.sp, fontWeight = FontWeight(weight), letterSpacing = 0.sp)

/** Sizes made for reading: long text is 18 on 30. Every size follows the person's own text setting. */
private val type = Typography().let { base ->
    base.copy(
        displayMedium = role(base.displayMedium, 45, 52, 700).copy(letterSpacing = (-0.5).sp),
        displaySmall = role(base.displaySmall, 36, 44, 700).copy(letterSpacing = (-0.5).sp),
        headlineLarge = role(base.headlineLarge, 32, 40, 700),
        headlineMedium = role(base.headlineMedium, 28, 36, 700),
        titleLarge = role(base.titleLarge, 22, 28, 700),
        titleMedium = role(base.titleMedium, 18, 24, 600),
        titleSmall = role(base.titleSmall, 14, 20, 600),
        bodyLarge = role(base.bodyLarge, 18, 30, 400),
        bodyMedium = role(base.bodyMedium, 16, 24, 400),
        bodySmall = role(base.bodySmall, 14, 20, 400),
        labelLarge = role(base.labelLarge, 16, 24, 600))
}

/** GoreeCloud UI's Material 3 Expressive shapes and motion with this app's own colors. */
@Composable
internal fun ViewerTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    GoreeCloudExpressiveTheme(darkTheme = dark, accent = GoreeAccent.Iris, reduceMotion = true) {
        MaterialTheme(colorScheme = remember(dark) { colors(dark) }, typography = type, content = content)
    }
}

/** Large text gets its own arrangement, so nothing is squeezed onto one line. */
internal val largeText: Boolean @Composable get() = LocalDensity.current.fontScale > 1.3f

/** Keeps text clear of camera cutouts and side bars when the device is turned. */
internal val sides: WindowInsets @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

/** Keeps the clock and navigation icons readable on whatever color is behind them. */
@Composable
internal fun SystemIcons(over: Color) {
    val view = LocalView.current
    val darkIcons = over.luminance() > 0.3f
    // Android repeats this choice when the device turns or its theme changes, so it has to be made here and not on the window.
    LaunchedEffect(view, darkIcons) {
        val style = if (darkIcons) SystemBarStyle.light(TRANSPARENT, TRANSPARENT) else SystemBarStyle.dark(TRANSPARENT)
        (view.context as? ComponentActivity)?.enableEdgeToEdge(style, style)
    }
}

/** The turned corner of the icon's page, drawn from the same shapes. The icon itself is not changed. */
@Composable
internal fun TurnedCorner(size: Dp) {
    val colors = look
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.size(size)) {
        val u = this.size.width / 46f
        scale(if (mirrored) -1f else 1f, 1f) {
            drawPath(Path().apply { moveTo(46 * u, 0f); lineTo(46 * u, 46 * u); lineTo(0f, 46 * u); close() }, colors.deep)
            drawPath(Path().apply {
                moveTo(46 * u, 0f); lineTo(16 * u, 0f); quadraticTo(0f, 0f, 0f, 16 * u); lineTo(0f, 46 * u); close()
            }, colors.fold)
        }
    }
}

/** A short bar that moves while something is being read. It stands still when the phone's animations are off. */
@Composable
internal fun WorkingBar(track: Color, bar: Color, label: String, modifier: Modifier = Modifier) {
    val at by rememberInfiniteTransition(label = "working").animateFloat(0f, 1f,
        infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "place")
    Canvas(modifier.size(88.dp, 12.dp).semantics { contentDescription = label; progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) {
        val round = CornerRadius(size.height / 2)
        val width = 40.dp.toPx()
        drawRoundRect(track, cornerRadius = round)
        drawRoundRect(bar, Offset((size.width - width) * at, 0f), Size(width, size.height), round)
    }
}

/** A round button inside the floating bar and the sheets. */
@Composable
internal fun RoundButton(icon: ImageVector, label: String, enabled: Boolean = true, lit: Boolean = false, size: Dp = 56.dp, glyph: Dp = 24.dp, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(size).clip(CircleShape).background(if (lit) scheme.primaryContainer else Color.Transparent)
        .clickable(enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(glyph), tint = (if (lit) scheme.onPrimaryContainer else scheme.primary).copy(alpha = if (enabled) 1f else 0.38f))
    }
}

/** The one floating bar of a document. */
@Composable
internal fun FloatingBar(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Surface(modifier, RoundedCornerShape(32.dp), MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 6.dp, content = content)

/** What scrolls under the floating bar fades out instead of showing through around it. */
@Composable
internal fun BoxScope.BottomFade(color: Color, height: Dp) = Spacer(
    Modifier.align(Alignment.BottomCenter).fillMaxWidth().windowInsetsBottomHeight(WindowInsets.navigationBars.add(WindowInsets(bottom = height)))
        .background(Brush.verticalGradient(0f to color.copy(alpha = 0f), 0.5f to color)))

/** One family of line icons, drawn for this app on a 24-unit grid with a 2-unit stroke. */
internal object Icons {
    private fun icon(name: String, path: String, width: Float = 2f, turns: Boolean = false) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = turns)
            .addPath(PathParser().parsePathString(path).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
    private fun box(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 ${-r} ${r}h${2 * r - w}a$r $r 0 0 1 ${-r} ${-r}v${2 * r - h}a$r $r 0 0 1 $r ${-r}z"
    private fun ring(x: Float, y: Float, r: Float) = "M${x - r} ${y}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0z"

    val go = icon("go", "M4 12h16M13 5l7 7-7 7", 2.4f, turns = true)
    val close = icon("close", "M6 6l12 12M18 6L6 18")
    val find = icon("find", ring(10.5f, 10.5f, 6.5f) + "M15.5 15.5L20.5 20.5")
    val previous = icon("previous", "M15 5l-7 7 7 7", turns = true)
    val next = icon("next", "M9 5l7 7-7 7", turns = true)
    val options = icon("options", "M3 7h9M18 7h3M3 17h3M12 17h9" + ring(15f, 7f, 3f) + ring(9f, 17f, 3f))
    val pages = icon("pages", box(3f, 4f, 7.5f, 10f, 2f) + box(13.5f, 4f, 7.5f, 10f, 2f) + "M5 19h3.5M15.5 19H19")
    val single = icon("single", box(5f, 2.5f, 14f, 19f, 2.5f) + "M9 8h6M9 12h6M9 16h3")
    val scroll = icon("scroll", box(6f, 2.5f, 12f, 8f, 2f) + box(6f, 13.5f, 12f, 8f, 2f))
    val focus = icon("focus", "M3 8V5.5A2.5 2.5 0 0 1 5.5 3H8M16 3h2.5A2.5 2.5 0 0 1 21 5.5V8M21 16v2.5a2.5 2.5 0 0 1-2.5 2.5H16M8 21H5.5A2.5 2.5 0 0 1 3 18.5V16")
    val width = icon("width", "M3 5v14M21 5v14M7 12h10M10 9l-3 3 3 3M14 9l3 3-3 3")
    val sharp = icon("sharp", "M12 3l2.2 6.8L21 12l-6.8 2.2L12 21l-2.2-6.8L3 12l6.8-2.2z")
    val minus = icon("minus", "M5 12h14")
    val plus = icon("plus", "M5 12h14M12 5v14")
    val tick = icon("tick", "M5 12.5l4.5 4.5L19 7.5", 3.2f)
}
