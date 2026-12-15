package cn.ju0.rainbowpan.ui.components

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.data.Api
import cn.ju0.rainbowpan.data.FileItem
import cn.ju0.rainbowpan.data.LibraryApi
import cn.ju0.rainbowpan.util.Downloader
import cn.ju0.rainbowpan.util.Qr
import java.util.concurrent.Executors

/** Native glass-style action sheet for file and folder actions. */
class NativeFileActions(
    private val activity: ComponentActivity,
    private val onChanged: () -> Unit = {},
    private val onMultiSelect: ((FileItem) -> Unit)? = null
) {
    private val io = Executors.newSingleThreadExecutor()
    private val ctx: Context get() = activity
    private val dp get() = { n: Float -> NativeUi.dp(ctx, n) }

    fun show(item: FileItem) {
        val overlay = FrameLayout(ctx).apply {
            setBackgroundColor(0x55090D18)
            alpha = 0f
            isClickable = true
        }
        val sheet = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            background = NativeUi.rounded(Color.rgb(249, 250, 253), dp(30f).toFloat())
            elevation = dp(20f).toFloat()
            setPadding(dp(18f), dp(10f), dp(18f), dp(26f))
            clipToOutline = true
            translationY = dp(520f).toFloat()
        }
        val dialog = android.app.Dialog(ctx)
        val root = FrameLayout(ctx)
        root.addView(overlay, FrameLayout.LayoutParams(-1,-1))
        val lp = FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM).apply {
            leftMargin = dp(8f); rightMargin = dp(8f); bottomMargin = dp(8f)
        }
        root.addView(sheet,lp)
        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(-1,-1)
        dialog.window?.setDimAmount(0f)
        dialog.window?.setWindowAnimations(android.R.style.Animation_InputMethod)
        overlay.setOnClickListener { dialog.dismiss() }

        val handle = View(ctx).apply {
            background = NativeUi.rounded(0xFFCBD0DA.toInt(),dp(4f).toFloat())
        }
        sheet.addView(handle,LinearLayout.LayoutParams(dp(38f),dp(4f)).apply { gravity=Gravity.CENTER;bottomMargin=dp(14f) })

        val title=NativeUi.label(ctx,item.name.ifEmpty{"未命名"},16f,NativeUi.ink,true).apply { maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END }
        sheet.addView(title,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(3f)})
        sheet.addView(NativeUi.label(ctx,"${item.sizeText}  ·  ${item.type.uppercase()}",11.5f,NativeUi.faint),LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(12f)})

        val rows = listOf(
            "打开 / 预览" to { dialog.dismiss(); open(item) },
            "下载文件" to { dialog.dismiss(); Downloader.start(ctx, Config.site+"down.php/"+item.hash+"."+item.ext,item.name,Downloader.mimeOf(item.ext)) },
            "复制下载链接" to { dialog.dismiss(); copy(Config.site+"down.php/"+item.hash+"."+item.ext,"下载链接已复制") },
            "分享链接 / 二维码" to { dialog.dismiss(); shareFile(item) },
            "评论与详情" to { dialog.dismiss(); activity.startActivity(android.content.Intent(ctx,cn.ju0.rainbowpan.ui.DetailActivity::class.java).putExtra(cn.ju0.rainbowpan.ui.DetailActivity.EXTRA_HASH,item.hash)) },
            "移动到文件夹" to { dialog.dismiss(); move(listOf(item)) },
            "访问权限（隐藏/加密）" to { dialog.dismiss(); access(item) },
            (if(cn.ju0.rainbowpan.data.Records.isFavorite(ctx,item.hash)) "取消收藏" else "收藏") to {
                dialog.dismiss(); val added=cn.ju0.rainbowpan.data.Records.toggleFavorite(ctx,item);toast(if(added)"已收藏" else "已取消收藏")
            }
        )
        rows.forEachIndexed { i, pair ->
            val row=LinearLayout(ctx).apply {
                orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL
                background=NativeUi.rounded(Color.WHITE,dp(17f).toFloat())
                setPadding(dp(15f),dp(13f),dp(15f),dp(13f))
                isClickable=true;isFocusable=true
                setOnClickListener { NativeUi.springScale(this);pair.second() }
            }
            row.addView(NativeUi.label(ctx,actionGlyph(i),17f,if(i==7)0xFFFFB547.toInt() else NativeUi.blue,true))
            row.addView(NativeUi.label(ctx,pair.first,13.5f,NativeUi.ink).apply{setPadding(dp(12f),0,0,0)},LinearLayout.LayoutParams(0,-2,1f))
            row.addView(NativeUi.label(ctx,"›",20f,NativeUi.faint))
            sheet.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(7f)})
        }
        if(onMultiSelect!=null){
            val multi=NativeUi.pill(ctx,"多选",onClick={dialog.dismiss();onMultiSelect.invoke(item)})
            sheet.addView(multi,LinearLayout.LayoutParams(-1,dp(44f)).apply{topMargin=dp(2f)})
        }
        val del=NativeUi.pill(ctx,"移入回收站",primary=false,onClick={
            AlertDialog.Builder(ctx).setTitle("删除文件").setMessage("确定把「${item.name}」移入回收站吗？\n30 天内可以恢复。").setNegativeButton("取消",null).setPositiveButton("删除"){_,_->dialog.dismiss();io.execute{val r=Api.delete(item.hash);activity.runOnUiThread{toast(r.second);if(r.first)onChanged()}}}.show()
        }).apply{setTextColor(NativeUi.danger)}
        sheet.addView(del,LinearLayout.LayoutParams(-1,dp(44f)).apply{topMargin=dp(4f)})

        dialog.setOnShowListener {
            sheet.animate().translationY(0f).setDuration(420).setInterpolator(DecelerateInterpolator()).start()
            overlay.animate().alpha(1f).setDuration(180).start()
        }
        dialog.setOnDismissListener { io.shutdown() }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(-1,-1)
    }

    fun move(items: List<FileItem>) {
        io.execute {
            val result=LibraryApi.listLibrary(0)
            activity.runOnUiThread {
                if(!result.ok){toast(result.error);return@runOnUiThread}
                val folders=result.folders
                val labels=arrayOf("根目录（我的文件）")+folders.map{it.name}.toTypedArray()
                AlertDialog.Builder(ctx).setTitle("移动到文件夹").setItems(labels){_,which->
                    val target=if(which==0)0L else folders[which-1].id
                    io.execute {
                        var moved=0; var err=""
                        items.forEach { item ->
                            var id=item.id
                            if(id<=0) id=Api.accessInfo(item.hash).id
                            if(id<=0) id=LibraryApi.findIdByHash(item.hash)
                            if(id<=0){err="无法识别文件 ${item.name}"}else{
                                val r=LibraryApi.moveFiles(listOf(id),target);if(r.first)moved++ else err=r.second
                            }
                        }
                        activity.runOnUiThread { toast(if(err.isEmpty())"已移动 $moved 个文件" else "$err（已移动 $moved 个）");if(moved>0)onChanged() }
                    }
                }.show()
            }
        }
    }

    fun shareFolder(folder: LibraryApi.FolderEntry) {
        val choices=arrayOf("永久","1 天","7 天","30 天")
        AlertDialog.Builder(ctx).setTitle("分享文件夹：${folder.name}").setItems(choices){_,which->
            val days=listOf(0,1,7,30)[which]
            io.execute {
                val share=LibraryApi.createFolderShare(folder.id,days)
                activity.runOnUiThread {
                    if(!share.ok){toast(share.error);return@runOnUiThread}
                    showShareResult("文件夹分享",share.url,share.tokenId,true)
                }
            }
        }.show()
    }

    private fun shareFile(item:FileItem) {
        val choices=arrayOf("永久","1 天","7 天","30 天")
        AlertDialog.Builder(ctx).setTitle("分享文件：${item.name}").setItems(choices){_,which->
            val days=listOf(0,1,7,30)[which]
            io.execute { val s=LibraryApi.createShare(item.hash,days);activity.runOnUiThread{if(!s.ok)toast(s.error) else showShareResult("文件分享",s.pageUrl,s.tokenId,false)} }
        }.show()
    }

    private fun showShareResult(title:String,url:String,tokenId:String,isFolder:Boolean) {
        val layout=LinearLayout(ctx).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER_HORIZONTAL;setPadding(dp(16f),dp(8f),dp(16f),0)}
        Qr.encode(url,480)?.let { bitmap ->
            layout.addView(ImageView(ctx).apply{setImageBitmap(bitmap);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(dp(196f),dp(196f)))
        }
        val link=TextView(ctx).apply{text=url;textSize=11f;setTextColor(NativeUi.muted);gravity=Gravity.CENTER;maxLines=3;ellipsize=android.text.TextUtils.TruncateAt.MIDDLE;setPadding(0,dp(8f),0,0)}
        layout.addView(link,LinearLayout.LayoutParams(-1,-2))
        AlertDialog.Builder(ctx).setTitle(title).setView(layout)
            .setNeutralButton("复制链接"){_,_->copy(url,"链接已复制")}
            .setNegativeButton("关闭",null)
            .setPositiveButton("撤销分享"){_,_->io.execute{val r=if(isFolder)LibraryApi.revokeFolderShare(tokenId) else LibraryApi.revokeShare(tokenId);activity.runOnUiThread{toast(r.second)}}}
            .show()
    }

    private fun access(item:FileItem) {
        io.execute {
            val i=Api.fileAccess(item.hash)
            activity.runOnUiThread {
                if(!i.first){toast("读取权限失败");return@runOnUiThread}
                val options=arrayOf("公开","隐藏","设置密码","取消密码")
                AlertDialog.Builder(ctx).setTitle("访问权限").setItems(options){_,which->
                    when(which){
                        0->saveAccess(item,false,null)
                        1->saveAccess(item,true,null)
                        2->{val e=EditText(ctx).apply{hint="仅字母数字，最多32位"};AlertDialog.Builder(ctx).setTitle("设置文件密码").setView(e).setNegativeButton("取消",null).setPositiveButton("保存"){_,_->saveAccess(item,false,e.text.toString())}.show()}
                        3->saveAccess(item,false,null)
                    }
                }.show()
            }
        }
    }

    private fun saveAccess(item:FileItem,hide:Boolean,pwd:String?) {
        io.execute { val r=Api.setFileAccess(item.hash,hide,pwd);activity.runOnUiThread{toast(r.second);if(r.first)onChanged()} }
    }

    private fun open(item:FileItem) {
        val t=item.type.lowercase()
        if(t in setOf("zip","jar","docx","xlsx","pptx","rar","7z","tar","gz")) {
            activity.startActivity(android.content.Intent(ctx,cn.ju0.rainbowpan.ui.ArchiveActivity::class.java).putExtra(cn.ju0.rainbowpan.ui.ArchiveActivity.EXTRA_HASH,item.hash).putExtra(cn.ju0.rainbowpan.ui.ArchiveActivity.EXTRA_NAME,item.name).putExtra(cn.ju0.rainbowpan.ui.ArchiveActivity.EXTRA_TYPE,item.type));return
        }
        val viewable=t in setOf("jpg","jpeg","png","gif","webp","bmp","svg","ico","mp4","webm","mov","m4v","3gp","mkv","flv","avi","mp3","wav","ogg","m4a","flac","aac","txt","md","json","log","csv","xml","yml","yaml","ini","conf","js","css","html","php","java","kt","py","sh","sql")
        val intent=if(viewable) android.content.Intent(ctx,cn.ju0.rainbowpan.ui.PreviewActivity::class.java).putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_HASH,item.hash).putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_TYPE,item.type).putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_NAME,item.name).putExtra(cn.ju0.rainbowpan.ui.PreviewActivity.EXTRA_PWD,item.pwd) else android.content.Intent(ctx,cn.ju0.rainbowpan.ui.DetailActivity::class.java).putExtra(cn.ju0.rainbowpan.ui.DetailActivity.EXTRA_HASH,item.hash)
        activity.startActivity(intent)
    }

    private fun copy(value: String, message: String) {
        val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("链接", value))
        toast(message)
    }

    private fun actionGlyph(index:Int)=listOf("▶","⇩","↗","⌯","ⓘ","↔","◉","☆").getOrElse(index){"•"}
    private fun dp(v:Float)=NativeUi.dp(ctx,v)
    private fun toast(s:String)=Toast.makeText(ctx,s,Toast.LENGTH_SHORT).show()
}
