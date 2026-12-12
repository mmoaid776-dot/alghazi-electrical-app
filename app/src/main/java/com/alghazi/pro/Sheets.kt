package com.alghazi.pro

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/* ═════════════════ نافذة المشروع ═════════════════ */
@Composable
fun ProjectSheet(repo: Repo, id: String?, onClose: () -> Unit, act: Actions) {
    val p = LocalPal.current
    val ex = remember { repo.projects.firstOrNull { it.id == id } }
    var name by remember { mutableStateOf(ex?.name ?: "") }
    var client by remember { mutableStateOf(ex?.client ?: "") }
    var location by remember { mutableStateOf(ex?.location ?: "") }
    var type by remember { mutableStateOf(ex?.type ?: WORK_TYPES[0]) }
    var status by remember { mutableStateOf(ex?.status ?: "قيد التنفيذ") }
    var notes by remember { mutableStateOf(ex?.notes ?: "") }

    fun save() {
        if (name.isBlank()) { act.toast("اكتب اسم المشروع"); return }
        val now = System.currentTimeMillis()
        val ok = repo.saveProject(
            Project(
                id = ex?.id ?: newId(), name = name.trim(), client = client.trim(), location = location.trim(),
                type = type, status = status, notes = notes.trim(), created = ex?.created ?: now, updated = now,
            ),
        )
        if (!ok) { act.toast("تعذّر الحفظ على الهاتف، تحقق من المساحة المتاحة"); return }
        act.toast("تم حفظ المشروع")
        onClose()
    }

    Sheet(onClose) {
        SheetTitle(if (ex == null) "مشروع جديد" else "تعديل المشروع", onClose)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            AGField("اسم المشروع *", name, { name = it }, placeholder = "مثال: فيلا أبو أحمد")
            AGField("العميل", client, { client = it }, placeholder = "اسم صاحب المشروع")
            AGField("الموقع", location, { location = it }, placeholder = "الحي / الشارع")
            Column {
                Text("نوع العمل", color = p.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                ChipRow { for (t in WORK_TYPES) Chip(t, type == t) { type = t } }
            }
            Column {
                Text("الحالة", color = p.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                ChipRow { for (s in STATUSES) Chip(s, status == s) { status = s } }
            }
            AGField("ملاحظات", notes, { notes = it }, singleLine = false, minLines = 3)
            if (ex != null) {
                val n = repo.reportsOf(ex.id).size
                GlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Ic("link", 20.dp, Gold3)
                        Text("الكشوف المرتبطة: $n", color = p.text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        GButton("عرضها", { act.showReportsOf(ex.id); onClose() }, small = true)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GButton("حفظ", { save() }, Modifier.weight(1f), icon = "check", style = BStyle.Primary)
            if (ex != null) GButton("حذف", {
                act.confirm("حذف المشروع؟", "سيُحذف المشروع وتبقى كشوفه غير مرتبطة به.") { act.undoable("تم حذف المشروع") { repo.deleteProject(ex.id) }; onClose() }
            }, icon = "trash", style = BStyle.Danger)
        }
    }
}

/* ═════════════════ محرّر الكشف ═════════════════ */
class EItem(val id: String, name: String, qty: String, unit: String) {
    var name by mutableStateOf(name)
    var qty by mutableStateOf(qty)
    var unit by mutableStateOf(unit)
    fun toItem() = Item(id, name, parseQty(qty), unit)
}

class ESection(val id: String, name: String, items: List<EItem>) {
    var name by mutableStateOf(name)
    val items = mutableStateListOf<EItem>().also { it.addAll(items) }
}

class EReport(src: Report) {
    val id = src.id
    val type = src.type
    val created = src.created
    val no = src.no
    var projectId by mutableStateOf(src.projectId)
    var client by mutableStateOf(src.client)
    var project by mutableStateOf(src.project)
    var location by mutableStateOf(src.location)
    var date by mutableStateOf(src.date)
    var notes by mutableStateOf(src.notes)
    val sections = mutableStateListOf<ESection>().also { l ->
        src.sections.forEach { s ->
            l.add(ESection(s.id, s.name, s.items.map { EItem(it.id, it.name, if (it.qty == 0.0) "" else fmt(it.qty), it.unit) }))
        }
    }

    fun toReport(updated: Long) = Report(
        id = id, type = type, projectId = projectId, client = client.trim(), project = project.trim(), location = location.trim(),
        date = date.trim(), notes = notes.trim(),
        sections = sections.map { s -> Section(s.id, s.name.trim(), s.items.map { it.toItem() }) },
        created = created, updated = updated, no = no,
    )
}

private class Hist(val name: String, var n: Int, var unit: String)

private val ROOMS = listOf("الصالة", "غرفة النوم", "المطبخ", "الحمام", "المدخل", "الشرفة", "الممر", "الخارجي")

@Composable
fun EditorSheet(repo: Repo, reportId: String?, type: String, projectId: String, onClose: () -> Unit, act: Actions) {
    val p = LocalPal.current
    val base = remember {
        val ex = repo.reports.firstOrNull { it.id == reportId }
        if (ex != null) ex else {
            val pr = repo.projects.firstOrNull { it.id == projectId }
            val now = System.currentTimeMillis()
            Report(
                id = newId(), type = type, projectId = pr?.id ?: "", client = pr?.client ?: "", project = pr?.name ?: "",
                location = pr?.location ?: "", date = today(), notes = "",
                sections = listOf(Section(newId(), "", listOf(Item(newId(), "", 0.0, defaultUnit(type))))),
                created = now, updated = now,
            )
        }
    }
    val isNew = remember { repo.reports.none { it.id == base.id } }
    val er = remember { EReport(base) }
    val snap = remember { er.toReport(0L) }
    val rType = er.type
    var focusId by remember { mutableStateOf<String?>(null) }

    val hist = remember {
        val m = LinkedHashMap<String, Hist>()
        for (r in repo.reports) if (r.type == rType) for (s in r.sections) for (i in s.items) {
            val n = i.name.trim()
            if (n.isEmpty()) continue
            val k = n.lowercase()
            val h = m[k]
            if (h == null) m[k] = Hist(n, 1, itemUnit(i, rType)) else h.n += 1
        }
        m.values.sortedByDescending { it.n }
    }

    fun tryClose() {
        if (er.toReport(0L) != snap) act.confirm("تجاهل التغييرات؟", "لم تُحفظ تعديلاتك على هذا الكشف.") { onClose() } else onClose()
    }

    var pv by remember { mutableStateOf<Report?>(null) }

    /** الكشف بعد التنظيف (بنود فارغة تُحذف) ومعه رقمه، دون حفظ. */
    fun build(): Report? {
        val r = er.toReport(System.currentTimeMillis())
        val cleaned = r.copy(
            no = if (er.no > 0) er.no else repo.nextNo(),
            sections = r.sections
                .map { s -> s.copy(items = s.items.filter { it.name.isNotBlank() }) }
                .filter { it.items.isNotEmpty() || it.name.isNotBlank() },
        )
        if (cleaned.sections.all { it.items.isEmpty() }) { act.toast("أضف بنداً واحداً على الأقل"); return null }
        return cleaned
    }

    fun save(): Report? {
        val c = build() ?: return null
        val s = repo.saveReport(c)
        if (repo.saveError) { act.toast("تعذّر الحفظ على الهاتف، تحقق من المساحة المتاحة"); return null }
        return s
    }

    Sheet(::tryClose) {
        SheetTitle(
            (if (isNew) "كشف جديد" else "تعديل الكشف") + " — " + (if (rType == T_MAT) "مواد" else "نقاط") +
                " — رقم " + fmtNo(if (er.no > 0) er.no else repo.nextNo()),
            ::tryClose,
        )
        LazyColumn(
            Modifier.weight(1f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
                    Column {
                        Text("ربط بمشروع", color = p.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                        ChipRow {
                            Chip("بدون ربط", er.projectId.isEmpty()) { er.projectId = "" }
                            for (pr in repo.projects) Chip(pr.name.ifBlank { "بدون اسم" }, er.projectId == pr.id) {
                                er.projectId = pr.id; er.project = pr.name; er.client = pr.client; er.location = pr.location
                            }
                        }
                    }
                    AGField("اسم المشروع", er.project, { er.project = it })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AGField("العميل", er.client, { er.client = it }, Modifier.weight(1f))
                        AGField("التاريخ", er.date, { er.date = it }, Modifier.weight(0.7f))
                    }
                    AGField("الموقع", er.location, { er.location = it })
                }
            }
            for (sec in er.sections) {
                item(key = "h" + sec.id) {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AGField(null, sec.name, { sec.name = it }, Modifier.weight(1f), placeholder = if (rType == T_PTS) "اسم الغرفة / الطابق" else "اسم القسم (اختياري)")
                            IconBtn("trash", {
                                if (er.sections.size <= 1) act.toast("يجب أن يبقى قسم واحد على الأقل")
                                else act.confirm("حذف القسم؟", "سيُحذف القسم وكل بنوده.") { er.sections.remove(sec) }
                            }, tint = BadC, size = 46.dp)
                        }
                        Text("إجمالي القسم: " + unitSummary(sec.items.map { it.toItem() }, rType, false), color = p.muted, fontSize = 12.sp)
                    }
                }
                items(sec.items, key = { it.id }) { it0 ->
                    val focused = focusId == it0.id
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AGField(null, it0.name, { v -> it0.name = v }, Modifier.weight(1f), placeholder = if (rType == T_PTS) "نوع النقطة" else "اسم المادة", onFocus = { f -> if (f) focusId = it0.id })
                            AGField(null, it0.qty, { v -> it0.qty = v }, Modifier.width(74.dp), placeholder = "0", numeric = true, onFocus = { f -> if (f) focusId = it0.id })
                            Box(
                                Modifier.width(62.dp).height(46.dp).clip(RoundedCornerShape(13.dp)).background(Gold3.copy(alpha = 0.12f))
                                    .border(1.dp, Gold3.copy(alpha = 0.5f), RoundedCornerShape(13.dp)).bounceClick { focusId = it0.id },
                                contentAlignment = Alignment.Center,
                            ) { Text(it0.unit.ifBlank { defaultUnit(rType) }, color = p.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                            Box(Modifier.size(34.dp).bounceClick { sec.items.remove(it0) }, contentAlignment = Alignment.Center) { Ic("x", 18.dp, p.muted) }
                        }
                        if (focused) {
                            val typed = it0.name.trim().lowercase()
                            val sugg = hist.filter { h -> h.name.lowercase() != typed && (typed.isEmpty() || h.name.lowercase().contains(typed)) }.take(8)
                            if (sugg.isNotEmpty()) ChipRow {
                                for (h in sugg) Chip(h.name, false) { it0.name = h.name; it0.unit = h.unit }
                            }
                            ChipRow {
                                for (u in UNITS) Chip(u, it0.unit == u) { it0.unit = u }
                            }
                        }
                    }
                }
                item(key = "a" + sec.id) {
                    GButton("إضافة بند", {
                        val ni = EItem(newId(), "", "", defaultUnit(rType))
                        sec.items.add(ni); focusId = ni.id
                    }, Modifier.fillMaxWidth(), icon = "plus", style = BStyle.Gold, small = true)
                }
            }
            item {
                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (rType == T_PTS) "إضافة غرفة سريعة" else "إضافة قسم سريع", color = p.muted, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    ChipRow {
                        Chip("+ قسم فارغ", false) { er.sections.add(ESection(newId(), "", listOf(EItem(newId(), "", "", defaultUnit(rType))))) }
                        for (rm in ROOMS) Chip(rm, false) { er.sections.add(ESection(newId(), rm, listOf(EItem(newId(), "", "", defaultUnit(rType))))) }
                    }
                }
            }
            item { AGField("ملاحظات", er.notes, { er.notes = it }, singleLine = false, minLines = 3) }
            item { Spacer(Modifier.height(10.dp)) }
        }
        Column(Modifier.fillMaxWidth().background(p.sheet).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "الإجمالي: " + quantitySummary(er.toReport(0L)),
                color = p.accent, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            GButton("معاينة الكشف قبل الحفظ", { pv = build() }, Modifier.fillMaxWidth(), icon = "image", small = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton("حفظ", {
                    if (save() != null) { act.toast("تم حفظ الكشف"); onClose() }
                }, Modifier.weight(1f), icon = "check", style = BStyle.Primary)
                GButton("حفظ وتصدير", {
                    val s = save()
                    if (s != null) { onClose(); act.shareReport(s.id) }
                }, Modifier.weight(1f), icon = "share", style = BStyle.Gold)
            }
        }
    }
    pv?.let { r ->
        PreviewSheet(
            r, { pv = null },
            { if (save() != null) { pv = null; act.toast("تم حفظ الكشف"); onClose() } },
        )
    }
}


/** معاينة الكشف كما سيُصدَّر (نفس مخطِّط PDF/PNG) قبل الحفظ. */
@Composable
fun PreviewSheet(r: Report, onBack: () -> Unit, onSave: () -> Unit) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    var img by remember { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val bmp = withContext(Dispatchers.Default) {
            try {
                val bytes = ReportLayout(ctx.applicationContext, r).renderPng()
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
            } catch (e: Throwable) { null }
        }
        if (bmp == null) failed = true else img = bmp
    }
    Sheet(onBack) {
        SheetTitle("معاينة الكشف — رقم " + fmtNo(r.no), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp)) {
            val im = img
            if (failed) Empty("alert", "تعذّر تجهيز المعاينة")
            else if (im == null) Empty("image", "جارٍ تجهيز المعاينة…")
            else Image(
                im, null,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, Gold3.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                contentScale = ContentScale.FillWidth,
            )
            Spacer(Modifier.height(14.dp))
        }
        Row(Modifier.fillMaxWidth().background(p.sheet).padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GButton("رجوع للتعديل", onBack, Modifier.weight(1f), icon = "edit")
            GButton("حفظ", onSave, Modifier.weight(1f), icon = "check", style = BStyle.Primary)
        }
    }
}

/* ═════════════════ نافذة التصدير والمشاركة ═════════════════ */
@Composable
fun ShareSheet(repo: Repo, reportId: String, onClose: () -> Unit, act: Actions) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val r = remember { repo.reports.firstOrNull { it.id == reportId } }
    if (r == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val scope = rememberCoroutineScope()
    val layout = remember { ReportLayout(ctx.applicationContext, r) }
    var busy by remember { mutableStateOf(false) }
    var png by remember { mutableStateOf<ByteArray?>(null) }
    var preview by remember { mutableStateOf<ImageBitmap?>(null) }
    val base = remember {
        "كشف-" + fmtNo(r.no) + "-" + r.project.ifBlank { r.client }.ifBlank { "المركز-التقني" } + "-" + r.date.replace('/', '-')
    }

    LaunchedEffect(Unit) {
        val bytes = withContext(Dispatchers.Default) { try { layout.renderPng() } catch (e: Throwable) { null } }
        if (bytes != null) {
            png = bytes
            preview = withContext(Dispatchers.Default) {
                try {
                    val o = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)?.asImageBitmap()
                } catch (e: Throwable) { null }
            }
        } else act.toast("تعذّر تجهيز الصورة")
    }

    fun withPdf(block: (ReportLayout.PdfResult) -> Unit) {
        if (busy) return
        scope.launch {
            busy = true
            val res = withContext(Dispatchers.Default) { try { layout.renderPdf() } catch (e: Throwable) { null } }
            busy = false
            if (res == null) act.toast("تعذّر إنشاء PDF") else { repo.noteExport(); block(res) }
        }
    }

    fun withPng(block: (ByteArray) -> Unit) {
        val b = png
        if (b == null) act.toast("لحظة… الصورة قيد التجهيز") else { repo.noteExport(); block(b) }
    }

    Sheet(onClose) {
        SheetTitle("تصدير الكشف", onClose)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("صورة PNG", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton("مشاركة", { withPng { Files.share(ctx, "$base.png", "image/png", it, "مشاركة الكشف") } }, Modifier.weight(1f), icon = "share", style = BStyle.Primary, small = true)
                GButton("حفظ في التنزيلات", {
                    withPng { act.toast(if (Files.saveDownloads(ctx, "$base.png", "image/png", it)) "تم الحفظ في التنزيلات" else "تعذّر الحفظ") }
                }, Modifier.weight(1f), icon = "down", small = true)
            }
            Text("ملف PDF (صفحات A4)", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton("مشاركة", { withPdf { Files.share(ctx, "$base.pdf", "application/pdf", it.bytes, "مشاركة الكشف") } }, Modifier.weight(1f), icon = "share", style = BStyle.Primary, small = true, enabled = !busy)
                GButton("حفظ في التنزيلات", {
                    withPdf { act.toast(if (Files.saveDownloads(ctx, "$base.pdf", "application/pdf", it.bytes)) "تم الحفظ في التنزيلات" else "تعذّر الحفظ") }
                }, Modifier.weight(1f), icon = "down", small = true, enabled = !busy)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton("طباعة", { withPdf { Files.print(ctx, base, it) } }, Modifier.weight(1f), icon = "print", small = true, enabled = !busy)
                GButton("مشاركة كنص", { Files.shareText(ctx, buildShareText(r), "مشاركة الكشف") }, Modifier.weight(1f), icon = "copy", small = true)
            }
            GButton("إرسال نصاً عبر واتساب", {
                act.open("https://wa.me/?text=" + Uri.encode(buildShareText(r)))
            }, Modifier.fillMaxWidth(), icon = "wa", style = BStyle.Wa, small = true)
            if (busy) Text("جارٍ إنشاء الملف…", color = p.muted, fontSize = 12.5.sp)
            Text("معاينة", color = p.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
            val pv = preview
            if (pv == null) Empty("image", "جارٍ تجهيز المعاينة…")
            else Image(
                pv, null,
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, Gold3.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                contentScale = ContentScale.FillWidth,
            )
            Spacer(Modifier.height(14.dp))
        }
    }
}

/* ═════════════════ نافذة تأكيد ═════════════════ */
@Composable
fun ConfirmOverlay(title: String, msg: String, onYes: () -> Unit, onNo: () -> Unit) {
    val p = LocalPal.current
    BackHandler(onBack = onNo)
    Box(
        Modifier.fillMaxSize().background(Color(0xCC020408)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onNo),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(28.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(p.sheet).border(1.dp, Gold3.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {}).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, color = p.accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(msg, color = p.text, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GButton("تأكيد", onYes, Modifier.weight(1f), style = BStyle.Primary)
                GButton("إلغاء", onNo, Modifier.weight(1f))
            }
        }
    }
}

/* ═════════════════ عارض الصور ═════════════════ */
@Composable
fun ImageViewer(resId: Int, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var scale by remember { mutableFloatStateOf(1f) }
    var off by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    off = if (scale <= 1f) Offset.Zero else off + pan
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { scale = 1f; off = Offset.Zero }) },
        contentAlignment = Alignment.Center,
    ) {
        PicImage(
            resId, 1536,
            Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale; translationX = off.x; translationY = off.y },
            ContentScale.FillWidth, 1.5f,
        )
        Box(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(14.dp)) { IconBtn("x", onClose) }
    }
}

/* ═════════════════ قفل PIN ═════════════════ */
@Composable
fun PinPad(onComplete: (String) -> Unit) {
    val p = LocalPal.current
    var pin by remember { mutableStateOf("") }
    LaunchedEffect(pin) { if (pin.length == 4) onComplete(pin) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                for (i in 0 until 4) {
                    Box(
                        Modifier.size(16.dp).clip(CircleShape)
                            .background(if (i < pin.length) goldBrush() else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                            .border(1.5.dp, Gold3, CircleShape),
                    )
                }
            }
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
            for (row in rows) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (k in row) {
                        if (k.isEmpty()) Spacer(Modifier.size(70.dp))
                        else Box(
                            Modifier.size(70.dp).clip(CircleShape).background(p.chip).border(1.dp, p.cardBorder, CircleShape).bounceClick {
                                if (k == "⌫") { if (pin.isNotEmpty()) pin = pin.dropLast(1) } else if (pin.length < 4) pin += k
                            },
                            contentAlignment = Alignment.Center,
                        ) { Text(k, color = p.text, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
fun LockScreen(repo: Repo) {
    val p = LocalPal.current
    var tries by remember { mutableIntStateOf(0) }
    var wrong by remember { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    BackHandler { }
    Box(Modifier.fillMaxSize().background(p.bg).pointerInput(Unit) {}.systemBarsPadding(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PicImage(R.drawable.logo, 300, Modifier.size(84.dp).clip(CircleShape).border(2.dp, goldBrush(), CircleShape))
            ShimmerText(Brand.SHORT, 26)
            Text(if (wrong) "الرمز غير صحيح" else "أدخل رمز القفل", color = if (wrong) BadC else p.muted, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.graphicsLayer { translationX = shake.value }) {
                key(tries) {
                    PinPad { pin ->
                        if (repo.checkPin(pin)) repo.locked = false
                        else {
                            wrong = true
                            scope.launch {
                                repeat(3) { shake.animateTo(18f, tween(45)); shake.animateTo(-18f, tween(45)) }
                                shake.animateTo(0f, tween(45))
                                tries++
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PinSetupSheet(repo: Repo, onClose: () -> Unit, act: Actions) {
    val p = LocalPal.current
    var step by remember { mutableIntStateOf(1) }
    var first by remember { mutableStateOf("") }
    var round by remember { mutableIntStateOf(0) }
    Sheet(onClose) {
        SheetTitle("قفل التطبيق", onClose)
        Column(Modifier.fillMaxWidth().weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(if (step == 1) "اختر رمزاً من 4 أرقام" else "أعد إدخال الرمز للتأكيد", color = p.text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(18.dp))
            key(step, round) {
                PinPad { pin ->
                    if (step == 1) { first = pin; step = 2 }
                    else if (pin == first) {
                        repo.setPin(pin); repo.locked = false
                        act.toast("تم تفعيل القفل"); onClose()
                    } else {
                        act.toast("الرمزان غير متطابقين، حاول من جديد")
                        step = 1; first = ""; round++
                    }
                }
            }
        }
    }
}

/* ═════════════════ الجولة التعريفية ═════════════════ */
@Composable
fun Onboarding(onDone: () -> Unit) {
    val p = LocalPal.current
    val pages = listOf(
        Triple("bolt", "أهلاً بك في المركز التقني للكهرباء", "تطبيق أصلي على هاتفك لإدارة مشاريع التمديدات الكهربائية وكشوف المواد والنقاط، يعمل بدون إنترنت."),
        Triple("receipt", "إدخال سريع ومترابط", "أنشئ المشروع، اربط به الكشوف، وأضف الأقسام والبنود مع اقتراحات ذكية للأسماء والوحدات. تُجمَّع البنود المتشابهة تلقائياً."),
        Triple("share", "تصدير احترافي", "صدّر أي كشف بصورة أو PDF بصفحات A4 بهويتك الذهبية، أو أرسله نصاً عبر واتساب، أو اطبعه مباشرة."),
        Triple("lock", "بياناتك لك وحدك", "كل شيء محفوظ على هاتفك فقط. خذ نسخة احتياطية دورياً، وفعّل قفل PIN لحماية التطبيق."),
    )
    val ps = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()
    Box(Modifier.fillMaxSize().background(p.bg).pointerInput(Unit) {}.systemBarsPadding()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.Start) {
                Text("تخطي", color = p.muted, fontSize = 14.sp, modifier = Modifier.bounceClick(onClick = onDone).padding(8.dp))
            }
            HorizontalPager(ps, Modifier.weight(1f)) { i ->
                val (ic, title, body) = pages[i]
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    if (i == 0) PicImage(R.drawable.logo, 400, Modifier.size(130.dp).clip(CircleShape).border(3.dp, goldBrush(), CircleShape))
                    else Box(Modifier.size(120.dp).clip(CircleShape).background(goldBrush()), contentAlignment = Alignment.Center) { Ic(ic, 56.dp, Color(0xFF1A1204)) }
                    Spacer(Modifier.height(28.dp))
                    Text(title, color = p.accent, fontSize = 22.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(body, color = p.text, fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 24.sp)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(8.dp)) {
                for (i in pages.indices) Box(
                    Modifier.size(if (ps.currentPage == i) 22.dp else 8.dp, 8.dp).clip(CircleShape)
                        .background(if (ps.currentPage == i) goldBrush() else Brush.linearGradient(listOf(p.muted.copy(alpha = 0.4f), p.muted.copy(alpha = 0.4f)))),
                )
            }
            GButton(
                if (ps.currentPage == pages.size - 1) "ابدأ الآن" else "التالي",
                { if (ps.currentPage == pages.size - 1) onDone() else scope.launch { ps.animateScrollToPage(ps.currentPage + 1) } },
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), style = BStyle.Primary,
            )
        }
    }
}

/* ═════════════════ شاشة البداية ═════════════════ */
@Composable
fun Splash(onDone: () -> Unit) {
    val a = remember { Animatable(0f) }
    var out by remember { mutableStateOf(false) }
    val al by animateFloatAsState(if (out) 0f else 1f, tween(450), label = "splashAlpha")
    LaunchedEffect(Unit) {
        a.animateTo(1f, tween(900))
        delay(650)
        out = true
        delay(470)
        onDone()
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = al }.background(Brush.verticalGradient(listOf(Ink0, Navy, Ink0))).pointerInput(Unit) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PicImage(
                R.drawable.logo, 400,
                Modifier.size(140.dp).graphicsLayer { val s = 0.6f + 0.4f * a.value; scaleX = s; scaleY = s; alpha = a.value }
                    .clip(CircleShape).border(3.dp, goldBrush(), CircleShape),
            )
            ShimmerText(Brand.SHORT, 32)
            Text(Brand.NAME, color = Color(0xFFE9E2D0), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}
