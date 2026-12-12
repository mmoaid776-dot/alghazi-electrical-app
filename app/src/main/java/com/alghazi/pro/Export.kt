package com.alghazi.pro

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/** كتلة رسم في التقرير: ارتفاعها ودالة الرسم (canvas, topY). */
class Block(val h: Float, val draw: (Canvas, Float) -> Unit)

/**
 * مخطِّط التقرير: يبني كتل الرأس والبيانات والجدول والملخص والتذييل مرة واحدة،
 * ثم يرسمها إما في صورة واحدة طويلة أو في صفحات A4 (PDF) مع تكرار رأس الجدول.
 * كل الأبعاد بوحدات منطقية بعرض 1240.
 */
class ReportLayout(ctx: Context, private val r: Report) {
    companion object {
        const val W = 1240f
        const val M = 60f
        const val PH = W * 842f / 595f
        private const val GOLD = 0xFFD4A544.toInt()
        private const val GOLD_LIGHT = 0xFFF6DF8E.toInt()
        private const val NAVY = 0xFF0B1D33.toInt()
        private const val INK = 0xFF17202A.toInt()
    }

    private val innerW = W - 2 * M
    private val unitW = 230f
    private val qtyW = 170f
    private val nameW = innerW - unitW - qtyW
    private val rows = aggregate(r)
    private val logo: Bitmap = Bitmap.createScaledBitmap(
        BitmapFactory.decodeResource(ctx.resources, R.drawable.logo), 340, 340, true,
    )

    private fun tp(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun lay(
        text: String, p: TextPaint, w: Float,
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
        maxLines: Int = 0, ltr: Boolean = false,
    ): StaticLayout {
        val b = StaticLayout.Builder.obtain(text, 0, text.length, p, w.toInt().coerceAtLeast(1))
            .setAlignment(align)
            .setTextDirection(if (ltr) TextDirectionHeuristics.LTR else TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .setLineSpacing(8f, 1f)
        if (maxLines > 0) b.setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END)
        return b.build()
    }

    private fun Canvas.put(l: StaticLayout, x: Float, y: Float) {
        save(); translate(x, y); l.draw(this); restore()
    }

    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; style = Paint.Style.FILL }
    private fun stroke(c: Int, w: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c; style = Paint.Style.STROKE; strokeWidth = w }

    private val title = (if (r.type == T_MAT) "كشف حصر المواد" else "كشف حصر النقاط الكهربائية") +
        (if (r.no > 0) "  •  رقم " + fmtNo(r.no) else "")

    /* ───── الكتل ───── */
    private fun header(): Block {
        val l1 = lay(Brand.NAME, tp(44f, GOLD_LIGHT, true), innerW - 230f)
        val l2 = lay(title, tp(32f, Color.WHITE, true), innerW - 230f)
        val l3 = lay(Brand.SLOGAN, tp(23f, 0xFFC9D3DF.toInt()), innerW - 230f)
        return Block(272f) { c, y ->
            val rect = RectF(M - 20f, y, W - M + 20f, y + 250f)
            c.drawRoundRect(rect, 26f, 26f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, 0xFF0F2744.toInt(), 0xFF07101C.toInt(), Shader.TileMode.CLAMP)
            })
            c.drawRect(M + 10f, y + 241f, W - M - 10f, y + 246f, Paint().apply {
                shader = LinearGradient(M, 0f, W - M, 0f, intArrayOf(0x00D9AD45, GOLD_LIGHT, 0x00D9AD45), null, Shader.TileMode.CLAMP)
            })
            val clip = Path().apply { addRoundRect(RectF(M + 6f, y + 40f, M + 176f, y + 210f), 24f, 24f, Path.Direction.CW) }
            c.save(); c.clipPath(clip)
            c.drawBitmap(logo, null, RectF(M + 6f, y + 40f, M + 176f, y + 210f), Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
            c.drawRoundRect(RectF(M + 6f, y + 40f, M + 176f, y + 210f), 24f, 24f, stroke(GOLD, 3f))
            val total = l1.height + l2.height + l3.height + 20f
            var ty = y + (246f - total) / 2f
            c.put(l1, M + 200f, ty); ty += l1.height + 8f
            c.put(l2, M + 200f, ty); ty += l2.height + 12f
            c.put(l3, M + 200f, ty)
        }
    }

    private fun meta(): Block {
        val labelP = tp(26f, 0xFF8A6A1C.toInt(), true)
        val valueP = tp(27f, INK)
        val fields = listOf("العميل" to r.client, "المشروع" to r.project, "الموقع" to r.location, "التاريخ" to r.date)
        return Block(190f) { c, y ->
            val rect = RectF(M, y, W - M, y + 172f)
            c.drawRoundRect(rect, 20f, 20f, fill(0xFFF8F6EF.toInt()))
            c.drawRoundRect(rect, 20f, 20f, stroke(0xFFE4D2A0.toInt(), 2f))
            c.drawRect(W - M - 8f, y + 18f, W - M, y + 154f, fill(GOLD))
            fields.forEachIndexed { i, (k, v) ->
                val rightEdge = if (i % 2 == 0) W - M - 34f else W / 2f - 20f
                val ry = y + 28f + (i / 2) * 68f
                val lbl = lay("$k:", labelP, 200f, maxLines = 1)
                val lw = minOf(labelP.measureText("$k:"), 200f)
                c.put(lbl, rightEdge - 200f, ry)
                val colW = innerW / 2f - 70f
                val vw = (colW - lw - 14f).coerceAtLeast(60f)
                val vl = lay(v.ifBlank { "—" }, valueP, vw, maxLines = 1)
                c.put(vl, rightEdge - lw - 14f - vw, ry)
            }
        }
    }

    private fun thead(): Block {
        val p = tp(28f, GOLD_LIGHT, true)
        val l1 = lay(if (r.type == T_MAT) "اسم المادة" else "نوع النقطة", p, nameW - 46f)
        val l2 = lay("الكمية", p, qtyW, Layout.Alignment.ALIGN_CENTER)
        val l3 = lay("الوحدة", p, unitW, Layout.Alignment.ALIGN_CENTER)
        return Block(76f) { c, y ->
            c.drawRoundRect(RectF(M, y, W - M, y + 76f), 16f, 16f, fill(NAVY))
            val ty = y + (76f - l1.height) / 2f
            c.put(l1, M + unitW + qtyW + 20f, ty)
            c.put(l2, M + unitW, ty)
            c.put(l3, M, ty)
        }
    }

    private fun rowBlocks(): List<Block> = rows.mapIndexed { i, row ->
        val nl = lay(row.name, tp(29f, INK), nameW - 46f, maxLines = 3)
        val ql = lay(fmt(row.qty), tp(30f, INK, true), qtyW, Layout.Alignment.ALIGN_CENTER, ltr = true)
        val ul = lay(row.unit, tp(27f, INK), unitW - 20f, Layout.Alignment.ALIGN_CENTER, maxLines = 1)
        val h = maxOf(78f, nl.height + 36f)
        Block(h) { c, y ->
            c.drawRect(M, y, W - M, y + h, fill(if (i % 2 == 1) 0xFFF3F5F8.toInt() else Color.WHITE))
            c.drawLine(M, y + h, W - M, y + h, stroke(0xFFDDE3EA.toInt(), 1.5f))
            val sep = stroke(0xFFE7EBF0.toInt(), 1.5f)
            c.drawLine(M + unitW, y + 8f, M + unitW, y + h - 8f, sep)
            c.drawLine(M + unitW + qtyW, y + 8f, M + unitW + qtyW, y + h - 8f, sep)
            c.put(nl, M + unitW + qtyW + 20f, y + (h - nl.height) / 2f)
            c.put(ql, M + unitW, y + (h - ql.height) / 2f)
            c.put(ul, M + 10f, y + (h - ul.height) / 2f)
        }
    }

    private fun summary(): Block {
        val l = lay("ملخص الكميات: " + quantitySummary(r), tp(31f, GOLD_LIGHT, true), innerW - 80f, Layout.Alignment.ALIGN_CENTER, maxLines = 4)
        val bh = l.height + 48f
        return Block(bh + 24f) { c, y ->
            val rect = RectF(M, y, W - M, y + bh)
            c.drawRoundRect(rect, 20f, 20f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(M, y, W - M, y + bh, 0xFF12253C.toInt(), 0xFF08121E.toInt(), Shader.TileMode.CLAMP)
            })
            c.drawRoundRect(rect, 20f, 20f, stroke(GOLD, 3f))
            c.put(l, M + 40f, y + 24f)
        }
    }

    private fun notes(): Block? {
        if (r.notes.isBlank()) return null
        val l = lay("ملاحظات: " + r.notes.trim(), tp(26f, 0xFF3A4654.toInt()), innerW - 50f, maxLines = 6)
        val bh = l.height + 40f
        return Block(bh + 24f) { c, y ->
            val rect = RectF(M, y, W - M, y + bh)
            c.drawRoundRect(rect, 16f, 16f, fill(0xFFFAFAFA.toInt()))
            c.drawRoundRect(rect, 16f, 16f, stroke(0xFFD9DEE5.toInt(), 2f))
            c.put(l, M + 25f, y + 20f)
        }
    }

    private fun footer(): Block {
        val l1 = lay("شكراً لثقتكم بالمركز التقني للكهرباء • ${Brand.AREAS}", tp(24f, 0xFF5B6672.toInt()), innerW, Layout.Alignment.ALIGN_CENTER)
        val l2 = lay("${Brand.PHONE}  •  ${Brand.PHONE2}   |   ${Brand.EMAIL}", tp(22f, 0xFF5B6672.toInt()), innerW, Layout.Alignment.ALIGN_CENTER, ltr = true)
        val l3 = lay(Brand.EN, tp(20f, 0xFFB58A30.toInt(), true), innerW, Layout.Alignment.ALIGN_CENTER, ltr = true)
        return Block(160f) { c, y ->
            c.drawRect(M, y + 8f, W - M, y + 11f, Paint().apply {
                shader = LinearGradient(M, 0f, W - M, 0f, intArrayOf(0x00D9AD45, GOLD, 0x00D9AD45), null, Shader.TileMode.CLAMP)
            })
            c.put(l1, M, y + 28f)
            c.put(l2, M, y + 70f)
            c.put(l3, M, y + 108f)
        }
    }

    private fun frame(c: Canvas, h: Float) {
        c.drawRoundRect(RectF(18f, 18f, W - 18f, h - 18f), 28f, 28f, stroke(GOLD, 6f))
    }

    /* ───── صورة واحدة طويلة ───── */
    fun renderPng(): ByteArray {
        val blocks = ArrayList<Block>()
        blocks += header(); blocks += meta(); blocks += thead()
        blocks += rowBlocks()
        if (rows.isEmpty()) blocks += Block(70f) { _, _ -> }
        blocks += Block(30f) { _, _ -> }
        blocks += summary()
        notes()?.let { blocks += it }
        blocks += footer()
        val total = 46f + blocks.sumOf { it.h.toDouble() }.toFloat() + 46f
        val scale = minOf(2f, 9000f / total)
        val bmp = Bitmap.createBitmap((W * scale).toInt(), (total * scale).toInt(), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        c.scale(scale, scale)
        frame(c, total)
        var y = 46f
        for (b in blocks) { b.draw(c, y); y += b.h }
        val bo = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, bo)
        bmp.recycle()
        return bo.toByteArray()
    }

    /* ───── PDF بصفحات A4 مع تكرار رأس الجدول وعدم قصّ الصفوف ───── */
    class PdfResult(val bytes: ByteArray, val pages: Int)

    fun renderPdf(): PdfResult {
        val header = header(); val meta = meta(); val thead = thead()
        val limit = PH - 100f
        val pages = ArrayList<List<Pair<Block, Float>>>()
        var cur = ArrayList<Pair<Block, Float>>()
        var y = 48f
        fun add(b: Block) { cur.add(b to y); y += b.h }
        fun newPage() { pages.add(cur); cur = ArrayList(); y = 48f }
        add(header); add(meta); add(thead)
        for (b in rowBlocks()) {
            if (y + b.h > limit) { newPage(); add(thead) }
            add(b)
        }
        val tail = ArrayList<Block>()
        tail += Block(30f) { _, _ -> }
        tail += summary()
        notes()?.let { tail += it }
        tail += footer()
        for (b in tail) {
            if (y + b.h > limit) newPage()
            add(b)
        }
        pages.add(cur)

        val doc = PdfDocument()
        val pageP = tp(22f, 0xFF8A94A0.toInt())
        pages.forEachIndexed { i, list ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, i + 1).create())
            val c = page.canvas
            val s = 595f / W
            c.scale(s, s)
            frame(c, PH)
            for ((b, by) in list) b.draw(c, by)
            val pl = lay("صفحة ${i + 1} من ${pages.size}", pageP, innerW, Layout.Alignment.ALIGN_CENTER)
            c.put(pl, M, PH - 70f)
            doc.finishPage(page)
        }
        val bo = ByteArrayOutputStream()
        doc.writeTo(bo)
        doc.close()
        return PdfResult(bo.toByteArray(), pages.size)
    }
}

/* ───────── الملفات: حفظ، مشاركة، طباعة ───────── */
object Files {
    private fun safeName(n: String) = n.replace(Regex("[\\\\/:*?\"<>|]"), "_")

    fun saveDownloads(ctx: Context, name: String, mime: String, bytes: ByteArray): Boolean {
        return try {
            val safe = safeName(name)
            if (Build.VERSION.SDK_INT >= 29) {
                val v = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safe)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Technical Center")
                }
                val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return false
                val os = ctx.contentResolver.openOutputStream(uri) ?: return false
                os.use { it.write(bytes) }
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Technical Center")
                dir.mkdirs()
                File(dir, safe).writeBytes(bytes)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun share(ctx: Context, name: String, mime: String, bytes: ByteArray, title: String): Boolean {
        return try {
            val dir = File(ctx.cacheDir, "shared")
            dir.mkdirs()
            val cutoff = System.currentTimeMillis() - 24L * 3600 * 1000
            dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
            val f = File(dir, safeName(name))
            f.writeBytes(bytes)
            val uri: Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(i, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            false
        }
    }

    /** يحفظ صورة في معرض الصور (Pictures/Technical Center) كنسخة جديدة. يعيد رابطها أو null عند الفشل. */
    fun saveImage(ctx: Context, src: File, mime: String, name: String): Uri? {
        return try {
            val safe = safeName(name)
            if (Build.VERSION.SDK_INT >= 29) {
                val v = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, safe)
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Technical Center")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return null
                ctx.contentResolver.openOutputStream(uri)?.use { os -> src.inputStream().use { it.copyTo(os) } } ?: return null
                ctx.contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                uri
            } else {
                val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Technical Center")
                dir.mkdirs()
                val f = File(dir, safe)
                src.copyTo(f, true)
                android.media.MediaScannerConnection.scanFile(ctx, arrayOf(f.path), arrayOf(mime), null)
                Uri.fromFile(f)
            }
        } catch (e: Exception) {
            null
        }
    }

    /** مشاركة ملف موجود في الذاكرة المؤقتة (cache) عبر FileProvider. */
    fun shareFile(ctx: Context, f: File, mime: String, title: String): Boolean {
        return try {
            val uri: Uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            val i = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(i, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            false
        }
    }

    fun shareText(ctx: Context, text: String, title: String) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(i, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun open(ctx: Context, url: String): Boolean = try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }

    fun print(ctx: Context, name: String, pdf: ReportLayout.PdfResult) {
        val pm = ctx.getSystemService(Context.PRINT_SERVICE) as PrintManager
        pm.print(name, PdfPrintAdapter(name, pdf.bytes, pdf.pages), PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }

    fun readRaw(ctx: Context, resId: Int): ByteArray = ctx.resources.openRawResource(resId).use { it.readBytes() }
}

private class PdfPrintAdapter(
    private val name: String,
    private val bytes: ByteArray,
    private val pageCount: Int,
) : PrintDocumentAdapter() {
    override fun onLayout(
        oldAttributes: PrintAttributes?, newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?, callback: LayoutResultCallback?, extras: Bundle?,
    ) {
        if (cancellationSignal?.isCanceled == true) { callback?.onLayoutCancelled(); return }
        val info = PrintDocumentInfo.Builder(name)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(pageCount)
            .build()
        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?, destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?, callback: WriteResultCallback?,
    ) {
        try {
            FileOutputStream(destination?.fileDescriptor).use { it.write(bytes) }
            callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (e: Exception) {
            callback?.onWriteFailed(e.message)
        }
    }
}

/** نص المشاركة (واتساب وغيره). */
fun buildShareText(r: Report): String {
    val rows = aggregate(r).joinToString("\n") { "${it.name} — ${fmt(it.qty)} ${it.unit}" }
    return buildString {
        append(Brand.NAME).append('\n')
        append(if (r.type == T_MAT) "كشف حصر مواد" else "كشف حصر نقاط")
        if (r.no > 0) append(" — رقم ").append(fmtNo(r.no))
        append('\n')
        append("العميل: ").append(r.client.ifBlank { "—" }).append('\n')
        append("المشروع: ").append(r.project.ifBlank { "—" }).append('\n')
        append("الموقع: ").append(r.location.ifBlank { "—" }).append('\n')
        append("التاريخ: ").append(r.date.ifBlank { "—" }).append("\n\n")
        append(rows).append("\n\n")
        append("ملخص الكميات: ").append(quantitySummary(r)).append("\n\n")
        append("شكراً لثقتكم بالمركز التقني للكهرباء\n").append(Brand.PHONE).append(" • ").append(Brand.PHONE2)
    }
}
