package cn.ju0.rainbowpan.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http

/**
 * 通用预览页。
 *
 * 图片 / 视频 / 音频 / 文本 都交给 WebView 渲染：
 *  - 图片：自带双指缩放、双击放大
 *  - 视频：<video controls> 走系统解码器，支持进度拖动
 *  - 音频：<audio controls>
 *  - 文本：等宽 <pre>，可滚动
 *
 * 为什么不自己写播放器：系统解码器覆盖面最广，WebView 的视频控件已经够用，
 * 引入 ExoPlayer 会让包体积涨 2MB 以上，收益不明显。
 */
class PreviewActivity : ComponentActivity() {

    private var web: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val hash = intent.getStringExtra(EXTRA_HASH) ?: run { finish(); return }
        val type = intent.getStringExtra(EXTRA_TYPE) ?: ""
        val name = intent.getStringExtra(EXTRA_NAME) ?: "预览"
        var pwd = intent.getStringExtra(EXTRA_PWD) ?: ""

        setTitle(name)

        val root = FrameLayout(this)
        val wv = WebView(this)
        root.addView(
            wv,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        setContentView(root)
        web = wv

        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = true
            displayZoomControls = false
            mediaPlaybackRequiresUserGesture = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        wv.webChromeClient = WebChromeClient()
        wv.webViewClient = WebViewClient()

        // 探测密码必须在后台线程：主线程网络请求会抛 NetworkOnMainThreadException 直接闪退
        fun probeThen(onReady: (Boolean) -> Unit) {
            if (pwd.isNotEmpty()) {
                onReady(false)
                return
            }
            Thread {
                var need = false
                try {
                    val probe = Http.get(Config.site + "file.php?hash=" + hash)
                    need = probe.body.contains("请输入密码") ||
                        probe.body.contains("请先输入文件密码")
                } catch (_: Throwable) {
                    need = false
                }
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) onReady(need)
                }
            }.start()
        }

        fun render(pw: String) {
            val base = Config.site
            val src = base + "view.php/" + hash + "." + type.ifEmpty { "file" } +
                if (pw.isNotEmpty()) "?pwd=" + Uri.encode(pw) else ""

        val html = when (type.lowercase()) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico" -> pageImage(src, name)
            "mp4", "webm", "mov", "m4v", "3gp", "mkv", "flv", "avi" -> pageVideo(src, name)
            "mp3", "wav", "ogg", "m4a", "flac", "aac" -> pageAudio(src, name)
            "txt", "md", "json", "log", "csv", "xml", "yml", "yaml", "ini", "conf",
            "js", "css", "html", "php", "java", "kt", "py", "sh", "sql" -> pageText(src, name)
            else -> pageOther(src, name)
        }
            wv.loadDataWithBaseURL(base, html, "text/html", "UTF-8", null)
        }

        probeThen { need ->
            if (need) {
                showPasswordPrompt { pw ->
                    pwd = pw
                    render(pw)
                }
            } else {
                render(pwd)
            }
        }
    }

    private fun showPasswordPrompt(onOk: (String) -> Unit) {
        val builder = android.app.AlertDialog.Builder(this)
        val input = android.widget.EditText(this).apply {
            hint = "请输入文件密码"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        builder.setTitle("该文件需要密码")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("确定") { _, _ -> onOk(input.text.toString().trim()) }
            .setNegativeButton("取消") { _, _ -> finish() }
            .show()
    }

    override fun onDestroy() {
        web?.let {
            it.loadUrl("about:blank")
            it.destroy()
        }
        web = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_HASH = "hash"
        const val EXTRA_TYPE = "type"
        const val EXTRA_NAME = "name"
        const val EXTRA_PWD = "pwd"

        fun intent(
            activity: ComponentActivity?,
            hash: String,
            type: String,
            name: String,
            pwd: String = ""
        ): Intent? {
            val ctx = activity ?: return null
            return Intent(ctx, PreviewActivity::class.java)
                .putExtra(EXTRA_HASH, hash)
                .putExtra(EXTRA_TYPE, type)
                .putExtra(EXTRA_NAME, name)
                .putExtra(EXTRA_PWD, pwd)
        }
    }
}

private fun shell(title: String, body: String, extraCss: String = "") = """
<!doctype html>
<html><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,user-scalable=yes">
<title>${esc(title)}</title>
<style>
  html,body{margin:0;padding:0;background:#0f1115;color:#e6e8ee;
    font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,"PingFang SC",sans-serif;}
  .wrap{display:flex;align-items:center;justify-content:center;min-height:100vh;}
  $extraCss
</style>
</head><body>$body</body></html>
"""

private fun pageImage(src: String, title: String) = shell(
    title,
    """<div class="wrap"><img src="${esc(src)}" style="max-width:100%;height:auto;display:block"></div>""",
    "img{max-width:100vw;max-height:100vh;object-fit:contain}"
)

private fun pageVideo(src: String, title: String) = shell(
    title,
    """<div class="wrap"><video src="${esc(src)}" controls autoplay playsinline
        style="width:100%;max-height:100vh"></video></div>""",
    "video{background:#000}"
)

private fun pageAudio(src: String, title: String) = shell(
    title,
    """<div class="wrap" style="flex-direction:column;gap:18px">
        <div style="font-size:15px;opacity:.8">${esc(title)}</div>
        <audio src="${esc(src)}" controls autoplay style="width:82%"></audio>
       </div>"""
)

private fun pageText(src: String, title: String) = shell(
    title,
    """<pre id="c" style="margin:0;padding:16px;white-space:pre-wrap;word-break:break-all;
        font-family:ui-monospace,Menlo,Consolas,monospace;font-size:13px;line-height:1.55">读取中…</pre>
       <script>
         fetch("${esc(src)}").then(function(r){return r.text()})
           .then(function(t){document.getElementById("c").textContent=t})
           .catch(function(e){document.getElementById("c").textContent="读取失败："+e});
       </script>"""
)

private fun pageOther(src: String, title: String) = shell(
    title,
    """<div class="wrap" style="flex-direction:column;gap:16px;padding:24px;text-align:center">
        <div style="font-size:44px">📄</div>
        <div style="font-size:15px">${esc(title)}</div>
        <div style="font-size:12px;opacity:.6">该格式不支持内嵌预览</div>
        <a href="${esc(src)}" style="margin-top:8px;padding:10px 22px;border-radius:8px;
           background:#4f8bff;color:#fff;text-decoration:none;font-size:13px">下载文件</a>
       </div>"""
)

private fun esc(s: String): String = s
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
