package cn.ju0.rainbowpan.ui

import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import cn.ju0.rainbowpan.data.Records
import cn.ju0.rainbowpan.util.humanSize

/** 浏览记录 / 我的收藏 */
class RecordsActivity : ComponentActivity() {
    private var favoritesMode = false
    private var entries: List<Records.Entry> = emptyList()
    private lateinit var content: FrameLayout
    private lateinit var colors: RecordsColors
    private lateinit var clearButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        favoritesMode = intent.getBooleanExtra(EXTRA_FAVORITE, false)
        colors = RecordsColors(this)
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
        reload()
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
        header.addView(TextView(this).apply {
            text = if (favoritesMode) "我的收藏" else "浏览记录"
            textSize = 18f
            setTextColor(colors.ink)
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        clearButton = TextView(this).apply {
            text = "清空"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(colors.accent)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setOnClickListener {
                springTap(this)
                confirmClear()
            }
        }
        header.addView(clearButton)
        root.addView(header)
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun reload() {
        entries = if (favoritesMode) Records.favorites(this) else Records.history(this)
        render()
    }

    private fun render() {
        if (!::content.isInitialized) return
        clearButton.visibility = if (!favoritesMode && entries.isNotEmpty()) View.VISIBLE else View.GONE
        content.removeAllViews()
        if (entries.isEmpty()) {
            val empty = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
            }
            empty.addView(TextView(this).apply {
                text = if (favoritesMode) "☆" else "◷"
                textSize = 44f
                gravity = Gravity.CENTER
                setTextColor(colors.muted)
            })
            empty.addView(TextView(this).apply {
                text = if (favoritesMode) "还没有收藏" else "还没有浏览记录"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(colors.muted)
            }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
            content.addView(empty, FrameLayout.LayoutParams(-1, -1))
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

    private fun createRow(entry: Records.Entry): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassCard(colors.card, dp(16), colors.stroke)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                springTap(this)
                startActivity(android.content.Intent(this@RecordsActivity, DetailActivity::class.java)
                    .putExtra(DetailActivity.EXTRA_HASH, entry.hash))
            }
            setOnLongClickListener {
                AlertDialog.Builder(this@RecordsActivity)
                    .setTitle(if (favoritesMode) "移除收藏？" else "删除浏览记录？")
                    .setMessage(entry.name)
                    .setNegativeButton("取消", null)
                    .setPositiveButton("移除") { _, _ ->
                        Records.remove(this@RecordsActivity,
                            if (favoritesMode) "favorite" else "history", entry.hash)
                        reload()
                    }
                    .show()
                true
            }
        }
        row.addView(TextView(this).apply {
            text = typeMark(entry.type)
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(colors.accent)
        }, LinearLayout.LayoutParams(dp(38), dp(42)))
        val details = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        details.addView(TextView(this).apply {
            text = entry.name.ifEmpty { "未命名" }
            textSize = 14f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(colors.ink)
        })
        details.addView(TextView(this).apply {
            text = humanSize(entry.size)
            textSize = 11f
            setTextColor(colors.muted)
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
        row.addView(details, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
        return row.also {
            it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) }
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle("清空浏览记录？")
            .setMessage("此操作会清除本机保存的浏览历史。")
            .setNegativeButton("取消", null)
            .setPositiveButton("清空") { _, _ ->
                Records.clearHistory(this)
                reload()
            }
            .show()
    }

    private fun typeMark(type: String) = when (type.lowercase()) {
        "zip", "rar", "7z", "tar", "gz" -> "▱"
        "jpg", "jpeg", "png", "gif", "webp" -> "▧"
        "mp3", "wav", "m4a" -> "♫"
        "mp4", "mov", "avi" -> "▶"
        "apk" -> "◈"
        else -> "◇"
    }

    private fun springTap(view: View) {
        view.animate().scaleX(.97f).scaleY(.97f).setDuration(70).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(OvershootInterpolator(2.2f)).start()
        }.start()
    }

    private fun glassCard(color: Int, radius: Int, stroke: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
        setStroke(dp(1), stroke)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_FAVORITE = "favorite"
    }
}

private data class RecordsColors(val context: Context) {
    val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    val bg = if (dark) Color.rgb(18, 19, 22) else Color.rgb(246, 247, 249)
    val card = if (dark) Color.rgb(28, 29, 33) else Color.WHITE
    val ink = if (dark) Color.rgb(232, 234, 237) else Color.rgb(26, 28, 30)
    val muted = if (dark) Color.rgb(154, 160, 166) else Color.rgb(120, 126, 134)
    val accent = if (dark) Color.rgb(106, 155, 255) else Color.rgb(47, 111, 237)
    val stroke = if (dark) Color.rgb(49, 53, 61) else Color.rgb(235, 238, 243)
}
