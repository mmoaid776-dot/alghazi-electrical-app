package com.alghazi.pro

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private val MONTHS = listOf(
    "كانون الثاني", "شباط", "آذار", "نيسان", "أيار", "حزيران",
    "تموز", "آب", "أيلول", "تشرين الأول", "تشرين الثاني", "كانون الأول",
)

/** كل أرقام الإحصائيات تُحسب من بيانات التطبيق الفعلية فقط. */
class StatsData(
    val projects: Int,
    val byStatus: List<Pair<String, Int>>,
    val reports: Int,
    val matReports: Int,
    val ptsReports: Int,
    val distinctMaterials: Int,
    val itemLines: Int,
    val months: List<Pair<String, Int>>,
    val top: List<Pair<String, Int>>,
)

fun computeStats(projects: List<Project>, reports: List<Report>, now: Long = System.currentTimeMillis()): StatsData {
    val byStatus = STATUSES.map { s -> s to projects.count { it.status == s } }
    val mats = reports.filter { it.type == T_MAT }
    val pts = reports.filter { it.type == T_PTS }
    val names = HashSet<String>()
    val freq = HashMap<String, Pair<String, Int>>()
    var lines = 0
    for (r in mats) {
        val seen = HashSet<String>()
        for (s in r.sections) for (i in s.items) {
            val n = i.name.trim()
            if (n.isEmpty()) continue
            lines++
            val k = n.lowercase()
            names.add(k)
            if (seen.add(k)) freq[k] = (freq[k]?.first ?: n) to ((freq[k]?.second ?: 0) + 1)
        }
    }
    val months = ArrayList<Pair<String, Int>>()
    for (back in 5 downTo 0) {
        val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.DAY_OF_MONTH, 1); add(Calendar.MONTH, -back) }
        val y = c.get(Calendar.YEAR); val m = c.get(Calendar.MONTH)
        val n = reports.count {
            val rc = Calendar.getInstance().apply { timeInMillis = it.created }
            rc.get(Calendar.YEAR) == y && rc.get(Calendar.MONTH) == m
        }
        months.add(MONTHS[m] to n)
    }
    val top = freq.values.sortedByDescending { it.second }.take(5)
    return StatsData(projects.size, byStatus, reports.size, mats.size, pts.size, names.size, lines, months, top)
}

fun fmtDuration(ms: Long): String {
    val m = ms / 60_000L
    return when {
        ms < 60_000L -> "أقل من دقيقة"
        m < 60 -> "$m دقيقة"
        else -> "${m / 60} ساعة و ${m % 60} دقيقة"
    }
}

private val STATUS_COLORS = listOf(Color(0xFF9AA7B8), InfoC, OkC, WarnC)

@Composable
private fun Card2(title: String, content: @Composable () -> Unit) {
    val p = LocalPal.current
    GlassCard {
        Text(title, color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun anim(target: Float): Float {
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(target) { go = true }
    val v by animateFloatAsState(if (go) target else 0f, tween(900), label = "stat")
    return v
}

@Composable
private fun MonthBars(months: List<Pair<String, Int>>) {
    val p = LocalPal.current
    val max = (months.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
        for ((label, n) in months) {
            val f = anim(n.toFloat() / max)
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text(n.toString(), color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(3.dp))
                Box(
                    Modifier.fillMaxWidth(0.62f).height((92.dp * f).coerceAtLeast(3.dp)).clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                        .then(if (n == 0) Modifier.background(p.cardBorder) else Modifier.background(goldBrush())),
                )
                Spacer(Modifier.height(6.dp))
                Text(label, color = p.muted, fontSize = 9.5.sp, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 11.sp)
            }
        }
    }
}

@Composable
private fun Donut(parts: List<Pair<String, Int>>) {
    val p = LocalPal.current
    val total = parts.sumOf { it.second }
    val prog = anim(1f)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            val track = p.cardBorder
            Canvas(Modifier.size(120.dp)) {
                val sw = 22.dp.toPx()
                val tl = Offset(sw / 2, sw / 2)
                val sz = Size(size.width - sw, size.height - sw)
                drawArc(track, 0f, 360f, false, tl, sz, style = Stroke(sw))
                if (total > 0) {
                    var start = -90f
                    parts.forEachIndexed { i, (_, n) ->
                        if (n > 0) {
                            val sweep = 360f * n / total * prog
                            drawArc(STATUS_COLORS[i % STATUS_COLORS.size], start, (sweep - 2f).coerceAtLeast(0.5f), false, tl, sz, style = Stroke(sw, cap = StrokeCap.Butt))
                            start += 360f * n / total * prog
                        }
                    }
                }
            }
            Text(total.toString(), color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Black)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            parts.forEachIndexed { i, (name, n) ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(STATUS_COLORS[i % STATUS_COLORS.size]))
                    Text(name, color = p.text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(n.toString(), color = p.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun HBars(rows: List<Pair<String, Int>>) {
    val p = LocalPal.current
    val max = (rows.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((name, n) in rows) {
            val f = anim(n.toFloat() / max)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(name, color = p.text, fontSize = 13.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$n كشف", color = p.muted, fontSize = 12.sp)
                }
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(p.cardBorder)) {
                    Box(Modifier.fillMaxWidth(f.coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(goldHBrush()))
                }
            }
        }
    }
}

@Composable
private fun KV(k: String, v: String) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(k, color = p.muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(v, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun StatsScreen(repo: Repo, act: Actions) {
    val p = LocalPal.current
    val s = computeStats(repo.projects.toList(), repo.reports.toList())
    val cur = repo.currentVersion()
    Page {
        item { Heading("الإحصائيات") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("المشاريع", s.projects, "folder", Modifier.weight(1f))
                StatCard("الكشوف (الفواتير)", s.reports, "receipt", Modifier.weight(1f))
                StatCard("أصناف المواد", s.distinctMaterials, "box", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("مرات الاستخدام", repo.launches, "bolt", Modifier.weight(1f))
                StatCard("عمليات التصدير", repo.exportsCount, "share", Modifier.weight(1f))
                StatCard("صور بعلامة مائية", repo.watermarksCount, "wm", Modifier.weight(1f))
            }
        }
        item {
            Card2("الكشوف المنشأة (آخر 6 أشهر)") {
                if (s.reports == 0) Empty("chart", "لا توجد كشوف بعد، ستظهر الرسوم عند إنشاء أول كشف.")
                else MonthBars(s.months)
            }
        }
        item {
            Card2("المشاريع حسب الحالة") {
                if (s.projects == 0) Empty("folder", "لا توجد مشاريع بعد.") else Donut(s.byStatus)
            }
        }
        item {
            Card2("أنواع الكشوف") {
                KV("كشوف المواد", s.matReports.toString())
                KV("كشوف النقاط", s.ptsReports.toString())
                KV("إجمالي بنود المواد المسجّلة", s.itemLines.toString())
            }
        }
        if (s.top.isNotEmpty()) item { Card2("أكثر المواد تكراراً في الكشوف") { HBars(s.top) } }
        item {
            Card2("استخدام التطبيق") {
                KV("مدة الاستخدام الإجمالية", fmtDuration(repo.usageMs))
                KV("أول تشغيل", if (repo.firstRun == 0L) "—" else dateTime(repo.firstRun))
                KV("عدد مرات الفتح", repo.launches.toString())
                Text("تُحسب من استخدامك الفعلي على هذا الهاتف فقط.", color = p.muted, fontSize = 11.5.sp)
            }
        }
        item {
            Card2("الإصدارات") {
                KV("الإصدار الحالي", cur.name + " (رقم البناء " + cur.code + ")")
                KV("تاريخ آخر تثبيت/تحديث", dateTime(repo.installedAt()))
                KV("عدد الإصدارات التي عملت على هذا الجهاز", repo.versions.size.toString())
                for (v in repo.versions.reversed()) Text("• " + v.name + " (" + v.code + ") — أول ظهور " + dateTime(v.at), color = p.muted, fontSize = 12.sp)
                KV("حالة الإصدار الأخير", "مثبّت ويعمل")
            }
        }
        item {
            Card2("حالة التطبيق") {
                KV("ملف البيانات", if (repo.loadError) "تعذّرت قراءته (حُفظت نسخة منه)" else "سليم")
                KV("آخر عملية حفظ", if (repo.saveError) "فشلت (تحقق من المساحة)" else "ناجحة")
                KV("إغلاقات غير متوقعة", repo.crashes.toString())
                KV("آخر نسخة احتياطية", dateTime(repo.lastBackup))
                KV("نسخة الأمان الداخلية", if (repo.safetyTime() == 0L) "لا توجد بعد" else dateTime(repo.safetyTime()))
                KV("عدد التقييمات", "غير متاح")
                Text("التطبيق غير منشور على متجر Google Play بعد، فلا توجد بيانات تقييم موثوقة. لن تُعرض أرقام تقديرية.", color = p.muted, fontSize = 11.5.sp)
            }
        }
    }
}
