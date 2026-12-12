package cn.ju0.rainbowpan.data

/** 文件条目 */
data class FileItem(
    val id: Long = 0,
    val name: String = "",
    val type: String = "",
    val size: Long = 0,
    val hash: String = "",
    val time: String = "",
    val ip: String = "",
    val block: Int = 0,
    val hide: Int = 0,
    val pwd: String = "",
    val count: Long = 0,
    val canManage: Boolean = false
) {
    val ext: String get() = type.ifEmpty { "file" }
    val sizeText: String get() = cn.ju0.rainbowpan.util.humanSize(size)
}

/** 文件夹 */
data class Folder(
    val id: Long = 0,
    val name: String = "",
    val parentId: Long = 0,
    val fileCount: Int = 0
)

/** 分页结果 */
data class Page(
    val ok: Boolean = false,
    val error: String = "",
    val items: List<FileItem> = emptyList(),
    val total: Int = 0,
    val page: Int = 1,
    val pages: Int = 1
)

/** 文件详情 */
data class Detail(
    val ok: Boolean = false,
    val error: String = "",
    val name: String = "",
    val hash: String = "",
    val type: String = "",
    val size: Long = 0,
    val count: Long = 0,
    val ip: String = "",
    val time: String = "",
    val downloadUrl: String = "",
    val viewUrl: String = "",
    val pageUrl: String = "",
    val viewType: String = "other",
    val htmlCode: String = "",
    val ubbCode: String = "",
    val canManage: Boolean = false,
    val needPwd: Boolean = false,
    val blocked: Boolean = false
) {
    val sizeText: String get() = cn.ju0.rainbowpan.util.humanSize(size)
}

/** 站点配置（act=config） */
data class SiteConfig(
    val ok: Boolean = false,
    val error: String = "",
    val title: String = "",
    val keywords: String = "",
    val description: String = "",
    val notice: String = "",
    val noticeFile: String = "",
    val userLogin: Boolean = false,
    val forceLogin: Boolean = false,
    val fileSearch: Boolean = false,
    val uploadSizeMb: Long = 0,
    val uploadChooseStorage: Boolean = false,
    val typeImage: String = "",
    val typeAudio: String = "",
    val typeVideo: String = "",
    val siteUrl: String = "",
    val isLogin: Boolean = false,
    val userName: String = "",
    val userFace: String = "",
    val userLevel: Int = 0
)

/** 当前登录用户 */
data class Account(
    val loggedIn: Boolean = false,
    val uid: Long = 0,
    val nickname: String = "",
    val email: String = "",
    val avatar: String = "",
    val level: Int = 0
)
