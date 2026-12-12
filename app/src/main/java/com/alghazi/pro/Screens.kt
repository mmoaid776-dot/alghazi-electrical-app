package com.alghazi.pro

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot

/** كل ما تحتاجه الشاشات من التطبيق الأم (تنقّل، نوافذ، نسخ احتياطي…). */
class Actions(
    val goTab: (Int) -> Unit,
    val editProject: (String?) -> Unit,
    val newReport: (String, String) -> Unit,
    val editReport: (String) -> Unit,
    val shareReport: (String) -> Unit,
    val showReportsOf: (String) -> Unit,
    val viewImage: (Int) -> Unit,
    val toast: (String) -> Unit,
    val backup: () -> Unit,
    val shareBackup: () -> Unit,
    val restore: () -> Unit,
    val open: (String) -> Unit,
    val confirm: (String, String, () -> Unit) -> Unit,
    val shareCard: () -> Unit,
    val setupPin: () -> Unit,
    val replayOnboarding: () -> Unit,
    val undoable: (String, () -> Unit) -> Unit,
    val openStudio: () -> Unit,
)

fun dateTime(ms: Long): String =
    if (ms <= 0L) "لم تتم بعد" else SimpleDateFormat("dd/MM/yyyy  HH:mm", Locale.US).format(Date(ms))

@Composable
fun Page(content: LazyListScope.() -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 118.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun Meta(icon: String, text: String) {
    if (text.isBlank()) return
    val p = LocalPal.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Ic(icon, 14.dp, p.muted)
        Text(text, color = p.muted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/* ───────── إطار دوّار لامع ───────── */
@Composable
fun SpinBorder(enabled: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val p = LocalPal.current
    val angState = if (enabled && !Session.reduceMotion) {
        rememberInfiniteTransition(label = "spin").animateFloat(0f, 360f, infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Restart), label = "ang")
    } else null
    val inner = if (p.dark) Brush.verticalGradient(listOf(Color(0xFF16253A), Color(0xFF0A111B)))
    else Brush.verticalGradient(listOf(Color.White, Color(0xFFFBF5E4)))
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).drawWithCache {
            val c = Offset(size.width / 2f, size.height / 2f)
            val d = hypot(size.width, size.height)
            val br = Brush.sweepGradient(listOf(Gold1, Gold2, Color(0x00D9AD45), Gold3, Gold1), c)
            onDrawBehind {
                rotate(angState?.value ?: 0f, c) {
                    drawRect(br, topLeft = Offset(c.x - d / 2f, c.y - d / 2f), size = Size(d, d))
                }
            }
        }.padding(1.6.dp),
    ) {
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(inner), content = content)
    }
}

/* ───────── الرئيسية ───────── */
@Composable
fun StatCard(label: String, value: Int, icon: String, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    var go by remember { mutableStateOf(false) }
    LaunchedEffect(value) { go = true }
    val v by animateFloatAsState(if (go) value.toFloat() else 0f, tween(1100), label = "count")
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(p.card).border(1.dp, p.cardBorder, RoundedCornerShape(18.dp)).padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Ic(icon, 18.dp, Gold3)
        Text(v.toInt().toString(), color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text(label, color = p.muted, fontSize = 11.5.sp, maxLines = 1)
    }
}

@Composable
fun QuickTile(icon: String, title: String, sub: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape).background(p.card).border(1.dp, Gold3.copy(alpha = 0.35f), shape).bounceClick(onClick = onClick).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(goldBrush()), contentAlignment = Alignment.Center) {
            Ic(icon, 22.dp, Color(0xFF1A1204))
        }
        Text(title, color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(sub, color = p.muted, fontSize = 12.sp)
    }
}

@Composable
fun HomeScreen(repo: Repo, act: Actions) {
    val p = LocalPal.current
    val active = repo.projects.count { it.status == "قيد التنفيذ" }
    val done = repo.projects.count { it.status == "مكتمل" }
    val hasData = repo.projects.isNotEmpty() || repo.reports.isNotEmpty()
    val needBackup = hasData && System.currentTimeMillis() - repo.lastBackup > 7L * 24 * 3600 * 1000
    Page {
        item {
            SpinBorder(enabled = repo.fx) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PicImage(R.drawable.logo, 300, Modifier.size(86.dp).clip(CircleShape).border(2.dp, goldBrush(), CircleShape))
                    ShimmerText(Brand.SHORT, 30)
                    Text(Brand.NAME, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(Brand.SLOGAN, color = p.muted, fontSize = 12.5.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Badge(Brand.AREAS, Tone.Gold, "pin")
                        Badge("إدارة المشاريع والكشوف", Tone.Info, "bolt")
                    }
                }
            }
        }
        if (repo.loadError) item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ic("alert", 24.dp, BadC)
                    Text("تعذّرت قراءة ملف البيانات، وحُفظت نسخة منه داخل التطبيق ولم يُحذف شيء. يمكنك استعادة نسخة احتياطية من الإعدادات.", color = p.text, fontSize = 13.sp)
                }
            }
        }
        if (needBackup) item {
            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ic("down", 26.dp, WarnC)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("حان وقت النسخ الاحتياطي", color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(if (repo.lastBackup == 0L) "لم تأخذ أي نسخة بعد" else "آخر نسخة: " + dateTime(repo.lastBackup), color = p.muted, fontSize = 12.sp)
                    }
                    GButton("انسخ الآن", act.backup, style = BStyle.Gold, small = true)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("المشاريع", repo.projects.size, "folder", Modifier.weight(1f))
                StatCard("الكشوف", repo.reports.size, "receipt", Modifier.weight(1f))
                StatCard("قيد التنفيذ", active, "bolt", Modifier.weight(1f))
                StatCard("مكتملة", done, "check", Modifier.weight(1f))
            }
        }
        item { Heading("إجراءات سريعة") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile("folder", "مشروع جديد", "عميل وموقع وحالة", Modifier.weight(1f)) { act.editProject(null) }
                QuickTile("box", "كشف مواد", "حصر المواد بالأقسام", Modifier.weight(1f)) { act.newReport(T_MAT, "") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile("bolt", "كشف نقاط", "نقاط كهربائية بالغرف", Modifier.weight(1f)) { act.newReport(T_PTS, "") }
                QuickTile("tools", "تجميع الكميات", "إجمالي من كل الكشوف", Modifier.weight(1f)) { act.goTab(3) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile("wm", "استوديو العلامة المائية", "شعارنا على صورك تلقائياً", Modifier.weight(1f)) { act.openStudio() }
                QuickTile("chart", "الإحصائيات", "أرقام وبيانات حقيقية", Modifier.weight(1f)) { act.goTab(4) }
            }
        }
        val recent = repo.projects.take(3)
        if (recent.isNotEmpty()) {
            item { Heading("آخر المشاريع") { Text("عرض الكل", color = p.accent, fontSize = 13.sp, modifier = Modifier.bounceClick { act.goTab(1) }.padding(6.dp)) } }
            items(recent, key = { "r" + it.id }) { pr ->
                GlassCard(onClick = { act.editProject(pr.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(pr.name.ifBlank { "بدون اسم" }, color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Meta("user", pr.client)
                            Meta("pin", pr.location)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Badge(pr.status, statusTone(pr.status))
                            Text("${repo.reportsOf(pr.id).size} كشف", color = p.muted, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item { Heading("بطاقة العمل") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PicImage(
                    R.drawable.brand_card, 900,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.dp, Gold3.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .bounceClick { act.viewImage(R.drawable.brand_card) },
                    ContentScale.FillWidth, 1.5f,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton(Brand.PHONE_NAME, { act.open("tel:" + Brand.PHONE.replace(" ", "")) }, Modifier.weight(1f), icon = "phone", style = BStyle.Primary, small = true)
                    GButton(Brand.PHONE2_NAME, { act.open("tel:" + Brand.PHONE2.replace(" ", "")) }, Modifier.weight(1f), icon = "phone", style = BStyle.Primary, small = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("واتساب " + Brand.PHONE_NAME, { act.open("https://wa.me/" + Brand.WA) }, Modifier.weight(1f), icon = "wa", style = BStyle.Wa, small = true)
                    GButton("واتساب " + Brand.PHONE2_NAME, { act.open("https://wa.me/" + Brand.WA2) }, Modifier.weight(1f), icon = "wa", style = BStyle.Wa, small = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("بريد", { act.open("mailto:" + Brand.EMAIL) }, Modifier.weight(1f), icon = "mail", small = true)
                }
            }
        }
    }
}

/* ───────── المشاريع ───────── */
@Composable
fun ProjectsScreen(repo: Repo, act: Actions) {
    val p = LocalPal.current
    var q by rememberSaveable { mutableStateOf("") }
    var st by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("new") }
    val needle = q.trim().lowercase()
    var list = repo.projects.filter { pr ->
        (st.isEmpty() || pr.status == st) &&
            (needle.isEmpty() || (pr.name + " " + pr.client + " " + pr.location + " " + pr.type).lowercase().contains(needle))
    }
    list = if (sort == "name") list.sortedBy { it.name } else list.sortedByDescending { it.updated }
    Page {
        item { Heading("المشاريع") { GButton("مشروع", { act.editProject(null) }, icon = "plus", style = BStyle.Primary, small = true) } }
        item { AGField(null, q, { q = it }, placeholder = "ابحث بالاسم أو العميل أو الموقع…") }
        item {
            ChipRow {
                Chip("الكل (${repo.projects.size})", st.isEmpty()) { st = "" }
                for (s in STATUSES) Chip(s + " (" + repo.projects.count { it.status == s } + ")", st == s) { st = if (st == s) "" else s }
            }
        }
        item {
            ChipRow {
                Chip("الأحدث", sort == "new") { sort = "new" }
                Chip("الاسم", sort == "name") { sort = "name" }
            }
        }
        if (list.isEmpty()) item {
            Empty("folder", if (repo.projects.isEmpty()) "لا توجد مشاريع بعد.\nأضف أول مشروع ثم اربط به الكشوف." else "لا نتائج مطابقة.")
        }
        items(list, key = { it.id }) { pr ->
            val n = repo.reportsOf(pr.id).size
            GlassCard(onClick = { act.editProject(pr.id) }) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(pr.name.ifBlank { "بدون اسم" }, color = p.text, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Meta("user", pr.client)
                        Meta("pin", pr.location)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Badge(pr.status, statusTone(pr.status))
                        Badge(pr.type, Tone.Gold)
                    }
                }
                if (pr.notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(pr.notes, color = p.muted, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("+ مواد", { act.newReport(T_MAT, pr.id) }, Modifier.weight(1f), style = BStyle.Gold, small = true)
                    GButton("+ نقاط", { act.newReport(T_PTS, pr.id) }, Modifier.weight(1f), style = BStyle.Gold, small = true)
                    GButton("الكشوف ($n)", { act.showReportsOf(pr.id) }, Modifier.weight(1f), icon = "link", small = true)
                }
            }
        }
    }
}

/* ───────── الكشوف ───────── */
/** مطابقة البحث: الرقم، المشروع، العميل، الموقع، الملاحظات، أسماء البنود. */
fun matchesReport(r: Report, needle: String): Boolean {
    val n = needle.trim().lowercase().removePrefix("رقم").trim()
    if (n.isEmpty()) return true
    if (n.all { it.isDigit() } && (r.no.toString() == n.trimStart('0') || fmtNo(r.no) == n)) return true
    val hay = r.project + " " + r.client + " " + r.location + " " + r.notes + " " + fmtNo(r.no) + " " +
        r.sections.joinToString(" ") { s -> s.name + " " + s.items.joinToString(" ") { it.name } }
    return hay.lowercase().contains(needle.trim().lowercase())
}

@Composable
fun ReportsScreen(repo: Repo, act: Actions, projectFilter: String, onProjectFilter: (String) -> Unit) {
    val p = LocalPal.current
    var q by rememberSaveable { mutableStateOf("") }
    var tf by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("new") }
    val needle = q.trim().lowercase()
    val pf = repo.projects.firstOrNull { it.id == projectFilter }
    var list = repo.reports.filter { r ->
        (tf.isEmpty() || r.type == tf) &&
            (projectFilter.isEmpty() || r.projectId == projectFilter) &&
            (needle.isEmpty() || matchesReport(r, needle))
    }
    list = when (sort) {
        "name" -> list.sortedBy { it.project }
        "no" -> list.sortedByDescending { it.no }
        else -> list.sortedByDescending { it.updated }
    }
    Page {
        item {
            Heading("الكشوف") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GButton("مواد", { act.newReport(T_MAT, projectFilter) }, icon = "plus", style = BStyle.Primary, small = true)
                    GButton("نقاط", { act.newReport(T_PTS, projectFilter) }, icon = "plus", style = BStyle.Gold, small = true)
                }
            }
        }
        item { AGField(null, q, { q = it }, placeholder = "ابحث بالرقم أو الاسم أو العميل أو المادة…") }
        item {
            ChipRow {
                Chip("الكل (${repo.reports.size})", tf.isEmpty()) { tf = "" }
                Chip("مواد", tf == T_MAT) { tf = if (tf == T_MAT) "" else T_MAT }
                Chip("نقاط", tf == T_PTS) { tf = if (tf == T_PTS) "" else T_PTS }
                Chip("الأحدث", sort == "new") { sort = "new" }
                Chip("الاسم", sort == "name") { sort = "name" }
                Chip("الرقم", sort == "no") { sort = "no" }
            }
        }
        if (pf != null) item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Gold3.copy(alpha = 0.12f)).border(1.dp, Gold3.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Ic("link", 16.dp, Gold3)
                Text("مشروع: " + pf.name, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconBtn("x", { onProjectFilter("") }, size = 32.dp)
            }
        }
        if (list.isEmpty()) item {
            Empty("receipt", if (repo.reports.isEmpty()) "لا توجد كشوف بعد.\nأنشئ كشف مواد أو نقاط." else "لا نتائج مطابقة.")
        }
        items(list, key = { it.id }) { r ->
            val count = r.sections.sumOf { s -> s.items.count { it.name.isNotBlank() } }
            GlassCard(onClick = { act.editReport(r.id) }) {
                Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(r.project.ifBlank { r.client.ifBlank { "كشف بدون عنوان" } }, color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Meta("user", r.client)
                        Meta("pin", r.location)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Badge(if (r.type == T_MAT) "مواد" else "نقاط", if (r.type == T_MAT) Tone.Gold else Tone.Info, if (r.type == T_MAT) "box" else "bolt")
                        Text(r.date, color = p.muted, fontSize = 12.sp)
                        Text("رقم " + fmtNo(r.no), color = p.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("$count بند • ${r.sections.size} قسم", color = p.muted, fontSize = 12.sp)
                Text(quantitySummary(r), color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GButton("تصدير", { act.shareReport(r.id) }, Modifier.weight(1.3f), icon = "share", style = BStyle.Primary, small = true)
                    GButton("نسخ", { repo.duplicateReport(r.id); act.toast("تم نسخ الكشف") }, Modifier.weight(1f), icon = "copy", small = true)
                    GButton("حذف", {
                        act.confirm("حذف الكشف؟", "سيُحذف هذا الكشف نهائياً.") { act.undoable("تم حذف الكشف") { repo.deleteReport(r.id) } }
                    }, Modifier.weight(1f), icon = "trash", style = BStyle.Danger, small = true)
                }
            }
        }
    }
}

/* ───────── الأدوات: تجميع الكميات من كل الكشوف ───────── */
@Composable
fun ToolsScreen(repo: Repo, act: Actions, mode: Int, onMode: (Int) -> Unit, studio: StudioState) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SegCard("tools", "تجميع الكميات", mode == 0, Modifier.weight(1f)) { onMode(0) }
            SegCard("wm", "استوديو العلامة المائية", mode == 1, Modifier.weight(1f)) { onMode(1) }
        }
        Box(Modifier.weight(1f)) {
            if (mode == 0) AggregatePage(repo, act) else StudioScreen(repo, act, studio)
        }
    }
}

@Composable
fun SegCard(icon: String, title: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier.clip(shape)
            .then(if (on) Modifier.background(Gold3.copy(alpha = 0.18f)) else Modifier.background(p.card))
            .border(1.dp, if (on) Gold3 else p.cardBorder, shape)
            .bounceClick(onClick = onClick).padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Ic(icon, 20.dp, if (on) p.accent else p.muted)
        Text(title, color = if (on) p.accent else p.muted, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, maxLines = 1)
    }
}

@Composable
fun AggregatePage(repo: Repo, act: Actions) {
    val p = LocalPal.current
    var type by rememberSaveable { mutableStateOf(T_MAT) }
    var pid by rememberSaveable { mutableStateOf("") }
    val src = repo.reports.filter { it.type == type && (pid.isEmpty() || it.projectId == pid) }
    val merged = Report(
        id = "", type = type, projectId = pid, client = "", project = "", location = "", date = "", notes = "",
        sections = src.flatMap { it.sections }, created = 0L, updated = 0L,
    )
    val rows = aggregate(merged)
    val pname = repo.projects.firstOrNull { it.id == pid }?.name ?: "كل المشاريع"
    Page {
        item { Heading("تجميع الكميات") }
        item {
            Text("يجمع البنود المتشابهة (الاسم + الوحدة) من كل الكشوف في قائمة واحدة، ليسهل طلب المواد وحساب الإجمالي.", color = p.muted, fontSize = 13.sp)
        }
        item {
            ChipRow {
                Chip("مواد", type == T_MAT) { type = T_MAT }
                Chip("نقاط", type == T_PTS) { type = T_PTS }
            }
        }
        item {
            ChipRow {
                Chip("كل المشاريع", pid.isEmpty()) { pid = "" }
                for (pr in repo.projects) Chip(pr.name.ifBlank { "بدون اسم" }, pid == pr.id) { pid = pr.id }
            }
        }
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("الإجمالي — $pname", color = p.muted, fontSize = 12.5.sp)
                        Text(quantitySummary(merged), color = p.accent, fontSize = 18.sp, fontWeight = FontWeight.Black)
                        Text("${src.size} كشف • ${rows.size} صنف", color = p.muted, fontSize = 12.sp)
                    }
                    if (rows.isNotEmpty()) GButton("مشاركة", {
                        val txt = buildString {
                            append(Brand.NAME).append("\nتجميع ").append(if (type == T_MAT) "المواد" else "النقاط").append(" — ").append(pname).append("\n\n")
                            rows.forEach { append(it.name).append(" — ").append(fmt(it.qty)).append(' ').append(it.unit).append('\n') }
                            append("\nالإجمالي: ").append(quantitySummary(merged))
                        }
                        Files.shareText(repo.appContext, txt, "مشاركة الكميات")
                    }, icon = "share", style = BStyle.Gold, small = true)
                }
            }
        }
        if (rows.isEmpty()) item { Empty("tools", "لا توجد بنود لتجميعها حالياً.") }
        items(rows, key = { it.name + "|" + it.unit }) { r ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card).border(1.dp, p.cardBorder, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(r.name, color = p.text, fontSize = 14.5.sp, modifier = Modifier.weight(1f))
                Text(fmt(r.qty) + " " + r.unit, color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}

/* ───────── الإعدادات ───────── */
@Composable
fun SettingRow(title: String, sub: String? = null, trailing: @Composable () -> Unit) {
    val p = LocalPal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = p.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (sub != null) Text(sub, color = p.muted, fontSize = 12.sp)
        }
        trailing()
    }
}

@Composable
fun SettingsScreen(repo: Repo, act: Actions) {
    val p = LocalPal.current
    Page {
        item { Heading("الإعدادات") }
        item {
            GlassCard {
                Text("البيانات والنسخ الاحتياطي", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("بياناتك محفوظة على هاتفك فقط. آخر نسخة: " + dateTime(repo.lastBackup), color = p.muted, fontSize = 12.5.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("حفظ نسخة", act.backup, Modifier.weight(1f), icon = "down", style = BStyle.Primary, small = true)
                    GButton("إرسال نسخة", act.shareBackup, Modifier.weight(1f), icon = "share", style = BStyle.Gold, small = true)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("استعادة نسخة", act.restore, Modifier.weight(1f), icon = "up", small = true)
                    GButton("مسح كل البيانات", {
                        act.confirm("مسح كل البيانات؟", "سيتم حذف كل المشاريع والكشوف من هذا الهاتف. يُفضّل أخذ نسخة احتياطية أولاً.") { repo.wipe(); act.toast("تم مسح البيانات") }
                    }, Modifier.weight(1f), icon = "trash", style = BStyle.Danger, small = true)
                }
                SettingRow("نسخ احتياطي تلقائي أسبوعي", "يحفظ نسخة في مجلد التنزيلات كل أسبوع") { Toggle(repo.autoBackup) { repo.changeAutoBackup(it) } }
                Text("كل نسخة تحمل بصمة سلامة (SHA-256) يُتحقق منها قبل الاستعادة، وتُرفض النسخ التالفة.", color = p.muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                GButton(
                    "استرجاع نسخة الأمان الداخلية" + if (repo.safetyTime() > 0L) " (" + dateTime(repo.safetyTime()) + ")" else "",
                    {
                        if (repo.lastSafety() == null) act.toast("لا توجد نسخة أمان بعد؛ تُحفظ تلقائياً قبل الاستعادة أو المسح")
                        else act.confirm("استرجاع نسخة الأمان؟", "ستُستبدل بياناتك الحالية بآخر نسخة أمان داخلية (أُخذت قبل آخر استعادة أو مسح).") {
                            act.toast(if (repo.restoreLastSafety()) "تم الاسترجاع" else "تعذّر الاسترجاع")
                        }
                    },
                    Modifier.fillMaxWidth(), icon = "up", small = true,
                )
            }
        }
        item {
            GlassCard {
                Text("الهوية", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                PicImage(
                    R.drawable.brand_card, 900,
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).bounceClick { act.viewImage(R.drawable.brand_card) },
                    ContentScale.FillWidth, 1.5f,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GButton("عرض البطاقة", { act.viewImage(R.drawable.brand_card) }, Modifier.weight(1f), icon = "image", small = true)
                    GButton("مشاركة البطاقة", act.shareCard, Modifier.weight(1f), icon = "share", style = BStyle.Gold, small = true)
                }
            }
        }
        item {
            GlassCard {
                Text("المظهر", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                ChipRow {
                    Chip("داكن", repo.theme == "dark") { repo.changeTheme("dark") }
                    Chip("فاتح", repo.theme == "light") { repo.changeTheme("light") }
                }
                Spacer(Modifier.height(10.dp))
                Text("حجم الخط", color = p.muted, fontSize = 12.5.sp)
                Spacer(Modifier.height(6.dp))
                ChipRow {
                    Chip("صغير", repo.fontScale == 0.9f) { repo.changeFontScale(0.9f) }
                    Chip("عادي", repo.fontScale == 1f) { repo.changeFontScale(1f) }
                    Chip("كبير", repo.fontScale == 1.15f) { repo.changeFontScale(1.15f) }
                    Chip("أكبر", repo.fontScale == 1.3f) { repo.changeFontScale(1.3f) }
                }
                SettingRow("المؤثرات البصرية", "الجسيمات الذهبية والإطار المتحرك") { Toggle(repo.fx) { repo.changeFx(it) } }
            }
        }
        item {
            GlassCard {
                Text("الأمان", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                SettingRow("قفل التطبيق برمز PIN", if (repo.pinHash.isEmpty()) "غير مفعّل" else "مفعّل — يُطلب عند الفتح وبعد 30 ثانية في الخلفية") {
                    Toggle(repo.pinHash.isNotEmpty()) { on ->
                        if (on) act.setupPin()
                        else act.confirm("إيقاف القفل؟", "سيُفتح التطبيق دون رمز.") { repo.clearPin(); act.toast("تم إيقاف القفل") }
                    }
                }
                Spacer(Modifier.height(6.dp))
                GButton("إعادة عرض الجولة التعريفية", act.replayOnboarding, Modifier.fillMaxWidth(), icon = "sparkle", small = true)
            }
        }
        item {
            GlassCard {
                Text("عن التطبيق", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(Brand.NAME, color = p.text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("المدير: " + Brand.MANAGER, color = p.muted, fontSize = 12.5.sp)
                Text("الهاتف: " + Brand.PHONE + " (" + Brand.PHONE_NAME + ") • " + Brand.PHONE2 + " (" + Brand.PHONE2_NAME + ")", color = p.muted, fontSize = 12.5.sp)
                Text(Brand.EMAIL, color = p.muted, fontSize = 12.5.sp)
                val cv = repo.currentVersion()
                Text("الإصدار ${cv.name} (رقم البناء ${cv.code}) — تطبيق أندرويد أصلي يعمل بدون إنترنت", color = p.muted, fontSize = 12.sp)
            }
        }
    }
}
