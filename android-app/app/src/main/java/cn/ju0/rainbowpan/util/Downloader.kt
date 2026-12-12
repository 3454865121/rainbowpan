package cn.ju0.rainbowpan.util

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.widget.Toast
import cn.ju0.rainbowpan.Config

/** 系统下载：交给 DownloadManager，自动进通知栏、支持断点续传 */
object Downloader {

    fun start(ctx: Context, url: String, fileName: String, mime: String = "") {
        try {
            val cookie = CookieManager.getInstance().getCookie(url) ?: ""
            val req = DownloadManager.Request(Uri.parse(url))
                .setTitle(fileName)
                .setDescription("来自 ${Config.site}")
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                )
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)

            if (cookie.isNotEmpty()) req.addRequestHeader("Cookie", cookie)
            req.addRequestHeader("User-Agent", Config.UA)
            req.addRequestHeader("Referer", Config.site)
            if (mime.isNotEmpty()) req.setMimeType(mime)

            val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(req)
            Toast.makeText(ctx, "已加入下载：$fileName", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, "下载失败：${e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
        }
    }

    /** 根据扩展名猜 MIME */
    fun mimeOf(ext: String): String {
        val e = ext.lowercase().trim()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(e) ?: "application/octet-stream"
    }

    /** 从文件名里取扩展名 */
    fun extOf(name: String): String {
        val i = name.lastIndexOf('.')
        return if (i > 0 && i < name.length - 1) name.substring(i + 1) else ""
    }
}