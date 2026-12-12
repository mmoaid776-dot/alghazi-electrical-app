package com.alghazi.pro

import androidx.compose.animation.AnimatedVisibility
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ───────── ضغط بحركة نابضة ───────── */
fun Modifier.bounceClick(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.96f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "bounce")
    this
        .graphicsLayer { scaleX = sc; scaleY = sc }
        .clickable(interactionSource = src, indication = null, enabled = enabled, onClick = onClick)
}

/* ───────── نص ذهبي لامع (الحركة في مرحلة الرسم فقط، بلا إعادة تركيب) ───────── */
@Composable
fun ShimmerText(text: String, size: Int, modifier: Modifier = Modifier, letterSpacing: Float = 0f, animate: Boolean = true) {
    if (!animate || Session.reduceMotion) {
        Text(
            text, modifier = modifier,
            style = TextStyle(brush = goldHBrush(), fontSize = size.sp, fontWeight = FontWeight.Black, letterSpacing = letterSpacing.sp),
        )
        return
    }
    val inf = rememberInfiniteTransition(label = "shimmer")
    val x = inf.animateFloat(-300f, 600f, infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart), label = "x")
    Text(
        text,
        modifier = modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val v = x.value
                drawRect(
                    Brush.linearGradient(GoldStops, start = Offset(v, 0f), end = Offset(v + 420f, 0f), tileMode = TileMode.Mirror),
                    blendMode = BlendMode.SrcIn,
                )
            },
        style = TextStyle(color = Color.White, fontSize = size.sp, fontWeight = FontWeight.Black, letterSpacing = letterSpacing.sp),
    )
}

/* ───────── صور مُصغّرة تُفكّ خارج الخيط الرئيسي وتُخزَّن ───────── */
object PicCache {
    private val map = HashMap<String, ImageBitmap>()
    fun get(k: String): ImageBitmap? = synchronized(map) { map[k] }
    fun put(k: String, v: ImageBitmap) { synchronized(map) { map[k] = v } }
    fun decode(ctx: Context, resId: Int, maxPx: Int): ImageBitmap {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(ctx.resources, resId, o)
        var ss = 1
        while (o.outWidth / (ss * 2) >= maxPx) ss *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = ss }
        return BitmapFactory.decodeResource(ctx.resources, resId, o2).asImageBitmap()
    }
}

@Composable
fun PicImage(resId: Int, maxPx: Int, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, ratio: Float? = null) {
    val ctx = LocalContext.current.applicationContext
    val key = "$resId@$maxPx"
    val bmp by produceState<ImageBitmap?>(PicCache.get(key), key) {
        if (value == null) {
            value = withContext(Dispatchers.IO) { PicCache.decode(ctx, resId, maxPx).also { PicCache.put(key, it) } }
        }
    }
    val b = bmp
    if (b != null) Image(b, null, modifier, contentScale = contentScale)
    else Box(if (ratio != null) modifier.aspectRatio(ratio) else modifier)
}

/* ───────── بطاقة زجاجية ───────── */
@Composable
fun GlassCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(20.dp)
    var m = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(p.card)
        .border(1.dp, p.cardBorder, shape)
        .drawBehind {
            drawLine(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, Gold2.copy(alpha = 0.55f), Color.Transparent)),
                start = Offset(0f, 1f), end = Offset(size.width, 1f), strokeWidth = 1.dp.toPx(),
            )
        }
    if (onClick != null) m = m.bounceClick(onClick = onClick)
    Column(m.padding(16.dp), content = content)
}

/* ───────── الأزرار ───────── */
enum class BStyle { Primary, Gold, Plain, Danger, Wa }

@Composable
fun GButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: String? = null,
    style: BStyle = BStyle.Plain, small: Boolean = false, iconFill: Boolean = false, enabled: Boolean = true,
) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(if (small) 12.dp else 14.dp)
    val bg: Brush
    val fg: Color
    val bd: Color?
    when (style) {
        BStyle.Primary -> { bg = goldBrush(); fg = Color(0xFF1A1204); bd = null }
        BStyle.Gold -> {
            bg = SolidColor(Gold3.copy(alpha = if (p.dark) 0.10f else 0.15f))
            fg = if (p.dark) Gold2 else GoldDeep
            bd = if (p.dark) Color(0xFF80652D) else Color(0xFFC9A24C)
        }
        BStyle.Danger -> {
            bg = SolidColor(BadC.copy(alpha = 0.10f))
            fg = if (p.dark) Color(0xFFFFB2B8) else Color(0xFFB2303A)
            bd = if (p.dark) Color(0xFF6E3C42) else Color(0xFFE3A3A8)
        }
        BStyle.Wa -> { bg = Brush.verticalGradient(listOf(Color(0xFF1FA855), Color(0xFF12803F))); fg = Color.White; bd = Color(0xFF1FA855) }
        BStyle.Plain -> { bg = p.btnPlain; fg = p.text; bd = p.btnPlainBorder }
    }
    var m = modifier
    if (style == BStyle.Primary) m = m.shadow(8.dp, shape, ambientColor = Gold3, spotColor = Gold3)
    m = m.clip(shape).background(bg)
    if (bd != null) m = m.border(1.dp, bd, shape)
    m = m.bounceClick(enabled = enabled, onClick = onClick)
        .heightIn(min = if (small) 38.dp else 46.dp)
        .padding(horizontal = if (small) 11.dp else 15.dp, vertical = 8.dp)
    Row(m, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Ic(icon, if (small) 17.dp else 19.dp, fg, fill = iconFill)
        Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = if (small) 12.5.sp else 14.sp, maxLines = 1)
    }
}

@Composable
fun IconBtn(icon: String, onClick: () -> Unit, tint: Color = Gold2, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(Gold3.copy(alpha = 0.10f))
            .border(1.dp, Gold3.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).bounceClick(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Ic(icon, 20.dp, tint) }
}

@Composable
fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(30.dp)
    var m = Modifier.clip(shape)
    m = if (on) m.background(goldBrush()) else m.background(p.chip).border(1.dp, p.cardBorder, shape)
    Text(
        text, color = if (on) Color(0xFF1A1204) else p.muted, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1,
        modifier = m.bounceClick(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
fun ChipRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

enum class Tone { Gold, Ok, Warn, Bad, Info }

@Composable
fun Badge(text: String, tone: Tone = Tone.Gold, icon: String? = null) {
    val p = LocalPal.current
    val c = when (tone) {
        Tone.Gold -> if (p.dark) Gold2 else GoldDeep
        Tone.Ok -> if (p.dark) OkC else Color(0xFF177A55)
        Tone.Warn -> if (p.dark) WarnC else Color(0xFF9A6508)
        Tone.Bad -> if (p.dark) BadC else Color(0xFFB2303A)
        Tone.Info -> if (p.dark) InfoC else Color(0xFF2A63B8)
    }
    val shape = RoundedCornerShape(30.dp)
    Row(
        Modifier.clip(shape).background(c.copy(alpha = 0.08f)).border(1.dp, c.copy(alpha = 0.4f), shape).padding(horizontal = 10.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Ic(icon, 14.dp, c)
        Text(text, color = c, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

fun statusTone(s: String): Tone = when (s) {
    "مكتمل" -> Tone.Ok
    "قيد التنفيذ" -> Tone.Warn
    "متوقف" -> Tone.Bad
    "لم يبدأ" -> Tone.Info
    else -> Tone.Gold
}

@Composable
fun Heading(title: String, trailing: (@Composable () -> Unit)? = null) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(4.dp, 20.dp).clip(RoundedCornerShape(3.dp)).background(goldBrush()))
            Text(title, color = p.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (trailing != null) trailing()
    }
}

@Composable
fun Empty(icon: String, text: String) {
    val p = LocalPal.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).border(1.dp, p.cardBorder, RoundedCornerShape(20.dp)).padding(vertical = 30.dp, horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Ic(icon, 34.dp, Gold3.copy(alpha = 0.8f))
        Text(text, color = p.muted, fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/* ───────── حقل إدخال ───────── */
@Composable
fun AGField(
    label: String?, value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier,
    placeholder: String = "", numeric: Boolean = false, singleLine: Boolean = true, minLines: Int = 1,
    onFocus: ((Boolean) -> Unit)? = null,
) {
    val p = LocalPal.current
    var focused by remember { mutableStateOf(false) }
    val bc by animateColorAsState(if (focused) Gold3 else p.fieldBorder, label = "fieldBorder")
    val shape = RoundedCornerShape(13.dp)
    Column(modifier) {
        if (label != null) Text(label, color = p.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        BasicTextField(
            value = value, onValueChange = onValue, singleLine = singleLine, minLines = minLines,
            textStyle = TextStyle(color = p.text, fontSize = 15.sp),
            cursorBrush = SolidColor(Gold3),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text,
                imeAction = if (singleLine) ImeAction.Next else ImeAction.Default,
            ),
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused; onFocus?.invoke(it.isFocused) },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(shape).background(p.field).border(1.dp, bc, shape)
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, color = p.muted.copy(alpha = 0.6f), fontSize = 14.sp)
                    inner()
                }
            },
        )
    }
}

/* ───────── نافذة سفلية (طبقة فوق التطبيق) ───────── */
@Composable
fun Sheet(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    val vis = remember { MutableTransitionState(false).apply { targetState = true } }
    BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().background(Color(0xCC020408))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
    ) {
        AnimatedVisibility(
            visibleState = vis,
            enter = slideInVertically(tween(380)) { it } + fadeIn(tween(250)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().fillMaxHeight(0.94f)
                    .imePadding()
                    .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .background(p.sheet)
                    .border(1.dp, Gold3.copy(alpha = 0.45f), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .navigationBarsPadding(),
                content = content,
            )
        }
    }
}

@Composable
fun SheetTitle(title: String, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = LocalPal.current.accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        IconBtn("x", onClose, size = 38.dp)
    }
}

/** تبديل (Switch) ذهبي. */
@Composable
fun Toggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val p = LocalPal.current
    val pos by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "tgl")
    Box(
        Modifier.size(52.dp, 30.dp).clip(RoundedCornerShape(30.dp))
            .background(if (on) Gold3.copy(alpha = 0.3f) else p.chip)
            .border(1.dp, if (on) Gold3 else p.fieldBorder, RoundedCornerShape(30.dp))
            .bounceClick { onChange(!on) },
    ) {
        Box(
            Modifier.padding(3.dp).graphicsLayer { translationX = -pos * 22.dp.toPx() }.align(Alignment.CenterStart)
                .size(22.dp).clip(RoundedCornerShape(22.dp))
                .background(if (on) goldBrush() else SolidColor(p.muted)),
        )
    }
}
