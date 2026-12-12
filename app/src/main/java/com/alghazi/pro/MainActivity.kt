package com.alghazi.pro

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/** يسجّل الإغلاقات غير المتوقعة (عدد + آخر خطأ) ثم يترك النظام يتعامل معها كالمعتاد. */
object CrashLog {
    fun install(ctx: Context) {
        val app = ctx.applicationContext
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val p = app.getSharedPreferences("alghazi_pro", Context.MODE_PRIVATE)
                p.edit().putInt("crashes", p.getInt("crashes", 0) + 1)
                    .putString("lastCrash", System.currentTimeMillis().toString() + " " + e.javaClass.simpleName + ": " + (e.message ?: "")).commit()
            } catch (_: Throwable) {
            }
            prev?.uncaughtException(t, e)
        }
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var repo: Repo
    private var stoppedAt = 0L
    private var startedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        enableEdgeToEdge()
        repo = Repo(applicationContext)
        if (!Session.counted) { Session.counted = true; repo.noteLaunch() }
        setContent { AlGhaziApp(repo) }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = System.currentTimeMillis()
        if (startedAt > 0L) repo.addUsage(stoppedAt - startedAt)
        startedAt = 0L
    }

    override fun onStart() {
        super.onStart()
        startedAt = System.currentTimeMillis()
        if (stoppedAt > 0L && repo.pinHash.isNotEmpty() && System.currentTimeMillis() - stoppedAt > 30_000L) repo.locked = true
    }
}
