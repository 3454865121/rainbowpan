package cn.ju0.panadmin

import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

/**
 * 登录页：直接加载站点后台登录页，用户在网页里输入账号密码。
 * 登录成功后后台会下发 admin_token cookie，检测到就跳主页。
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private var jumped = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 已有登录态直接进主界面
        if (Session.hasAdminToken()) {
            goMain()
            return
        }

        web = WebView(this)
        setContentView(web)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            cacheMode = WebSettings.LOAD_NO_CACHE
            userAgentString = Config.UA
        }

        web.webChromeClient = WebChromeClient()
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (jumped) return
                // 登录成功后会跳到 index.php，且 cookie 里出现 admin_token
                if (Session.hasAdminToken()) {
                    jumped = true
                    Session.markLogged(this@LoginActivity, true)
                    goMain()
                }
            }
        }

        web.loadUrl(Config.ADMIN_URL + "login.php")
    }

    private fun goMain() {
        startActivity(Intent(this, AdminActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        try {
            web.destroy()
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }
}
