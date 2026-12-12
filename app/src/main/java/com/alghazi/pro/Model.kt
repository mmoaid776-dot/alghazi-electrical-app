package com.alghazi.pro

import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/* ───────── ثوابت (نفس نظام إدخال البيانات في النسخة السابقة) ───────── */

val STATUSES = listOf("لم يبدأ", "قيد التنفيذ", "مكتمل", "متوقف")
val WORK_TYPES = listOf("تسحيب", "بياض", "سواد", "حر", "كامل")
val UNITS = listOf("قطعة", "متر", "لفة", "علبة", "كرتونة", "نقطة", "طقم", "كيس")
const val T_MAT = "materials"
const val T_PTS = "points"

object Brand {
    const val NAME = "المركز التقني للكهرباء"
    const val SHORT = "المركز التقني"
    const val EN = "TECHNICAL CENTER FOR ELECTRICITY"
    const val SLOGAN = "الإبداع أسلوبنا... والإتقان هويتنا"
    const val SUB = "هندسة كهربائية ... بإضاءة أجمل"
    const val SERVICES = "هندسة لوحات • تمديد وصيانة • أنظمة إنارة وحماية"
    const val PHONE = "+963 940 834 719"
    const val WA = "963940834719"
    const val PHONE_NAME = "أبو مؤيد"
    const val PHONE2 = "+963 983 166 128"
    const val WA2 = "963983166128"
    const val PHONE2_NAME = "مؤيد"
    const val EMAIL = "mmoaid776@gmail.com"
    const val AREAS = "الرقة - الطبقة"
    const val MANAGER = "غازي أبو مؤيد"
}

/* ───────── النماذج ───────── */

data class Project(
    val id: String,
    val name: String,
    val client: String,
    val location: String,
    val type: String,
    val status: String,
    val notes: String,
    val created: Long,
    val updated: Long,
)

data class Item(val id: String, val name: String, val qty: Double, val unit: String)

data class Section(val id: String, val name: String, val items: List<Item>)

data class Report(
    val id: String,
    val type: String,
    val projectId: String,
    val client: String,
    val project: String,
    val location: String,
    val date: String,
    val notes: String,
    val sections: List<Section>,
    val created: Long,
    val updated: Long,
    /** رقم الكشف التسلسلي التلقائي (0 = لم يُرقَّم بعد). */
    val no: Int = 0,
)

data class AggRow(val name: String, val qty: Double, val unit: String)

/* ───────── أدوات ───────── */

fun newId(): String =
    System.currentTimeMillis().toString(36) + Random.nextInt(1679616).toString(36)

/** رقم الكشف بأربع خانات (0007). */
fun fmtNo(n: Int): String = if (n <= 0) "—" else n.toString().padStart(4, '0')

fun today(): String = SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())

fun defaultUnit(type: String): String = if (type == T_PTS) "نقطة" else "قطعة"

fun fmt(n: Double): String {
    val r = Math.round(n * 100) / 100.0
    return if (r % 1.0 == 0.0) r.toLong().toString() else r.toString()
}

/** يقبل الأرقام العربية والفاصلة العربية ويعيد رقماً غير سالب. */
fun parseQty(s: String): Double {
    val sb = StringBuilder()
    for (c in s.trim()) {
        when {
            c in '٠'..'٩' -> sb.append('0' + (c - '٠'))
            c == '٫' || c == ',' || c == '،' -> sb.append('.')
            else -> sb.append(c)
        }
    }
    return (sb.toString().toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
}

fun itemUnit(i: Item, type: String): String = i.unit.trim().ifEmpty { defaultUnit(type) }

/** تجميع العناصر المتشابهة (الاسم + الوحدة) من كل الأقسام، مرتبة أبجدياً. */
fun aggregate(r: Report): List<AggRow> {
    val m = LinkedHashMap<String, AggRow>()
    val ws = Regex("\\s+")
    for (s in r.sections) {
        for (it0 in s.items) {
            val n = it0.name.trim()
            if (n.isEmpty()) continue
            val u = itemUnit(it0, r.type)
            val key = n.lowercase().replace(ws, " ") + "|" + u.lowercase().replace(ws, " ")
            val old = m[key]
            m[key] = AggRow(old?.name ?: n, (old?.qty ?: 0.0) + it0.qty, u)
        }
    }
    val col = Collator.getInstance(Locale("ar"))
    return m.values.sortedWith { a, b ->
        val c = col.compare(a.name, b.name)
        if (c != 0) c else col.compare(a.unit, b.unit)
    }
}

fun unitSummary(items: List<Item>, type: String, namedOnly: Boolean): String {
    val m = LinkedHashMap<String, Double>()
    for (i in items) {
        if (namedOnly && i.name.trim().isEmpty()) continue
        val u = itemUnit(i, type)
        m[u] = (m[u] ?: 0.0) + i.qty
    }
    return if (m.isEmpty()) "0" else m.entries.joinToString(" • ") { "${fmt(it.value)} ${it.key}" }
}

fun quantitySummary(r: Report): String =
    unitSummary(r.sections.flatMap { it.items }, r.type, true)

fun totalQty(r: Report): Double = r.sections.sumOf { s -> s.items.sumOf { it.qty } }

/* ───────── JSON (متوافق مع نسخة الويب القديمة) ───────── */

private fun JSONObject.str(k: String): String = if (isNull(k)) "" else optString(k, "")

/** يضمن معرّفاً غير مكرر (بيانات قديمة قد تحوي تكراراً، والقوائم تحتاج مفاتيح فريدة). */
private fun uniq(seen: MutableSet<String>, id: String): String {
    var x = if (id.isEmpty() || id in seen) newId() else id
    while (x in seen) x = newId()
    seen.add(x)
    return x
}

object Codec {
    fun projectsFrom(a: JSONArray): List<Project> {
        val seen = HashSet<String>()
        return (0 until a.length()).map { idx ->
            val o = a.getJSONObject(idx)
            val created = o.optLong("created", System.currentTimeMillis())
            Project(
                id = uniq(seen, o.str("id")),
                name = o.str("name"),
                client = o.str("client"),
                location = o.str("location"),
                type = o.str("type").ifEmpty { "تسحيب" },
                status = o.str("status").ifEmpty { "قيد التنفيذ" },
                notes = o.str("notes"),
                created = created,
                updated = o.optLong("updated", created),
            )
        }
    }

    fun reportsFrom(a: JSONArray): List<Report> {
        val seen = HashSet<String>()
        return (0 until a.length()).map { idx ->
            val o = a.getJSONObject(idx)
            val secs = o.optJSONArray("sections") ?: JSONArray()
            val created = o.optLong("created", System.currentTimeMillis())
            val inner = HashSet<String>()
            val rid = uniq(seen, o.str("id"))
            val sections = (0 until secs.length()).map { si ->
                val so = secs.getJSONObject(si)
                val its = so.optJSONArray("items") ?: JSONArray()
                val sid = uniq(inner, so.str("id"))
                val items = (0 until its.length()).map { ii ->
                    val io = its.getJSONObject(ii)
                    val q = io.optDouble("qty", 0.0)
                    Item(
                        id = uniq(inner, io.str("id")),
                        name = io.str("name"),
                        qty = if (q.isNaN() || q < 0) 0.0 else q,
                        unit = io.str("unit"),
                    )
                }
                Section(id = sid, name = so.str("name"), items = items)
            }
            Report(
                id = rid,
                type = o.str("type").ifEmpty { T_MAT },
                projectId = o.str("projectId"),
                client = o.str("client"),
                project = o.str("project"),
                location = o.str("location"),
                date = o.str("date"),
                notes = o.str("notes"),
                sections = sections,
                created = created,
                updated = o.optLong("updated", created),
                no = o.optInt("no", 0).coerceAtLeast(0),
            )
        }
    }

    fun toJson(p: Project): JSONObject = JSONObject()
        .put("id", p.id).put("name", p.name).put("client", p.client).put("location", p.location)
        .put("type", p.type).put("status", p.status).put("notes", p.notes)
        .put("created", p.created).put("updated", p.updated)

    fun toJson(r: Report): JSONObject = JSONObject()
        .put("id", r.id).put("type", r.type).put("projectId", r.projectId)
        .put("client", r.client).put("project", r.project).put("location", r.location)
        .put("date", r.date).put("notes", r.notes)
        .put("created", r.created).put("updated", r.updated).put("no", r.no)
        .put("sections", JSONArray().also { sa ->
            for (s in r.sections) {
                sa.put(JSONObject().put("id", s.id).put("name", s.name).put("items", JSONArray().also { ia ->
                    for (i in s.items) {
                        ia.put(JSONObject().put("id", i.id).put("name", i.name).put("qty", i.qty).put("unit", i.unit))
                    }
                }))
            }
        })
}
