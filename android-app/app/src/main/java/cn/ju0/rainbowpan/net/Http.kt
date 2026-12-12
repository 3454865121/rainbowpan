package cn.ju0.rainbowpan.net

import cn.ju0.rainbowpan.Config
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 极简 OkHttp 封装。
 * 站点有 txprotect.php：UA 必须是移动端、Accept 必须带 text/html、Accept-Language 必须带 zh，
 * 否则整站会被判成爬虫直接拦掉。所有请求统一从这里出，保证头部一致。
 */
object Http {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .cookieJar(WebCookieJar)
        .build()

    /** 上传用的长超时客户端 */
    val uploadClient: OkHttpClient = client.newBuilder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .build()

    /**
     * OSS 直传客户端。
     * 大文件（数百 MB）直传阿里云，写超时要给足；不带 cookie，避免把站点凭据发给第三方。
     */
    val directClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(600, TimeUnit.SECONDS)
        .writeTimeout(600, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    class Resp(
        val ok: Boolean,
        val code: Int,
        val body: String,
        val error: String = "",
        val ms: Long = 0
    )

    fun get(url: String, referer: String = Config.site): Resp =
        exec(Request.Builder().url(url).get(), referer)

    fun postForm(url: String, form: Map<String, String>, referer: String = Config.site): Resp {
        val body = form.entries.joinToString("&") { (k, v) ->
            "${enc(k)}=${enc(v)}"
        }.toRequestBody("application/x-www-form-urlencoded; charset=UTF-8".toMediaType())
        return exec(Request.Builder().url(url).post(body), referer)
    }

    fun postJson(url: String, json: String, referer: String = Config.site): Resp {
        val body = json.toRequestBody("application/json; charset=UTF-8".toMediaType())
        return exec(Request.Builder().url(url).post(body), referer)
    }

    private fun exec(builder: Request.Builder, referer: String): Resp {
        val t0 = System.currentTimeMillis()
        return try {
            val req = builder
                .header("User-Agent", Config.UA)
                .header("Accept", Config.ACCEPT)
                .header("Accept-Language", Config.ACCEPT_LANG)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", referer)
                .header("Cache-Control", "no-cache")
                .build()
            client.newCall(req).execute().use { r ->
                val text = r.body?.string() ?: ""
                Resp(r.isSuccessful, r.code, text, ms = System.currentTimeMillis() - t0)
            }
        } catch (e: IOException) {
            Resp(false, -1, "", e.javaClass.simpleName + ": " + (e.message ?: ""),
                System.currentTimeMillis() - t0)
        }
    }

    /**
     * multipart/form-data 上传单个分块。
     */
    fun uploadPart(
        url: String,
        fields: Map<String, String>,
        fileField: String,
        fileName: String,
        data: ByteArray,
        referer: String = Config.site
    ): Resp {
        val t0 = System.currentTimeMillis()
        return try {
            val mb = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
            for ((k, v) in fields) mb.addFormDataPart(k, v)
            mb.addFormDataPart(
                fileField, fileName,
                data.toRequestBody("application/octet-stream".toMediaType())
            )
            val req = Request.Builder()
                .url(url)
                .post(mb.build())
                .header("User-Agent", Config.UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", Config.ACCEPT_LANG)
                .header("Referer", referer)
                .build()
            uploadClient.newCall(req).execute().use { r ->
                val text = r.body?.string() ?: ""
                Resp(r.isSuccessful, r.code, text, ms = System.currentTimeMillis() - t0)
            }
        } catch (e: IOException) {
            Resp(false, -1, "", e.javaClass.simpleName + ": " + (e.message ?: ""),
                System.currentTimeMillis() - t0)
        }
    }

/** 二进制下载到文件，返回 (是否成功, 错误信息) */
    fun downloadTo(url: String, dest: java.io.File, referer: String = Config.site): Pair<Boolean, String> {
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", Config.UA)
                .header("Accept", "*/*")
                .header("Accept-Language", Config.ACCEPT_LANG)
                .header("Referer", referer)
                .get()
                .build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return false to ("HTTP " + r.code)
                val body = r.body ?: return false to "空响应体"
                dest.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    dest.outputStream().use { output ->
                        input.copyTo(output, 64 * 1024)
                    }
                }
                true to ""
            }
        } catch (e: Exception) {
            false to (e.javaClass.simpleName + ": " + (e.message ?: ""))
        }
    }

    fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

    /**
     * 把一段可流式的数据 POST 到外部地址（OSS）。
     * 不发送站点 cookie，只带必要头部。
     */
    fun directPost(url: String, body: okhttp3.RequestBody): Resp {
        val t0 = System.currentTimeMillis()
        return try {
            val req = Request.Builder()
                .url(url)
                .post(body)
                .header("User-Agent", Config.UA)
                .build()
            directClient.newCall(req).execute().use { r ->
                Resp(r.isSuccessful, r.code, r.body?.string() ?: "",
                    ms = System.currentTimeMillis() - t0)
            }
        } catch (e: IOException) {
            Resp(false, -1, "", e.javaClass.simpleName + ": " + (e.message ?: ""),
                System.currentTimeMillis() - t0)
        }
    }
}