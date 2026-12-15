package cn.ju0.rainbowpan

import android.app.AlertDialog
import cn.ju0.rainbowpan.data.Records
import cn.ju0.rainbowpan.data.Uploader
import cn.ju0.rainbowpan.util.Updater
import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Color
import android.text.InputType
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.Auth
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.data.OssUploader
import cn.ju0.rainbowpan.data.Page
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.ui.DetailActivity
import cn.ju0.rainbowpan.ui.PreviewActivity
import cn.ju0.rainbowpan.ui.ArchiveActivity
import cn.ju0.rainbowpan.ui.components.NativeUi
import cn.ju0.rainbowpan.util.Downloader
import java.util.concurrent.Executors
import kotlin.math.max

/** AndroidX View-only shell. Compose is not used by this Activity. */
class MainActivity : AppCompatActivity() {
    private enum class Tab(val label: String, val glyph: String) {
        HOME("首页", "⌂"), FILES("文件", "▤"), UPLOAD("上传", "+"), MINE("我的", "◉")
    }

    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private lateinit var root: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var headerSub: TextView
    private lateinit var toolbarRight: LinearLayout
    private lateinit var body: FrameLayout
    private lateinit var nav: LinearLayout
    private lateinit var swipe: SwipeRefreshLayout
    private var tab = Tab.HOME
    private var page = Page()
    private var currentPage = 1
    private var mineOnly = false
    private var loading = false
    private var searchMode = false
    private var searchInput: EditText? = null
    private var nickname = ""
    private var email = ""
    private var avatar = ""
    private var loggedIn = false
    private var selected = LinkedHashSet<String>()
    private var uploadHide = false
    private var uploadPassword = ""
    private var dark = false

    private val picker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) upload(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Auth.site(this)
        window.statusBarColor = NativeUi.bg
        window.navigationBarColor = android.graphics.Color.WHITE
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }
        buildShell()
        load(1, false)
        loadProfile()
    }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(NativeUi.bg)
            clipChildren = false
            clipToPadding = false
        }
        setContentView(root)

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(NativeUi.dp(this@MainActivity, 22f), NativeUi.dp(this@MainActivity, 16f),
                NativeUi.dp(this@MainActivity, 14f), NativeUi.dp(this@MainActivity, 10f))
        }
        val heading = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        headerTitle = NativeUi.label(this, "彩虹云盘", 25f, NativeUi.ink, true)
        headerSub = NativeUi.label(this, "文件都在这里", 12f, NativeUi.faint)
        heading.addView(headerTitle)
        heading.addView(headerSub, LinearLayout.LayoutParams(-2, NativeUi.dp(this, 19f)))
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
        toolbarRight = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(toolbarRight)
        root.addView(header, LinearLayout.LayoutParams(-1, -2))

        swipe = SwipeRefreshLayout(this).apply {
            setColorSchemeColors(NativeUi.blue, NativeUi.cyan)
            setOnRefreshListener { load(currentPage, mineOnly, currentKeyword) }
        }
        body = FrameLayout(this)
        swipe.addView(body, ViewGroup.LayoutParams(-1, -1))
        root.addView(swipe, LinearLayout.LayoutParams(-1, 0, 1f))

        nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(NativeUi.dp(this@MainActivity, 10f), NativeUi.dp(this@MainActivity, 7f),
                NativeUi.dp(this@MainActivity, 10f), NativeUi.dp(this@MainActivity, 7f))
            background = NativeUi.glass(this@MainActivity, NativeUi.dp(this@MainActivity, 32f).toFloat())
            elevation = NativeUi.dp(this@MainActivity, 12f).toFloat()
        }
        val navWrap = FrameLayout(this).apply {
            setPadding(NativeUi.dp(this@MainActivity, 16f), NativeUi.dp(this@MainActivity, 8f),
                NativeUi.dp(this@MainActivity, 16f), NativeUi.dp(this@MainActivity, 12f))
            addView(nav, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        }
        root.addView(navWrap, LinearLayout.LayoutParams(-1, -2))
        renderNav()
        renderCurrent()
    }

    private var currentKeyword = ""

    private fun renderNav() {
        nav.removeAllViews()
        Tab.entries.forEach { t ->
            val active = tab == t
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(NativeUi.dp(this@MainActivity, 8f), NativeUi.dp(this@MainActivity, 5f),
                    NativeUi.dp(this@MainActivity, 8f), NativeUi.dp(this@MainActivity, 3f))
                if (active && t != Tab.UPLOAD) background = NativeUi.rounded(0x22FFFFFF, NativeUi.dp(this@MainActivity, 24f).toFloat())
                setOnClickListener {
                    if (t == Tab.UPLOAD) { showUploadOptions(); return@setOnClickListener }
                    tab = t; searchMode = false; selected.clear()
                    renderNav(); renderCurrent()
                    animate().scaleX(0.94f).scaleY(0.94f).setDuration(90).withEndAction {
                        animate().scaleX(1f).scaleY(1f).setDuration(380)
                            .setInterpolator(android.view.animation.OvershootInterpolator(2.4f)).start()
                    }.start()
                }
            }
            val icon = NativeUi.label(this, t.glyph, if (t == Tab.UPLOAD) 22f else 20f,
                if (active || t == Tab.UPLOAD) NativeUi.blue else NativeUi.faint, true).apply { gravity = Gravity.CENTER }
            val label = NativeUi.label(this, t.label, 10.5f,
                if (active) NativeUi.blue else NativeUi.faint, active).apply { gravity = Gravity.CENTER }
            item.addView(icon, LinearLayout.LayoutParams(-1, NativeUi.dp(this, 25f)))
            item.addView(label)
            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }

    private fun renderCurrent() {
        when {
            searchMode -> renderSearch()
            tab == Tab.HOME || tab == Tab.FILES -> renderFiles()
            tab == Tab.MINE -> renderMine()
            else -> renderFiles()
        }
        renderToolbar()
    }

    private fun renderToolbar() {
        toolbarRight.removeAllViews()
        if (searchMode) {
            val input = EditText(this).apply {
                hint = "搜索文件名"
                textSize = 14f
                maxLines = 1
                setPadding(NativeUi.dp(this@MainActivity, 14f), 0, NativeUi.dp(this@MainActivity, 14f), 0)
                background = NativeUi.rounded(0xF0FFFFFF.toInt(), NativeUi.dp(this@MainActivity, 22f).toFloat())
                setText(currentKeyword)
                setOnEditorActionListener { v, _, _ ->
                    currentKeyword = v.text.toString().trim()
                    load(1, false, currentKeyword)
                    true
                }
            }
            searchInput = input
            toolbarRight.addView(input, LinearLayout.LayoutParams(NativeUi.dp(this, 205f), NativeUi.dp(this, 42f)))
            toolbarRight.addView(NativeUi.pill(this, "×", onClick = { searchMode = false; currentKeyword = ""; renderCurrent() }),
                LinearLayout.LayoutParams(-2, -2).apply { leftMargin = NativeUi.dp(this@MainActivity, 5f) })
        } else if (tab == Tab.HOME || tab == Tab.FILES) {
            toolbarRight.addView(NativeUi.pill(this, "⌕", onClick = { searchMode = true; renderCurrent() }))
            toolbarRight.addView(NativeUi.pill(this, "↻", onClick = { load(currentPage, mineOnly, currentKeyword) }),
                LinearLayout.LayoutParams(-2, -2).apply { leftMargin = NativeUi.dp(this@MainActivity, 4f) })
        }
    }

    private fun load(p: Int, mine: Boolean, keyword: String = "") {
        if (loading) return
        loading = true
        swipe.isRefreshing = true
        renderCurrent()
        io.execute {
            val result = Api.list(p, mine, keyword)
            main.post {
                page = result; currentPage = p; mineOnly = mine; currentKeyword = keyword
                loading = false; swipe.isRefreshing = false
                renderCurrent()
            }
        }
    }

    private fun renderSearch() {
        headerTitle.text = "搜索文件"
        headerSub.text = "输入名称关键字"
        body.removeAllViews()
        val wrapper = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(wrapper, ViewGroup.LayoutParams(-1, -1))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(NativeUi.dp(this@MainActivity,16f),0,NativeUi.dp(this@MainActivity,16f),0) }
        val row = NativeUi.row(this)
        val input = EditText(this).apply {
            hint = "搜索文件名"
            maxLines = 1
            textSize = 14f
            setText(currentKeyword)
            setPadding(NativeUi.dp(this@MainActivity,14f),0,NativeUi.dp(this@MainActivity,14f),0)
            background = NativeUi.rounded(Color.WHITE,NativeUi.dp(this@MainActivity,22f).toFloat())
            setOnEditorActionListener { v,_,_-> currentKeyword=v.text.toString().trim();load(1,false,currentKeyword);true }
        }
        row.addView(input,LinearLayout.LayoutParams(0,NativeUi.dp(this,46f),1f))
        row.addView(NativeUi.pill(this,"搜索",true,true){currentKeyword=input.text.toString().trim();load(1,false,currentKeyword)},LinearLayout.LayoutParams(-2,-2).apply{leftMargin=NativeUi.dp(this@MainActivity,8f)})
        col.addView(row,LinearLayout.LayoutParams(-1,-2).apply{topMargin=NativeUi.dp(this@MainActivity,8f);bottomMargin=NativeUi.dp(this@MainActivity,12f)})
        wrapper.addView(col, ViewGroup.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))
        val listHost = FrameLayout(this)
        wrapper.addView(listHost, LinearLayout.LayoutParams(-1, 0, 1f))
        val old=tab
        tab=Tab.HOME
        renderFiles(listHost)
        tab=old
    }

    private fun renderFiles(target: ViewGroup? = null) {
        headerTitle.text = if (searchMode) "搜索" else if (tab == Tab.HOME) "彩虹云盘" else "文件"
        headerSub.text = if (!page.ok && page.error.isNotEmpty()) page.error else "共 ${page.total} 个文件"
        val host: ViewGroup = target ?: body
        host.removeAllViews()
        val scroll = ScrollView(this).apply { clipToPadding = false; setPadding(0, 0, 0, NativeUi.dp(this@MainActivity, 8f)) }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        if (tab == Tab.FILES && !searchMode) {
            val chips = NativeUi.row(this).apply { setPadding(NativeUi.dp(this@MainActivity, 18f), NativeUi.dp(this@MainActivity, 3f), 0, NativeUi.dp(this@MainActivity, 10f)) }
            chips.addView(NativeUi.pill(this, if (mineOnly) "全部" else "全部", !mineOnly) { if (mineOnly) load(1,false) })
            chips.addView(NativeUi.pill(this, "我的", mineOnly) { if (!mineOnly) load(1,true) }, LinearLayout.LayoutParams(-2,-2).apply { leftMargin=NativeUi.dp(this@MainActivity,8f) })
            col.addView(chips)
        }
        if (loading && page.items.isEmpty()) {
            repeat(6) { idx ->
                val sk = NativeUi.card(this, 14, 18)
                sk.addView(NativeUi.label(this, if (idx % 2 == 0) "━━━━━━━━━━━━━━" else "━━━━━━━━━━", 14f, 0xFFE7EBF2.toInt()))
                col.addView(sk, cardParams())
            }
        } else if (page.items.isEmpty()) {
            val empty = NativeUi.card(this, 24, 24)
            empty.gravity = Gravity.CENTER
            empty.addView(NativeUi.label(this, page.error.ifEmpty { if (searchMode) "没有找到匹配文件" else "这里还没有文件" }, 14f, NativeUi.muted))
            col.addView(empty, cardParams())
        } else {
            page.items.forEachIndexed { i, f ->
                val card = NativeUi.card(this, 12, 20)
                card.orientation = LinearLayout.HORIZONTAL
                card.gravity = Gravity.CENTER_VERTICAL
                val icon = TextView(this).apply {
                    text = typeGlyph(f.type); textSize = 20f; gravity = Gravity.CENTER
                    setTextColor(typeColor(f.type)); background = NativeUi.rounded(0x20FFFFFF, NativeUi.dp(this@MainActivity, 13f).toFloat())
                }
                card.addView(icon, LinearLayout.LayoutParams(NativeUi.dp(this, 43f), NativeUi.dp(this, 43f)))
                val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(NativeUi.dp(this@MainActivity, 12f), 0, NativeUi.dp(this@MainActivity, 4f), 0) }
                val title = NativeUi.label(this, f.name, 14f, NativeUi.ink, true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
                val sub = NativeUi.label(this, "${f.sizeText}  ·  ${f.time.take(10)}  ·  ${f.type.uppercase()}", 11f, NativeUi.faint)
                info.addView(title); info.addView(sub, LinearLayout.LayoutParams(-1, NativeUi.dp(this, 20f)))
                card.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
                val more = NativeUi.pill(this, "⋯", onClick = { showFileMenu(card, f) })
                card.addView(more, LinearLayout.LayoutParams(-2,-2))
                card.setOnClickListener { if (selected.isNotEmpty()) toggleSelection(f) else openFile(f) }
                card.setOnLongClickListener { if (selected.isEmpty()) selected.add(f.hash); showFileMenu(card,f); true }
                col.addView(card, cardParams())
                if (i < page.items.lastIndex) col.addView(NativeUi.spacer(this, 2))
            }
            if (page.pages > 1) renderPager(col)
        }
        scroll.addView(col)
        host.addView(scroll, ViewGroup.LayoutParams(-1, -1))
    }

    private fun renderPager(col: LinearLayout) {
        val row = NativeUi.row(this, Gravity.CENTER)
        row.addView(NativeUi.pill(this, "上一页", onClick = { if (currentPage > 1) load(currentPage - 1, mineOnly, currentKeyword) }))
        row.addView(NativeUi.label(this, "  $currentPage / ${page.pages}  ", 12f, NativeUi.muted))
        row.addView(NativeUi.pill(this, "下一页", onClick = { if (currentPage < page.pages) load(currentPage + 1, mineOnly, currentKeyword) }))
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin=NativeUi.dp(this@MainActivity,10f) })
    }

    private fun renderMine() {
        headerTitle.text = if (loggedIn) nickname.ifEmpty { "我的" } else "我的"
        headerSub.text = if (loggedIn) email else "登录后使用完整功能"
        body.removeAllViews()
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val profile=NativeUi.card(this,20,24)
        profile.addView(NativeUi.label(this, if(loggedIn) "◉  $nickname" else "◉  游客", 19f, NativeUi.ink, true))
        profile.addView(NativeUi.label(this, if(loggedIn) email else "邮箱登录", 12f, NativeUi.muted), LinearLayout.LayoutParams(-1,NativeUi.dp(this,25f)))
        col.addView(profile,cardParams())
        val items = mutableListOf<Pair<String,()->Unit>>()
        if (!loggedIn) items += "邮箱登录 / 注册" to { showAuthDialog() }
        else items += "退出登录" to { Auth.logout(); loggedIn=false;nickname="";email="";renderCurrent() }
        items += "我的文件夹" to { openFolders() }
        items += "浏览记录" to { startActivity(Intent(this,cn.ju0.rainbowpan.ui.RecordsActivity::class.java)) }
        items += "我的收藏" to { startActivity(Intent(this,cn.ju0.rainbowpan.ui.RecordsActivity::class.java).putExtra(cn.ju0.rainbowpan.ui.RecordsActivity.EXTRA_FAVORITE,true)) }
        items += "回收站" to { startActivity(Intent(this,cn.ju0.rainbowpan.ui.TrashActivity::class.java)) }
        items += "检查更新" to { checkUpdate() }
        items += "外观：${if(dark) "深色" else "浅色"}" to { dark=!dark; renderCurrent() }
        items.forEach { (label, action) ->
            val c=NativeUi.card(this,15,18); c.addView(NativeUi.label(this,"›   $label",14f,NativeUi.ink))
            c.setOnClickListener { action() }; col.addView(c,cardParams())
        }
        scroll.addView(col); body.addView(scroll)
    }

    private fun cardParams() = LinearLayout.LayoutParams(-1,-2).apply {
        leftMargin=NativeUi.dp(this@MainActivity,16f); rightMargin=NativeUi.dp(this@MainActivity,16f)
        topMargin=NativeUi.dp(this@MainActivity,5f); bottomMargin=NativeUi.dp(this@MainActivity,5f)
    }

    private fun typeGlyph(t:String)=when(t.lowercase()) { "apk"->"◈"; "jpg","jpeg","png","gif","webp"->"▧"; "mp4","mov","mkv","avi"->"▶"; "mp3","wav","m4a"->"♫"; "zip","rar","7z","gz"->"▣"; else->"▤" }
    private fun typeColor(t:String)=when(t.lowercase()){ "apk"->0xff3d9b70.toInt(); "jpg","jpeg","png","gif","webp"->0xffe88940.toInt(); "mp4","mov","mkv","avi"->0xffd25e8a.toInt(); "zip","rar","7z","gz"->NativeUi.blue; else->NativeUi.muted }

    private fun toggleSelection(f:FileItem) {
        if(!selected.add(f.hash)) selected.remove(f.hash)
        Toast.makeText(this,"已选 ${selected.size} 项",Toast.LENGTH_SHORT).show()
    }

    private fun showFileMenu(anchor:View,f:FileItem) {
        val popup=PopupMenu(this,anchor)
        popup.menu.add("打开 / 预览").setOnMenuItemClickListener { openFile(f); true }
        popup.menu.add("下载").setOnMenuItemClickListener { Downloader.start(this,Config.site+"down.php/"+f.hash+"."+f.ext,f.name,Downloader.mimeOf(f.ext)); true }
        popup.menu.add("复制下载链接").setOnMenuItemClickListener { copyText(Config.site+"down.php/"+f.hash+"."+f.ext,"下载链接已复制"); true }
        popup.menu.add(if(Records.isFavorite(this,f.hash)) "取消收藏" else "收藏").setOnMenuItemClickListener { Toast.makeText(this,if(Records.toggleFavorite(this,f))"已收藏" else "已取消收藏",Toast.LENGTH_SHORT).show(); true }
        popup.menu.add("评论与详情").setOnMenuItemClickListener { openFile(f,true); true }
        popup.menu.add("移动到文件夹").setOnMenuItemClickListener { showMoveDialog(f); true }
        popup.menu.add("访问权限（隐藏/加密）").setOnMenuItemClickListener { showAccessDialog(f); true }
        popup.menu.add("分享").setOnMenuItemClickListener { shareFile(f); true }
        popup.menu.add("多选").setOnMenuItemClickListener { selected.add(f.hash); renderCurrent(); true }
        popup.menu.add("删除").setOnMenuItemClickListener { confirmDelete("删除文件","确定把「${f.name}」移入回收站吗？") { io.execute { val r=Api.delete(f.hash); main.post { Toast.makeText(this,r.second,Toast.LENGTH_SHORT).show(); load(currentPage,mineOnly,currentKeyword) } } }; true }
        popup.show()
    }

    private fun openFile(f:FileItem, detail:Boolean=false) {
        Records.visit(this,f)
        val t=f.type.lowercase()
        if(!detail && t in setOf("zip","jar","docx","xlsx","pptx","rar","7z","tar","gz")) {
            startActivity(Intent(this,ArchiveActivity::class.java).putExtra(ArchiveActivity.EXTRA_HASH,f.hash).putExtra(ArchiveActivity.EXTRA_NAME,f.name).putExtra(ArchiveActivity.EXTRA_TYPE,f.type)); return
        }
        val viewable=t in setOf("jpg","jpeg","png","gif","webp","bmp","svg","ico","mp4","webm","mov","m4v","3gp","mkv","flv","avi","mp3","wav","ogg","m4a","flac","aac","txt","md","json","log","csv","xml","yml","yaml","ini","conf","js","css","html","php","java","kt","py","sh","sql")
        if(!detail && viewable) startActivity(Intent(this,PreviewActivity::class.java).putExtra(PreviewActivity.EXTRA_HASH,f.hash).putExtra(PreviewActivity.EXTRA_TYPE,f.type).putExtra(PreviewActivity.EXTRA_NAME,f.name).putExtra(PreviewActivity.EXTRA_PWD,f.pwd))
        else startActivity(Intent(this,DetailActivity::class.java).putExtra(DetailActivity.EXTRA_HASH,f.hash))
    }

    private fun confirmDelete(title:String,message:String,onConfirm:()->Unit) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message).setNegativeButton("取消",null).setPositiveButton("删除"){_,_->onConfirm()}.show()
    }

    private fun copyText(s:String,msg:String) {
        val cm=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("链接",s)); Toast.makeText(this,msg,Toast.LENGTH_SHORT).show()
    }

    private fun showAuthDialog() {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;setPadding(NativeUi.dp(this@MainActivity,22f),0,NativeUi.dp(this@MainActivity,22f),0) }
        val mail=EditText(this).apply { hint="QQ 邮箱"; inputType=android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS }
        val code=EditText(this).apply { hint="6 位验证码"; inputType=android.text.InputType.TYPE_CLASS_NUMBER }
        val nick=EditText(this).apply { hint="昵称（注册时填写）" }
        val pass=EditText(this).apply { hint="密码（至少 8 位）"; inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD }
        listOf(mail,code,nick,pass).forEach{ box.addView(it,LinearLayout.LayoutParams(-1,NativeUi.dp(this,52f))) }
        val dialog=AlertDialog.Builder(this).setTitle("邮箱登录 / 注册").setView(box)
            .setNeutralButton("发送验证码",null).setNegativeButton("取消",null).setPositiveButton("注册",null).create()
        dialog.setOnShowListener {
            dialog.getButton(-3).setOnClickListener { io.execute { val r=Auth.sendCode(mail.text.toString());main.post{Toast.makeText(this,r.second,Toast.LENGTH_LONG).show()} } }
            dialog.getButton(-1).setOnClickListener {
                val em=mail.text.toString().trim(); val pw=pass.text.toString()
                if(code.text.isNotBlank() && nick.text.isNotBlank()) io.execute {
                    val r=Auth.register(em,code.text.toString(),nick.text.toString(),pw); main.post { Toast.makeText(this,r.second,Toast.LENGTH_LONG).show(); if(r.first){loggedIn=true;this.email=em;this.nickname=nick.text.toString();dialog.dismiss();renderCurrent()} }
                } else io.execute { val r=Auth.login(em,pw);main.post{Toast.makeText(this,r.second,Toast.LENGTH_LONG).show();if(r.first){loggedIn=true;this.email=em;dialog.dismiss();loadProfile()}} }
            }
        }
        dialog.show()
    }

    private fun loadProfile(){ io.execute { val a=Auth.profile(); main.post { loggedIn=a.loggedIn;nickname=a.nickname;if(a.email.isNotEmpty())email=a.email;avatar=a.avatar;renderCurrent() } } }

    private fun showUploadOptions(){
        val choices=arrayOf("公开上传","隐藏上传","加密上传")
        AlertDialog.Builder(this).setTitle("上传权限").setItems(choices){_,which->
            uploadHide=which==1
            uploadPassword=""
            if(which==2){ val edit=EditText(this).apply{hint="设置字母数字密码，至少4位";inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD}; AlertDialog.Builder(this).setTitle("加密上传").setView(edit).setNegativeButton("取消",null).setPositiveButton("选择文件"){_,_->uploadPassword=edit.text.toString();picker.launch(arrayOf("*/*"))}.show() }
            else picker.launch(arrayOf("*/*"))
        }.show()
    }

    private fun upload(uri:Uri){
        val (name,size)=Uploader.queryMeta(this,uri)
        val bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100}
        val dialog=AlertDialog.Builder(this).setTitle("上传文件").setMessage("准备中…").setView(bar).setNegativeButton("后台运行",null).create()
        dialog.show()
        io.execute {
            val direct=OssUploader.upload(this,uri,name,size,uploadHide,uploadPassword){pc,st->main.post{bar.progress=pc;dialog.setMessage("$st  $pc%")}}
            val result=if(direct.ok) direct else {
                val r=Uploader.upload(this,uri,uploadHide,uploadPassword){pc,st->main.post{bar.progress=pc;dialog.setMessage("分块回退：$st  $pc%")}}
                OssUploader.Result(r.ok,r.message,r.hash,r.id,r.exists)
            }
            main.post { dialog.dismiss(); Toast.makeText(this,result.message,Toast.LENGTH_LONG).show(); if(result.ok)load(1,false) }
        }
    }

    private fun checkUpdate(){ io.execute { val m=Updater.fetch();main.post { if(m.ok&&Updater.isNewer(m.version,Config.VERSION)) AlertDialog.Builder(this).setTitle("发现 ${m.version}").setMessage(m.notes).setNegativeButton("稍后",null).setPositiveButton("更新"){_,_-> io.execute { val (f,e)=Updater.download(this,m){};main.post{if(f!=null)Updater.install(this,f)else Toast.makeText(this,e,Toast.LENGTH_LONG).show()} } }.show() else Toast.makeText(this,if(m.ok)"已是最新版本" else m.error,Toast.LENGTH_SHORT).show() } } }

    private fun shareFile(f:FileItem){ io.execute { val s=LibraryApi.createShare(f.hash,7);main.post { if(s.ok) { copyText(s.pageUrl,"分享链接已复制");AlertDialog.Builder(this).setMessage(s.pageUrl).setPositiveButton("完成",null).show() } else Toast.makeText(this,s.error,Toast.LENGTH_LONG).show() } } }

    private fun showAccessDialog(f:FileItem){
        val choices=arrayOf("公开","隐藏","设置密码")
        AlertDialog.Builder(this).setTitle("访问权限").setItems(choices){_,w->
            if(w<2) saveAccess(f,w==1,null) else {
                val e=EditText(this).apply{hint="密码，字母数字"}
                AlertDialog.Builder(this).setTitle("设置访问密码").setView(e).setNegativeButton("取消",null).setPositiveButton("保存"){_,_->saveAccess(f,false,e.text.toString())}.show()
            }
        }.show()
    }
    private fun saveAccess(f:FileItem,hide:Boolean,pwd:String?){io.execute{val r=Api.setFileAccess(f.hash,hide,pwd);main.post{Toast.makeText(this,r.second,Toast.LENGTH_SHORT).show()}}}
    private fun showMoveDialog(f:FileItem){io.execute{val r=LibraryApi.listLibrary(0);main.post{if(!r.ok){Toast.makeText(this,r.error,Toast.LENGTH_SHORT).show();return@post};val folders=r.folders;val names=arrayOf("根目录")+folders.map{it.name};AlertDialog.Builder(this).setTitle("移动到文件夹").setItems(names){_,i->io.execute{val id=if(i==0)0L else folders[i-1].id; val fid=if(f.id>0)f.id else Api.accessInfo(f.hash).id; val result=LibraryApi.moveFiles(listOf(fid),id);main.post{Toast.makeText(this,result.second,Toast.LENGTH_SHORT).show();if(result.first)load(currentPage,mineOnly,currentKeyword)}}}.show()}}}
    private fun openFolders(){ Toast.makeText(this,"文件夹浏览已由原生页面迁移队列处理",Toast.LENGTH_SHORT).show(); startActivity(Intent(this,cn.ju0.rainbowpan.ui.FolderActivity::class.java)) }
    private fun checkPlaceholder(){ }

    override fun onBackPressed(){ if(searchMode){searchMode=false;currentKeyword="";renderCurrent()}else if(selected.isNotEmpty()){selected.clear();renderCurrent()}else super.onBackPressed() }
    override fun onDestroy(){io.shutdown();super.onDestroy()}
}
