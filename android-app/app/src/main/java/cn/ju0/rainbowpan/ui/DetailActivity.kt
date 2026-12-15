package cn.ju0.rainbowpan.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.setPadding
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.Detail
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.util.Downloader

class DetailActivity : ComponentActivity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var palette: Palette
    private lateinit var content: LinearLayout
    private var favorite = false
    private var activeDetail = cn.ju0.rainbowpan.data.Detail()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        palette = Palette(isDarkMode())
        window.statusBarColor = palette.bg
        window.navigationBarColor = palette.bg
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = if (palette.dark) 0 else
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val hash = intent.getStringExtra(EXTRA_HASH).orEmpty()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(palette.bg)
        }
        root.addView(makeToolbar(), LinearLayout.LayoutParams(-1, dp(56)))
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(24))
        }
        scroll.addView(content, android.widget.FrameLayout.LayoutParams(-1, -2))
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0, bars.top, 0, bars.bottom)
            insets
        }
        setContentView(root)
        showLoading()

        Thread {
            val result = try {
                Api.detail(hash)
            } catch (_: Throwable) {
                Detail(error = "加载失败")
            }
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                activeDetail = result
                if (result.hash.isNotEmpty()) {
                    favorite = cn.ju0.rainbowpan.data.Records.isFavorite(this, result.hash)
                }
                renderDetail(result)
            }
        }.start()
    }

    private fun makeToolbar(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), 0, dp(16), 0)
        }
        val back = textView("‹", 30f, palette.ink).apply {
            gravity = Gravity.CENTER
            contentDescription = "返回"
            background = rounded(palette.card, dp(18), palette.line)
            setOnClickListener { finish() }
        }
        bar.addView(back, LinearLayout.LayoutParams(dp(42), dp(42)))
        val title = textView("文件详情", 17f, palette.ink).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(14), 0, 0, 0)
        }
        bar.addView(title, LinearLayout.LayoutParams(0, -1, 1f))
        return bar
    }

    private fun showLoading() {
        content.removeAllViews()
        val box = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(ProgressBar(this@DetailActivity).apply {
                indeterminateTintList = android.content.res.ColorStateList.valueOf(palette.accent)
            }, LinearLayout.LayoutParams(dp(28), dp(28)))
        }
        content.addView(box, LinearLayout.LayoutParams(-1, dp(260)))
    }

    private fun renderDetail(detail: Detail) {
        content.removeAllViews()
        if (!detail.ok) {
            val error = textView(detail.error.ifEmpty { "文件不存在" }, 13f, palette.muted)
            error.gravity = Gravity.CENTER
            error.setPadding(dp(24))
            content.addView(error, LinearLayout.LayoutParams(-1, dp(220)))
            return
        }

        val infoCard = card(22, 20)
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(textView(fileGlyph(detail.type), 25f, palette.accent),
            LinearLayout.LayoutParams(dp(38), dp(38)))
        val name = textView(detail.name.ifEmpty { "未命名" }, 15f, palette.ink).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        header.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        infoCard.addView(header)
        addInfoLine(infoCard, "大小", detail.sizeText)
        addInfoLine(infoCard, "类型", detail.type.ifEmpty { "未知" }.uppercase())
        addInfoLine(infoCard, "上传时间", detail.time.ifEmpty { "—" })
        addInfoLine(infoCard, "下载次数", "${detail.count} 次")
        if (detail.ip.isNotEmpty()) addInfoLine(infoCard, "上传者 IP", detail.ip)
        if (detail.blocked) {
            infoCard.addView(textView("该文件已被冻结", 12f, Color.rgb(239, 68, 68)).apply {
                setPadding(0, dp(12), 0, 0)
            })
        }
        content.addView(infoCard, fullWidth())
        addGap(14)

        val primaryActions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val open = pillButton("▶  打开", filled = true) {
            startActivity(
                Intent(this, PreviewActivity::class.java)
                    .putExtra(PreviewActivity.EXTRA_HASH, detail.hash)
                    .putExtra(PreviewActivity.EXTRA_TYPE, detail.type)
                    .putExtra(PreviewActivity.EXTRA_NAME, detail.name)
            )
        }
        primaryActions.addView(open, LinearLayout.LayoutParams(0, dp(48), 1f))
        val download = pillButton("⇩  下载", filled = false) {
            val nameForDownload = detail.name.ifEmpty { detail.hash + "." + detail.type }
            Downloader.start(
                this, detail.downloadUrl, nameForDownload,
                Downloader.mimeOf(detail.type.ifEmpty { Downloader.extOf(nameForDownload) })
            )
        }
        val secondButtonParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
            marginStart = dp(10)
        }
        primaryActions.addView(download, secondButtonParams)
        content.addView(primaryActions, fullWidth())
        addGap(12)

        val secondary = card(18, 6)
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        addAction(actionRow, if (favorite) "★" else "☆", if (favorite) "已收藏" else "收藏") {
            val added = cn.ju0.rainbowpan.data.Records.toggleFavorite(
                this,
                cn.ju0.rainbowpan.data.FileItem(
                    hash = detail.hash,
                    name = detail.name,
                    type = detail.type,
                    size = detail.size
                )
            )
            favorite = added
            Toast.makeText(this, if (added) "已收藏" else "已取消收藏", Toast.LENGTH_SHORT).show()
            renderDetail(detail)
        }
        addAction(actionRow, "↗", "复制链接") {
            copyToClipboard(this, detail.downloadUrl, "链接已复制")
        }
        addAction(actionRow, "↗", "浏览器") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(detail.downloadUrl)))
            } catch (_: Exception) {
                Toast.makeText(this, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
            }
        }
        if (detail.canManage) {
            addAction(actionRow, "⌫", "删除", danger = true) {
                Thread {
                    val (ok, message) = try {
                        Api.delete(detail.hash)
                    } catch (_: Throwable) {
                        false to "删除失败"
                    }
                    mainHandler.post {
                        if (isFinishing || isDestroyed) return@post
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                        if (ok) finish()
                    }
                }.start()
            }
        }
        secondary.addView(actionRow, LinearLayout.LayoutParams(-1, -2))
        content.addView(secondary, fullWidth())
        addGap(14)
        content.addView(buildComments(detail.hash), fullWidth())
        addGap(24)
    }

    private fun buildComments(hash: String): View {
        val card = card(18, 16)
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        heading.addView(textView("评论", 14f, palette.ink).apply {
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        val count = textView("(0)", 12f, palette.faint)
        count.setPadding(dp(7), 0, 0, 0)
        heading.addView(count)
        card.addView(heading)

        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(list, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val input = EditText(this).apply {
            hint = "写评论…"
            textSize = 13f
            setTextColor(palette.ink)
            setHintTextColor(palette.faint)
            maxLines = 3
            filters = arrayOf(android.text.InputFilter.LengthFilter(500))
            setPadding(dp(12), dp(9), dp(12), dp(9))
            background = rounded(palette.bg, dp(12), palette.line)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        inputRow.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        lateinit var send: TextView
        send = pillButton("发送", filled = true, minWidthDp = 62) {
            val value = input.text.toString()
            if (value.isBlank()) return@pillButton
            send.isEnabled = false
            Thread {
                val (ok, message) = try {
                    LibraryApi.addComment(hash, value)
                } catch (_: Throwable) {
                    false to "发送失败"
                }
                mainHandler.post {
                    if (isFinishing || isDestroyed) return@post
                    send.isEnabled = true
                    if (ok) {
                        input.text.clear()
                        loadComments(hash, list, count)
                    } else {
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    }
                }
            }.start()
        }
        inputRow.addView(send, LinearLayout.LayoutParams(-2, dp(42)).apply {
            marginStart = dp(8)
        })
        card.addView(inputRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        loadComments(hash, list, count)
        return card
    }

    private fun loadComments(hash: String, list: LinearLayout, count: TextView) {
        list.removeAllViews()
        val progress = ProgressBar(this).apply {
            indeterminateTintList = android.content.res.ColorStateList.valueOf(palette.accent)
        }
        list.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(progress, LinearLayout.LayoutParams(dp(20), dp(20)))
        }, LinearLayout.LayoutParams(-1, dp(54)))
        Thread {
            val result = try {
                LibraryApi.comments(hash)
            } catch (_: Throwable) {
                LibraryApi.CommentList(error = "评论加载失败")
            }
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                list.removeAllViews()
                count.text = "(${result.comments.size})"
                when {
                    !result.ok -> list.addView(textView(
                        result.error.ifEmpty { "加载失败" }, 12f, palette.faint
                    ).apply { setPadding(0, dp(8), 0, dp(8)) })
                    result.comments.isEmpty() -> list.addView(textView(
                        "还没有评论，来说两句", 12f, palette.faint
                    ).apply { setPadding(0, dp(8), 0, dp(8)) })
                    else -> result.comments.forEach { comment ->
                        val row = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.TOP
                            setPadding(0, dp(7), 0, dp(7))
                        }
                        val textColumn = LinearLayout(this).apply {
                            orientation = LinearLayout.VERTICAL
                        }
                        val identity = LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                        }
                        identity.addView(textView(comment.name, 12f, palette.ink).apply {
                            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        })
                        identity.addView(textView(comment.createdAt, 10f, palette.faint).apply {
                            setPadding(dp(7), 0, 0, 0)
                        })
                        textColumn.addView(identity)
                        textColumn.addView(textView(comment.content, 13f, palette.muted).apply {
                            setPadding(0, dp(3), 0, 0)
                        })
                        row.addView(textColumn, LinearLayout.LayoutParams(0, -2, 1f))
                        if (comment.canDelete) {
                            val delete = textView("删除", 11f, palette.danger).apply {
                                gravity = Gravity.CENTER
                                setPadding(dp(9), dp(4), dp(4), dp(4))
                                setOnClickListener {
                                    it.isEnabled = false
                                    Thread {
                                        val (ok, message) = try {
                                            LibraryApi.deleteComment(comment.id)
                                        } catch (_: Throwable) {
                                            false to "删除失败"
                                        }
                                        mainHandler.post {
                                            if (isFinishing || isDestroyed) return@post
                                            Toast.makeText(this@DetailActivity, message, Toast.LENGTH_SHORT).show()
                                            it.isEnabled = true
                                            if (ok) loadComments(hash, list, count)
                                        }
                                    }.start()
                                }
                            }
                            row.addView(delete)
                        }
                        list.addView(row)
                    }
                }
            }
        }.start()
    }

    private fun addAction(
        row: LinearLayout,
        glyph: String,
        label: String,
        danger: Boolean = false,
        onClick: () -> Unit
    ) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            background = ripple(0x00000000, dp(14), palette.line)
            setPadding(dp(8), dp(7), dp(8), dp(7))
            contentDescription = label
            setOnClickListener { onClick() }
            setOnTouchListener { view, event -> animateTouch(view, event); false }
        }
        item.addView(textView(glyph, 21f, if (danger) palette.danger else palette.muted).apply {
            gravity = Gravity.CENTER
        })
        item.addView(textView(label, 11f, if (danger) palette.danger else palette.faint).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        })
        row.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
    }

    private fun addInfoLine(card: LinearLayout, label: String, value: String) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(4), 0, dp(4))
        }
        row.addView(textView(label, 12f, palette.faint), LinearLayout.LayoutParams(dp(82), -2))
        row.addView(textView(value, 12f, palette.muted), LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(row)
    }

    private fun pillButton(
        label: String,
        filled: Boolean,
        minWidthDp: Int = 0,
        onClick: () -> Unit
    ): TextView = textView(label, 14f, if (filled) Color.WHITE else palette.ink).apply {
        gravity = Gravity.CENTER
        isClickable = true
        isFocusable = true
        minWidth = dp(minWidthDp)
        background = ripple(
            if (filled) palette.accent else palette.card,
            dp(16),
            if (filled) palette.accent else palette.line
        )
        setOnClickListener { onClick() }
        setOnTouchListener { view, event -> animateTouch(view, event); false }
    }

    private fun animateTouch(view: View, event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.96f).scaleY(0.96f)
                .setDuration(110).start()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.animate()
                .scaleX(1f).scaleY(1f).setDuration(260)
                .setInterpolator(OvershootInterpolator(1.15f)).start()
        }
    }

    private fun card(cornerDp: Int, insetDp: Int): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(insetDp))
        background = rounded(palette.card, dp(cornerDp), palette.line)
    }

    private fun textView(text: String, sizeSp: Float, color: Int): TextView = TextView(this).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(color)
        includeFontPadding = true
    }

    private fun rounded(fill: Int, radiusPx: Int, stroke: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fill)
            cornerRadius = radiusPx.toFloat()
            setStroke(dp(1), stroke)
        }

    private fun ripple(fill: Int, radiusPx: Int, stroke: Int): android.graphics.drawable.Drawable {
        val content = rounded(fill, radiusPx, stroke)
        return android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(palette.ripple), content, null
        )
    }

    private fun fullWidth() = LinearLayout.LayoutParams(-1, -2)

    private fun addGap(heightDp: Int) {
        content.addView(View(this), LinearLayout.LayoutParams(-1, dp(heightDp)))
    }

    private fun isDarkMode(): Boolean =
        resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private data class Palette(val dark: Boolean) {
        val bg = if (dark) Color.rgb(18, 19, 22) else Color.rgb(246, 247, 249)
        val card = if (dark) Color.rgb(28, 29, 33) else Color.WHITE
        val line = if (dark) Color.rgb(47, 49, 55) else Color.rgb(232, 234, 238)
        val ink = if (dark) Color.rgb(232, 234, 237) else Color.rgb(26, 28, 30)
        val muted = if (dark) Color.rgb(154, 160, 166) else Color.rgb(95, 99, 104)
        val faint = if (dark) Color.rgb(107, 112, 118) else Color.rgb(154, 160, 166)
        val accent = if (dark) Color.rgb(106, 155, 255) else Color.rgb(47, 111, 237)
        val danger = if (dark) Color.rgb(242, 139, 130) else Color.rgb(217, 48, 37)
        val ripple = if (dark) 0x33FFFFFF else 0x22000000
    }

    companion object {
        const val EXTRA_HASH = "hash"
    }
}

private fun fileGlyph(type: String): String = when (type.lowercase()) {
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "ico" -> "▧"
    "mp4", "webm", "mov", "m4v", "3gp", "mkv", "flv", "avi" -> "▶"
    "mp3", "wav", "ogg", "m4a", "flac", "aac" -> "♫"
    else -> "▤"
}

private fun copyToClipboard(ctx: Context, text: String, toast: String) {
    val manager = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("链接", text))
    Toast.makeText(ctx, toast, Toast.LENGTH_SHORT).show()
}
