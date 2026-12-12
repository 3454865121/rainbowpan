package cn.ju0.rainbowpan

/** 全局配置。站点地址可在「我的」里修改，持久化在 SharedPreferences。 */
object Config {
    const val APP_NAME = "RainbowPan"
    const val VERSION = "9.0.0"

    /** 默认站点，末尾必须带斜杠 */
    const val DEFAULT_SITE = "https://your-site.com/"

    const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    const val ACCEPT =
        "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8"

    const val ACCEPT_LANG = "zh-CN,zh;q=0.9,en;q=0.6"

    /** 站点根地址（运行时可改） */
    @Volatile
    var site: String = DEFAULT_SITE

    fun normalize(url: String): String {
        var u = url.trim()
        if (u.isEmpty()) return DEFAULT_SITE
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        if (!u.endsWith("/")) u += "/"
        return u
    }
}
