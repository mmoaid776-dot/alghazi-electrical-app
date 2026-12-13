package com.alghazi.pro

import android.content.Context
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UiFlowTest {
    @get:Rule val rule = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before fun setup() {
        Ci.fresh()
        Ci.ctx.getSharedPreferences("alghazi_pro", Context.MODE_PRIVATE).edit().putBoolean("onb", true).putBoolean("fx", false).commit()
        Session.splashShown = true; Session.reduceMotion = true; Session.counted = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After fun tearDown() { scenario?.close() }

    private fun shot(name: String) {
        rule.waitForIdle()
        Thread.sleep(1300)
        rule.waitForIdle()
        Ci.save("ui_$name", rule.onRoot().captureToImage().asAndroidBitmap(), 720)
    }

    private fun tab(i: Int) {
        rule.waitUntil(20000) { rule.onAllNodesWithTag("nav_$i").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithTag("nav_$i").performClick(); rule.waitForIdle()
    }

    /** ينتقل إلى تبويب ويعيد المحاولة إن كانت شاشة البداية ما زالت تغطي الواجهة. */
    private fun goTab(i: Int, marker: String) {
        repeat(6) {
            tab(i)
            try { rule.waitUntil(4000) { rule.onAllNodesWithText(marker, substring = true).fetchSemanticsNodes().isNotEmpty() }; return } catch (_: Throwable) {}
        }
        waitText(marker)
    }

    private fun scrollToText(t: String) {
        try { rule.onAllNodes(hasScrollAction()).onLast().performScrollToNode(hasText(t, substring = true)) } catch (_: Throwable) {}
    }

    private fun waitText(t: String, timeout: Long = 20000) {
        try {
            rule.waitUntil(timeout) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            Ci.log("TIMEOUT waiting for: $t")
            try { Ci.log(rule.onRoot().printToString(80)) } catch (_: Throwable) {}
            var tree = ""
            try { tree = rule.onRoot().printToString(60) } catch (_: Throwable) {}
            throw AssertionError("TIMEOUT waiting for [$t]\n" + tree.take(6000), e)
        }
    }

    private fun waitGone(t: String, timeout: Long = 30000) {
        rule.waitUntil(timeout) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun fullFlow() {
        // الرئيسية
        waitText("المركز التقني")
        shot("01_home")

        // مشروع جديد
        goTab(1, "ابحث بالاسم أو العميل أو الموقع")
        rule.onNodeWithText("مشروع").performClick()
        waitText("مشروع جديد")
        run {
            val n = rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size
            rule.onAllNodes(hasSetTextAction())[n - 4].performTextInput("فيلا الاختبار")
        }
        shot("02_project_sheet")
        rule.onAllNodesWithText("حفظ").onFirst().performClick()
        waitText("تم حفظ المشروع")
        waitText("فيلا الاختبار")
        shot("03_projects")

        // كشف مواد جديد
        goTab(2, "ابحث بالرقم")
        rule.onAllNodesWithText("مواد").onFirst().performClick()
        waitText("كشف جديد")
        waitText("رقم 0001")
        val nameF = hasSetTextAction() and hasText("اسم المادة")
        val qtyF = hasSetTextAction() and hasText("0")
        try { rule.onAllNodes(hasScrollAction()).onLast().performScrollToNode(nameF) } catch (_: Throwable) {}
        rule.waitUntil(10000) { rule.onAllNodes(nameF).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodes(nameF).onFirst().performTextInput("مفتاح مزدوج")
        rule.onAllNodes(qtyF).onFirst().performTextInput("12")
        shot("04_editor")
        rule.onNodeWithText("معاينة الكشف قبل الحفظ").performClick()
        waitText("معاينة الكشف — رقم 0001")
        waitGone("جارٍ تجهيز المعاينة")
        shot("05_preview")
        rule.onAllNodesWithText("حفظ").onLast().performClick()
        waitText("تم حفظ الكشف")
        waitText("رقم 0001")
        shot("06_reports")

        // بحث بالرقم
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("1")
        rule.waitForIdle()
        waitText("رقم 0001")
        waitText("12 قطعة")
        // ملاحظة: الكشف أُنشئ بلا مشروع مرتبط فقد يكون العنوان "كشف بدون عنوان"

        // الإحصائيات
        tab(4)
        waitText("الكشوف (الفواتير)")
        shot("07_stats")

        // الأدوات واستوديو العلامة المائية
        tab(3)
        rule.onAllNodesWithText("استوديو العلامة المائية").onFirst().performClick()
        waitText("من المعرض")
        waitText("الكاميرا")
        shot("08_studio")

        // الإعدادات + حفظ نسخة احتياطية فعلية في التنزيلات + المظهر الفاتح
        tab(5)
        waitText("البيانات والنسخ الاحتياطي")
        scrollToText("حفظ نسخة")
        rule.onNodeWithText("حفظ نسخة").performClick()
        waitText("تم حفظ النسخة في مجلد التنزيلات")
        shot("09_settings")
        scrollToText("فاتح")
        rule.onNodeWithText("فاتح").performClick()
        tab(0)
        shot("10_home_light")
        tab(4)
        shot("11_stats_light")

        // البيانات حُفظت فعلاً
        val repo = Repo(Ci.ctx)
        assertEquals(1, repo.projects.size); assertEquals(1, repo.reports.size); assertEquals(1, repo.reports[0].no)
        assertEquals("مفتاح مزدوج", repo.reports[0].sections[0].items[0].name)
        assertEquals(12.0, repo.reports[0].sections[0].items[0].qty, 0.0)
        Ci.log("UI full flow ok")
    }
}
