package cn.ju0.rainbowpan.data

import android.content.Context
import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.util.Json

/**
 * 账号与会话。
 *
 * 登录态靠 Cookie（user_token + PHPSESSID）维持，由 WebView 的 CookieManager 统一保管，
 * OkHttp 的请求也带同一份 Cookie（见 [cn.ju0.rainbowpan.net.CookieJar]）。
 * 邮箱注册/登录走后端的 email_auth.php。
 */
object Auth {

    private const val SP = "rainbow_prefs"
    private const val K_SITE = "site"
    private const val K_EMAIL = "email"
    private const val K_NICK = "nickname"
    private const val K_UID = "uid"

    fun site(ctx: Context): String {
        val sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE)
        val s = sp.getString(K_SITE, Config.DEFAULT_SITE) ?: Config.DEFAULT_SITE
        Config.site = Config.normalize(s)
        return Config.site
    }

    fun setSite(ctx: Context, url: String) {
        val n = Config.normalize(url)
        Config.site = n
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).edit().putString(K_SITE, n).apply()
    }

    /** 是否有本地记录的联系方式（粗判，真正校验走 profile 接口） */
    fun isLoggedIn(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE)
        return (sp.getLong(K_UID, 0L) > 0L) || cachedEmail(ctx).isNotEmpty()
    }

    fun cachedEmail(ctx: Context): String =
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getString(K_EMAIL, "") ?: ""

    fun cachedNickname(ctx: Context): String =
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getString(K_NICK, "") ?: ""

    fun cachedUid(ctx: Context): Long =
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getLong(K_UID, 0L)

    fun saveProfile(ctx: Context, email: String, nickname: String, uid: Long) {
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).edit()
            .putString(K_EMAIL, email)
            .putString(K_NICK, nickname)
            .putLong(K_UID, uid)
            .apply()
    }

    /** 发送邮箱验证码 */
    fun sendCode(email: String): Pair<Boolean, String> {
        val body = "{\"email\":\"${Json.escape(email)}\"}"
        val r = Http.postJson(Config.site + "email_auth.php?action=send_code", body)
        return outcome(r.body, r.ok, r.error)
    }

    /** 邮箱注册 */
    fun register(email: String, code: String, nickname: String, password: String): Pair<Boolean, String> {
        val body = "{" +
            "\"email\":\"${Json.escape(email)}\"," +
            "\"verify_code\":\"${Json.escape(code)}\"," +
            "\"nickname\":\"${Json.escape(nickname)}\"," +
            "\"password\":\"${Json.escape(password)}\"}"
        val r = Http.postJson(Config.site + "email_auth.php?action=register", body)
        return outcome(r.body, r.ok, r.error)
    }

    /** 邮箱登录 */
    fun login(email: String, password: String): Pair<Boolean, String> {
        val body = "{\"email\":\"${Json.escape(email)}\",\"password\":\"${Json.escape(password)}\"}"
        val r = Http.postJson(Config.site + "email_auth.php?action=login", body)
        return outcome(r.body, r.ok, r.error)
    }

    /** 退出登录：清站点的 user_token */
    fun logout() {
        try {
            android.webkit.CookieManager.getInstance().setCookie(
                Config.site, "user_token=; path=/; expires=Thu, 01 Jan 1970 00:00:00 GMT"
            )
            android.webkit.CookieManager.getInstance().flush()
        } catch (_: Exception) { }
    }

    /**
     * 读取当前登录用户。
     *
     * 只认 email_auth.php?action=profile：
     *  - 401 表示未登录
     *  - code=0 时返回 uid / nickname / bound_email
     *
     * 不能用首页或 login.php 的文案判断——首页套的是公共模板，
     * 未登录和已登录的 HTML 里都可能出现同一句话，判不准。
     */
    fun profile(): Account {
        val r = Http.get(Config.site + "email_auth.php?action=profile")
        if (r.code == 401) return Account(loggedIn = false)
        if (!r.body.trimStart().startsWith("{")) {
            // 兜底：V6.0 的 act=config 有 islogin
            val c = Http.get(Config.site + "ajax.php?act=config")
            if (c.ok && Json.long(c.body, "code", -1) == 0L &&
                Json.int(c.body, "islogin") == 1
            ) {
                return Account(
                    loggedIn = true,
                    nickname = Json.str(c.body, "nickname") ?: "",
                    avatar = Json.str(c.body, "faceimg") ?: ""
                )
            }
            return Account(loggedIn = false)
        }
        if (Json.long(r.body, "code", -1) != 0L) return Account(loggedIn = false)
        return Account(
            loggedIn = true,
            uid = Json.long(r.body, "uid"),
            nickname = Json.str(r.body, "nickname") ?: "",
            email = Json.str(r.body, "bound_email") ?: "",
            avatar = Json.str(r.body, "avatar") ?: ""
        )
    }

    private fun outcome(body: String, httpOk: Boolean, err: String): Pair<Boolean, String> {
        if (body.trimStart().startsWith("{")) {
            val code = Json.long(body, "code", -1)
            val msg = Json.str(body, "msg") ?: ""
            return if (code == 0L) true to msg.ifEmpty { "成功" } else false to msg.ifEmpty { "失败" }
        }
        return if (httpOk) true to "成功" else false to err
    }
}
