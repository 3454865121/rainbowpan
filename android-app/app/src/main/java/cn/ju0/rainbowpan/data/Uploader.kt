package cn.ju0.rainbowpan.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.util.Json
import java.io.File
import java.security.MessageDigest

/**
 * 文件上传。
 *
 * 站点协议（V5.7 与 V6.0 一致）：
 *  1. POST ajax.php?act=pre_upload  {csrf_token, name, hash, size, show, ispwd, pwd}
 *     → {code:0, chunks, chunksize, hash}   或  {code:1, exists:1} 表示已存在（秒传）
 *  2. POST ajax.php?act=upload_part  分块 multipart {csrf_token, chunk(从1开始), hash, file}
 *     → 中间块 {code:0, chunk:n}；最后一块 {code:1, msg:'文件上传成功！', id}
 *
 * 分块大小由服务端下发（通常 8MB）。hash 是整文件的 MD5，用于秒传与完整性校验。
 */
object Uploader {

    private const val DEFAULT_CHUNK = 8 * 1024 * 1024

    class Result(
        val ok: Boolean,
        val message: String,
        val hash: String = "",
        val id: Long = 0,
        val exists: Boolean = false
    )

    /** 读取 URI 的显示名与大小 */
    fun queryMeta(ctx: Context, uri: Uri): Pair<String, Long> {
        var name = "upload.bin"
        var size = -1L
        try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val si = c.getColumnIndex(OpenableColumns.SIZE)
                if (c.moveToFirst()) {
                    if (ni >= 0) c.getString(ni)?.let { name = it }
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        } catch (_: Exception) { }
        if (size <= 0) {
            try {
                ctx.contentResolver.openInputStream(uri)?.use { size = it.available().toLong() }
            } catch (_: Exception) { }
        }
        return name to size
    }

    /** 计算整文件 MD5（流式，不占内存） */
    private fun md5Of(ctx: Context, uri: Uri): String? {
        return try {
            val md = MessageDigest.getInstance("MD5")
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                val buf = ByteArray(256 * 1024)
                while (true) {
                    val n = ins.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 执行上传。
     * @param onProgress (percent 0-100, 阶段说明)
     */
    fun upload(
        ctx: Context,
        uri: Uri,
        hide: Boolean = false,
        password: String = "",
        onProgress: (Int, String) -> Unit
    ): Result {
        val (rawName, size) = queryMeta(ctx, uri)
        val name = rawName.ifEmpty { "upload.bin" }
        if (size <= 0) return Result(false, "无法读取文件大小")

        onProgress(0, "计算校验值…")
        val hash = md5Of(ctx, uri) ?: return Result(false, "无法读取文件内容")
        onProgress(2, "准备上传…")

        // 1) pre_upload
        val token = Api.csrf()
        if (token.isEmpty()) return Result(false, "无法获取 CSRF 令牌，请先打开一次站点")

        val pre = Http.postForm(
            Config.site + "ajax.php?act=pre_upload",
            mapOf(
                "csrf_token" to token,
                "name" to name,
                "hash" to hash,
                "size" to size.toString(),
                // show=1 公开（默认显示在列表），show=0 隐藏（仅自己可见）
                "show" to if (hide) "0" else "1",
                "ispwd" to if (password.isNotEmpty()) "1" else "0",
                "pwd" to password
            )
        )
        val preBody = pre.body
        if (!preBody.trimStart().startsWith("{")) {
            return Result(false, "上传失败：服务器返回异常（HTTP ${pre.code}）")
        }
        val preCode = Json.long(preBody, "code", -1)
        if (preCode == 1L) {
            // 秒传：服务器已存在同内容文件
            return Result(true, "秒传成功（文件已存在）", hash, Json.long(preBody, "id"), exists = true)
        }
        if (preCode != 0L) {
            return Result(false, Json.str(preBody, "msg") ?: "上传被拒绝")
        }

        val chunks = Json.int(preBody, "chunks", 1).coerceAtLeast(1)
        val chunkSize = Json.long(preBody, "chunksize", DEFAULT_CHUNK.toLong())
            .coerceAtLeast(64 * 1024L)

        // 2) 逐块上传
        val tmp: File = File.createTempFile("chunk_", ".part", ctx.cacheDir)
        try {
            ctx.contentResolver.openInputStream(uri)?.use { ins ->
                val buf = ByteArray(chunkSize.toInt())
                for (i in 1..chunks) {
                    var read = 0
                    while (read < chunkSize) {
                        val n = ins.read(buf, read, (chunkSize - read).toInt())
                        if (n <= 0) break
                        read += n
                    }
                    if (read <= 0) return Result(false, "读取文件中断（第 $i 块）")
                    val part = if (read == buf.size) buf else buf.copyOf(read)
                    tmp.writeBytes(part)

                    val r = Http.uploadPart(
                        Config.site + "ajax.php?act=upload_part",
                        mapOf(
                            "csrf_token" to token,
                            "chunk" to i.toString(),
                            "hash" to hash
                        ),
                        fileField = "file",
                        fileName = name,
                        data = part
                    )
                    val body = r.body
                    if (!body.trimStart().startsWith("{")) {
                        return Result(false, "第 $i 块上传失败：HTTP ${r.code}")
                    }
                    val code = Json.long(body, "code", -1)
                    if (code == 1L) {
                        val okMsg = Json.str(body, "msg") ?: "上传成功"
                        onProgress(100, okMsg)
                        return Result(
                            true, okMsg, hash,
                            Json.long(body, "id"),
                            exists = Json.int(body, "exists") == 1
                        )
                    }
                    if (code != 0L) {
                        return Result(false, Json.str(body, "msg") ?: "第 $i 块上传失败")
                    }
                    val pct = (i * 100) / chunks
                    onProgress(pct, "上传中 $i/$chunks")
                }
            }
            return Result(false, "上传未完成：服务器未确认最后一块")
        } catch (e: Exception) {
            return Result(false, "${e.javaClass.simpleName}: ${e.message}")
        } finally {
            runCatching { tmp.delete() }
        }
    }
}