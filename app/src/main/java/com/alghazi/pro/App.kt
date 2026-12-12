package com.alghazi.pro

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import kotlin.random.Random

object Session {
    var splashShown = false
    var counted = false
    /** يوقف الحركات اللانهائية (للاختبارات الآلية أو الأجهزة الضعيفة). */
    var reduceMotion = false
}

data class EdReq(val id: String?, val type: String, val projectId: String)
class ConfirmReq(val title: String, val msg: String, val yes: () -> Unit)

private class Spark(val x: Float, val y: Float, val r: Float, val sp: Float, val ph: Float)

@Composable
fun AlGhaziApp(repo: Repo) {
    val dark = repo.theme != "light"
    val pal = if (dark) DarkPal else LightPal
    val d = LocalDensity.current
    val view = LocalView.current
    SideEffect {
        val w = (view.context as? Activity)?.window
        if (w != null) {
            val c = WindowCompat.getInsetsController(w, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalPal provides pal,
        LocalDensity provides Density(d.density, d.fontScale * repo.fontScale),
        LocalContentColor provides pal.text,
    ) {
        MaterialTheme { Root(repo) }
    }
}

@Composable
fun Sparks(dark: Boolean) {
    val ps = remember { List(34) { Spark(Random.nextFloat(), Random.nextFloat(), 1f + Random.nextFloat() * 2.4f, 0.012f + Random.nextFloat() * 0.035f, Random.nextFloat() * 6.28f) } }
    var t by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { var last = 0L; while (true) withFrameNanos { n -> if (n - last >= 33_000_000L) { last = n; t = n } } }
    Canvas(Modifier.fillMaxSize()) {
        val sec = t / 1_000_000_000f
        for (q in ps) {
            val yy = (((q.y - sec * q.sp) % 1f) + 1f) % 1f
            val xx = q.x + sin(sec * 0.5f + q.ph) * 0.02f
            val a = (0.12f + 0.5f * (0.5f + 0.5f * sin(sec * 1.5f + q.ph))) * (if (dark) 1f else 0.7f)
            drawCircle(Gold2.copy(alpha = a), q.r.dp.toPx(), Offset(xx * size.width, yy * size.height))
        }
    }
}

@Composable
fun NavBar(tab: Int, onTab: (Int) -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    val items = listOf("home" to "الرئيسية", "folder" to "المشاريع", "receipt" to "الكشوف", "tools" to "الأدوات", "chart" to "الإحصائيات", "gear" to "الإعدادات")
    val shape = RoundedCornerShape(28.dp)
    BoxWithConstraints(
        modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth().height(66.dp)
            .shadow(14.dp, shape).clip(shape).background(p.sheet.copy(alpha = 0.97f)).border(1.dp, Gold3.copy(alpha = 0.45f), shape),
    ) {
        val w = maxWidth / items.size
        val x by animateDpAsState(w * tab, spring(dampingRatio = 0.7f, stiffness = 320f), label = "navx")
        Box(
            Modifier.offset(x = x).width(w).fillMaxHeight().padding(6.dp).clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Gold3.copy(alpha = 0.30f), Gold3.copy(alpha = 0.10f)))),
        )
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { i, (ic, lb) ->
                val sel = i == tab
                Column(
                    Modifier.weight(1f).fillMaxHeight().testTag("nav_$i").bounceClick { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Ic(ic, 22.dp, if (sel) p.accent else p.muted)
                    Text(lb, color = if (sel) p.accent else p.muted, fontSize = 10.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun Root(repo: Repo) {
    val p = LocalPal.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableIntStateOf(0) }
    var projectFilter by remember { mutableStateOf("") }
    var projSheet by remember { mutableStateOf<String?>(null) }
    var editor by remember { mutableStateOf<EdReq?>(null) }
    var shareId by remember { mutableStateOf<String?>(null) }
    var viewer by remember { mutableStateOf<Int?>(null) }
    var pinSetup by remember { mutableStateOf(false) }
    var onb by remember { mutableStateOf(!repo.onboarded) }
    var splash by remember { mutableStateOf(!Session.splashShown) }
    var confirm by remember { mutableStateOf<ConfirmReq?>(null) }
    var toastMsg by remember { mutableStateOf("") }
    var toastOn by remember { mutableStateOf(false) }
    var toastN by remember { mutableIntStateOf(0) }
    var toastLabel by remember { mutableStateOf("") }
    var toastAct by remember { mutableStateOf<(() -> Unit)?>(null) }
    var toolsMode by remember { mutableIntStateOf(0) }
    val studio = remember { StudioState() }

    fun toast(m: String, label: String = "", a: (() -> Unit)? = null) {
        toastMsg = m; toastLabel = label; toastAct = a; toastOn = true; toastN++
    }
    LaunchedEffect(toastN) { if (toastN > 0) { delay(if (toastAct != null) 6000 else 2300); toastOn = false } }
    LaunchedEffect(repo.saveError) { if (repo.saveError) toast("تعذّر الحفظ على الهاتف، تحقق من المساحة المتاحة") }

    fun backupName(prefix: String) = prefix + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + ".json"

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val text = try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } } catch (e: Exception) { null }
            val info = if (text == null) null else repo.peek(text)
            if (text == null || info == null) toast("الملف ليس نسخة احتياطية صالحة")
            else if (info.verified == false) toast("النسخة تالفة أو عُدّلت يدوياً، رُفضت الاستعادة لحماية بياناتك")
            else confirm = ConfirmReq(
                "استعادة النسخة؟",
                "ستُستبدل بياناتك الحالية بـ ${info.projects} مشروع و ${info.reports} كشف." +
                    (if (info.verified == true) "\nتم التحقق من سلامة النسخة ✓" else "\nنسخة قديمة بلا بصمة سلامة.") +
                    "\nتُحفظ نسخة أمان من بياناتك الحالية قبل الاستعادة.",
            ) {
                if (repo.importJson(text)) toast("تمت الاستعادة بنجاح") else toast("فشلت الاستعادة، لم تتغير بياناتك")
            }
        }
    }

    val act = Actions(
        goTab = { tab = it; if (it == 3) toolsMode = 0 },
        editProject = { projSheet = it ?: "" },
        newReport = { t, pid -> editor = EdReq(null, t, pid) },
        editReport = { editor = EdReq(it, "", "") },
        shareReport = { shareId = it },
        showReportsOf = { projectFilter = it; tab = 2 },
        viewImage = { viewer = it },
        toast = { toast(it) },
        backup = {
            val bytes = repo.backupJson().toByteArray()
            if (Files.saveDownloads(ctx, backupName("TECHNICAL-CENTER-backup-"), "application/json", bytes)) {
                repo.markBackup(false); toast("تم حفظ النسخة في مجلد التنزيلات")
            } else toast("تعذّر الحفظ، جرّب «إرسال نسخة»")
        },
        shareBackup = {
            val bytes = repo.backupJson().toByteArray()
            if (Files.share(ctx, backupName("TECHNICAL-CENTER-backup-"), "application/json", bytes, "إرسال النسخة الاحتياطية")) repo.markBackup(false)
            else toast("تعذّرت المشاركة")
        },
        restore = { picker.launch(arrayOf("*/*")) },
        open = { if (!Files.open(ctx, it)) toast("تعذّر فتح الرابط") },
        confirm = { t, m, y -> confirm = ConfirmReq(t, m, y) },
        shareCard = {
            scope.launch {
                val bytes = withContext(Dispatchers.Default) {
                    val bmp = BitmapFactory.decodeResource(ctx.resources, R.drawable.brand_card)
                    val bo = ByteArrayOutputStream()
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, bo)
                    bo.toByteArray()
                }
                Files.share(ctx, "TECHNICAL-CENTER-card.png", "image/png", bytes, "مشاركة بطاقة العمل")
            }
        },
        setupPin = { pinSetup = true },
        replayOnboarding = { onb = true },
        undoable = { msg, action ->
            val snap = repo.snapshot()
            action()
            toast(msg, "تراجع") { if (repo.restoreSnapshot(snap)) toast("تمت الاستعادة") else toast("تعذّر التراجع") }
        },
        openStudio = { toolsMode = 1; tab = 3 },
    )

    // نسخ احتياطي تلقائي أسبوعي (يُحفظ في التنزيلات)
    LaunchedEffect(repo.autoBackup, repo.locked) {
        val has = repo.projects.isNotEmpty() || repo.reports.isNotEmpty()
        if (repo.autoBackup && !repo.locked && has && System.currentTimeMillis() - repo.lastAuto > 7L * 24 * 3600 * 1000) {
            delay(3000)
            val bytes = repo.backupJson().toByteArray()
            val ok = withContext(Dispatchers.IO) { Files.saveDownloads(ctx, backupName("TECHNICAL-CENTER-auto-"), "application/json", bytes) }
            if (ok) { repo.markBackup(true); toast("تم أخذ نسخة احتياطية تلقائية") }
        }
    }

    BackHandler(enabled = tab != 0) { tab = 0 }

    Box(Modifier.fillMaxSize().background(p.bg)) {
        if (repo.fx && !Session.reduceMotion) Sparks(p.dark)
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PicImage(R.drawable.logo, 128, Modifier.size(36.dp).clip(CircleShape).border(1.5.dp, Gold3, CircleShape))
                Column(Modifier.weight(1f)) {
                    ShimmerText(Brand.SHORT, 17, animate = false)
                    Text(Brand.SUB, color = p.muted, fontSize = 11.sp)
                }
                if (repo.pinHash.isNotEmpty()) IconBtn("lock", { repo.locked = true }, size = 38.dp)
            }
            Box(Modifier.weight(1f)) {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = { (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 25 }) togetherWith fadeOut(tween(140)) },
                    label = "pages",
                ) { t ->
                    when (t) {
                        0 -> HomeScreen(repo, act)
                        1 -> ProjectsScreen(repo, act)
                        2 -> ReportsScreen(repo, act, projectFilter) { projectFilter = it }
                        3 -> ToolsScreen(repo, act, toolsMode, { toolsMode = it }, studio)
                        4 -> StatsScreen(repo, act)
                        else -> SettingsScreen(repo, act)
                    }
                }
            }
        }
        NavBar(tab, { tab = it }, Modifier.align(Alignment.BottomCenter))

        projSheet?.let { id -> key(id) { ProjectSheet(repo, id.ifEmpty { null }, { projSheet = null }, act) } }
        editor?.let { e -> key(e) { EditorSheet(repo, e.id, e.type, e.projectId, { editor = null }, act) } }
        shareId?.let { id -> key(id) { ShareSheet(repo, id, { shareId = null }, act) } }
        if (pinSetup) PinSetupSheet(repo, { pinSetup = false }, act)
        viewer?.let { v -> ImageViewer(v) { viewer = null } }
        confirm?.let { c -> ConfirmOverlay(c.title, c.msg, { confirm = null; c.yes() }, { confirm = null }) }

        AnimatedVisibility(
            visible = toastOn,
            enter = fadeIn(tween(200)) + slideInVertically(tween(250)) { it },
            exit = fadeOut(tween(250)),
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 100.dp, start = 24.dp, end = 24.dp),
        ) {
            Row(
                Modifier.shadow(10.dp, RoundedCornerShape(30.dp)).clip(RoundedCornerShape(30.dp)).background(Brush.horizontalGradient(GoldStops)).padding(horizontal = 20.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(toastMsg, color = Color(0xFF1A1204), fontWeight = FontWeight.Bold, fontSize = 13.5.sp, modifier = Modifier.weight(1f, fill = false))
                val ta = toastAct
                if (toastLabel.isNotEmpty() && ta != null) Text(
                    toastLabel, color = Color(0xFF3A2700), fontWeight = FontWeight.Black, fontSize = 14.sp,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x33000000)).bounceClick { toastOn = false; ta() }.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }

        if (repo.locked) LockScreen(repo)
        if (onb && !repo.locked) Onboarding { repo.setOnboarded(); onb = false }
        if (splash) Splash { splash = false; Session.splashShown = true }
    }
}
