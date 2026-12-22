package com.waitingforrain.cetvocab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Audio.init(this)
        val data = AppData(this)
        val holder = Holder(data)
        setContent {
            var ready by remember { mutableStateOf(false) }
            var darkOverride by remember { mutableStateOf<Boolean?>(null) }
            val systemDark = isSystemInDarkTheme()
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    data.repo.loadAll()
                    loadCachedBanks(data)
                }
                if (data.loadNative()) {
                    ready = true
                } else {
                    Migration(this@MainActivity, data) { ok, msg ->
                        if (!ok) { holder.migrationFailed = true; holder.migrationMsg = msg }
                        else if (msg.isNotEmpty()) holder.migrationMsg = msg
                        data.normalize()
                        if (ok) data.save() // 失败不落盘，保留旧数据下次启动可重试迁移
                        ready = true; holder.bump()
                    }.start()
                }
            }
            val prefDark = when (data.prefs.optString("cet-theme")) {
                "dark" -> true; "light" -> false; else -> null }
            val dark = darkOverride ?: prefDark ?: systemDark
            Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF0A0A0E) else Color(0xFFF2F2F4))) {
                // 在 Box 内容作用域内读 version 并订阅，否则 bump 后 when 不重组（开屏卡死）
                val v = holder.version
                when {
                    !ready -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("正在准备词库…", color = if (dark) Color.White else Color.Black) }
                    v >= 0 && !holder.splashDone && data.prefs.optString("cet-skip-splash") != "on" ->
                        Splash { holder.splashDone = true; holder.bump() }
                    else -> AppRoot(data, holder, dark) {
                        val next = !dark
                        darkOverride = next
                        data.prefs.put("cet-theme", if (next) "dark" else "light")
                        data.save(); holder.bump()
                    }
                }
            }
        }
    }
    override fun onPause() {
        super.onPause(); Audio.stop()
    }
}
