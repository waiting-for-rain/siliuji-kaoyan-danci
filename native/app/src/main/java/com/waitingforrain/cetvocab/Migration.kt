package com.waitingforrain.cetvocab

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import org.json.JSONObject

// 首次启动迁移：隐藏 WebView 以现版同源 https://localhost/ 打开空白页，
// 读 localStorage 全部键 + IndexedDB articles，计数对账后写入原生存储。
// 失败保留旧数据不覆盖、提示可重试；旧 WebView 数据不删除（回退保险）。
class Migration(private val ctx: Context, private val data: AppData,
                private val onDone: (Boolean, String) -> Unit) {
    private var webView: WebView? = null
    private var finished = false

    inner class Bridge {
        @JavascriptInterface
        fun result(json: String) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { handle(json) }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun start() {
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
            wv.loadDataWithBaseURL("https://localhost/", "<html><body></body></html>",
                "text/html", "UTF-8", null)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (!finished) finish(false, "读取旧数据超时，可稍后重试；旧数据未动。")
            }, 15000)
        } catch (e: Exception) {
            finish(false, "迁移启动失败，可重试；旧数据未动。")
        }
    }

    private fun handle(json: String) {
        if (finished) return
        try {
            val root = JSONObject(json)
            val ls = root.optJSONObject("ls") ?: JSONObject()
            val stateText = ls.optString("cetwords-v1")
            if (stateText.isEmpty()) { finish(true, ""); return } // 全新安装
            val old = JSONObject(stateText)
            // 计数对账
            var learned = 0; var unf = 0
            val prog = old.optJSONObject("progress")
            if (prog != null) for (pk in prog.keys()) {
                val rows = prog.optJSONObject(pk) ?: continue
                for (w in rows.keys()) { val r = rows.optJSONObject(w) ?: continue
                    if (r.optBoolean("seen")) learned++
                    if (r.optBoolean("unfamiliar")) unf++ }
            }
            data.state = old
            for (k in ls.keys()) if (k != "cetwords-v1") data.prefs.put(k, ls.optString(k))
            val arts = root.optJSONObject("articles")
            if (arts != null) for (d in arts.keys()) data.articles.put(d, arts.optJSONObject(d))
            data.normalize()
            // 对账复核：迁移后计数须一致
            var learned2 = 0; var unf2 = 0
            val prog2 = data.state.optJSONObject("progress")
            if (prog2 != null) for (pk in prog2.keys()) {
                val rows = prog2.optJSONObject(pk) ?: continue
                for (w in rows.keys()) { val r = rows.optJSONObject(w) ?: continue
                    if (r.optBoolean("seen")) learned2++
                    if (r.optBoolean("unfamiliar")) unf2++ }
            }
            if (learned != learned2 || unf != unf2) {
                finish(false, "迁移对账不一致，已保留旧数据，可重试。"); return
            }
            data.save(); data.saveArticles()
            data.store.write("migrated.flag", "1")
            finish(true, "已迁移旧进度：已学 $learned 词 · 生疏 $unf 词")
        } catch (e: Exception) {
            finish(false, "迁移失败，已保留旧数据，可重试。")
        }
    }
    private fun finish(ok: Boolean, msg: String) {
        if (finished) return; finished = true
        try { webView?.destroy() } catch (e: Exception) { }
        onDone(ok, msg)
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
