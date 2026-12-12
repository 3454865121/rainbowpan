package cn.ju0.panadmin

/** 后台 App 全局配置 */
object Config {
    const val VERSION = "1.0.0"

    /** 站点根地址，必须以 / 结尾 */
    const val SITE = "https://your-site.com/"

    /** 后台入口 */
    const val ADMIN_URL = SITE + "admin/"

    const val UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    const val ACCEPT_LANG = "zh-CN,zh;q=0.9,en;q=0.6"
}
