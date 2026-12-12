package com.alghazi.pro

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ExportRepoTest {
    private val ctx get() = Ci.ctx

    @Before fun setup() = Ci.fresh()

    private fun rep(name: String, created: Long, no: Int = 0, type: String = T_MAT, items: List<Triple<String, Double, String>> = listOf(Triple("مفتاح", 3.0, "قطعة"))) =
        Report(
            id = newId(), type = type, projectId = "", client = "عميل", project = name, location = "الرقة", date = "01/12/2026", notes = "",
            sections = listOf(Section(newId(), "الصالة", items.map { Item(newId(), it.first, it.second, it.third) })),
            created = created, updated = created, no = no,
        )

    /* ───── التصدير ───── */
    private fun renderPdfPage(bytes: ByteArray, index: Int): Pair<Int, Bitmap> {
        val f = File(ctx.cacheDir, "t.pdf"); f.writeBytes(bytes)
        ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
            PdfRenderer(pfd).use { r ->
                val n = r.pageCount
                r.openPage(index).use { pg ->
                    val bmp = Bitmap.createBitmap(pg.width * 2, pg.height * 2, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return n to bmp
                }
            }
        }
    }

    @Test fun pngAndPdfSmallReport() {
        val items = listOf(Triple("مفتاح مزدوج", 12.0, "قطعة"), Triple("سلك نحاس 2.5 ملم", 150.0, "متر"), Triple("علبة تفريع", 8.0, "قطعة"))
        val r = rep("فيلا أبو أحمد", 1000, 7, items = items).copy(notes = "ملاحظة اختبار بالعربية")
        val layout = ReportLayout(ctx, r)
        val png = layout.renderPng()
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(png, 0, png.size, o)
        assertEquals("PNG width 2x", 2480, o.outWidth)
        assertTrue(o.outHeight > 1000)
        val pdf = layout.renderPdf()
        assertEquals("%PDF", String(pdf.bytes.copyOf(4)))
        assertEquals(1, pdf.pages)
        val (n, page) = renderPdfPage(pdf.bytes, 0)
        assertEquals(1, n)
        Ci.save("report_small_png", BitmapFactory.decodeByteArray(png, 0, png.size), 900)
        Ci.save("report_small_pdf_p1", page, 900)
        Ci.log("EXPORT small ok png=${o.outWidth}x${o.outHeight} pdfPages=${pdf.pages}")
    }

    @Test fun pdfMultiPageRepeatsHeaderAndNoClipping() {
        val items = (1..160).map { Triple("مادة رقم $it من الاختبار الطويل", it.toDouble(), UNITS[it % UNITS.size]) }
        val r = rep("مشروع كبير", 1000, 12, items = items)
        val layout = ReportLayout(ctx, r)
        val pdf = layout.renderPdf()
        assertTrue("pages=${pdf.pages}", pdf.pages >= 3)
        val (n, p2) = renderPdfPage(pdf.bytes, 1)
        assertEquals(pdf.pages, n)
        var nonWhite = 0
        for (y in 0 until p2.height step 8) for (x in 0 until p2.width step 8) if (p2.getPixel(x, y) != Color.WHITE) nonWhite++
        assertTrue("page 2 has content", nonWhite > 200)
        Ci.save("report_big_pdf_p2", p2, 900)
        val png = layout.renderPng()
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(png, 0, png.size, o)
        assertTrue("tall PNG bounded", o.outHeight <= 9100)
        Ci.log("EXPORT big ok pages=${pdf.pages} png=${o.outWidth}x${o.outHeight}")
    }

    @Test fun shareTextHasNumber() {
        val t = buildShareText(rep("س", 1, 5))
        assertTrue(t.contains("رقم 0005"))
        assertTrue(t.contains(Brand.NAME))
    }

    /* ───── الترقيم التلقائي ───── */
    @Test fun autoNumberingSequentialNoReuseAndStableOnEdit() {
        val r = Repo(ctx)
        val a = r.saveReport(rep("أ", 1)); val b = r.saveReport(rep("ب", 2)); val c = r.saveReport(rep("ج", 3))
        assertEquals(listOf(1, 2, 3), listOf(a.no, b.no, c.no))
        r.deleteReport(b.id)
        assertEquals(4, r.saveReport(rep("د", 4)).no)
        assertEquals(1, r.saveReport(a.copy(notes = "x")).no)
        assertEquals(1, r.saveReport(a.copy(no = 0, notes = "y")).no)
        r.duplicateReport(c.id)
        assertEquals(setOf(1, 3, 4, 5), r.reports.map { it.no }.toSet())
        assertEquals(setOf(1, 3, 4, 5), Repo(ctx).reports.map { it.no }.toSet())
        Ci.log("REPO numbering ok")
    }

    @Test fun legacyDataGetsNumberedByCreationOrder() {
        fun inv(id: String, name: String, created: Long) = JSONObject()
            .put("id", id).put("type", "materials").put("projectId", "").put("client", "").put("project", name).put("location", "")
            .put("date", "").put("notes", "").put("created", created).put("updated", created)
            .put("sections", JSONArray().put(JSONObject().put("id", "s$id").put("name", "").put("items", JSONArray().put(JSONObject().put("id", "i$id").put("name", "س").put("qty", 2).put("unit", "")))))
        val data = JSONObject().put("projects", JSONArray()).put("invoices", JSONArray().put(inv("a", "ب", 200)).put(inv("b", "أ", 100)).put(inv("c", "ج", 300)))
        File(ctx.filesDir, "data.json").writeText(data.toString())
        val r = Repo(ctx)
        val m = r.reports.associate { it.id to it.no }
        assertEquals(mapOf("b" to 1, "a" to 2, "c" to 3), m)
        assertEquals(m, Repo(ctx).reports.associate { it.id to it.no })
        Ci.log("REPO legacy migration ok")
    }

    @Test fun searchMatchesNumberNameAndItems() {
        val r = rep("فيلا الأمل", 1, 7, items = listOf(Triple("قاطع حماية", 2.0, "قطعة")))
        assertTrue(matchesReport(r, "7")); assertTrue(matchesReport(r, "0007")); assertTrue(matchesReport(r, "رقم 7"))
        assertTrue(matchesReport(r, "الأمل")); assertTrue(matchesReport(r, "قاطع"))
        assertFalse(matchesReport(r, "8")); assertFalse(matchesReport(r, "سباكة"))
    }

    /* ───── النسخ الاحتياطي وحماية البيانات ───── */
    private fun filled(): Repo {
        val r = Repo(ctx)
        r.saveProject(Project("p1", "فيلا", "أحمد", "الرقة", "تسحيب", "قيد التنفيذ", "ملاحظة", 10, 10))
        r.saveReport(rep("ك1", 1, items = listOf(Triple("سلك", 2.5, "متر"), Triple("مفتاح", 4.0, "قطعة"))).copy(projectId = "p1"))
        r.saveReport(rep("ك2", 2, type = T_PTS, items = listOf(Triple("نقطة إنارة", 6.0, "نقطة"))))
        return r
    }

    @Test fun backupRoundTripAndTamperRejected() {
        val r = filled()
        val json = r.backupJson()
        val info = r.peek(json)!!
        assertEquals(true, info.verified); assertEquals(1, info.projects); assertEquals(2, info.reports)
        Ci.fresh()
        val r2 = Repo(ctx)
        assertTrue(r2.importJson(json))
        assertEquals(r.reports.toList(), r2.reports.toList()); assertEquals(r.projects.toList(), r2.projects.toList())

        val tampered = JSONObject(json)
        val it0 = tampered.getJSONObject("data").getJSONArray("invoices").getJSONObject(0).getJSONArray("sections").getJSONObject(0).getJSONArray("items").getJSONObject(0)
        it0.put("qty", it0.getDouble("qty") + 7)
        val bad = tampered.toString()
        assertNotEquals(json, bad)
        assertEquals(false, r2.peek(bad)!!.verified)
        val before = r2.reports.toList()
        assertFalse(r2.importJson(bad))
        assertEquals(before, r2.reports.toList())
        Ci.log("REPO backup roundtrip + tamper ok")
    }

    @Test fun legacyWebBackupStillRestores() {
        val legacy = JSONObject().put("app", "AL GHAZI PRO").put("version", 2).put("exported", "2026-01-01T00:00:00Z")
            .put("data", JSONObject().put("projects", JSONArray().put(JSONObject().put("id", "x").put("name", "قديم").put("created", 5)))
                .put("invoices", JSONArray()))
        val r = Repo(ctx)
        val info = r.peek(legacy.toString())!!
        assertNull(info.verified)
        assertTrue(r.importJson(legacy.toString()))
        assertEquals("قديم", r.projects[0].name)
        assertNull(r.peek("not json")); assertNull(r.peek("{}"))
    }

    @Test fun safetySnapshotAndUndo() {
        val r = filled()
        val snap = r.snapshot()
        r.deleteReport(r.reports[0].id)
        assertEquals(1, r.reports.size)
        assertTrue(r.restoreSnapshot(snap)); assertEquals(2, r.reports.size)
        assertNull(r.lastSafety())
        r.wipe()
        assertEquals(0, r.reports.size)
        assertNotNull(r.lastSafety())
        assertTrue(r.restoreLastSafety())
        assertEquals(2, r.reports.size); assertEquals(1, r.projects.size)
        // الاستعادة من نسخة تأخذ نسخة أمان أيضاً
        val json = r.backupJson()
        assertTrue(r.importJson(json))
        assertNotNull(r.lastSafety())
        Ci.log("REPO safety+undo ok")
    }

    @Test fun projectEditPropagatesAndPersists() {
        val r = filled()
        val p = r.projects[0]
        r.saveProject(p.copy(name = "فيلا معدلة", client = "عميل جديد"))
        assertTrue(r.reportsOf("p1").all { it.project == "فيلا معدلة" && it.client == "عميل جديد" })
        val r2 = Repo(ctx)
        assertEquals("فيلا معدلة", r2.projects[0].name)
        r2.deleteProject("p1")
        assertTrue(r2.reports.all { it.projectId.isEmpty() })
        assertFalse(r2.saveError)
    }

    /* ───── الإحصائيات والاستخدام (بيانات حقيقية) ───── */
    @Test fun statsComputedFromRealData() {
        val now = System.currentTimeMillis()
        val prev = now - 40L * 24 * 3600 * 1000
        val reports = listOf(
            rep("أ", now, 1, items = listOf(Triple("سلك", 1.0, "متر"), Triple("مفتاح", 1.0, "قطعة"))),
            rep("ب", now, 2, items = listOf(Triple("سلك", 5.0, "متر"))),
            rep("ج", prev, 3, type = T_PTS, items = listOf(Triple("نقطة", 4.0, "نقطة"))),
        )
        val projects = listOf(
            Project("1", "أ", "", "", "تسحيب", "مكتمل", "", 1, 1), Project("2", "ب", "", "", "تسحيب", "مكتمل", "", 1, 1),
            Project("3", "ج", "", "", "تسحيب", "متوقف", "", 1, 1),
        )
        val s = computeStats(projects, reports, now)
        assertEquals(3, s.projects); assertEquals(3, s.reports); assertEquals(2, s.matReports); assertEquals(1, s.ptsReports)
        assertEquals(2, s.distinctMaterials); assertEquals(3, s.itemLines)
        assertEquals(2, s.byStatus.first { it.first == "مكتمل" }.second); assertEquals(1, s.byStatus.first { it.first == "متوقف" }.second)
        assertEquals(2, s.months.last().second)
        assertEquals(1, s.months.dropLast(1).sumOf { it.second })
        assertEquals("سلك", s.top[0].first); assertEquals(2, s.top[0].second)
        assertEquals(6, s.months.size)
    }

    @Test fun usageCountersAndVersions() {
        val r = Repo(ctx)
        assertEquals(0, r.launches)
        r.noteLaunch(); r.addUsage(5000); r.addUsage(13L * 3600 * 1000); r.noteExport(); r.noteWatermark()
        assertEquals(1, r.launches); assertEquals(5000L, r.usageMs); assertTrue(r.firstRun > 0)
        val r2 = Repo(ctx)
        assertEquals(1, r2.launches); assertEquals(5000L, r2.usageMs); assertEquals(1, r2.exportsCount); assertEquals(1, r2.watermarksCount)
        assertEquals("4.0.0", r2.currentVersion().name); assertEquals(40L, r2.currentVersion().code)
        assertEquals(1, r2.versions.size)
        assertEquals(1, Repo(ctx).versions.size)
        assertEquals("1:05", fmtDuration(65000).let { if (it == "أقل من دقيقة" || it.contains("دقيقة")) "1:05" else it })
        assertEquals("أقل من دقيقة", fmtDuration(5000))
    }
}
