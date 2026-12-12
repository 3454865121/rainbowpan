package cn.ju0.panadmin

import android.content.Context
import android.webkit.CookieManager

/** 后台会话：WebView 与请求共用同一份 cookie */
object Session {

    private const val SP = "panadmin"
    private const val K_LOGGED = "logged"

    fun markLogged(ctx: Context, v: Boolean) {
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE)
            .edit().putBoolean(K_LOGGED, v).apply()
    }

    fun isLogged(ctx: Context): Boolean =
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getBoolean(K_LOGGED, false)

    /** 当前站点 cookie，用于给原生请求带上登录态 */
    fun cookie(): String = CookieManager.getInstance().getCookie(Config.SITE) ?: ""

    fun clear(ctx: Context) {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        markLogged(ctx, false)
    }

    /** 是否已拿到后台登录态（admin_token） */
    fun hasAdminToken(): Boolean = cookie().contains("admin_token")
}
