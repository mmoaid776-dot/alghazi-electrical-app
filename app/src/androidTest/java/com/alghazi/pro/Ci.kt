package com.alghazi.pro

import android.content.Context
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.io.FileOutputStream

/** أدوات مشتركة للاختبارات: مجلد نتائج على الجهاز يُسحب إلى GitHub، وتنظيف بيانات التطبيق. */
object Ci {
    val ctx: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    val dir: File get() {
        val extra = try { InstrumentationRegistry.getArguments().getString("additionalTestOutputDir") } catch (_: Throwable) { null }
        return (if (extra != null) File(extra) else File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "ci")).also { it.mkdirs() }
    }

    fun log(s: String) {
        try { File(dir, "log.txt").appendText(s + "\n") } catch (_: Exception) {}
    }

    fun save(name: String, bmp: Bitmap, maxW: Int = 900) {
        try {
            val s = if (bmp.width > maxW) maxW.toFloat() / bmp.width else 1f
            val out = if (s < 1f) Bitmap.createScaledBitmap(bmp, maxW, (bmp.height * s).toInt().coerceAtLeast(1), true) else bmp
            FileOutputStream(File(dir, "$name.png")).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: Exception) {
            log("save failed $name: $e")
        }
    }

    /** يمسح بيانات التطبيق وإعداداته ليبدأ كل اختبار من الصفر. */
    fun fresh() {
        ctx.filesDir.listFiles()?.forEach { it.deleteRecursively() }
        ctx.getSharedPreferences("alghazi_pro", Context.MODE_PRIVATE).edit().clear().commit()
    }
}
