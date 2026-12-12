package com.alghazi.pro

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** مخزن البيانات الوحيد: ملف JSON داخل التطبيق + إعدادات SharedPreferences. */
class Repo(private val ctx: Context) {
    val appContext: Context = ctx.applicationContext
    val projects = mutableStateListOf<Project>()
    val reports = mutableStateListOf<Report>()

    private val prefs: SharedPreferences = ctx.getSharedPreferences("alghazi_pro", Context.MODE_PRIVATE)
    private val file = File(ctx.filesDir, "data.json")

    var loadError by mutableStateOf(false)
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

    /** هل الشاشة مقفلة الآن؟ (تُفعَّل عند الفتح وبعد ترك التطبيق مدة). */
    var locked by mutableStateOf(pinHash.isNotEmpty())

    init {
        load()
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

    private fun dataObject(): JSONObject = JSONObject()
        .put("projects", JSONArray().also { a -> projects.forEach { a.put(Codec.toJson(it)) } })
        .put("invoices", JSONArray().also { a -> reports.forEach { a.put(Codec.toJson(it)) } })

    private fun persist() {
        try {
            val tmp = File(ctx.filesDir, "data.json.tmp")
            tmp.writeText(dataObject().toString())
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    /* ───── المشاريع ───── */
    fun saveProject(p: Project) {
        val ix = projects.indexOfFirst { it.id == p.id }
        if (ix >= 0) projects[ix] = p else projects.add(0, p)
        // الربط: تعديل المشروع يحدّث بيانات تقاريره
        for (i in reports.indices) {
            val r = reports[i]
            if (r.projectId == p.id) reports[i] = r.copy(project = p.name, client = p.client, location = p.location)
        }
        persist()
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
    fun saveReport(r: Report) {
        val ix = reports.indexOfFirst { it.id == r.id }
        if (ix >= 0) reports[ix] = r else reports.add(0, r)
        persist()
    }

    fun deleteReport(id: String) {
        reports.removeAll { it.id == id }
        persist()
    }

    fun duplicateReport(id: String) {
        val r = reports.firstOrNull { it.id == id } ?: return
        val now = System.currentTimeMillis()
        val c = r.copy(
            id = newId(), date = today(), created = now, updated = now,
            sections = r.sections.map { s -> s.copy(id = newId(), items = s.items.map { it.copy(id = newId()) }) },
        )
        reports.add(0, c)
        persist()
    }

    fun wipe() {
        projects.clear(); reports.clear()
        persist()
    }

    /* ───── النسخ الاحتياطي (نفس صيغة نسخة الويب) ───── */
    fun backupJson(): String {
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        return JSONObject()
            .put("app", "AL GHAZI PRO").put("version", 2)
            .put("exported", iso.format(Date()))
            .put("data", dataObject())
            .toString(2)
    }

    /** يعيد (عدد المشاريع، عدد التقارير) إن كان النص نسخة صالحة، وإلا null. */
    fun peek(text: String): Pair<Int, Int>? = try {
        val root = JSONObject(text)
        val d = root.optJSONObject("data") ?: root
        val p = d.optJSONArray("projects")
        val r = d.optJSONArray("invoices")
        if (p == null || r == null) null else Pair(p.length(), r.length())
    } catch (e: Exception) {
        null
    }

    fun importJson(text: String): Boolean = try {
        val root = JSONObject(text)
        val d = root.optJSONObject("data") ?: root
        val np = Codec.projectsFrom(d.getJSONArray("projects"))
        val nr = Codec.reportsFrom(d.getJSONArray("invoices"))
        projects.clear(); projects.addAll(np)
        reports.clear(); reports.addAll(nr)
        persist()
        true
    } catch (e: Exception) {
        false
    }
}
