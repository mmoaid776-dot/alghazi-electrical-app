package com.alghazi.pro

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class WatermarkTest {
    private val ctx get() = Ci.ctx
    private val outDir get() = File(ctx.cacheDir, "wmtest")

    private fun photo(w: Int, h: Int, light: Boolean): Bitmap {
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        val p = Paint()
        val cols = if (light) intArrayOf(0xFFFFFFFF.toInt(), 0xFFF2E9D2.toInt()) else intArrayOf(0xFF05070A.toInt(), 0xFF1B2433.toInt())
        p.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), cols, null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        val q = Paint(Paint.ANTI_ALIAS_FLAG)
        q.color = if (light) 0xFF3B82C4.toInt() else 0xFFE0A030.toInt()
        c.drawCircle(w * 0.25f, h * 0.30f, minOf(w, h) * 0.15f, q)
        q.color = if (light) 0xFF2E7D32.toInt() else 0xFF8E24AA.toInt()
        c.drawRect(w * 0.55f, h * 0.10f, w * 0.90f, h * 0.35f, q)
        // نطاق أبيض/أسود خلف مكان العلامة لاختبار التباين
        q.color = if (light) Color.WHITE else Color.BLACK
        c.drawRect(w * 0.45f, h * 0.70f, w.toFloat(), h.toFloat(), q)
        return b
    }

    private fun write(b: Bitmap, f: File, png: Boolean) {
        FileOutputStream(f).use { b.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it) }
    }

    private fun diffPx(a: Int, b: Int): Int =
        maxOf(abs(Color.red(a) - Color.red(b)), abs(Color.green(a) - Color.green(b)), abs(Color.blue(a) - Color.blue(b)))

    private fun check(w: Int, h: Int, light: Boolean, png: Boolean) {
        outDir.mkdirs()
        val src = File(outDir, "src_${w}x${h}_${light}.${if (png) "png" else "jpg"}")
        val b = photo(w, h, light)
        write(b, src, png)
        b.recycle()
        val beforeLen = src.length(); val beforeMod = src.lastModified()

        val t0 = System.currentTimeMillis()
        val o = Watermark.process(ctx, Uri.fromFile(src), outDir)
        val ms = System.currentTimeMillis() - t0
        val res = o.result

        // الأبعاد مطابقة للأصل (لا قص ولا تغيير مقاس)
        assertEquals("width", w, res.width)
        assertEquals("height", h, res.height)
        assertFalse("sampled", res.sampled)
        // الأصل لم يُمسّ
        assertEquals(beforeLen, src.length()); assertEquals(beforeMod, src.lastModified())

        val orig = BitmapFactory.decodeFile(src.path)
        val after = BitmapFactory.decodeFile(res.file.path)
        assertNotNull(after)
        assertEquals(w, after.width); assertEquals(h, after.height)

        // موضع العلامة: الربع السفلي الأيمن، وحجمها متناسب مع عرض الصورة
        val plate: RectF = Watermark.plateRect(w, h)
        assertTrue("plate in bottom-right", (plate.left + plate.right) / 2f > w / 2f && (plate.top + plate.bottom) / 2f > h / 2f && plate.left > w * 0.4f && plate.right <= w && plate.bottom <= h)
        val ratio = plate.width() / w
        assertTrue("plate ratio $ratio", ratio in 0.25f..0.5f)

        // خارج العلامة: لا تغيير على الصورة (PNG مطابق تماماً، JPEG ضمن هامش الضغط)
        val pad = plate.height() * 0.4f
        val big = RectF(plate.left - pad, plate.top - pad, plate.right + pad, plate.bottom + pad)
        val step = maxOf(1, minOf(w, h) / 120)
        var outsideMax = 0; var outsideSum = 0L; var outsideN = 0
        var insideChanged = 0; var insideN = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val d = diffPx(orig.getPixel(x, y), after.getPixel(x, y))
                if (plate.contains(x.toFloat(), y.toFloat())) {
                    insideN++; if (d > 25) insideChanged++
                } else if (!big.contains(x.toFloat(), y.toFloat())) {
                    outsideN++; outsideSum += d; if (d > outsideMax) outsideMax = d
                }
                x += step
            }
            y += step
        }
        if (png) assertEquals("PNG outside must be identical", 0, outsideMax)
        else assertTrue("JPEG outside mean diff ${outsideSum.toDouble() / outsideN}", outsideSum.toDouble() / outsideN < 4.0)
        val frac = insideChanged.toDouble() / insideN
        assertTrue("watermark visible inside plate: $frac", frac > 0.5)

        Ci.save("wm_${w}x${h}_${if (light) "light" else "dark"}_${if (png) "png" else "jpg"}", after)
        Ci.log("WM ${w}x${h} light=$light png=$png ok in ${ms}ms plateRatio=$ratio insideChanged=$frac outsideMax=$outsideMax")
        orig.recycle(); after.recycle(); src.delete(); res.file.delete()
    }

    @Test fun landscapeLightPng() = check(4000, 3000, true, true)
    @Test fun portraitDarkPng() = check(3000, 4000, false, true)
    @Test fun squareLightJpg() = check(2000, 2000, true, false)
    @Test fun smallLandscapeDarkJpg() = check(1280, 720, false, false)
    @Test fun smallPortraitLightJpg() = check(720, 1280, true, false)
    @Test fun hiResLandscapeJpg() = check(6000, 4000, false, false)

    @Test fun exifRotate90IsApplied() {
        outDir.mkdirs()
        val src = File(outDir, "exif6.jpg")
        val b = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFF223344.toInt())
        c.drawRect(0f, 0f, 300f, 300f, Paint().apply { color = Color.RED })
        write(b, src, false); b.recycle()
        val ex = ExifInterface(src.path)
        ex.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
        ex.saveAttributes()

        val res = Watermark.process(ctx, Uri.fromFile(src), outDir).result
        assertEquals(2000, res.width); assertEquals(3000, res.height)
        val after = BitmapFactory.decodeFile(res.file.path)
        // بعد التدوير 90° مع عقارب الساعة ينتقل المربع الأحمر من أعلى اليسار إلى أعلى اليمين
        val px = after.getPixel(2000 - 100, 100)
        assertTrue("red marker at top-right", Color.red(px) > 180 && Color.green(px) < 90)
        val tl = after.getPixel(100, 100)
        assertFalse("top-left no longer red", Color.red(tl) > 180 && Color.green(tl) < 90)
        Ci.save("wm_exif6_portrait", after)
        Ci.log("WM exif rotate90 ok ${res.width}x${res.height}")
        after.recycle(); src.delete(); res.file.delete()
    }

    @Test fun exifRotate180IsApplied() {
        outDir.mkdirs()
        val src = File(outDir, "exif3.jpg")
        val b = Bitmap.createBitmap(2400, 1600, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawColor(0xFF223344.toInt())
        c.drawRect(0f, 0f, 300f, 300f, Paint().apply { color = Color.RED })
        write(b, src, false); b.recycle()
        val ex = ExifInterface(src.path)
        ex.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_180.toString())
        ex.saveAttributes()
        val res = Watermark.process(ctx, Uri.fromFile(src), outDir).result
        assertEquals(2400, res.width); assertEquals(1600, res.height)
        val after = BitmapFactory.decodeFile(res.file.path)
        // المربع الأحمر صار أسفل اليمين (تحت العلامة قد يتغطى جزء منه؛ نفحص أعلى اليسار أنه لم يعد أحمر)
        val tl = after.getPixel(100, 100)
        assertFalse(Color.red(tl) > 180 && Color.green(tl) < 90)
        Ci.log("WM exif rotate180 ok")
        after.recycle(); src.delete(); res.file.delete()
    }

    @Test fun saveToGalleryCreatesNewCopy() {
        outDir.mkdirs()
        val src = File(outDir, "gal.png")
        val b = photo(1600, 1200, true); write(b, src, true); b.recycle()
        val res = Watermark.process(ctx, Uri.fromFile(src), outDir).result
        val name = "TC-test-" + System.currentTimeMillis() + ".png"
        val uri = Files.saveImage(ctx, res.file, res.mime, name)
        assertNotNull("saveImage returned null", uri)
        val cur = ctx.contentResolver.query(uri!!, arrayOf(MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.SIZE), null, null, null)
        assertNotNull(cur)
        cur!!.use {
            assertTrue(it.moveToFirst())
            assertEquals(name, it.getString(0))
            assertEquals(res.file.length(), it.getLong(1))
        }
        // الصورة الأصلية لم تُستبدل
        assertTrue(src.exists())
        Ci.log("WM gallery save ok $uri")
        ctx.contentResolver.delete(uri, null, null)
        src.delete(); res.file.delete()
    }

    @Test fun invalidInputFailsCleanly() {
        outDir.mkdirs()
        val bad = File(outDir, "bad.jpg")
        bad.writeText("this is not an image")
        try {
            Watermark.process(ctx, Uri.fromFile(bad), outDir)
            fail("expected failure")
        } catch (e: Exception) {
            Ci.log("WM invalid input rejected: " + e.javaClass.simpleName)
        } finally {
            bad.delete()
        }
    }
}
