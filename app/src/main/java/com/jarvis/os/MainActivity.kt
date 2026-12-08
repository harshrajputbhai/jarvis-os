package com.jarvis.os

import android.graphics.Color
import android.os.Bundle
import android.os.Looper
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.jarvis.os.ui.hud.JarvisHudApp
import java.io.File

class MainActivity : ComponentActivity() {
    @Volatile private var drawn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val crashFile = File(filesDir, "last_crash.txt")
        val prev = if (crashFile.exists()) crashFile.readText() else null
        if (!prev.isNullOrBlank()) {
            crashFile.delete()
            val tv = TextView(this)
            tv.text = "PREVIOUS LOG:\n\n" + prev
            tv.setTextColor(Color.parseColor("#FF5252"))
            tv.textSize = 12f
            tv.setPadding(36, 64, 36, 36)
            tv.setBackgroundColor(Color.parseColor("#060B14"))
            val sv = ScrollView(this)
            sv.addView(tv)
            setContentView(sv)
            return
        }
        Thread {
            try { Thread.sleep(8000) } catch (_: Exception) {}
            if (!drawn) {
                val trace = Looper.getMainLooper().thread.stackTrace.joinToString("\n")
                crashFile.writeText("MAIN THREAD STUCK:\n" + trace)
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }.start()
        setContent { JarvisHudApp() }
        window.decorView.post { drawn = true }
    }
}
