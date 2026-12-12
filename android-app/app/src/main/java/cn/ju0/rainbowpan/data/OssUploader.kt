package cn.ju0.rainbowpan.data

import android.content.Context
import android.net.Uri
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.util.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okio.BufferedSink
import java.security.MessageDigest

/**
 * 阿里云 OSS 直传。
 *
 * 流程：
 *  1. GET  api.php?act=oss_sign&name=&hash=&size=  → 拿 url / key / post 字段
 *  2. POST url（multipart，把 post 的字段逐个作为表单域，最后跟 file 体）
 *  3. POST api.php  act=oss_commit 登记到 pre_file
 *
 * 关键点：文件体用 RequestBody 直接从 ContentResolver 流式写入，
 * 不把整个文件读进内存，几百 MB 也不会 OOM。
 * 服务器完全不参与数据搬运，避免 PHP-FPM 超时被杀导致 502。
 */
object OssUploader {

    class Result(
        val ok: Boolean,
        val message: String,
        val hash: String = "",
        val id: Long = 0,
        val exists: Boolean = false
    )

    /** 站点是否支持直传（有 api.php 且开了 OSS） */
    private fun sign(
        name: String, hash: String, size: Long
    ): Pair<Map<String, String>, String> {
        val r = Http.get(
            Config.site + "api.php?act=oss_sign&name=" + Http.enc(name) +
                "&hash=" + hash + "&size=" + size
        )
        if (!r.body.trimStart().startsWith("{")) return emptyMap<String, String>() to "签名接口无响应"
        val code = Json.long(r.body, "code", -1)
        if (code == 1L) return emptyMap<String, String>() to "EXISTS"
        if (code != 0L) return emptyMap<String, String>() to (Json.str(r.body, "msg") ?: "签名失败")

        val url = Json.str(r.body, "url") ?: ""
        if (url.isEmpty()) return emptyMap<String, String>() to "签名地址为空"

        // 服务端把签名表单字段平铺成 f_<name>，逐个取出来
        val post = LinkedHashMap<String, String>()
        for (k in Json.strArray(r.body, "fields")) {
            val v = Json.str(r.body, "f_" + k)
            if (!v.isNullOrEmpty()) post[k] = v
        }
        post["__url"] = url
        post["__key"] = Json.str(r.body, "key") ?: hash
        return post to ""
    }

    /**
     * 执行直传。
     * @param onProgress (percent 0-100, 阶段说明)
     */
    fun upload(
        ctx: Context,
        uri: Uri,
        name: String,
        size: Long,
        hide: Boolean = false,
        password: String = "",
        onProgress: (Int, String) -> Unit
    ): Result {
        if (size <= 0) return Result(false, "无法读取文件大小")

        onProgress(0, "计算校验值…")
        val hash = md5Of(ctx, uri) ?: return Result(false, "无法读取文件内容")
        onProgress(3, "获取上传凭证…")

        val (param, err) = sign(name, hash, size)
        if (err == "EXISTS") {
            // OSS 上已有同内容，直接登记
            val c = commit(hash, name, size, hide, password)
            return if (c.first) Result(true, "秒传成功", hash, c.second, exists = true)
            else Result(false, c.third)
        }
        if (param.isEmpty()) return Result(false, err)

        val url = param["__url"] ?: return Result(false, "签名地址为空")
        val key = param["__key"] ?: hash

        onProgress(5, "上传中…")

        // 构造 multipart：字段在前，文件在最后
        val builder = MultipartBody.Builder().setType(MultipartBody.FORM)
        for ((k, v) in param) {
            if (k.startsWith("__")) continue
            builder.addFormDataPart(k, v)
        }
        val body = ProgressRequestBody(
            contentType = "application/octet-stream",
            totalSize = size,
            opener = { ctx.contentResolver.openInputStream(uri) },
            onProgress = { sent ->
                val pct = 5 + (sent * 90 / size).toInt()
                onProgress(pct.coerceIn(5, 95), "上传中 ${pct}%")
            }
        )
        builder.addFormDataPart("file", name, body)

        val r = Http.directPost(url, builder.build())
        if (!r.ok) {
            return Result(false, "直传失败（HTTP ${r.code}）${r.error}")
        }

        onProgress(96, "登记文件…")
        val c = commit(hash, name, size, hide, password)
        return if (c.first) {
            onProgress(100, "上传成功")
            Result(true, "文件上传成功！", hash, c.second)
        } else {
            Result(false, "登记失败：${c.third}")
        }
    }

    /** 登记到站点数据库，返回 (ok, id, msg) */
    private fun commit(
        hash: String, name: String, size: Long, hide: Boolean, password: String
    ): Triple<Boolean, Long, String> {
        val esc = { s: String -> Json.escape(s) }
        val body = """{"act":"oss_commit","hash":"${esc(hash)}","name":"${esc(name)}",
            "size":$size,"show":${if (hide) 0 else 1},
            "ispwd":${if (password.isNotEmpty()) 1 else 0},
            "pwd":"${esc(password)}"}""".trimIndent().replace("\n", "")
        val r = Http.postJson(Config.site + "api.php", body)
        if (!r.body.trimStart().startsWith("{")) {
            return Triple(false, 0, "登记接口无响应（HTTP ${r.code}）")
        }
        val code = Json.long(r.body, "code", -1)
        if (code != 1L && code != 0L) {
            return Triple(false, 0, Json.str(r.body, "msg") ?: "登记失败")
        }
        return Triple(true, Json.long(r.body, "id"), Json.str(r.body, "msg") ?: "已登记")
    }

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

    /** 流式上传体：边读边写，不占内存，同时上报进度 */
    private class ProgressRequestBody(
        private val contentType: String,
        private val totalSize: Long,
        private val opener: () -> java.io.InputStream?,
        private val onProgress: (Long) -> Unit
    ) : RequestBody() {
        override fun contentType() = contentType.toMediaType()

        override fun contentLength() = totalSize

        override fun writeTo(sink: BufferedSink) {
            val ins = opener() ?: return
            ins.use { input ->
                val buf = ByteArray(128 * 1024)
                var sent = 0L
                var lastReport = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    sink.write(buf, 0, n)
                    sent += n
                    // 每 512KB 报一次，避免主线程被刷爆
                    if (sent - lastReport >= 512 * 1024) {
                        lastReport = sent
                        onProgress(sent)
                    }
                }
                onProgress(sent)
            }
        }
    }
}
