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
            val versionTop = holder.version // 恢复合并改了主题偏好后重读
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) {
                    data.repo.loadAll()
                    loadCachedBanks(data)
                }
                data.loadNative() // 无原生数据时用默认状态，不先落盘
                data.normalize()
                if (data.store.exists("restore139.done")) {
                    ready = true
                } else {
                    // v1.39 恢复版首启：强制重读旧版 WebView 数据并只增合并，
                    // 结果弹窗明示计数；读不到明确提示且不清空现有数据，
                    // 并提供恢复词表尽力导入。之后可在设置内手动重复触发。
                    startOldRestore(data, holder, firstLaunch = true) { ready = true }
                }
            }
            val prefDark = when (data.themeMode()) {
                "dark" -> true; "light" -> false; else -> null } // auto 跟随系统
            val dark = darkOverride ?: prefDark ?: systemDark
            Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF171A1F) else Color(0xFFF4F5F3))) {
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
                            .put("cet-theme-mode", if (next) "dark" else "light")
                        data.save(); holder.bump()
                    }
                }
            }
            if (versionTop < 0) return@setContent
        }
    }
    // 不允许后台播放：切后台/锁屏直接打断停止全部音频，回到前台不自动续播
    override fun onPause() {
        super.onPause(); interruptAllAudio()
    }
}
