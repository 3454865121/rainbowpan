package cn.ju0.rainbowpan.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.Window
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.ui.components.NativeFileActions
import cn.ju0.rainbowpan.ui.components.NativeUi
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/** Native, paginated folder browser and management screen. */
class FolderActivity : AppCompatActivity() {
    private val io: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val path = mutableListOf(LibraryApi.FolderEntry(0, "我的文件", 0))

    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private var currentPage = 1
    private var pageCount = 1
    private var totalFiles = 0
    private var loadGeneration = 0
    private var destroyed = false
    private var isLoading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureEdgeToEdge(window)

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(NativeUi.bg)
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(root)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (path.size > 1) {
                    path.removeAt(path.lastIndex)
                    currentPage = 1
                    load()
                } else {
                    finish()
                }
            }
        })
        load()
    }

    private fun configureEdgeToEdge(targetWindow: Window) {
        WindowCompat.setDecorFitsSystemWindows(targetWindow, false)
        targetWindow.statusBarColor = Color.TRANSPARENT
        targetWindow.navigationBarColor = Color.TRANSPARENT
        WindowCompat.getInsetsController(targetWindow, targetWindow.decorView).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
    }

    private fun renderShell() {
        root.removeAllViews()
        val toolbar = NativeUi.row(this).apply {
            setPadding(dp(15), dp(10), dp(14), dp(5))
        }
        toolbar.addView(NativeUi.pill(this, "‹", onClick = {
            if (path.size > 1) {
                path.removeAt(path.lastIndex)
                currentPage = 1
                load()
            } else finish()
        }).apply {
            textSize = 23f
            contentDescription = "返回"
            setPadding(dp(13), dp(8), dp(13), dp(8))
        })
        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11), 0, dp(6), 0)
        }
        titleColumn.addView(NativeUi.label(this, path.last().name, 17f, NativeUi.ink, true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        titleColumn.addView(NativeUi.label(this, if (isLoading) "正在同步…" else "$totalFiles 个文件", 10.5f, NativeUi.faint))
        toolbar.addView(titleColumn, LinearLayout.LayoutParams(0, dp(44), 1f))
        toolbar.addView(NativeUi.pill(this, "↻", onClick = {
            currentPage = 1
            load()
        }).apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            contentDescription = "刷新"
        })
        toolbar.addView(NativeUi.pill(this, "＋", primary = true, onClick = { createFolder() }).apply {
            setPadding(dp(13), dp(10), dp(13), dp(10))
            contentDescription = "新建文件夹"
        }, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        val share = NativeUi.pill(this, "分享", onClick = { shareCurrent() }).apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            contentDescription = "分享当前文件夹"
        }
        toolbar.addView(share, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
        root.addView(toolbar, LinearLayout.LayoutParams(-1, -2))

        val crumbs = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding(dp(17), dp(2), dp(17), dp(10))
        }
        val crumbRow = NativeUi.row(this)
        path.forEachIndexed { index, folder ->
            if (index > 0) crumbRow.addView(NativeUi.label(this, "›", 13f, NativeUi.faint).apply {
                setPadding(dp(7), 0, dp(7), 0)
            })
            crumbRow.addView(NativeUi.pill(this, folder.name, selected = index == path.lastIndex, onClick = {
                while (path.lastIndex > index) path.removeAt(path.lastIndex)
                currentPage = 1
                load()
            }).apply {
                textSize = 11.5f
                setPadding(dp(12), dp(7), dp(12), dp(7))
            })
        }
        crumbs.addView(crumbRow)
        root.addView(crumbs, LinearLayout.LayoutParams(-1, -2))

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(0, 0, 0, dp(10))
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(2), 0, dp(12))
        }
        scroll.addView(content, android.widget.FrameLayout.LayoutParams(-1, -2))
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(NativeUi.label(this, "点按打开 · 长按或 ⋯ 管理", 10.5f, NativeUi.faint).apply {
            setPadding(dp(20), dp(4), dp(20), dp(7))
        }, LinearLayout.LayoutParams(-1, -2))
    }

    private fun load() {
        if (destroyed || isFinishing) return
        val generation = ++loadGeneration
        val folderId = path.last().id
        val requestedPage = currentPage.coerceAtLeast(1)
        isLoading = true
        renderShell()
        content.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER
            addView(ProgressBar(this@FolderActivity).apply {
                indeterminateTintList = android.content.res.ColorStateList.valueOf(NativeUi.blue)
            }, LinearLayout.LayoutParams(dp(28), dp(28)))
        }, LinearLayout.LayoutParams(-1, dp(190)))

        try {
            io.execute {
                val result = try {
                    LibraryApi.listLibrary(folderId, page = requestedPage)
                } catch (e: Exception) {
                    null
                }
                main.post {
                    if (!isUiActive(generation)) return@post
                    isLoading = false
                    if (result == null) {
                        showLoadError("加载失败，请检查网络后刷新")
                        return@post
                    }
                    if (!result.ok) {
                        showLoadError(result.error.ifEmpty { "加载失败" })
                        return@post
                    }
                    val strictFolders = result.folders.filter { it.parentId == folderId }
                    val count = maxOf(result.total, result.files.size)
                    totalFiles = result.total
                    pageCount = maxOf(1, (count + PAGE_SIZE - 1) / PAGE_SIZE)
                    if (requestedPage > pageCount) {
                        currentPage = pageCount
                        load()
                        return@post
                    }
                    currentPage = requestedPage
                    renderContent(strictFolders, result.files, generation)
                }
            }
        } catch (_: RejectedExecutionException) {
            if (isUiActive(generation)) {
                isLoading = false
                showLoadError("加载任务已结束，请重新打开文件夹")
            }
        }
    }

    private fun renderContent(
        folders: List<LibraryApi.FolderEntry>,
        files: List<FileItem>,
        generation: Int
    ) {
        content.removeAllViews()
        if (folders.isEmpty() && files.isEmpty()) {
            val empty = NativeUi.card(this, 24, 22).apply {
                gravity = Gravity.CENTER
                addView(NativeUi.label(this@FolderActivity, "✧", 30f, NativeUi.blue).apply { gravity = Gravity.CENTER })
                addView(NativeUi.label(this@FolderActivity, "这里还没有内容", 13f, NativeUi.faint).apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(8), 0, 0)
                })
            }
            content.addView(empty, cardParams(top = 14, bottom = 8))
        } else {
            if (folders.isNotEmpty()) {
                sectionHeading("文件夹", folders.size.toString())
                folders.forEach { folder -> addFolderRow(folder) }
            }
            if (files.isNotEmpty()) {
                sectionHeading("文件", if (totalFiles > files.size) "$totalFiles 项" else files.size.toString())
                files.forEach { file -> addFileRow(file, generation) }
            }
        }
        addPagination()
    }

    private fun sectionHeading(title: String, count: String) {
        val row = NativeUi.row(this).apply {
            setPadding(dp(20), dp(13), dp(20), dp(5))
        }
        row.addView(NativeUi.label(this, title, 13f, NativeUi.ink, true), LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(NativeUi.label(this, count, 10.5f, NativeUi.faint))
        content.addView(row)
    }

    private fun addFolderRow(folder: LibraryApi.FolderEntry) {
        val card = NativeUi.card(this, 14, 19)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.addView(NativeUi.label(this, "▰", 21f, NativeUi.blue).apply { gravity = Gravity.CENTER })
        card.addView(NativeUi.label(this, folder.name, 14f, NativeUi.ink, true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }, LinearLayout.LayoutParams(0, dp(42), 1f).apply { leftMargin = dp(12) })
        card.addView(NativeUi.pill(this, "⋯", onClick = { showFolderMenu(folder) }).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            contentDescription = "${folder.name} 操作菜单"
        })
        card.isClickable = true
        card.isFocusable = true
        card.setOnClickListener {
            path.add(folder)
            currentPage = 1
            load()
        }
        card.setOnLongClickListener {
            showFolderMenu(folder)
            true
        }
        content.addView(card, cardParams())
    }

    private fun addFileRow(file: FileItem, generation: Int) {
        val card = NativeUi.card(this, 13, 18)
        card.orientation = LinearLayout.HORIZONTAL
        card.gravity = Gravity.CENTER_VERTICAL
        card.addView(NativeUi.label(this, fileGlyph(file.type), 20f, NativeUi.blue).apply {
            gravity = Gravity.CENTER
        })
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(4), dp(6), dp(4))
        }
        column.addView(NativeUi.label(this, file.name.ifEmpty { "未命名文件" }, 13.5f, NativeUi.ink, true).apply {
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        })
        column.addView(NativeUi.label(this, "${file.sizeText}  ·  ${file.type.ifEmpty { "文件" }.uppercase()}", 10.5f, NativeUi.faint))
        card.addView(column, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(NativeUi.pill(this, "⋯", onClick = {
            if (isUiActive(generation)) NativeFileActions(this@FolderActivity, onChanged = { load() }).show(file)
        }).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            contentDescription = "${file.name} 操作菜单"
        })
        card.isClickable = true
        card.isFocusable = true
        card.setOnClickListener { openDetails(file) }
        card.setOnLongClickListener {
            if (isUiActive(generation)) NativeFileActions(this@FolderActivity, onChanged = { load() }).show(file)
            true
        }
        content.addView(card, cardParams())
    }

    private fun addPagination() {
        val panel = NativeUi.card(this, 13, 18)
        val row = NativeUi.row(this)
        val prev = NativeUi.pill(this, "‹ 上一页", onClick = {
            if (currentPage > 1 && !isLoading) {
                currentPage--
                load()
            }
        }).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            isEnabled = currentPage > 1 && !isLoading
            alpha = if (isEnabled) 1f else 0.45f
        }
        row.addView(prev, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(NativeUi.label(this, "$currentPage / $pageCount", 12f, NativeUi.ink, true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), 0)
        }, LinearLayout.LayoutParams(-2, dp(40)))
        val next = NativeUi.pill(this, "下一页 ›", onClick = {
            if (currentPage < pageCount && !isLoading) {
                currentPage++
                load()
            }
        }).apply {
            setPadding(dp(12), dp(9), dp(12), dp(9))
            isEnabled = currentPage < pageCount && !isLoading
            alpha = if (isEnabled) 1f else 0.45f
        }
        row.addView(next, LinearLayout.LayoutParams(0, -2, 1f))
        panel.addView(row)
        panel.addView(NativeUi.label(this, "共 $totalFiles 个文件 · 每页 $PAGE_SIZE 项", 10f, NativeUi.faint).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, 0)
        })
        content.addView(panel, cardParams(top = 12, bottom = 12))
    }

    private fun showLoadError(message: String) {
        content.removeAllViews()
        val panel = NativeUi.card(this, 20, 20).apply {
            gravity = Gravity.CENTER
            addView(NativeUi.label(this@FolderActivity, message, 13f, NativeUi.danger).apply {
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(16), dp(6), dp(16))
            })
            addView(NativeUi.pill(this@FolderActivity, "重试", primary = true, onClick = { load() }))
        }
        content.addView(panel, cardParams(top = 20))
    }

    private fun createFolder() {
        val input = folderNameInput("文件夹名称")
        AlertDialog.Builder(this)
            .setTitle("新建文件夹")
            .setView(dialogInputContainer(input))
            .setNegativeButton("取消", null)
            .setPositiveButton("创建") { _, _ ->
                val name = input.text.toString().trim()
                runOperation("创建文件夹失败", { LibraryApi.createFolder(name, path.last().id) }) { ok, message ->
                    toast(message)
                    if (ok) load()
                }
            }
            .show()
    }

    private fun showFolderMenu(folder: LibraryApi.FolderEntry) {
        AlertDialog.Builder(this)
            .setTitle(folder.name)
            .setItems(arrayOf("打开", "重命名", "分享文件夹", "删除空文件夹")) { _, index ->
                when (index) {
                    0 -> {
                        path.add(folder)
                        currentPage = 1
                        load()
                    }
                    1 -> renameFolder(folder)
                    2 -> shareFolder(folder)
                    3 -> confirmDeleteFolder(folder)
                }
            }
            .show()
    }

    private fun renameFolder(folder: LibraryApi.FolderEntry) {
        val input = folderNameInput("文件夹名称").apply { setText(folder.name); setSelection(text.length) }
        AlertDialog.Builder(this)
            .setTitle("重命名文件夹")
            .setView(dialogInputContainer(input))
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                runOperation("重命名失败", { LibraryApi.renameFolder(folder.id, input.text.toString()) }) { ok, message ->
                    toast(message)
                    if (ok) load()
                }
            }
            .show()
    }

    private fun confirmDeleteFolder(folder: LibraryApi.FolderEntry) {
        AlertDialog.Builder(this)
            .setTitle("删除文件夹？")
            .setMessage("只可删除空文件夹「${folder.name}」。如果文件夹仍有内容，服务端会保留它。")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ ->
                runOperation("删除失败", { LibraryApi.deleteFolder(folder.id) }) { ok, message ->
                    toast(message)
                    if (ok) load()
                }
            }
            .show()
    }

    private fun shareFolder(folder: LibraryApi.FolderEntry) {
        NativeFileActions(this, onChanged = { load() }).shareFolder(folder)
    }

    private fun shareCurrent() {
        if (path.lastIndex == 0) {
            toast("根目录不能分享")
            return
        }
        shareFolder(path.last())
    }

    private fun openDetails(file: FileItem) {
        if (file.hash.isBlank()) {
            toast("文件标识缺失，暂时无法打开详情")
            return
        }
        startActivity(Intent(this, DetailActivity::class.java).putExtra(DetailActivity.EXTRA_HASH, file.hash))
    }

    private fun folderNameInput(hintText: String) = EditText(this).apply {
        hint = hintText
        textSize = 15f
        setTextColor(NativeUi.ink)
        setHintTextColor(NativeUi.faint)
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        maxLines = 1
        setPadding(dp(14), dp(12), dp(14), dp(12))
        background = NativeUi.rounded(Color.WHITE, dp(14).toFloat(), Color.rgb(228, 232, 240), dp(1))
    }

    private fun dialogInputContainer(input: EditText): View = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(22), dp(8), dp(22), dp(4))
        addView(input, LinearLayout.LayoutParams(-1, -2))
    }

    private fun runOperation(
        fallbackError: String,
        operation: () -> Pair<Boolean, String>,
        onResult: (Boolean, String) -> Unit
    ) {
        if (destroyed || isFinishing) return
        try {
            io.execute {
                val result = try {
                    operation()
                } catch (e: Exception) {
                    false to (e.message?.takeIf { it.isNotBlank() }?.let { "$fallbackError：$it" } ?: fallbackError)
                }
                main.post {
                    if (!destroyed && !isFinishing && !isDestroyed) onResult(result.first, result.second)
                }
            }
        } catch (_: RejectedExecutionException) {
            toast("页面已关闭")
        }
    }

    private fun isUiActive(generation: Int): Boolean =
        !destroyed && !isFinishing && !isDestroyed && generation == loadGeneration

    private fun toast(message: String) {
        if (!destroyed && !isFinishing && !isDestroyed) {
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun cardParams(top: Int = 5, bottom: Int = 5) = LinearLayout.LayoutParams(-1, -2).apply {
        leftMargin = dp(15)
        rightMargin = dp(15)
        topMargin = dp(top)
        bottomMargin = dp(bottom)
    }

    private fun fileGlyph(type: String): String = when (type.lowercase()) {
        "apk" -> "◈"
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg" -> "▧"
        "mp4", "webm", "mov", "m4v", "3gp", "mkv" -> "▶"
        "mp3", "wav", "ogg", "m4a", "flac", "aac" -> "♫"
        "zip", "rar", "7z", "tar", "gz" -> "▣"
        else -> "▤"
    }

    private fun dp(value: Int): Int = NativeUi.dp(this, value.toFloat())

    override fun onDestroy() {
        destroyed = true
        loadGeneration++
        io.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val PAGE_SIZE = 50
    }
}
