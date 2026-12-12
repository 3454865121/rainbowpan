package cn.ju0.rainbowpan

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.Auth
import cn.ju0.rainbowpan.data.Page
import cn.ju0.rainbowpan.data.SiteConfig

import cn.ju0.rainbowpan.ui.screens.EmailAuthDialog
import cn.ju0.rainbowpan.ui.screens.FilesScreen
import cn.ju0.rainbowpan.ui.screens.FolderScreen
import cn.ju0.rainbowpan.ui.screens.HomeScreen
import cn.ju0.rainbowpan.ui.screens.MineScreen
import cn.ju0.rainbowpan.ui.screens.SearchScreen
import cn.ju0.rainbowpan.ui.screens.UploadScreen
import cn.ju0.rainbowpan.ui.theme.LocalPalette
import cn.ju0.rainbowpan.ui.theme.RainbowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Auth.site(this)
        setContent { App() }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    HOME("首页", Icons.Default.Home),
    FILES("文件", Icons.Default.Folder),
    UPLOAD("上传", Icons.Default.CloudUpload),
    MINE("我的", Icons.Default.Person)
}

@Composable
fun App() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    val systemDark = isSystemInDarkTheme()
    var dark by remember { mutableStateOf(systemDark) }
    var tab by remember { mutableStateOf(Tab.HOME) }

    var page by remember { mutableStateOf(Page()) }
    var loading by remember { mutableStateOf(false) }
    var mine by remember { mutableStateOf(false) }
    var currentPage by remember { mutableIntStateOf(1) }

    var siteCfg by remember { mutableStateOf(SiteConfig()) }
    var siteStatus by remember { mutableStateOf("") }
    var loggedIn by remember { mutableStateOf(false) }
    var nickname by remember { mutableStateOf(Auth.cachedNickname(ctx)) }
    var email by remember { mutableStateOf(Auth.cachedEmail(ctx)) }
    var avatar by remember { mutableStateOf("") }
    var showLogin by remember { mutableStateOf(false) }
    var sheetItem by remember { mutableStateOf<cn.ju0.rainbowpan.data.FileItem?>(null) }
    var shareItem by remember { mutableStateOf<cn.ju0.rainbowpan.data.FileItem?>(null) }
    var accessItem by remember { mutableStateOf<cn.ju0.rainbowpan.data.FileItem?>(null) }
    var moveItem by remember { mutableStateOf<cn.ju0.rainbowpan.data.FileItem?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var showFolders by remember { mutableStateOf(false) }
    // 多选：null 表示未进入多选模式
    var selected by remember { mutableStateOf<Set<String>?>(null) }
    var batchBusy by remember { mutableStateOf(false) }

    // 应用内更新
    var updateManifest by remember { mutableStateOf<cn.ju0.rainbowpan.util.Updater.Manifest?>(null) }
    var updateBusy by remember { mutableStateOf(false) }
    var updateMsg by remember { mutableStateOf("") }

    fun checkUpdate() {
        if (updateBusy) return
        updateBusy = true
        updateMsg = ""
        scope.launch {
            val m = withContext(Dispatchers.IO) { cn.ju0.rainbowpan.util.Updater.fetch() }
            updateBusy = false
            if (!m.ok) { updateMsg = m.error; return@launch }
            if (cn.ju0.rainbowpan.util.Updater.isNewer(m.version, Config.VERSION)) {
                updateManifest = m
            } else {
                updateMsg = "已是最新版本（${Config.VERSION}）"
                Toast.makeText(ctx, updateMsg, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun doUpdate(m: cn.ju0.rainbowpan.util.Updater.Manifest) {
        updateBusy = true
        updateMsg = "正在下载 ${m.version}…"
        scope.launch {
            val (file, err) = withContext(Dispatchers.IO) {
                cn.ju0.rainbowpan.util.Updater.download(ctx, m) { }
            }
            updateBusy = false
            if (file == null) {
                updateMsg = "下载失败：$err"
                return@launch
            }
            updateManifest = null
            val (ok, e2) = cn.ju0.rainbowpan.util.Updater.install(ctx, file)
            if (!ok) updateMsg = "安装失败：$e2"
        }
    }

    fun load(p: Int = 1, isMine: Boolean = mine) {
        if (loading) return
        loading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { Api.list(p, isMine) }
            page = result
            currentPage = p
            loading = false
        }
    }

    /** 点击文件：图片/视频/音频/文本直接预览，APK 走下载安装，其余进详情页 */
    fun openFile(f: cn.ju0.rainbowpan.data.FileItem) {
        if (f.hash.isEmpty()) {
            Toast.makeText(ctx, "缺少文件标识", Toast.LENGTH_SHORT).show()
            return
        }
        cn.ju0.rainbowpan.data.Records.visit(ctx, f)
        val t = f.type.lowercase()
        val viewable = t in setOf(
            "jpg","jpeg","png","gif","webp","bmp","svg","ico",
            "mp4","webm","mov","m4v","3gp","mkv","flv","avi",
            "mp3","wav","ogg","m4a","flac","aac",
            "txt","md","json","log","csv","xml","yml","yaml","ini","conf",
            "js","css","html","php","java","kt","py","sh","sql"
        )
        // 压缩包 -> 浏览压缩包内容
        if (t in setOf("zip", "jar", "docx", "xlsx", "pptx", "rar", "7z", "tar", "gz")) {
            ctx.startActivity(
                android.content.Intent(ctx, cn.ju0.rainbowpan.ui.ArchiveActivity::class.java)
                    .putExtra(cn.ju0.rainbowpan.ui.ArchiveActivity.EXTRA_HASH, f.hash)
                    .putExtra(cn.ju0.rainbowpan.ui.ArchiveActivity.EXTRA_NAME, f.name)
                    .putExtra(cn.ju0.rainbowpan.ui.ArchiveActivity.EXTRA_TYPE, f.type)
            )
            return
        }
        if (viewable) {
            ctx.startActivity(
                android.content.Intent(ctx, cn.ju0.rainbowpan.ui.PreviewActivity::class.java)
                    .putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_HASH, f.hash)
                    .putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_TYPE, f.type)
                    .putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_NAME, f.name)
                    .putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_PWD, f.pwd)
            )
        } else {
            ctx.startActivity(
                android.content.Intent(ctx, cn.ju0.rainbowpan.ui.DetailActivity::class.java)
                    .putExtra(cn.ju0.rainbowpan.ui.DetailActivity.EXTRA_HASH, f.hash)
            )
        }
    }


    fun copyText(text: String, tip: String) {
        val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
            as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("链接", text))
        Toast.makeText(ctx, tip, Toast.LENGTH_SHORT).show()
    }

    // 删除确认弹窗状态：存待确认的动作
    var confirmDialog by remember {
        mutableStateOf<Triple<String, String, () -> Unit>?>(null)
    }

    /** 统一的删除确认弹窗（Compose 实现） */
    fun confirmDelete(title: String, message: String, onConfirm: () -> Unit) {
        confirmDialog = Triple(title, message, onConfirm)
    }

    fun deleteFile(f: cn.ju0.rainbowpan.data.FileItem) {
        confirmDelete(
            title = "删除文件",
            message = "确定把「${f.name}」移入回收站吗？\n30 天内可以恢复。"
        ) {
            scope.launch {
                val (ok, msg) = withContext(Dispatchers.IO) { Api.delete(f.hash) }
                Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
                if (ok) load(currentPage, mine)
            }
        }
    }

    fun loadConfig() {
        scope.launch {
            val (cfg, acct) = withContext(Dispatchers.IO) {
                Api.config() to Auth.profile()
            }
            siteCfg = cfg
            siteStatus = if (cfg.ok) "正常" else cfg.error.ifEmpty { "异常" }

            // 登录态只认 profile 接口
            loggedIn = acct.loggedIn
            if (acct.loggedIn) {
                if (acct.nickname.isNotEmpty()) nickname = acct.nickname
                if (acct.email.isNotEmpty()) email = acct.email
                avatar = acct.avatar
                Auth.saveProfile(
                    ctx,
                    acct.email.ifEmpty { email },
                    acct.nickname.ifEmpty { nickname },
                    acct.uid
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        load(1, false)
        loadConfig()
    }

    RainbowTheme(dark = dark) {
        val p = LocalPalette.current
        Box(Modifier.fillMaxSize().background(p.bg)) {
            Scaffold(
                containerColor = Color.Transparent,
                bottomBar = {
                    NavigationBar(
                        containerColor = p.dock,
                        tonalElevation = 0.dp
                    ) {
                        Tab.entries.forEach { t ->
                            if (t == Tab.UPLOAD) {
                                // 中间主按钮：圆形实心
                                NavigationBarItem(
                                    selected = tab == t,
                                    onClick = { tab = t; showFolders = false; showSearch = false },
                                    icon = {
                                        Box(
                                            Modifier
                                                .size(42.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(p.accent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                t.icon, t.label,
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            t.label, fontSize = 10.5.sp,
                                            color = if (tab == t) p.accent else p.inkDim3
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = Color.Transparent
                                    )
                                )
                            } else {
                                NavigationBarItem(
                                    selected = tab == t,
                                    onClick = { tab = t; showFolders = false; showSearch = false },
                                    icon = {
                                        Icon(
                                            t.icon, t.label,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = { Text(t.label, fontSize = 10.5.sp) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = p.accent,
                                        selectedTextColor = p.accent,
                                        unselectedIconColor = p.inkDim3,
                                        unselectedTextColor = p.inkDim3,
                                        indicatorColor = p.accentSoft
                                    )
                                )
                            }
                        }
                    }
                }
            ) { pad ->
                Column(Modifier.fillMaxSize().padding(pad)) {
                    if (selected != null) {
                        // 多选操作栏
                        val p2 = LocalPalette.current
                        androidx.compose.foundation.layout.Row(
                            Modifier
                                .fillMaxWidth()
                                .background(p2.card)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "已选 ${selected!!.size} 项",
                                fontSize = 14.sp, color = p2.ink,
                                modifier = Modifier.weight(1f)
                            )
                            androidx.compose.material3.IconButton(
                                enabled = !batchBusy,
                                onClick = {
                                    val hashes = selected!!.toList()
                                    val items = page.items.filter { it.hash in hashes }
                                    batchBusy = true
                                    scope.launch {
                                        var ok = 0
                                        var fail = ""
                                        withContext(Dispatchers.IO) {
                                            for (it in items) {
                                                var fid = it.id
                                                if (fid <= 0) {
                                                    val info = cn.ju0.rainbowpan.data.Api.accessInfo(it.hash)
                                                    if (info.ok) fid = info.id
                                                }
                                                if (fid <= 0) {
                                                    val alt = cn.ju0.rainbowpan.data.LibraryApi.findIdByHash(it.hash)
                                                    if (alt > 0) fid = alt
                                                }
                                                if (fid <= 0) { fail = "部分文件无法识别"; continue }
                                                val (o, m) = cn.ju0.rainbowpan.data.LibraryApi.moveFiles(listOf(fid), 0)
                                                if (o) ok++ else fail = m
                                            }
                                        }
                                        batchBusy = false
                                        selected = null
                                        Toast.makeText(ctx, "已移动 $ok 个" + if (fail.isNotEmpty()) "，$fail" else "", Toast.LENGTH_SHORT).show()
                                        load(currentPage, mine)
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.DriveFileMove, "批量移回根目录",
                                    tint = p.accent, modifier = Modifier.size(20.dp)
                                )
                            }
                            androidx.compose.material3.IconButton(
                                enabled = !batchBusy,
                                onClick = {
                                    val hashes = selected!!.toList()
                                    confirmDelete(
                                        title = "批量删除",
                                        message = "确定把选中的 ${hashes.size} 个文件移入回收站吗？\n30 天内可以恢复。"
                                    ) {
                                        batchBusy = true
                                        scope.launch {
                                            var ok = 0
                                            var fail = ""
                                            withContext(Dispatchers.IO) {
                                                for (h in hashes) {
                                                    val (o, m) = Api.delete(h)
                                                    if (o) ok++ else fail = m
                                                }
                                            }
                                            batchBusy = false
                                            selected = null
                                            Toast.makeText(ctx, "已删除 $ok 个" + if (fail.isNotEmpty()) "，$fail" else "", Toast.LENGTH_SHORT).show()
                                            load(currentPage, mine)
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    Icons.Default.Delete, "批量删除",
                                    tint = p.danger, modifier = Modifier.size(20.dp)
                                )
                            }
                            androidx.compose.material3.TextButton(
                                onClick = { selected = null }
                            ) { Text("取消", fontSize = 12.5.sp) }
                        }
                    }

                    if (showFolders) {
                        BackHandler { showFolders = false }
                        FolderScreen(
                            onOpen = { f -> openFile(f) },
                            onLongPress = { f -> sheetItem = f }
                        )
                    } else if (showSearch) {
                        BackHandler { showSearch = false }
                        SearchScreen(
                            onOpen = { f -> openFile(f) },
                            onLongPress = { f -> sheetItem = f }
                        )
                    } else when (tab) {
                        Tab.HOME -> HomeScreen(
                            items = page.items,
                            loading = loading,
                            error = page.error,
                            total = page.total,
                            onRefresh = { load(1, false) },
                            onOpen = { f -> openFile(f) },
                            onLongPress = { f -> sheetItem = f },
                            onMore = { f -> sheetItem = f },
                            onSearch = { showSearch = true },
                            selection = selected,
                            onToggleSelect = { f ->
                                val cur = selected ?: emptySet()
                                selected = if (f.hash in cur) {
                                    (cur - f.hash).ifEmpty { null }
                                } else cur + f.hash
                            }
                        )
                        Tab.FILES -> FilesScreen(
                            items = page.items,
                            loading = loading,
                            error = page.error,
                            page = currentPage,
                            pages = page.pages,
                            mine = mine,
                            onToggleMine = { mine = !mine; load(1, mine) },
                            onPrev = { if (currentPage > 1) load(currentPage - 1) },
                            onNext = { if (currentPage < page.pages) load(currentPage + 1) },
                            onRefresh = { load(currentPage, mine) },
                            onOpen = { f -> openFile(f) },
                            onLongPress = { f -> sheetItem = f },
                            onMore = { f -> sheetItem = f },
                            onSearch = { showSearch = true },
                            selection = selected,
                            onToggleSelect = { f ->
                                val cur = selected ?: emptySet()
                                selected = if (f.hash in cur) {
                                    (cur - f.hash).ifEmpty { null }
                                } else cur + f.hash
                            }
                        )
                        Tab.UPLOAD -> UploadScreen(
                            onUploaded = { load(1, false); loadConfig() }
                        )
                        Tab.MINE -> MineScreen(
                            loggedIn = loggedIn,
                            nickname = nickname,
                            email = email,
                            avatar = avatar,
                            dark = dark,
                            onToggleTheme = { dark = !dark },
                            onLogin = { showLogin = true },
                            onLogout = {
                                Auth.logout()
                                loggedIn = false
                                nickname = ""
                            },
                            onCheckSite = { loadConfig() },
                            onCheckUpdate = { checkUpdate() },
                            onOpenFolders = { showFolders = true },
                            onOpenHistory = {
                                ctx.startActivity(
                                    android.content.Intent(ctx, cn.ju0.rainbowpan.ui.RecordsActivity::class.java)
                                )
                            },
                            onOpenFavorites = {
                                ctx.startActivity(
                                    android.content.Intent(ctx, cn.ju0.rainbowpan.ui.RecordsActivity::class.java)
                                        .putExtra(cn.ju0.rainbowpan.ui.RecordsActivity.EXTRA_FAVORITE, true)
                                )
                            },
                            onOpenTrash = {
                                ctx.startActivity(
                                    android.content.Intent(ctx, cn.ju0.rainbowpan.ui.TrashActivity::class.java)
                                )
                            },
                            siteStatus = siteStatus
                        )
                    }
                }
            }


            sheetItem?.let { f ->
                cn.ju0.rainbowpan.ui.components.FileActionSheet(
                    item = f,
                    onDismiss = { sheetItem = null },
                    onPreview = { openFile(f) },
                    onDownload = {
                        val url = cn.ju0.rainbowpan.Config.site + "down.php/" + f.hash + "." + f.type.ifEmpty { "file" }
                        cn.ju0.rainbowpan.util.Downloader.start(
                            ctx, url, f.name.ifEmpty { f.hash },
                            cn.ju0.rainbowpan.util.Downloader.mimeOf(f.type)
                        )
                    },
                    onCopyDownload = {
                        copyText(
                            cn.ju0.rainbowpan.Config.site + "down.php/" + f.hash + "." + f.type.ifEmpty { "file" },
                            "下载链接已复制"
                        )
                    },
                    onCopyPage = {
                        copyText(
                            cn.ju0.rainbowpan.Config.site + "file.php?hash=" + f.hash,
                            "页面链接已复制"
                        )
                    },
                    isFavorite = cn.ju0.rainbowpan.data.Records.isFavorite(ctx, f.hash),
                    onToggleFavorite = {
                        val added = cn.ju0.rainbowpan.data.Records.toggleFavorite(ctx, f)
                        Toast.makeText(
                            ctx,
                            if (added) "已收藏" else "已取消收藏",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onMove = { moveItem = f },
                    onMultiSelect = { selected = setOf(f.hash) },
                    onShare = { shareItem = f },
                    onAccess = {
                        scope.launch {
                            val (ok, hide, pwd) = withContext(Dispatchers.IO) {
                                cn.ju0.rainbowpan.data.Api.fileAccess(f.hash)
                            }
                            accessItem = if (ok) f.copy(hide = if (hide) 1 else 0, pwd = pwd) else f
                        }
                    },
                    onDetail = {
                        ctx.startActivity(
                            android.content.Intent(ctx, cn.ju0.rainbowpan.ui.DetailActivity::class.java)
                                .putExtra(cn.ju0.rainbowpan.ui.DetailActivity.EXTRA_HASH, f.hash)
                        )
                    },
                    onDelete = { deleteFile(f) }
                )
            }

            updateManifest?.let { m ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { if (!updateBusy) updateManifest = null },
                    containerColor = cn.ju0.rainbowpan.ui.theme.LocalPalette.current.bg,
                    title = {
                        Text("发现新版本 ${m.version}", fontSize = 17.sp)
                    },
                    text = {
                        Column {
                            Text(
                                "当前 ${Config.VERSION}",
                                fontSize = 12.sp,
                                color = cn.ju0.rainbowpan.ui.theme.LocalPalette.current.inkDim3
                            )
                            if (m.notes.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    m.notes,
                                    fontSize = 12.5.sp,
                                    color = cn.ju0.rainbowpan.ui.theme.LocalPalette.current.ink
                                )
                            }
                            if (updateBusy && updateMsg.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    updateMsg, fontSize = 11.5.sp,
                                    color = cn.ju0.rainbowpan.ui.theme.LocalPalette.current.inkDim3
                                )
                            }
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.Button(
                            enabled = !updateBusy,
                            onClick = { doUpdate(m) },
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = cn.ju0.rainbowpan.ui.theme.LocalPalette.current.accent
                            )
                        ) { Text(if (updateBusy) "下载中…" else "立即更新") }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { if (!updateBusy) updateManifest = null }
                        ) { Text("稍后", fontSize = 12.sp) }
                    }
                )
            }

            moveItem?.let { f ->
                cn.ju0.rainbowpan.ui.components.MoveDialog(
                    item = f,
                    onDismiss = { moveItem = null },
                    onMoved = { load(currentPage, mine) }
                )
            }

            accessItem?.let { f ->
                cn.ju0.rainbowpan.ui.components.AccessDialog(
                    item = f,
                    currentHide = f.hide == 1,
                    currentPwd = f.pwd,
                    onDismiss = { accessItem = null },
                    onSaved = { load(currentPage, mine) }
                )
            }

            shareItem?.let { f ->
                cn.ju0.rainbowpan.ui.components.ShareDialog(item = f) { shareItem = null }
            }

            confirmDialog?.let { (title, message, action) ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmDialog = null },
                    containerColor = p.card,
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                    title = {
                        Text(
                            title, fontSize = 16.sp,
                            color = p.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                        )
                    },
                    text = { Text(message, fontSize = 13.sp, color = p.inkDim) },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            onClick = {
                                confirmDialog = null
                                action()
                            }
                        ) { Text("删除", fontSize = 13.sp, color = p.danger) }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(
                            onClick = { confirmDialog = null }
                        ) { Text("取消", fontSize = 13.sp) }
                    }
                )
            }

            if (showLogin) {
                EmailAuthDialog(
                    onDismiss = { showLogin = false },
                    onSuccess = { mail ->
                        email = mail
                        showLogin = false
                        loggedIn = true
                        Auth.saveProfile(ctx, mail, nickname, Auth.cachedUid(ctx))
                        loadConfig()
                    }
                )
            }
        }
    }
}