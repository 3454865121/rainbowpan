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
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi

/** 回收站：30 天内可恢复 */
class TrashActivity : ComponentActivity() {
    private var entries: List<FileItem> = emptyList()
    private var loading = true
    private var busy = false
    private var error = ""
    private lateinit var content: FrameLayout
    private lateinit var countLabel: TextView
    private lateinit var colors: NativeColors

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        colors = NativeColors(this)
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
            gravity = Gravity.CENTER_VERTICAL
            orientation = LinearLayout.HORIZONTAL
        }
        val back = TextView(this).apply {
            text = "‹"
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(colors.ink)
            contentDescription = "返回"
            setOnClickListener { finish() }
        }
        header.addView(back, LinearLayout.LayoutParams(dp(48), dp(48)))
        header.addView(TextView(this).apply {
            text = "回收站"
            textSize = 18f
            setTextColor(colors.ink)
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        countLabel = TextView(this).apply {
            textSize = 12f
            setTextColor(colors.muted)
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(countLabel)
        root.addView(header)
        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun reload() {
        loading = true
        error = ""
        render()
        Thread {
            val response = try {
                LibraryApi.trash()
            } catch (e: Exception) {
                LibraryApi.TrashPage(error = e.message ?: e.javaClass.simpleName)
            }
            runOnUiThread {
                entries = response.items
                error = if (response.ok) "" else response.error.ifEmpty { "加载失败" }
                loading = false
                render()
            }
        }.start()
    }

    private fun perform(id: Long, restore: Boolean) {
        if (busy) return
        busy = true
        render()
        Thread {
            val result = try {
                if (restore) LibraryApi.restore(listOf(id)) else LibraryApi.purge(listOf(id))
            } catch (e: Exception) {
                false to (e.message ?: e.javaClass.simpleName)
            }
            runOnUiThread {
                busy = false
                Toast.makeText(this, result.second, Toast.LENGTH_SHORT).show()
                if (result.first) reload() else render()
            }
        }.start()
    }

    private fun render() {
        if (!::content.isInitialized) return
        countLabel.text = if (entries.isEmpty()) "" else "${entries.size} 项"
        content.removeAllViews()
        if (loading) {
            content.addView(ProgressBar(this).apply { isIndeterminate = true },
                FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER))
            return
        }
        if (error.isNotEmpty()) {
            val state = TextView(this).apply {
                text = "$error\n\n点击重试"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(colors.muted)
                setOnClickListener { reload() }
            }
            content.addView(state, FrameLayout.LayoutParams(-1, -1))
            return
        }
        if (entries.isEmpty()) {
            content.addView(TextView(this).apply {
                text = "回收站是空的"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(colors.muted)
            }, FrameLayout.LayoutParams(-1, -1))
            return
        }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4), dp(6), dp(4), dp(8))
        }
        entries.forEach { item -> list.addView(createRow(item)) }
        content.addView(ScrollView(this).apply {
            isFillViewport = true
            addView(list)
        }, FrameLayout.LayoutParams(-1, -1))
    }

    private fun createRow(item: FileItem): View {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(colors.card, dp(18)).apply {
                setStroke(dp(1), Color.rgb(235, 238, 243))
            }
            setPadding(dp(14), dp(12), dp(14), dp(10))
        }
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        info.addView(TextView(this).apply {
            text = typeMark(item.type)
            textSize = 19f
            gravity = Gravity.CENTER
            setTextColor(colors.accent)
        }, LinearLayout.LayoutParams(dp(34), dp(40)))
        val labels = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        labels.addView(TextView(this).apply {
            text = item.name.ifEmpty { "未命名" }
            textSize = 14f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setTextColor(colors.ink)
        })
        labels.addView(TextView(this).apply {
            text = "${item.sizeText} · 删除于 ${item.time}"
            textSize = 11f
            maxLines = 1
            setTextColor(colors.muted)
        })
        info.addView(labels, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
        card.addView(info)
        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, 0)
        }
        actions.addView(capsuleButton("恢复", false) {
            AlertDialog.Builder(this)
                .setTitle("恢复文件？")
                .setMessage("“${item.name.ifEmpty { "未命名" }}”将移回资料库。")
                .setNegativeButton("取消", null)
                .setPositiveButton("恢复") { _, _ -> perform(item.id, true) }
                .show()
        })
        actions.addView(capsuleButton("彻底删除", true) {
            AlertDialog.Builder(this)
                .setTitle("彻底删除？")
                .setMessage("“${item.name.ifEmpty { "未命名" }}”将被永久删除。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除") { _, _ -> perform(item.id, false) }
                .show()
        }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        card.addView(actions)
        return card.also {
            it.layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            }
        }
    }

    private fun capsuleButton(label: String, danger: Boolean, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 12f
        minHeight = dp(38)
        minimumHeight = dp(38)
        setPadding(dp(14), 0, dp(14), 0)
        setTextColor(if (danger) colors.danger else colors.accent)
        background = rounded(if (danger) colors.dangerSoft else colors.accentSoft, dp(30))
        isEnabled = !busy
        setOnClickListener { springTap(this); action() }
    }

    private fun springTap(view: View) {
        view.animate().scaleX(.95f).scaleY(.95f).setDuration(75).withEndAction {
            view.animate().scaleX(1f).scaleY(1f).setDuration(220)
                .setInterpolator(OvershootInterpolator(2.4f)).start()
        }.start()
    }

    private fun typeMark(type: String): String = when (type.lowercase()) {
        "zip", "rar", "7z", "tar", "gz" -> "▱"
        "jpg", "jpeg", "png", "gif", "webp" -> "▧"
        "mp3", "wav", "m4a" -> "♫"
        "mp4", "mov", "avi" -> "▶"
        else -> "◇"
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius.toFloat()
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}

private data class NativeColors(val context: Context) {
    val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
        Configuration.UI_MODE_NIGHT_YES
    val bg = Color.rgb(if (dark) 18 else 246, if (dark) 19 else 247, if (dark) 22 else 249)
    val card = if (dark) Color.rgb(28, 29, 33) else Color.WHITE
    val ink = if (dark) Color.rgb(232, 234, 237) else Color.rgb(26, 28, 30)
    val muted = if (dark) Color.rgb(154, 160, 166) else Color.rgb(120, 126, 134)
    val accent = if (dark) Color.rgb(106, 155, 255) else Color.rgb(47, 111, 237)
    val accentSoft = if (dark) Color.rgb(30, 42, 68) else Color.rgb(232, 240, 254)
    val danger = if (dark) Color.rgb(242, 139, 130) else Color.rgb(190, 45, 38)
    val dangerSoft = if (dark) Color.rgb(64, 35, 36) else Color.rgb(253, 235, 234)
    val stroke = if (dark) Color.rgb(49, 53, 61) else Color.rgb(235, 238, 243)
}
