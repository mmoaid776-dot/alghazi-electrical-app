package com.alghazi.pro

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** معلومات نسخة احتياطية قبل استعادتها. verified: true سليمة، false تالفة/معدّلة، null نسخة قديمة بلا بصمة. */
class BackupInfo(val projects: Int, val reports: Int, val verified: Boolean?, val exported: String)

/** إصدار ظهر على هذا الجهاز (لقسم الإحصائيات). */
class SeenVersion(val name: String, val code: Long, val at: Long)

/** مخزن البيانات الوحيد: ملف JSON داخل التطبيق + إعدادات SharedPreferences. */
class Repo(private val ctx: Context) {
    val appContext: Context = ctx.applicationContext
    val projects = mutableStateListOf<Project>()
    val reports = mutableStateListOf<Report>()

    private val prefs: SharedPreferences = ctx.getSharedPreferences("alghazi_pro", Context.MODE_PRIVATE)
    private val file = File(ctx.filesDir, "data.json")
    private val safetyDir = File(ctx.filesDir, "safety")

    var loadError by mutableStateOf(false)
        private set

    /** يصبح true إن فشلت آخر عملية كتابة على التخزين (مساحة ممتلئة مثلاً). */
    var saveError by mutableStateOf(false)
        private set

    var theme by mutableStateOf(prefs.getString("theme", "dark") ?: "dark")
        private set
    var fontScale by mutableStateOf(prefs.getFloat("font", 1f))
        private set
    var fx by mutableStateOf(prefs.getBoolean("fx", true))
        private set
    var autoBackup by mutableStateOf(prefs.getBoolean("auto", true))
        private set
    var onboarded by mutableStateOf(prefs.getBoolean("onb", false))
        private set
    var lastBackup by mutableLongStateOf(prefs.getLong("lastBackup", 0L))
        private set
    var lastAuto by mutableLongStateOf(prefs.getLong("lastAuto", 0L))
        private set
    var pinHash by mutableStateOf(prefs.getString("pin", "") ?: "")
        private set
    private var pinSalt: String = prefs.getString("salt", "") ?: ""

    /* ───── إحصاءات الاستخدام (حقيقية، محفوظة على الجهاز) ───── */
    var launches by mutableIntStateOf(prefs.getInt("launches", 0))
        private set
    var usageMs by mutableLongStateOf(prefs.getLong("usageMs", 0L))
        private set
    var firstRun by mutableLongStateOf(prefs.getLong("firstRun", 0L))
        private set
    var crashes by mutableIntStateOf(prefs.getInt("crashes", 0))
        private set
    var exportsCount by mutableIntStateOf(prefs.getInt("exports", 0))
        private set
    var watermarksCount by mutableIntStateOf(prefs.getInt("wms", 0))
        private set
    val versions = mutableStateListOf<SeenVersion>()

    /** هل الشاشة مقفلة الآن؟ (تُفعَّل عند الفتح وبعد ترك التطبيق مدة). */
    var locked by mutableStateOf(pinHash.isNotEmpty())

    init {
        load()
        migrateNumbers()
        loadVersions()
    }

    /* ───── الإعدادات ───── */
    fun changeTheme(v: String) { theme = v; prefs.edit().putString("theme", v).apply() }
    fun changeFontScale(v: Float) { fontScale = v; prefs.edit().putFloat("font", v).apply() }
    fun changeFx(v: Boolean) { fx = v; prefs.edit().putBoolean("fx", v).apply() }
    fun changeAutoBackup(v: Boolean) { autoBackup = v; prefs.edit().putBoolean("auto", v).apply() }
    fun setOnboarded() { onboarded = true; prefs.edit().putBoolean("onb", true).apply() }
    fun markBackup(auto: Boolean) {
        val now = System.currentTimeMillis()
        lastBackup = now
        val e = prefs.edit().putLong("lastBackup", now)
        if (auto) { lastAuto = now; e.putLong("lastAuto", now) }
        e.apply()
    }

    /* ───── عدّادات الاستخدام ───── */
    fun noteLaunch() {
        launches += 1
        val e = prefs.edit().putInt("launches", launches)
        if (firstRun == 0L) { firstRun = System.currentTimeMillis(); e.putLong("firstRun", firstRun) }
        e.apply()
    }

    fun addUsage(ms: Long) {
        if (ms <= 0L || ms > 12L * 3600 * 1000) return
        usageMs += ms
        prefs.edit().putLong("usageMs", usageMs).apply()
    }

    fun noteExport() { exportsCount += 1; prefs.edit().putInt("exports", exportsCount).apply() }
    fun noteWatermark() { watermarksCount += 1; prefs.edit().putInt("wms", watermarksCount).apply() }
    fun refreshCrashes() { crashes = prefs.getInt("crashes", 0) }

    private fun loadVersions() {
        val cur = currentVersion()
        val raw = prefs.getString("versions", "") ?: ""
        val list = raw.split(";").mapNotNull {
            val p = it.split("|")
            if (p.size == 3) SeenVersion(p[0], p[1].toLongOrNull() ?: 0L, p[2].toLongOrNull() ?: 0L) else null
        }.toMutableList()
        if (list.none { it.name == cur.name && it.code == cur.code }) {
            list.add(cur)
            prefs.edit().putString("versions", list.joinToString(";") { "${it.name}|${it.code}|${it.at}" }).apply()
        }
        versions.clear(); versions.addAll(list)
    }

    fun currentVersion(): SeenVersion = try {
        val pi = appContext.packageManager.getPackageInfo(appContext.packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
        SeenVersion(pi.versionName ?: "?", code, System.currentTimeMillis())
    } catch (e: Exception) {
        SeenVersion("?", 0L, System.currentTimeMillis())
    }

    /** تاريخ آخر تثبيت/تحديث للتطبيق من نظام أندرويد. */
    fun installedAt(): Long = try {
        appContext.packageManager.getPackageInfo(appContext.packageName, 0).lastUpdateTime
    } catch (e: Exception) {
        0L
    }

    /* ───── قفل PIN ───── */
    private fun hash(pin: String, salt: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest("alghazi|$salt|$pin".toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    fun setPin(pin: String) {
        pinSalt = newId()
        pinHash = hash(pin, pinSalt)
        prefs.edit().putString("pin", pinHash).putString("salt", pinSalt).apply()
    }

    fun clearPin() {
        pinHash = ""; pinSalt = ""
        prefs.edit().remove("pin").remove("salt").apply()
        locked = false
    }

    fun checkPin(pin: String): Boolean = pinHash.isNotEmpty() && hash(pin, pinSalt) == pinHash

    /* ───── التحميل والحفظ ───── */
    private fun load() {
        if (!file.exists()) return
        try {
            val o = JSONObject(file.readText())
            projects.addAll(Codec.projectsFrom(o.optJSONArray("projects") ?: JSONArray()))
            reports.addAll(Codec.reportsFrom(o.optJSONArray("invoices") ?: JSONArray()))
        } catch (e: Exception) {
            // لا نكتب فوق بيانات تالفة قبل حفظ نسخة منها
            loadError = true
            try { file.copyTo(File(ctx.filesDir, "data.corrupt.${System.currentTimeMillis()}.json"), true) } catch (_: Exception) {}
            projects.clear(); reports.clear()
        }
    }

    /** يرقّم الكشوف القديمة (بلا رقم) تسلسلياً بحسب تاريخ الإنشاء دون المساس بالأرقام الموجودة. */
    private fun migrateNumbers() {
        if (reports.none { it.no <= 0 }) return
        var next = (reports.maxOfOrNull { it.no } ?: 0) + 1
        val order = reports.indices.filter { reports[it].no <= 0 }.sortedBy { reports[it].created }
        for (ix in order) { reports[ix] = reports[ix].copy(no = next); next++ }
        if (!loadError) persist()
    }

    fun nextNo(): Int = (reports.maxOfOrNull { it.no } ?: 0) + 1

    private fun dataObject(): JSONObject = JSONObject()
        .put("projects", JSONArray().also { a -> projects.forEach { a.put(Codec.toJson(it)) } })
        .put("invoices", JSONArray().also { a -> reports.forEach { a.put(Codec.toJson(it)) } })

    /** كتابة ذرّية: ملف مؤقت ثم إعادة تسمية، مع مزامنة القرص. يعيد false عند فشل التخزين. */
    private fun persist(): Boolean {
        return try {
            val tmp = File(ctx.filesDir, "data.json.tmp")
            FileOutputStream(tmp).use { os ->
                os.write(dataObject().toString().toByteArray(Charsets.UTF_8))
                os.flush()
                try { os.fd.sync() } catch (_: Exception) {}
            }
            if (!tmp.renameTo(file)) {
                file.writeBytes(tmp.readBytes())
                tmp.delete()
            }
            saveError = false
            true
        } catch (e: Throwable) {
            saveError = true
            false
        }
    }

    fun clearSaveError() { saveError = false }

    /* ───── المشاريع ───── */
    fun saveProject(p: Project): Boolean {
        val ix = projects.indexOfFirst { it.id == p.id }
        if (ix >= 0) projects[ix] = p else projects.add(0, p)
        // الربط: تعديل المشروع يحدّث بيانات تقاريره
        for (i in reports.indices) {
            val r = reports[i]
            if (r.projectId == p.id) reports[i] = r.copy(project = p.name, client = p.client, location = p.location)
        }
        return persist()
    }

    fun deleteProject(id: String) {
        for (i in reports.indices) {
            if (reports[i].projectId == id) reports[i] = reports[i].copy(projectId = "")
        }
        projects.removeAll { it.id == id }
        persist()
    }

    fun reportsOf(projectId: String): List<Report> = reports.filter { it.projectId == projectId }

    /* ───── التقارير ───── */
    fun saveReport(r: Report): Report {
        val ix = reports.indexOfFirst { it.id == r.id }
        val saved = if (r.no <= 0) r.copy(no = if (ix >= 0 && reports[ix].no > 0) reports[ix].no else nextNo()) else r
        if (ix >= 0) reports[ix] = saved else reports.add(0, saved)
        persist()
        return saved
    }

    fun deleteReport(id: String) {
        reports.removeAll { it.id == id }
        persist()
    }

    fun duplicateReport(id: String) {
        val r = reports.firstOrNull { it.id == id } ?: return
        val now = System.currentTimeMillis()
        val c = r.copy(
            id = newId(), date = today(), created = now, updated = now, no = nextNo(),
            sections = r.sections.map { s -> s.copy(id = newId(), items = s.items.map { it.copy(id = newId()) }) },
        )
        reports.add(0, c)
        persist()
    }

    fun wipe() {
        safetySnapshot()
        projects.clear(); reports.clear()
        persist()
    }

    /* ───── التراجع عن الحذف + نسخ الأمان الداخلية ───── */
    fun snapshot(): String = dataObject().toString()

    fun restoreSnapshot(text: String): Boolean = try {
        val d = JSONObject(text)
        val np = Codec.projectsFrom(d.getJSONArray("projects"))
        val nr = Codec.reportsFrom(d.getJSONArray("invoices"))
        projects.clear(); projects.addAll(np)
        reports.clear(); reports.addAll(nr)
        persist()
        true
    } catch (e: Exception) {
        false
    }

    /** يحفظ نسخة أمان داخلية قبل أي عملية خطرة (استعادة/مسح). يحتفظ بآخر 5. */
    fun safetySnapshot() {
        if (projects.isEmpty() && reports.isEmpty()) return
        try {
            safetyDir.mkdirs()
            File(safetyDir, "data-${System.currentTimeMillis()}.json").writeText(dataObject().toString())
            safetyDir.listFiles()?.sortedByDescending { it.name }?.drop(5)?.forEach { it.delete() }
        } catch (_: Exception) {
        }
    }

    fun lastSafety(): File? = safetyDir.listFiles()?.filter { it.name.startsWith("data-") }?.maxByOrNull { it.name }

    fun safetyTime(): Long = lastSafety()?.name?.removePrefix("data-")?.removeSuffix(".json")?.toLongOrNull() ?: 0L

    fun restoreLastSafety(): Boolean {
        val f = lastSafety() ?: return false
        val text = try { f.readText() } catch (e: Exception) { return false }
        return restoreSnapshot(text)
    }

    /* ───── النسخ الاحتياطي (نفس صيغة نسخة الويب + بصمة سلامة) ───── */
    private fun digest(p: List<Project>, r: List<Report>): String {
        val md = MessageDigest.getInstance("SHA-256")
        for (x in p) md.update(Codec.toJson(x).toString().toByteArray(Charsets.UTF_8))
        md.update(byteArrayOf(0))
        for (x in r) md.update(Codec.toJson(x).toString().toByteArray(Charsets.UTF_8))
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun backupJson(): String {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return JSONObject()
            .put("app", "AL GHAZI PRO").put("version", 3)
            .put("exported", iso.format(Date()))
            .put("counts", JSONObject().put("projects", projects.size).put("invoices", reports.size))
            .put("checksum", digest(projects.toList(), reports.toList()))
            .put("data", dataObject())
            .toString(2)
    }

    /** يفحص النسخة دون تطبيقها: العدد + سلامة البصمة. null إن لم تكن نسخة صالحة. */
    fun peek(text: String): BackupInfo? = try {
        val root = JSONObject(text)
        val d = root.optJSONObject("data") ?: root
        val pa = d.optJSONArray("projects")
        val ra = d.optJSONArray("invoices")
        if (pa == null || ra == null) null else {
            val sum = root.optString("checksum", "")
            val verified: Boolean? = if (sum.isEmpty()) null else
                (digest(Codec.projectsFrom(pa), Codec.reportsFrom(ra)) == sum)
            BackupInfo(pa.length(), ra.length(), verified, root.optString("exported", ""))
        }
    } catch (e: Exception) {
        null
    }

    /** يستعيد النسخة بعد أخذ نسخة أمان. يرفض النسخ التالفة (البصمة لا تطابق). */
    fun importJson(text: String): Boolean = try {
        val root = JSONObject(text)
        val d = root.optJSONObject("data") ?: root
        val np = Codec.projectsFrom(d.getJSONArray("projects"))
        val nr = Codec.reportsFrom(d.getJSONArray("invoices"))
        val sum = root.optString("checksum", "")
        if (sum.isNotEmpty() && digest(np, nr) != sum) false else {
            safetySnapshot()
            projects.clear(); projects.addAll(np)
            reports.clear(); reports.addAll(nr)
            migrateNumbers()
            persist()
            true
        }
    } catch (e: Exception) {
        false
    }
}
