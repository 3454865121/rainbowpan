package cn.ju0.rainbowpan.ui

import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.GestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.Detail
import cn.ju0.rainbowpan.ui.components.NativeUi
import cn.ju0.rainbowpan.util.Downloader
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.net.WebCookieJar
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Collections
import java.util.concurrent.TimeUnit
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Native image, media and text preview. */
class PreviewActivity : ComponentActivity() {

    private val main = Handler(Looper.getMainLooper())
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val jobs = Collections.synchronizedList(mutableListOf<Future<*>>())
    private val tempFiles = Collections.synchronizedSet(mutableSetOf<File>())
    private val activeCalls = Collections.synchronizedSet(mutableSetOf<okhttp3.Call>())
    private var destroyed = false

    private lateinit var root: LinearLayout
    private lateinit var body: FrameLayout
    private var videoView: VideoView? = null
    private var mediaController: android.widget.MediaController? = null
    private var imageView: ZoomImageView? = null
    private var shownBitmap: Bitmap? = null
    private var activeHash = ""
    private var activeType = "file"
    private var activeName = "预览"
    private var activePassword = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        activeHash = intent.getStringExtra(EXTRA_HASH).orEmpty()
        activeType = intent.getStringExtra(EXTRA_TYPE).orEmpty().ifEmpty { "file" }
        activeName = intent.getStringExtra(EXTRA_NAME).orEmpty().ifEmpty { "预览" }
        activePassword = intent.getStringExtra(EXTRA_PWD).orEmpty()
        if (activeHash.isBlank()) {
            finish()
            return
        }

        configureEdgeToEdge()
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(NativeUi.bg)
        }
        root.addView(makeToolbar(), LinearLayout.LayoutParams(-1, dp(58)))
        body = FrameLayout(this).apply { setBackgroundColor(NativeUi.bg) }
        root.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
        showLoading("正在检查文件…")
        loadDetail(activeHash, activePassword)
    }

    private fun configureEdgeToEdge() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    private fun makeToolbar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, dp(18), 0)
        }
        val back = NativeUi.label(this, "‹", 31f, NativeUi.ink).apply {
            gravity = Gravity.CENTER
            contentDescription = "返回"
            isClickable = true
            isFocusable = true
            background = NativeUi.rounded(Color.WHITE, dp(18).toFloat(), Color.rgb(228, 232, 240))
            setOnClickListener { finish() }
        }
        bar.addView(back, LinearLayout.LayoutParams(dp(42), dp(42)))
        val title = NativeUi.label(this, activeName, 16f, NativeUi.ink, bold = true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(14), 0, 0, 0)
        }
        bar.addView(title, LinearLayout.LayoutParams(0, -1, 1f))
        return bar
    }

    private fun loadDetail(hash: String, password: String) {
        showLoading("正在检查文件…")
        submitIo {
            val detail = try {
                Api.detail(hash, password)
            } catch (t: Throwable) {
                Detail(error = t.message.orEmpty().ifEmpty { "文件信息读取失败" })
            }
            postUi {
                activePassword = password
                when {
                    !detail.ok && isPasswordGate(detail.error) ->
                        askPassword("密码不正确，请重试")
                    !detail.ok -> showError("读取失败", detail.error.ifEmpty { "文件不存在或暂不可用" })
                    detail.blocked -> showError("文件不可预览", "该文件已被冻结")
                    detail.needPwd && password.isBlank() -> askPassword("该文件需要密码")
                    detail.needPwd && detail.viewUrl.isBlank() -> askPassword("密码不正确，请重试")
                    else -> {
                        renderPreview(detail, password)
                    }
                }
            }
        }
    }

    private fun askPassword(message: String) {
        if (!alive()) return
        val input = EditText(this).apply {
            hint = "请输入文件密码"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("需要文件密码")
            .setMessage(message)
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("继续") { _, _ ->
                val password = input.text.toString().trim()
                if (password.isEmpty()) {
                    askPassword("请输入文件密码")
                } else {
                    loadDetail(activeHash, password)
                }
            }
            .setNegativeButton("取消") { _, _ -> finish() }
            .show()
    }

    private fun renderPreview(detail: Detail, password: String) {
        val ext = (detail.type.ifEmpty { activeType }).substringAfterLast('/').lowercase()
        activeType = ext.ifEmpty { "file" }
        activePassword = password
        when (activeType) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "ico" -> loadImage(detail, password)
            "mp4", "webm", "mov", "m4v", "3gp", "mkv", "flv", "avi", "mp3", "wav", "ogg", "m4a", "flac", "aac" ->
                showMedia(detail, password, activeType in AUDIO_TYPES)
            "txt", "md", "json", "log", "csv", "xml", "yml", "yaml", "ini", "conf",
            "js", "css", "html", "php", "java", "kt", "py", "sh", "sql" -> loadText(detail, password)
            else -> showUnsupported(detail, password)
        }
    }

    private fun loadImage(detail: Detail, password: String) {
        showLoading("正在加载图片…")
        val url = viewUrl(detail, password)
        val referer = referer(detail)
        submitIo {
            val file = try {
                File.createTempFile("preview-", ".cache", cacheDir)
            } catch (t: Throwable) {
                postUi { showError("图片加载失败", t.message.orEmpty().ifEmpty { "无法创建临时缓存" }) }
                return@submitIo
            }
            tempFiles.add(file)
            if (!alive()) {
                file.delete()
                tempFiles.remove(file)
                return@submitIo
            }
            val (ok, error) = try {
                val cookie = try {
                    android.webkit.CookieManager.getInstance().getCookie(url).orEmpty()
                } catch (_: Throwable) {
                    ""
                }
                val client = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(45, TimeUnit.SECONDS)
                    .cookieJar(WebCookieJar)
                    .build()
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", Config.UA)
                    .header("Accept", Config.ACCEPT)
                    .header("Accept-Language", Config.ACCEPT_LANG)
                    .header("Referer", referer)
                    .apply { if (cookie.isNotEmpty()) header("Cookie", cookie) }
                    .get()
                    .build()
                val call = client.newCall(request)
                synchronized(activeCalls) {
                    if (!alive()) call.cancel() else activeCalls.add(call)
                }
                try {
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            false to "HTTP ${response.code}"
                        } else {
                            val stream = response.body?.byteStream()
                            if (stream == null) false to "空响应体"
                            else {
                                stream.use { input -> file.outputStream().use { output -> input.copyTo(output, 64 * 1024) } }
                                true to ""
                            }
                        }
                    }
                } finally {
                    activeCalls.remove(call)
                }
            } catch (t: Throwable) {
                false to (t.message.orEmpty().ifEmpty { "图片下载失败" })
            }
            val bodyLooksGated = ok && try {
                val bytes = ByteArray(2048)
                val count = file.inputStream().use { it.read(bytes) }
                if (count <= 0) false else {
                    val prefix = String(bytes, 0, count, Charsets.UTF_8)
                    looksLikePasswordGate(prefix) || prefix.contains("<html", ignoreCase = true)
                }
            } catch (_: Throwable) { false }
            val bitmap = if (ok && !bodyLooksGated) decodeBitmap(file) else null
            if (alive()) {
                postUi {
                    if (bitmap == null) {
                        val gate = bodyLooksGated || detail.needPwd
                        showError(
                            if (gate) "需要文件密码" else "图片读取失败",
                            when {
                                bodyLooksGated -> "服务器返回了密码验证页面"
                                ok -> "图片格式暂不支持或文件内容无效"
                                else -> error.ifEmpty { "网络请求失败" }
                            },
                            if (gate || password.isNotEmpty()) "重新输入密码" else null,
                            if (gate || password.isNotEmpty()) ({
                                askPassword(if (gate) "请检查密码后重试" else "图片加载失败，请重试")
                            }) else null
                        )
                    } else {
                        shownBitmap?.recycle()
                        shownBitmap = bitmap
                        val zoom = ZoomImageView(this).apply {
                            contentDescription = activeName
                            showBitmap(bitmap)
                        }
                        imageView = zoom
                        body.removeAllViews()
                        body.addView(zoom, FrameLayout.LayoutParams(-1, -1))
                    }
                }
            } else {
                bitmap?.recycle()
            }
            file.delete()
            tempFiles.remove(file)
        }
    }

    private fun decodeBitmap(file: File): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val targetW = max(1, resources.displayMetrics.widthPixels)
            val targetH = max(1, resources.displayMetrics.heightPixels)
            var sample = 1
            while (sample < 1024 && (bounds.outWidth / (sample * 2) >= targetW ||
                bounds.outHeight / (sample * 2) >= targetH)
            ) sample *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        } catch (_: Throwable) {
            null
        }
    }

    private fun showMedia(detail: Detail, password: String, audio: Boolean) {
        body.removeAllViews()
        imageView = null
        val surface = if (audio) {
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(22), dp(28), dp(22), dp(16))
            }
        } else {
            FrameLayout(this)
        }
        if (audio) {
            val card = NativeUi.card(this, 20, 24).apply {
                gravity = Gravity.CENTER
                addView(NativeUi.label(this@PreviewActivity, "♫", 46f, NativeUi.blue).apply {
                    gravity = Gravity.CENTER
                }, LinearLayout.LayoutParams(-1, dp(90)))
                addView(NativeUi.label(this@PreviewActivity, activeName, 15f, NativeUi.ink, true).apply {
                    gravity = Gravity.CENTER
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(-1, -2))
            }
            surface.addView(card, LinearLayout.LayoutParams(-1, -2))
            surface.addView(View(this), LinearLayout.LayoutParams(1, dp(18)))
        }
        val mediaFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }
        val video = VideoView(this)
        videoView = video
        val media = android.widget.MediaController(this)
        media.setAnchorView(video)
        video.setMediaController(media)
        mediaController = media
        mediaFrame.addView(video, FrameLayout.LayoutParams(-1, -1))
        val spinner = ProgressBar(this).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(NativeUi.blue)
        }
        val spinnerBox = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(100, 0, 0, 0))
            addView(spinner, FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER))
        }
        mediaFrame.addView(spinnerBox, FrameLayout.LayoutParams(-1, -1))
        if (audio) {
            (surface as LinearLayout).addView(mediaFrame, LinearLayout.LayoutParams(-1, dp(230)))
            body.addView(surface, FrameLayout.LayoutParams(-1, -1))
        } else {
            body.addView(mediaFrame, FrameLayout.LayoutParams(-1, -1))
        }
        video.setOnPreparedListener { player ->
            if (!alive()) return@setOnPreparedListener
            player.isLooping = false
            spinnerBox.visibility = View.GONE
            video.start()
        }
        video.setOnErrorListener { _, _, _ ->
            if (alive()) {
                showError(
                    "无法播放媒体",
                    "格式不受支持、网络中断，或文件密码不正确",
                    if (password.isNotEmpty() || detail.needPwd) "重新输入密码" else null
                ) { askPassword("请检查密码后重试") }
            }
            true
        }
        try {
            video.setVideoURI(Uri.parse(viewUrl(detail, password)), mediaHeaders(viewUrl(detail, password), referer(detail)))
        } catch (t: Throwable) {
            showError("无法播放媒体", t.message.orEmpty().ifEmpty { "媒体地址无效" })
        }
    }

    private fun loadText(detail: Detail, password: String) {
        showLoading("正在读取文本…")
        val rawUrl = viewUrl(detail, password)
        val ref = referer(detail)
        submitIo {
            var (ok, content) = try {
                Api.textContent(activeHash, password)
            } catch (t: Throwable) {
                false to (t.message.orEmpty().ifEmpty { "文本读取失败" })
            }
            if ((!ok || looksLikePasswordGate(content)) && detail.viewUrl.isNotBlank()) {
                val legacy = try {
                    Http.get(rawUrl, ref)
                } catch (t: Throwable) {
                    Http.Resp(false, -1, "", t.message.orEmpty())
                }
                if (legacy.ok && !looksLikePasswordGate(legacy.body)) {
                    ok = true
                    content = legacy.body
                } else if (legacy.body.isNotBlank()) {
                    content = legacy.body
                }
            }
            val finalOk = ok && !looksLikePasswordGate(content)
            postUi {
                if (finalOk) {
                    showText(content)
                } else if (looksLikePasswordGate(content)) {
                    if (password.isBlank()) askPassword("该文件需要密码")
                    else showError("密码不正确", "请重新输入文件密码") { askPassword("密码不正确，请重试") }
                } else {
                    showError("文本读取失败", content.ifEmpty { "请求失败，请稍后重试" })
                }
            }
        }
    }

    private fun showText(content: String) {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(dp(18), dp(16), dp(18), dp(24))
        }
        val text = NativeUi.label(this, content, 14f, NativeUi.ink).apply {
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            setTextIsSelectable(true)
            setLineSpacing(dp(2).toFloat(), 1.08f)
            breakStrategy = android.text.Layout.BREAK_STRATEGY_HIGH_QUALITY
        }
        scroll.addView(text, ViewGroup.LayoutParams(-1, -2))
        body.removeAllViews()
        body.addView(scroll, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showUnsupported(detail: Detail, password: String) {
        showState(
            glyph = "▤",
            title = "暂不支持此格式的预览",
            subtitle = activeName,
            actionLabel = "下载文件"
        ) {
            enqueueNativeDownload(detail, password)
        }
    }

    private fun enqueueNativeDownload(detail: Detail, password: String) {
        val url = viewUrl(detail, password)
        try {
            val cookie = try { android.webkit.CookieManager.getInstance().getCookie(url).orEmpty() }
                catch (_: Throwable) { "" }
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(activeName.ifEmpty { "$activeHash.$activeType" })
                .setDescription("来自 ${Config.site}")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                    activeName.ifEmpty { "$activeHash.$activeType" }
                )
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
            request.addRequestHeader("User-Agent", Config.UA)
            request.addRequestHeader("Accept", Config.ACCEPT)
            request.addRequestHeader("Accept-Language", Config.ACCEPT_LANG)
            request.addRequestHeader("Referer", referer(detail))
            if (cookie.isNotEmpty()) request.addRequestHeader("Cookie", cookie)
            request.setMimeType(Downloader.mimeOf(activeType))
            (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            android.widget.Toast.makeText(this, "已加入下载队列", android.widget.Toast.LENGTH_SHORT).show()
        } catch (t: Throwable) {
            showError("下载失败", t.message.orEmpty().ifEmpty { "无法加入下载队列" })
        }
    }

    private fun showLoading(message: String) {
        if (!::body.isInitialized) return
        body.removeAllViews()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        panel.addView(ProgressBar(this).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(NativeUi.blue)
        }, LinearLayout.LayoutParams(dp(34), dp(34)))
        panel.addView(NativeUi.label(this, message, 13f, NativeUi.muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        })
        body.addView(panel, FrameLayout.LayoutParams(-1, -1))
    }

    private fun showError(
        title: String,
        message: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        if (!::body.isInitialized || !alive()) return
        showState("!", title, message, actionLabel, onAction)
    }

    private fun showState(
        glyph: String,
        title: String,
        subtitle: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        if (!::body.isInitialized) return
        body.removeAllViews()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
        }
        val card = NativeUi.card(this, 22, 24).apply {
            gravity = Gravity.CENTER
            addView(NativeUi.label(this@PreviewActivity, glyph, 36f,
                if (glyph == "!") NativeUi.danger else NativeUi.blue).apply {
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(-1, dp(72)))
            addView(NativeUi.label(this@PreviewActivity, title, 16f, NativeUi.ink, true).apply {
                gravity = Gravity.CENTER
                maxLines = 2
            }, LinearLayout.LayoutParams(-1, -2))
            addView(NativeUi.label(this@PreviewActivity, subtitle, 13f, NativeUi.muted).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(9), 0, 0)
                maxLines = 5
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(-1, -2))
            if (actionLabel != null && onAction != null) {
                addView(NativeUi.button(this@PreviewActivity, actionLabel, true, onAction).apply {
                    setPadding(dp(18), 0, dp(18), 0)
                }, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(18) })
            }
        }
        column.addView(card, LinearLayout.LayoutParams(-1, -2))
        body.addView(column, FrameLayout.LayoutParams(-1, -1))
    }

    private fun viewUrl(detail: Detail, password: String): String {
        val ext = detail.type.ifEmpty { activeType }.substringAfterLast('/').ifEmpty { "file" }
        val base = detail.viewUrl.ifEmpty { Config.site + "view.php/" + activeHash + "." + ext }
        // The legacy PHP route reads this suffix as part of PATH_INFO, not a normal query parameter.
        return if (password.isNotEmpty()) "$base&password=${Http.enc(password)}" else base
    }

    private fun referer(detail: Detail): String = detail.pageUrl.ifEmpty { Config.site }

    private fun mediaHeaders(url: String, referer: String): Map<String, String> {
        val headers = linkedMapOf(
            "User-Agent" to Config.UA,
            "Accept" to Config.ACCEPT,
            "Accept-Language" to Config.ACCEPT_LANG,
            "Referer" to referer
        )
        val cookie = try {
            android.webkit.CookieManager.getInstance().getCookie(url).orEmpty()
        } catch (_: Throwable) {
            ""
        }
        if (cookie.isNotEmpty()) headers["Cookie"] = cookie
        return headers
    }

    private fun isPasswordGate(text: String): Boolean = looksLikePasswordGate(text)

    private fun looksLikePasswordGate(text: String): Boolean {
        val s = text.lowercase()
        return s.contains("请输入密码") || s.contains("请先输入文件密码") ||
            s.contains("密码错误") || s.contains("密码不正确") || s.contains("password required") ||
            s.contains("file password")
    }

    private fun submitIo(block: () -> Unit) {
        if (!alive()) return
        try {
            val future = executor.submit {
                if (alive()) block()
            }
            jobs.add(future)
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            // Activity teardown raced with submission.
        }
    }

    private fun postUi(block: () -> Unit) {
        if (!alive()) return
        main.post {
            if (alive()) block()
        }
    }

    private fun alive(): Boolean = !destroyed && !isFinishing && !isDestroyed

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    override fun onStop() {
        videoView?.pause()
        mediaController?.hide()
        super.onStop()
    }

    override fun onDestroy() {
        destroyed = true
        synchronized(jobs) {
            jobs.forEach { it.cancel(true) }
            jobs.clear()
        }
        executor.shutdownNow()
        synchronized(activeCalls) {
            activeCalls.forEach { it.cancel() }
            activeCalls.clear()
        }
        videoView?.apply {
            setOnPreparedListener(null)
            setOnErrorListener(null)
            setMediaController(null)
            stopPlayback()
        }
        mediaController?.hide()
        mediaController = null
        videoView = null
        imageView?.setImageDrawable(null)
        imageView = null
        shownBitmap?.let { if (!it.isRecycled) it.recycle() }
        shownBitmap = null
        synchronized(tempFiles) {
            tempFiles.forEach { it.delete() }
            tempFiles.clear()
        }
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_HASH = "hash"
        const val EXTRA_TYPE = "type"
        const val EXTRA_NAME = "name"
        const val EXTRA_PWD = "pwd"

        private val AUDIO_TYPES = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac")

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

/** ImageView with fit-center, bounded matrix zoom and one-finger pan. */
private class ZoomImageView(context: android.content.Context) : ImageView(context) {
    private val zoomMatrix = Matrix()
    private var fitScale = 1f
    private var userScale = 1f
    private var lastX = 0f
    private var lastY = 0f
    private var dragging = false

    private val scaleDetector = ScaleGestureDetector(context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val next = (userScale * detector.scaleFactor).coerceIn(1f, 5f)
                val factor = next / userScale
                zoomMatrix.postScale(factor, factor, detector.focusX, detector.focusY)
                userScale = next
                constrainMatrix()
                imageMatrix = zoomMatrix
                return true
            }
        })
    private val gestureDetector = GestureDetector(context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (userScale > 1f) {
                    resetMatrix()
                } else {
                    zoomMatrix.postScale(2f, 2f, e.x, e.y)
                    userScale = 2f
                    constrainMatrix()
                    imageMatrix = zoomMatrix
                }
                return true
            }
        })

    init {
        scaleType = ScaleType.MATRIX
        setBackgroundColor(Color.BLACK)
        isFocusable = true
        isClickable = true
    }

    fun showBitmap(bitmap: Bitmap) {
        setImageBitmap(bitmap)
        resetMatrix()
        post { resetMatrix() }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        resetMatrix()
    }

    private fun resetMatrix() {
        val d = drawable ?: return
        val iw = d.intrinsicWidth.toFloat()
        val ih = d.intrinsicHeight.toFloat()
        if (iw <= 0f || ih <= 0f || width <= 0 || height <= 0) return
        fitScale = min(width / iw, height / ih).coerceAtLeast(0.001f)
        userScale = 1f
        zoomMatrix.reset()
        zoomMatrix.setScale(fitScale, fitScale)
        zoomMatrix.postTranslate((width - iw * fitScale) / 2f, (height - ih * fitScale) / 2f)
        imageMatrix = zoomMatrix
    }

    private fun constrainMatrix() {
        val d = drawable ?: return
        val rect = RectF(0f, 0f, d.intrinsicWidth.toFloat(), d.intrinsicHeight.toFloat())
        zoomMatrix.mapRect(rect)
        var dx = 0f
        var dy = 0f
        dx = if (rect.width() <= width) width / 2f - rect.centerX()
            else if (rect.left > 0f) -rect.left else if (rect.right < width) width - rect.right else 0f
        dy = if (rect.height() <= height) height / 2f - rect.centerY()
            else if (rect.top > 0f) -rect.top else if (rect.bottom < height) height - rect.bottom else 0f
        zoomMatrix.postTranslate(dx, dy)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        gestureDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = event.x
                lastY = event.y
                dragging = true
            }
            MotionEvent.ACTION_MOVE -> if (dragging && userScale > 1f && !scaleDetector.isInProgress && event.pointerCount == 1) {
                zoomMatrix.postTranslate(event.x - lastX, event.y - lastY)
                constrainMatrix()
                imageMatrix = zoomMatrix
                lastX = event.x
                lastY = event.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragging = false
        }
        return true
    }
}
