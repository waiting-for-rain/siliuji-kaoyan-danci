package com.waitingforrain.cetvocab

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

// 旧版数据读取（v1.39 恢复版）：隐藏 WebView 以旧版同源打开空白页，
// 读 localStorage 全部键（主状态 cetwords-v1 及 cet-palette/cet-theme/cet-haptics/
// cet-skip-splash/cet-article-cache/cet-article-reported-<日期> 等）+ IndexedDB cetvocab-db 短文。
// 只读不写、旧数据不删除；合并与落盘在 Restore.kt。读不到时区分「不存在」与「失败」，
// 调用方据此提示且绝不清空现有原生数据（旧版已卸载时数据通常已随卸载清除）。
class OldDataReader(private val ctx: Context, private val onDone: (OldDataResult) -> Unit) {
    private var webView: WebView? = null
    private var finished = false
    private var originIdx = 0
    private val origins = listOf("https://localhost/", "http://localhost/")

    inner class Bridge {
        @JavascriptInterface
        fun result(json: String) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { handle(json) }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun start() = loadOrigin()

    @SuppressLint("SetJavaScriptEnabled")
    private fun loadOrigin() {
        try {
            val wv = WebView(ctx); webView = wv
            wv.settings.javaScriptEnabled = true
            wv.settings.domStorageEnabled = true
            wv.settings.databaseEnabled = true
            wv.addJavascriptInterface(Bridge(), "NativeBridge")
            wv.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    view?.evaluateJavascript(JS, null)
                }
            }
            wv.loadDataWithBaseURL(origins[originIdx], "<html><body></body></html>",
                "text/html", "UTF-8", null)
            val idx = originIdx
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (!finished && idx == originIdx)
                    finish(OldDataResult.Failed("读取旧数据超时。"))
            }, 8000)
        } catch (e: Exception) {
            finish(OldDataResult.Failed("旧数据读取启动失败。"))
        }
    }

    private fun handle(json: String) {
        if (finished) return
        try {
            val root = JSONObject(json)
            val ls = root.optJSONObject("ls") ?: JSONObject()
            val stateText = ls.optString("cetwords-v1")
            if (stateText.isEmpty()) {
                // 当前源无旧进度：再试下一个源（旧版 scheme 差异兜底），都没有才判定不存在
                if (originIdx < origins.lastIndex) {
                    originIdx++
                    try { webView?.destroy() } catch (e: Exception) { }
                    loadOrigin(); return
                }
                finish(OldDataResult.NotFound(
                    "旧版存储中没有学习进度记录，可能已随卸载或清除数据被删除。"))
                return
            }
            val old = JSONObject(stateText)
            val prefs = JSONObject()
            for (k in ls.keys()) if (k != "cetwords-v1") prefs.put(k, ls.optString(k))
            val articles = root.optJSONObject("articles") ?: JSONObject()
            finish(OldDataResult.Found(old, prefs, articles))
        } catch (e: Exception) {
            finish(OldDataResult.Failed("旧数据解析失败。"))
        }
    }
    private fun finish(result: OldDataResult) {
        if (finished) return; finished = true
        try { webView?.destroy() } catch (e: Exception) { }
        onDone(result)
    }
    companion object {
        const val JS = """
(function(){
  var out={ls:{},articles:{}};
  try{ for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);out.ls[k]=localStorage.getItem(k);} }catch(e){}
  function send(){ try{ NativeBridge.result(JSON.stringify(out)); }catch(e){} }
  try{
    var req=indexedDB.open('cetvocab-db');
    req.onerror=function(){send();};
    req.onsuccess=function(){
      var db=req.result;
      if(!db.objectStoreNames.contains('articles')){send();return;}
      var tx=db.transaction('articles','readonly');
      var cur=tx.objectStore('articles').openCursor();
      cur.onsuccess=function(ev){ var c=ev.target.result;
        if(c){ if(c.value&&c.value.date&&c.value.article) out.articles[c.value.date]=c.value.article; c.continue(); }
        else send(); };
      cur.onerror=function(){send();};
    };
  }catch(e){ send(); }
})();
"""
    }
}
