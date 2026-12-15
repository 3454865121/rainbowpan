package cn.ju0.rainbowpan.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.util.Downloader
import cn.ju0.rainbowpan.util.humanSize
import java.io.File
import java.util.zip.ZipFile

/**
 * 压缩包浏览：先下载到缓存，再用 java.util.zip 读取条目；不支持的格式可交给系统下载。
 */
class ArchiveActivity : ComponentActivity() {
    private lateinit var hash: String
    private lateinit var archiveName: String
    private lateinit var type: String
    private lateinit var content: FrameLayout
    private lateinit var countLabel: TextView
    private lateinit var colors: ArchiveColors
    private var entries: List<Entry> = emptyList()
    private var loading = true
    private var error = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hash = intent.getStringExtra(EXTRA_HASH) ?: run { finish(); return }
        archiveName = intent.getStringExtra(EXTRA_NAME) ?: "压缩包"
        type = intent.getStringExtra(EXTRA_TYPE) ?: "zip"
        colors = ArchiveColors(this)
        window.statusBarColor = colors.bg
        window.navigationBarColor = colors.bg
        window.decorView.systemUiVisibility = if (colors.dark) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val root = createLayout()
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val system = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(dp(10), system.top + dp(8), dp(10), system.bottom + dp(8))
            insets
        }
        loadArchive()
    }

    private fun createLayout(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(colors.bg)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "‹"
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(colors.ink)
            contentDescription = "返回"
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.addView(TextView(this).apply {
            text = archiveName
            textSize = 16f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(colors.ink)
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        })
        countLabel = TextView(this).apply {
            textSize = 11f
            setTextColor(colors.muted)
        }
        titleBox.addView(countLabel)
        header.addView(titleBox, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(button("↓", true) { downloadArchive() })
        root.addView(header)
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun loadArchive() {
        loading = true
        error = ""
        render()
        Thread {
            val result = try {
                if (type.lowercase() !in setOf("zip", "apk", "jar", "docx", "xlsx", "pptx")) {
                    Triple(emptyList<Entry>(), "该格式不支持浏览（仅支持 zip 系）", "")
                } else {
                    val dir = File(cacheDir, "archives").apply { mkdirs() }
                    val out = File(dir, "$hash.$type")
                    var downloadError = ""
                    if (!out.exists() || out.length() == 0L) {
                        val url = Config.site + "down.php/" + hash + "." + type
                        val response = Http.get(url)
                        if (!response.ok) {
                            downloadError = "下载失败：${response.error}"
                        } else {
                            val binary = Http.downloadTo(url, out)
                            if (!binary.first) downloadError = binary.second
                        }
                    }
                    if (downloadError.isNotEmpty()) {
                        Triple(emptyList<Entry>(), downloadError, "")
                    } else {
                        val list = ArrayList<Entry>()
                        ZipFile(out).use { zip ->
                            val iterator = zip.entries()
                            while (iterator.hasMoreElements()) {
                                val entry = iterator.nextElement()
                                list.add(Entry(entry.name, entry.size.coerceAtLeast(0), entry.isDirectory))
                            }
                        }
                        list.sortWith(compareBy({ !it.isDir }, { it.name }))
                        Triple(list, "", out.absolutePath)
                    }
                }
            } catch (e: Exception) {
                Triple(emptyList<Entry>(), "${e.javaClass.simpleName}: ${e.message ?: "读取失败"}", "")
            }
            runOnUiThread { finishLoad(result.first, result.second) }
        }.start()
    }

    private fun finishLoad(items: List<Entry>, message: String) {
        if (isFinishing || isDestroyed) return
        entries = items
        error = message
        loading = false
        render()
    }

    private fun render() {
        if (!::content.isInitialized) return
        countLabel.text = if (entries.isEmpty()) "" else "${entries.count { !it.isDir }} 个文件"
        content.removeAllViews()
        if (loading) {
            val state = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(ProgressBar(this@ArchiveActivity).apply { isIndeterminate = true })
                addView(TextView(this@ArchiveActivity).apply {
                    text = "正在下载并解析…"
                    textSize = 13f
                    setTextColor(colors.muted)
                }, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(12) })
            }
            content.addView(state, FrameLayout.LayoutParams(-1, -1))
            return
        }
        if (error.isNotEmpty()) {
            val state = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(TextView(this@ArchiveActivity).apply {
                    text = error
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(colors.muted)
                }, LinearLayout.LayoutParams(-1, -2))
                addView(button("改为下载", false) { downloadArchive() },
                    LinearLayout.LayoutParams(-2, dp(44)).apply { topMargin = dp(12) })
            }
            content.addView(state, FrameLayout.LayoutParams(-1, -1))
            return
        }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(8))
        }
        entries.forEach { entry -> list.addView(createRow(entry)) }
        content.addView(ScrollView(this).apply {
            isFillViewport = true
            addView(list)
        }, FrameLayout.LayoutParams(-1, -1))
    }

    private fun createRow(entry: Entry): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(colors.card, dp(15)).apply {
                setStroke(dp(1), Color.rgb(235, 238, 243))
            }
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        row.addView(TextView(this).apply {
            text = if (entry.isDir) "▰" else "◇"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(colors.accent)
        }, LinearLayout.LayoutParams(dp(30), dp(36)))
        row.addView(TextView(this).apply {
            text = entry.name
            textSize = 12.5f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
            setTextColor(colors.ink)
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
        if (!entry.isDir) row.addView(TextView(this).apply {
            text = humanSize(entry.size)
            textSize = 10.5f
            setTextColor(colors.muted)
            gravity = Gravity.CENTER_VERTICAL
        }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        return row.also {
            it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) }
        }
    }

    private fun downloadArchive() {
        Downloader.start(this, Config.site + "down.php/" + hash + "." + type,
            archiveName, "application/octet-stream")
    }

    private fun button(label: String, filled: Boolean, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 12f
        minHeight = dp(40)
        minimumHeight = dp(40)
        setPadding(dp(14), 0, dp(14), 0)
        setTextColor(if (filled) Color.WHITE else colors.accent)
        background = rounded(if (filled) colors.accent else colors.accentSoft, dp(28))
        setOnClickListener {
            animate().scaleX(.96f).scaleY(.96f).setDuration(70).withEndAction {
                animate().scaleX(1f).scaleY(1f).setDuration(220)
                    .setInterpolator(android.view.animation.OvershootInterpolator(2.2f)).start()
            }.start()
            action()
        }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_HASH = "hash"
        const val EXTRA_NAME = "name"
        const val EXTRA_TYPE = "type"
    }
}

private data class Entry(val name: String, val size: Long, val isDir: Boolean)

private data class ArchiveColors(val context: Context) {
    val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    val bg = if (dark) Color.rgb(18, 19, 22) else Color.rgb(246, 247, 249)
    val card = if (dark) Color.rgb(28, 29, 33) else Color.WHITE
    val ink = if (dark) Color.rgb(232, 234, 237) else Color.rgb(26, 28, 30)
    val muted = if (dark) Color.rgb(154, 160, 166) else Color.rgb(120, 126, 134)
    val accent = if (dark) Color.rgb(106, 155, 255) else Color.rgb(47, 111, 237)
    val accentSoft = if (dark) Color.rgb(37, 50, 77) else Color.rgb(229, 237, 255)
    val stroke = if (dark) Color.rgb(49, 53, 61) else Color.rgb(235, 238, 243)
}
