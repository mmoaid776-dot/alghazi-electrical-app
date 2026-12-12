package com.alghazi.pro

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/** نتيجة معالجة صورة: الملف الناتج (في الذاكرة المؤقتة) وأبعاده ومكان العلامة. */
class WmResult(
    val file: File,
    val mime: String,
    val width: Int,
    val height: Int,
    val srcW: Int,
    val srcH: Int,
    val sampled: Boolean,
    val plate: RectF,
)

class WmOutput(val result: WmResult, val orig: ImageBitmap?, val after: ImageBitmap?)

/**
 * محرك العلامة المائية: يعمل محلياً بالكامل على الهاتف بلا إنترنت ولا ذكاء اصطناعي.
 * يقرأ الصورة، يصحّح اتجاهها حسب EXIF، يرسم الشعار + الاسم في الزاوية السفلية اليمنى
 * بحجم يتناسب مع أبعاد الصورة، ثم يحفظ نسخة جديدة دون المساس بالأصل.
 */
object Watermark {
    /** أقصى عدد بكسلات تُعالج بالدقة الكاملة (أكبر منها تُخفَّض بنسبة 2 فقط لحماية الذاكرة). */
    const val MAX_PIXELS = 40_000_000L
    private const val GOLD = 0xFFD4A544.toInt()
    private const val GOLD_LIGHT = 0xFFF6DF8E.toInt()

    private fun oriMatrix(o: Int): Matrix? = when (o) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { setScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { setRotate(180f) }
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { setScale(1f, -1f) }
        ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply { setRotate(90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { setRotate(90f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply { setRotate(-90f); postScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { setRotate(270f) }
        else -> null
    }

    /** يطبّق اتجاه EXIF فعلياً على البكسلات (يُرجع صورة قابلة للتعديل، ويحرّر المصدر عند التدوير). */
    fun orient(src: Bitmap, o: Int): Bitmap {
        val m = oriMatrix(o)
        if (m == null) return if (src.isMutable) src else src.copy(Bitmap.Config.ARGB_8888, true).also { src.recycle() }
        val r = RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())
        m.mapRect(r)
        m.postTranslate(-r.left, -r.top)
        val out = Bitmap.createBitmap(r.width().roundToInt(), r.height().roundToInt(), Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        src.recycle()
        return out
    }

    private var emblemCache: Bitmap? = null

    private fun emblem(ctx: Context, target: Int): Bitmap {
        val base = emblemCache ?: BitmapFactory.decodeResource(ctx.resources, R.drawable.wm_emblem).also { emblemCache = it }
        var cur = base
        val t = target.coerceAtLeast(8)
        // تصغير تدريجي بالنصف لتجنّب التشويش (aliasing)
        while (cur.width > t * 2) {
            val next = Bitmap.createScaledBitmap(cur, cur.width / 2, cur.height / 2, true)
            if (cur !== base) cur.recycle()
            cur = next
        }
        if (cur.width == t) return cur
        val res = Bitmap.createScaledBitmap(cur, t, t, true)
        if (cur !== base) cur.recycle()
        return res
    }

    /** مستطيل العلامة (بالبكسل) لصورة بهذه الأبعاد: أسفل اليمين، حجم يتناسب مع الأبعاد. */
    fun plateRect(w: Int, h: Int): RectF {
        val wf = w.toFloat(); val hf = h.toFloat()
        var pw = if (wf >= hf) wf * 0.30f else wf * 0.46f
        val lo = minOf(160f, wf * 0.9f)
        pw = pw.coerceIn(lo, wf * 0.9f)
        var ph = pw * 0.26f
        if (ph > hf * 0.5f) { ph = hf * 0.5f; pw = ph / 0.26f }
        val margin = ph * 0.40f
        val left = wf - margin - pw
        val top = hf - margin - ph
        return RectF(left, top, left + pw, top + ph)
    }

    /** يرسم العلامة على الصورة مباشرة ويعيد مستطيلها. */
    fun apply(ctx: Context, bmp: Bitmap): RectF {
        val plate = plateRect(bmp.width, bmp.height)
        val ph = plate.height()
        val c = Canvas(bmp)
        val radius = ph * 0.22f

        // الخلفية: كحلي داكن شبه شفاف يضمن وضوح العلامة فوق الخلفيات الفاتحة والداكنة
        val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(plate.left, plate.top, plate.right, plate.bottom, 0xCC0F2744.toInt(), 0xD907101C.toInt(), Shader.TileMode.CLAMP)
            setShadowLayer(ph * 0.14f, 0f, ph * 0.05f, 0x70000000)
        }
        c.drawRoundRect(plate, radius, radius, bgP)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = GOLD; strokeWidth = (ph * 0.03f).coerceAtLeast(1.5f); alpha = 235
        }
        c.drawRoundRect(plate, radius, radius, line)

        // الشعار على اليمين (اتجاه RTL)
        val pad = ph * 0.10f
        val e = (ph * 0.80f).roundToInt()
        val ex = plate.right - pad - e
        val ey = plate.top + (ph - e) / 2f
        val emb = emblem(ctx, e)
        c.drawBitmap(emb, null, RectF(ex, ey, ex + e, ey + e), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        emb.recycle()

        // اسم المركز التقني للكهرباء على يسار الشعار، بحجم خط يتقلص ليتسع في سطر واحد
        val tl = plate.left + pad * 1.4f
        val tw = (ex - pad * 1.3f) - tl
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; color = GOLD_LIGHT }
        var size = ph * 0.30f
        while (size > 4f) {
            tp.textSize = size
            if (tp.measureText(Brand.NAME) <= tw) break
            size *= 0.94f
        }
        tp.textSize = size
        tp.setShadowLayer(size * 0.08f, 0f, size * 0.04f, 0xFF000000.toInt())
        val lay = StaticLayout.Builder.obtain(Brand.NAME, 0, Brand.NAME.length, tp, tw.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        c.save()
        c.translate(tl, plate.top + (ph - lay.height) / 2f)
        lay.draw(c)
        c.restore()
        return plate
    }

    /** يقرأ الصورة، يعالجها، ويكتب النتيجة في outDir. يرمي استثناءً عند الفشل. */
    fun process(ctx: Context, uri: Uri, outDir: File): WmOutput {
        val cr = ctx.contentResolver
        outDir.mkdirs()
        val cutoff = System.currentTimeMillis() - 24L * 3600 * 1000
        outDir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        (cr.openInputStream(uri) ?: throw IllegalStateException("open")).use { BitmapFactory.decodeStream(it, null, bounds) }
        val sw = bounds.outWidth; val sh = bounds.outHeight
        if (sw <= 0 || sh <= 0) throw IllegalArgumentException("decode")
        val isPng = (bounds.outMimeType ?: "").contains("png", true)

        var exif = ExifInterface.ORIENTATION_NORMAL
        try {
            cr.openInputStream(uri)?.use { exif = ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        } catch (_: Throwable) {
        }

        var sample = 1
        while ((sw.toLong() / sample) * (sh.toLong() / sample) > MAX_PIXELS) sample *= 2
        var bmp: Bitmap? = null
        var tries = 0
        while (bmp == null) {
            try {
                val o = BitmapFactory.Options().apply {
                    inSampleSize = sample; inMutable = true; inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                bmp = (cr.openInputStream(uri) ?: throw IllegalStateException("open")).use { BitmapFactory.decodeStream(it, null, o) }
                if (bmp == null) throw IllegalArgumentException("decode")
            } catch (oom: OutOfMemoryError) {
                tries++
                if (tries > 4) throw oom
                sample *= 2
            }
        }
        var work: Bitmap = bmp!!
        work = orient(work, exif)
        val plate = apply(ctx, work)
        val w = work.width; val h = work.height

        val ext = if (isPng) "png" else "jpg"
        val mime = if (isPng) "image/png" else "image/jpeg"
        val out = File(outDir, "TC-" + System.currentTimeMillis() + "." + ext)
        FileOutputStream(out).use { os ->
            val ok = if (isPng) work.compress(Bitmap.CompressFormat.PNG, 100, os) else work.compress(Bitmap.CompressFormat.JPEG, 100, os)
            if (!ok) throw IllegalStateException("compress")
        }
        val after = thumb(work, 1400)
        work.recycle()

        // معاينة الصورة الأصلية (مصحّحة الاتجاه) للمقارنة
        val orig = try { origThumb(ctx, uri, exif, 1400) } catch (_: Throwable) { null }
        return WmOutput(WmResult(out, mime, w, h, if (exif in 5..8) sh else sw, if (exif in 5..8) sw else sh, sample > 1, plate), orig?.asImageBitmap(), after?.asImageBitmap())
    }

    private fun thumb(b: Bitmap, maxEdge: Int): Bitmap? = try {
        val s = maxEdge.toFloat() / maxOf(b.width, b.height)
        if (s >= 1f) b.copy(Bitmap.Config.ARGB_8888, false)
        else Bitmap.createScaledBitmap(b, (b.width * s).roundToInt().coerceAtLeast(1), (b.height * s).roundToInt().coerceAtLeast(1), true)
    } catch (_: Throwable) {
        null
    }

    private fun origThumb(ctx: Context, uri: Uri, exif: Int, maxEdge: Int): Bitmap? {
        val cr = ctx.contentResolver
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
        var s = 1
        while (maxOf(b.outWidth, b.outHeight) / (s * 2) >= maxEdge) s *= 2
        val o = BitmapFactory.Options().apply { inSampleSize = s; inMutable = true }
        val raw = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) } ?: return null
        return orient(raw, exif)
    }

    fun preview(file: File, maxEdge: Int): Bitmap? {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, b)
        var s = 1
        while (maxOf(b.outWidth, b.outHeight) / (s * 2) >= maxEdge) s *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = s })
    }
}

/** حالة الاستوديو (مرفوعة للأعلى لتبقى عند التنقل بين الأقسام). */
class StudioState {
    var out by mutableStateOf<WmOutput?>(null)
    var busy by mutableStateOf(false)
    var error by mutableStateOf("")
    var showOrig by mutableStateOf(false)
    var savedUri by mutableStateOf<String?>(null)
}

private fun errorText(e: Throwable): String = when {
    e is OutOfMemoryError -> "الصورة كبيرة جداً لذاكرة الهاتف. جرّب صورة بدقة أقل."
    else -> "تعذّر قراءة الصورة. اختر صورة بصيغة JPG أو PNG."
}

@Composable
fun StudioScreen(repo: Repo, act: Actions, st: StudioState) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var camUri by remember { mutableStateOf<Uri?>(null) }

    fun run(uri: Uri) {
        if (st.busy) return
        st.busy = true; st.error = ""; st.savedUri = null
        scope.launch {
            try {
                val o = withContext(Dispatchers.Default) { Watermark.process(ctx.applicationContext, uri, File(ctx.cacheDir, "wm")) }
                st.out = o; st.showOrig = false
                repo.noteWatermark()
            } catch (e: Throwable) {
                st.error = errorText(e)
            } finally {
                st.busy = false
            }
        }
    }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? -> if (uri != null) run(uri) }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok: Boolean ->
        val u = camUri
        if (ok && u != null) run(u)
    }

    fun openCamera() {
        try {
            val dir = File(ctx.cacheDir, "cam").apply { mkdirs() }
            val f = File(dir, "cap-" + System.currentTimeMillis() + ".jpg")
            val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            camUri = u
            cam.launch(u)
        } catch (e: Exception) {
            act.toast("تعذّر فتح الكاميرا على هذا الجهاز")
        }
    }

    fun doSave() {
        val o = st.out ?: return
        scope.launch {
            val ext = if (o.result.mime.contains("png")) "png" else "jpg"
            val uri = withContext(Dispatchers.IO) { Files.saveImage(ctx, o.result.file, o.result.mime, "TC-" + System.currentTimeMillis() + "." + ext) }
            if (uri != null) { st.savedUri = uri.toString(); act.toast("تم حفظ الصورة في معرض الصور") }
            else act.toast("تعذّر حفظ الصورة، تحقق من المساحة المتاحة")
        }
    }

    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok: Boolean ->
        if (ok) doSave() else act.toast("لا يمكن الحفظ في المعرض دون إذن التخزين")
    }

    fun save() {
        if (Build.VERSION.SDK_INT < 29 && ctx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            perm.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else doSave()
    }

    Page {
        item { Heading("استوديو العلامة المائية") }
        item {
            Text(
                "اختر صورة أو التقطها، فيضيف التطبيق شعار المركز واسمه تلقائياً في الزاوية السفلية اليمنى دون قص الصورة أو تغيير أبعادها. كل شيء يتم على هاتفك دون إنترنت.",
                color = p.muted, fontSize = 13.sp,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GButton("من المعرض", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.weight(1f), icon = "image", style = BStyle.Primary, enabled = !st.busy)
                GButton("الكاميرا", { openCamera() }, Modifier.weight(1f), icon = "camera", style = BStyle.Gold, enabled = !st.busy)
            }
        }
        if (st.busy) item { GlassCard { Text("جارٍ إضافة العلامة المائية…", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp) } }
        if (st.error.isNotEmpty()) item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ic("alert", 22.dp, BadC)
                    Text(st.error, color = p.text, fontSize = 13.sp)
                }
            }
        }
        val o = st.out
        if (o == null && !st.busy && st.error.isEmpty()) item {
            Empty("wm", "لم تُختر صورة بعد.\nاختر من المعرض أو التقط صورة جديدة.")
        }
        if (o != null) {
            item {
                ChipRow {
                    Chip("بعد إضافة العلامة", !st.showOrig) { st.showOrig = false }
                    Chip("الصورة الأصلية", st.showOrig) { st.showOrig = true }
                }
            }
            item {
                val shown = if (st.showOrig) (o.orig ?: o.after) else o.after
                if (shown != null) Image(
                    shown, null,
                    Modifier.fillMaxWidth().heightIn(max = 460.dp).clip(RoundedCornerShape(16.dp)).border(1.dp, Gold3.copy(alpha = 0.5f), RoundedCornerShape(16.dp)),
                    contentScale = ContentScale.Fit,
                )
            }
            item {
                GlassCard {
                    Text("الأبعاد: ${o.result.width} × ${o.result.height} بكسل" + if (o.result.sampled) "" else " (مطابقة للأصل)", color = p.text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    if (o.result.sampled) Text("الصورة تتجاوز 40 ميغابكسل فخُفّضت إلى النصف حفاظاً على ذاكرة الهاتف.", color = WarnC, fontSize = 12.sp)
                    Text("الصيغة: " + (if (o.result.mime.contains("png")) "PNG بلا فقدان" else "JPG بجودة 100%") + " • الحجم: " + (o.result.file.length() / 1024) + " ك.ب", color = p.muted, fontSize = 12.sp)
                    Text("الأصل لا يُعدَّل أبداً؛ تُحفظ نسخة جديدة.", color = p.muted, fontSize = 12.sp)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GButton(if (st.savedUri != null) "تم الحفظ ✓" else "حفظ في المعرض", { save() }, Modifier.weight(1f), icon = "down", style = BStyle.Primary, enabled = st.savedUri == null)
                    GButton("مشاركة", {
                        if (!Files.shareFile(ctx, o.result.file, o.result.mime, "مشاركة الصورة")) act.toast("تعذّرت المشاركة")
                    }, Modifier.weight(1f), icon = "share", style = BStyle.Gold)
                }
            }
            item { Spacer(Modifier.height(4.dp)) }
        }
    }
}
