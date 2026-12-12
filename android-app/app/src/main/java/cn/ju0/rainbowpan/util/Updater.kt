package cn.ju0.rainbowpan.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.util.Json
import java.io.File
import java.security.MessageDigest

/**
 * 应用内更新。
 *
 * 服务端清单（优先新接口，回退旧接口）：
 *   app_release.php → {version, url, sha256, size, notes}
 *   app_update.php  → {version, url, sha256, notes, sig}
 *
 * 流程：比对版本 → 下载到 cache/updates → 校验 SHA256 → 拉起系统安装器。
 */
object Updater {

    data class Manifest(
        val ok: Boolean = false,
        val version: String = "",
        val url: String = "",
        val sha256: String = "",
        val notes: String = "",
        val size: Long = 0,
        val error: String = ""
    )

    /** 读取远端清单 */
    fun fetch(): Manifest {
        for (path in listOf("app_release.php", "app_update.php")) {
            val r = Http.get(Config.site + path)
            if (!r.ok || !r.body.trimStart().startsWith("{")) continue
            val v = Json.str(r.body, "version") ?: continue
            if (v.isEmpty() || v == "0.0.0") continue
            return Manifest(
                ok = true,
                version = v,
                url = Json.str(r.body, "url") ?: "",
                sha256 = Json.str(r.body, "sha256") ?: "",
                notes = Json.str(r.body, "notes") ?: "",
                size = Json.long(r.body, "size")
            )
        }
        return Manifest(error = "无法获取更新信息")
    }

    /** 比较语义化版本：remote 是否比 current 新 */
    fun isNewer(remote: String, current: String): Boolean {
        fun parts(s: String): List<Int> =
            s.trim().removePrefix("v").split(".", "-")
                .map { seg -> seg.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
                .let { it + List(maxOf(0, 4 - it.size)) { 0 } }
        val a = parts(remote)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** 下载 APK 到缓存目录，返回文件 */
    fun download(ctx: Context, m: Manifest, onProgress: (Int) -> Unit): Pair<File?, String> {
        if (m.url.isEmpty()) return null to "更新地址为空"
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        val out = File(dir, "update-${m.version}.apk")
        if (out.exists() && out.length() > 0 && m.sha256.isNotEmpty()) {
            if (sha256Of(out).equals(m.sha256, ignoreCase = true)) return out to ""
        }
        val (ok, err) = Http.downloadTo(m.url, out)
        if (!ok) {
            runCatching { out.delete() }
            return null to err
        }
        onProgress(100)
        if (m.sha256.isNotEmpty()) {
            val got = sha256Of(out)
            if (!got.equals(m.sha256, ignoreCase = true)) {
                runCatching { out.delete() }
                return null to "安装包校验失败（SHA256 不匹配）"
            }
        }
        return out to ""
    }

    private fun sha256Of(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { ins ->
            val buf = ByteArray(128 * 1024)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** 拉起系统安装器 */
    fun install(ctx: Context, apk: File): Pair<Boolean, String> {
        return try {
            val uri: Uri = FileProvider.getUriForFile(
                ctx, ctx.packageName + ".update-apk", apk
            )
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
            true to ""
        } catch (e: Exception) {
            false to "${e.javaClass.simpleName}: ${e.message}"
        }
    }
}