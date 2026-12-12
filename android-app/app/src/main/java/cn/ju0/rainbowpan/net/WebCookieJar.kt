package cn.ju0.rainbowpan.net

import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

/**
 * 把 OkHttp 的 Cookie 和系统 WebView 的 CookieManager 打通。
 * 登录态由站点写 Cookie（user_token / PHPSESSID），
 * 这样网页登录、接口请求、下载共用同一份会话。
 */
object WebCookieJar : CookieJar {

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        for (c in cookies) {
            val sb = StringBuilder()
            sb.append(c.name).append('=').append(c.value)
            sb.append("; path=").append(c.path)
            if (c.domain.isNotEmpty()) sb.append("; domain=").append(c.domain)
            if (c.expiresAt < Long.MAX_VALUE / 2) {
                sb.append("; expires=").append(c.expiresAt)
            }
            cm.setCookie(url.toString(), sb.toString())
        }
        cm.flush()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val header = CookieManager.getInstance().getCookie(url.toString()) ?: return emptyList()
        val out = ArrayList<Cookie>()
        for (seg in header.split(";")) {
            val kv = seg.trim()
            val i = kv.indexOf('=')
            if (i <= 0) continue
            val name = kv.substring(0, i).trim()
            val value = kv.substring(i + 1).trim()
            if (name.isEmpty()) continue
            out.add(
                Cookie.Builder()
                    .name(name)
                    .value(value)
                    .domain(url.host)
                    .path("/")
                    .build()
            )
        }
        return out
    }
}
