package com.alghazi.pro

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/* ───────── الألوان ───────── */
val Gold1 = Color(0xFFA8731C)
val Gold2 = Color(0xFFF6DF8E)
val Gold3 = Color(0xFFD9AD45)
val GoldDeep = Color(0xFF7A5410)
val Navy = Color(0xFF0B1D33)
val Ink0 = Color(0xFF04070D)
val Ink1 = Color(0xFF09111D)
val OkC = Color(0xFF59D0A0)
val WarnC = Color(0xFFF0B64A)
val BadC = Color(0xFFF06B73)
val InfoC = Color(0xFF6AA7FF)
val GoldStops = listOf(Color(0xFFA8731C), Color(0xFFF8E29A), Color(0xFFD9A93F), Color(0xFF9A6616))

fun goldBrush(): Brush = Brush.linearGradient(GoldStops)
fun goldHBrush(): Brush = Brush.horizontalGradient(GoldStops)

@Immutable
class Pal(
    val dark: Boolean,
    val bg: Brush,
    val card: Brush,
    val cardBorder: Color,
    val text: Color,
    val muted: Color,
    val field: Color,
    val fieldBorder: Color,
    val sheet: Color,
    val accent: Color,
    val chip: Color,
    val btnPlain: Brush,
    val btnPlainBorder: Color,
)

val DarkPal = Pal(
    dark = true,
    bg = Brush.verticalGradient(listOf(Ink0, Ink1, Ink0)),
    card = Brush.linearGradient(listOf(Color(0xCC142032), Color(0xD10B121C))),
    cardBorder = Color(0x14FFFFFF),
    text = Color(0xFFF7F5EF),
    muted = Color(0xFFA9B3C1),
    field = Color(0xD9070C14),
    fieldBorder = Color(0xFF33435A),
    sheet = Color(0xFF111C2B),
    accent = Gold2,
    chip = Color(0x0AFFFFFF),
    btnPlain = Brush.verticalGradient(listOf(Color(0xFF1B2938), Color(0xFF121C28))),
    btnPlainBorder = Color(0xFF33455A),
)

val LightPal = Pal(
    dark = false,
    bg = Brush.verticalGradient(listOf(Color(0xFFF7F3E8), Color(0xFFFFFDF8), Color(0xFFF4EFE2))),
    card = SolidColor(Color.White),
    cardBorder = Color(0x1A141E32),
    text = Color(0xFF1B2433),
    muted = Color(0xFF566173),
    field = Color.White,
    fieldBorder = Color(0xFFD7D2C4),
    sheet = Color(0xFFFFFDF8),
    accent = GoldDeep,
    chip = Color(0x0D141E32),
    btnPlain = SolidColor(Color.White),
    btnPlainBorder = Color(0xFFD9D2BF),
)

val LocalPal = staticCompositionLocalOf { DarkPal }

/* ───────── الأيقونات: نفس مسارات SVG المستخدمة في النسخة السابقة ───────── */
val ICONS: Map<String, String> = mapOf(
    "home" to "M3 11.5 12 4l9 7.5M5.5 10v9.5h13V10M10 19.5v-5h4v5",
    "grid" to "M4 4h6.5v6.5H4zM13.5 4H20v6.5h-6.5zM4 13.5h6.5V20H4zM13.5 13.5H20V20h-6.5z",
    "folder" to "M3 7.5A1.5 1.5 0 0 1 4.5 6h4.2l2 2.2h8.8A1.5 1.5 0 0 1 21 9.7v8.8a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 18.5z",
    "receipt" to "M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6M9 12h6M9 16h3",
    "tools" to "M4 7h10M18 7h2M4 17h2M10 17h10M14 4v6M6 14v6",
    "gear" to "M12 15.5a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7zM19.4 13a7.6 7.6 0 0 0 0-2l2-1.5-2-3.4-2.3.9a7.4 7.4 0 0 0-1.7-1L15 3.5h-4l-.4 2.5a7.4 7.4 0 0 0-1.7 1l-2.3-.9-2 3.4 2 1.5a7.6 7.6 0 0 0 0 2l-2 1.5 2 3.4 2.3-.9a7.4 7.4 0 0 0 1.7 1l.4 2.5h4l.4-2.5a7.4 7.4 0 0 0 1.7-1l2.3.9 2-3.4z",
    "plus" to "M12 5v14M5 12h14",
    "bolt" to "M13.2 2 4 14h6.6L9.6 22 20 9.4h-6.9z",
    "phone" to "M6.6 3.5h3l1.3 4-2 1.3a11 11 0 0 0 5.3 5.3l1.3-2 4 1.3v3A2.5 2.5 0 0 1 17 18.5 14.5 14.5 0 0 1 5.5 7 2.5 2.5 0 0 1 6.6 3.5z",
    "mail" to "M4 6h16v12H4zM4 7l8 6 8-6",
    "wa" to "M12 3a9 9 0 0 0-7.7 13.6L3 21l4.5-1.2A9 9 0 1 0 12 3zM9 8.5c0 3.5 3 6.5 6.5 6.5l1-1.5-2-1-1 .7a4 4 0 0 1-2-2l.7-1-1-2z",
    "share" to "M18 8a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM6 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM18 22a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM8.6 13.5l6.8 4M15.4 6.5l-6.8 4",
    "print" to "M7 8V3.5h10V8M7 17H4.5v-7h15v7H17M7 14h10v6.5H7z",
    "image" to "M4 5h16v14H4zM8.5 10a1.5 1.5 0 1 0 0-3 1.5 1.5 0 0 0 0 3zM4 16l5-4 4 3 3-2 4 3",
    "trash" to "M5 7h14M10 7V4h4v3M7 7l1 13h8l1-13M10 11v5M14 11v5",
    "edit" to "M4 20l1-4L16.5 4.5a2 2 0 0 1 3 3L8 19zM14.5 6.5l3 3",
    "copy" to "M9 9h11v11H9zM5 15V4h11",
    "down" to "M12 4v11M7.5 11 12 15.5 16.5 11M5 20h14",
    "up" to "M12 16V5M7.5 9 12 4.5 16.5 9M5 20h14",
    "search" to "M11 18a7 7 0 1 0 0-14 7 7 0 0 0 0 14zM20 20l-4-4",
    "x" to "M6 6l12 12M18 6 6 18",
    "check" to "M5 12.5l4.5 4.5L19 7.5",
    "pin" to "M12 21s7-6.2 7-11.5A7 7 0 0 0 5 9.5C5 14.8 12 21 12 21zM12 12a2.5 2.5 0 1 0 0-5 2.5 2.5 0 0 0 0 5z",
    "user" to "M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4.5 20a7.5 7.5 0 0 1 15 0",
    "box" to "M12 3 20 7.5v9L12 21l-8-4.5v-9zM4 7.5l8 4.5 8-4.5M12 12v9",
    "alert" to "M12 4 2.8 19.5h18.4zM12 10v4.5M12 17v.2",
    "link" to "M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1 1M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1-1",
    "sparkle" to "M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8zM18.5 16l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8z",
    "lock" to "M6 11h12v9H6zM8.5 11V8a3.5 3.5 0 0 1 7 0v3",
    "back" to "M9 6l6 6-6 6",
    "chart" to "M4 20V4M4 20h16M8 16v-5M12 16V7M16 16v-8",
    "camera" to "M4 8h3l1.5-2.5h7L17 8h3v11H4zM12 17a3.5 3.5 0 1 0 0-7 3.5 3.5 0 0 0 0 7z",
    "wm" to "M12 3l8 3v6c0 5-3.5 8-8 9-4.5-1-8-4-8-9V6zM13 8l-3 5h3l-1 4 4-6h-3z",
    "clock" to "M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 7v5l3 2",
)

/** أيقونة خطية (أو ممتلئة) مرسومة من مسار SVG بدون أي مكتبة أيقونات. */
@Composable
fun Ic(name: String, size: Dp = 22.dp, tint: Color = LocalContentColor.current, fill: Boolean = false, stroke: Float = 1.8f) {
    val path = remember(name) {
        try {
            PathParser().parsePathString(ICONS[name] ?: "").toPath()
        } catch (e: Exception) {
            Path()
        }
    }
    Canvas(Modifier.size(size)) {
        val s = this.size.width / 24f
        withTransform({ scale(s, s, Offset.Zero) }) {
            if (fill) drawPath(path, tint, style = Fill)
            else drawPath(path, tint, style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
