package cn.ju0.rainbowpan.data

import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.util.Json

/**
 * 站点接口封装。
 *
 * 同时兼容两代后端：
 *  - V6.0：ajax.php 走 JSON（act=config / filelist / fileinfo / csrf ...）
 *  - V5.7：index.php 返回 HTML 表格，接口缺失时回退正则解析
 */
object Api {

    private fun base(): String = Config.site

    // ───────────── 站点配置 ─────────────

    fun config(): SiteConfig {
        val r = Http.get(base() + "ajax.php?act=config")
        if (!r.ok) return SiteConfig(error = r.error.ifEmpty { "HTTP ${r.code}" })
        if (!r.body.trimStart().startsWith("{")) {
            // 回退：旧版直接从首页 HTML 提取
            val h = Http.get(base())
            return parseLegacyConfig(h.body, h.ok, h.error)
        }
        val code = Json.long(r.body, "code", -1)
        if (code == -4L) {
            // 旧版 V5.7 没有 act=config，回退解析首页
            val h = Http.get(base())
            return parseLegacyConfig(h.body, h.ok, h.error)
        }
        if (code != 0L) return SiteConfig(error = Json.str(r.body, "msg") ?: "接口返回异常")
        return SiteConfig(
            ok = true,
            title = Json.str(r.body, "title") ?: "",
            keywords = Json.str(r.body, "keywords") ?: "",
            description = Json.str(r.body, "description") ?: "",
            notice = Json.str(r.body, "gonggao") ?: "",
            noticeFile = Json.str(r.body, "gg_file") ?: "",
            userLogin = Json.int(r.body, "userlogin") == 1,
            forceLogin = Json.int(r.body, "forcelogin") == 1,
            fileSearch = Json.int(r.body, "filesearch") == 1,
            uploadSizeMb = Json.long(r.body, "upload_size"),
            uploadChooseStorage = Json.int(r.body, "upload_choose_storage") == 1,
            typeImage = Json.str(r.body, "type_image") ?: "",
            typeAudio = Json.str(r.body, "type_audio") ?: "",
            typeVideo = Json.str(r.body, "type_video") ?: "",
            siteUrl = Json.str(r.body, "siteurl") ?: base(),
            isLogin = Json.int(r.body, "islogin") == 1,
            userName = Json.str(r.body, "nickname") ?: "",
            userFace = Json.str(r.body, "faceimg") ?: "",
            userLevel = Json.int(r.body, "level")
        )
    }

    private fun parseLegacyConfig(html: String, ok: Boolean, err: String): SiteConfig {
        if (!ok) return SiteConfig(error = err)
        fun grab(p: String): String =
            Regex(p, RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1)?.trim() ?: ""
        return SiteConfig(
            ok = true,
            title = grab("<title>([^<]*)</title>"),
            notice = grab("snackbar\\(\\{content: \"([^\"]*)\""),
            // 新首页登录后显示「账号管理 / 退出登录」，未登录显示「登录 / 注册」
            isLogin = html.contains("账号管理") || html.contains("退出登录") || html.contains("您已登录")
        )
    }

    // ───────────── CSRF ─────────────

    /**
     * 取 CSRF 令牌。
     *
     * V6.0 有专门的 act=csrf；
     * V5.7 只在需要它的页面里以 hidden input 下发，实测只有 upload.php / file.php 有，
     * 首页没有，所以逐个试。
     */
    fun csrf(): String {
        val r = Http.get(base() + "ajax.php?act=csrf")
        if (r.ok) Json.str(r.body, "csrf_token")?.let { if (it.isNotEmpty()) return it }

        val pages = listOf("upload.php", "", "file.php")
        for (pg in pages) {
            val h = Http.get(base() + pg)
            if (!h.ok) continue
            val v = Regex("name=\"csrf_token\"[^>]*value=\"([^\"]+)\"").find(h.body)
                ?.groupValues?.get(1)
                ?: Regex("id=\"csrf_token\"[^>]*value=\"([^\"]+)\"").find(h.body)
                    ?.groupValues?.get(1)
            if (!v.isNullOrEmpty()) return v
        }
        return ""
    }

    // ───────────── 文件列表 ─────────────

    fun list(page: Int = 1, mine: Boolean = false, keyword: String = "", pageSize: Int = 20): Page {
        val sb = StringBuilder(base())
        sb.append("ajax.php?act=filelist&page=").append(page).append("&pagesize=").append(pageSize)
        if (mine) sb.append("&m=mine")
        if (keyword.isNotBlank()) sb.append("&kw=").append(Http.enc(keyword.trim()))
        val r = Http.get(sb.toString())
        if (r.ok && r.body.trimStart().startsWith("{") && Json.long(r.body, "code", -1) == 0L) {
            val items = Json.objArray(r.body, "list").map { o ->
                FileItem(
                    id = Json.long(o, "id"),
                    name = Json.str(o, "name") ?: "",
                    type = Json.str(o, "type") ?: "",
                    size = Json.long(o, "size"),
                    hash = Json.str(o, "hash") ?: "",
                    time = Json.str(o, "addtime") ?: "",
                    ip = Json.str(o, "ip") ?: "",
                    block = Json.int(o, "block"),
                    hide = Json.int(o, "hide"),
                    pwd = Json.str(o, "pwd") ?: "",
                    count = Json.long(o, "count"),
                    canManage = Json.int(o, "manage") == 1
                )
            }
            return Page(
                ok = true,
                items = items,
                total = Json.int(r.body, "total"),
                page = Json.int(r.body, "page", page),
                pages = maxOf(1, Json.int(r.body, "pages", 1))
            )
        }
        // 回退旧版 HTML
        val legacy = StringBuilder(base())
        legacy.append("index.php?page=").append(page)
        if (mine) legacy.append("&m=mine")
        if (keyword.isNotBlank()) legacy.append("&kw=").append(Http.enc(keyword.trim()))
        // 注意：这里必须重新请求旧版页面。
        // 线上 V5.7 的 ajax.php?act=filelist 会返回 {"code":-4,"msg":"No Act"}，
        // HTTP 状态仍是 200，直接把 r 当成 HTML 解析会得到 0 个文件。
        val h = Http.get(legacy.toString())
        if (!h.ok) return Page(error = h.error.ifEmpty { "HTTP ${h.code}" })
        val items = parseLegacyList(h.body)
        // 新版：共 10 个文件 · 第 1 / 1 页    旧版：共有 10 个文件 ... 共 1 页
        val m = Regex("共\\s*(\\d+)\\s*个文件.{0,40}?(?:第\\s*(\\d+)\\s*/\\s*(\\d+)\\s*页|共\\s*(\\d+)\\s*页)", RegexOption.DOT_MATCHES_ALL)
            .find(h.body)
        return Page(
            ok = true, items = items,
            total = m?.groupValues?.get(1)?.toIntOrNull() ?: items.size,
            page = page,
            pages = m?.groupValues?.get(2)?.toIntOrNull() ?: 1
        )
    }

    /**
     * 解析首页文件列表。同时兼容两套结构：
     *
     * 新版（2026-12 改版后）：
     *   <div class="pub-item">
     *     <span class="pub-col-idx">1</span>
     *     <span class="pub-col-name">
     *       <span class="pub-icon is-android">...</span>
     *       <span class="pub-name" title="文件名">文件名</span>
     *     </span>
     *     <span class="pub-col-size">105.59 KB</span>
     *     <span class="pub-col-type"><span class="pub-chip is-android">apk</span></span>
     *     <span class="pub-col-time">2026-12-12 12:15:14</span>
     *     <span class="pub-col-ip">111.199.76.*</span>
     *     <span class="pub-col-act">
     *       <a href="./down.php/HASH.apk">下载</a>
     *       <a href="./file.php?hash=HASH">查看</a>
     *     </span>
     *   </div>
     *
     * 旧版：<tr><td><b>1</b></td>...<td><i class="fa fa-android fa-fw"></i>名称</td><td>大小</td>...
     */
    private fun parseLegacyList(html: String): List<FileItem> {
        val modern = parsePubItems(html)
        if (modern.isNotEmpty()) return modern
        return parseTableRows(html)
    }

    /** 新版 .pub-item 卡片 */
    private fun parsePubItems(html: String): List<FileItem> {
        val out = ArrayList<FileItem>()
        val itemRe = Regex("<div class=\"pub-item\">(.*?)</div>", RegexOption.DOT_MATCHES_ALL)
        val nameRe = Regex("<span class=\"pub-name\"[^>]*>([^<]*)</span>")
        val sizeRe = Regex("<span class=\"pub-col-size\">([^<]*)</span>")
        val typeRe = Regex("<span class=\"pub-chip[^>]*>([^<]*)</span>")
        val timeRe = Regex("<span class=\"pub-col-time\">([^<]*)</span>")
        val ipRe = Regex("<span class=\"pub-col-ip\">([^<]*)</span>")
        val hashRe = Regex("down\\.php/([0-9a-fA-F]{32})\\.([0-9a-zA-Z]+)")

        for (m in itemRe.findAll(html)) {
            val row = m.groupValues[1]
            val hv = hashRe.find(row) ?: continue
            val name = nameRe.find(row)?.groupValues?.get(1)?.trim().orEmpty()
            if (name.isEmpty()) continue
            out.add(
                FileItem(
                    name = unesc(name),
                    type = typeRe.find(row)?.groupValues?.get(1)?.trim()
                        ?: hv.groupValues[2].trim(),
                    hash = hv.groupValues[1],
                    time = timeRe.find(row)?.groupValues?.get(1)?.trim().orEmpty(),
                    ip = ipRe.find(row)?.groupValues?.get(1)?.trim().orEmpty(),
                    size = parseSize(sizeRe.find(row)?.groupValues?.get(1)?.trim().orEmpty())
                )
            )
        }
        return out
    }

    /** 旧版表格行 */
    private fun parseTableRows(html: String): List<FileItem> {
        val out = ArrayList<FileItem>()
        val rowRe = Regex("<tr><td><b>\\d+</b></td>(.*?)</tr>", RegexOption.DOT_MATCHES_ALL)
        val cellRe = Regex(
            "fa-fw\"></i>([^<]*)</td><td>([^<]*)</td><td><font[^>]*>([^<]*)</font></td><td>([^<]*)</td><td>([^<]*)</",
            RegexOption.DOT_MATCHES_ALL
        )
        val hashRe = Regex("down\\.php/([0-9a-fA-F]{32})\\.([0-9a-zA-Z]+)")
        for (m in rowRe.findAll(html)) {
            val row = m.groupValues[1]
            val c = cellRe.find(row) ?: continue
            val hv = hashRe.find(row)
            out.add(
                FileItem(
                    name = unesc(c.groupValues[1]).trim(),
                    type = c.groupValues[3].trim(),
                    hash = hv?.groupValues?.get(1) ?: "",
                    time = c.groupValues[4].trim(),
                    ip = c.groupValues[5].trim(),
                    size = parseSize(c.groupValues[2].trim())
                )
            )
        }
        return out
    }

    /** "4.02 MB" -> 字节数 */
    private fun parseSize(s: String): Long {
        val m = Regex("([0-9.]+)\\s*(B|KB|MB|GB|TB)", RegexOption.IGNORE_CASE).find(s) ?: return 0
        val v = m.groupValues[1].toDoubleOrNull() ?: return 0
        val mul = when (m.groupValues[2].uppercase()) {
            "TB" -> 1024L * 1024 * 1024 * 1024
            "GB" -> 1024L * 1024 * 1024
            "MB" -> 1024L * 1024
            "KB" -> 1024L
            else -> 1L
        }
        return (v * mul).toLong()
    }

    private fun unesc(s: String): String = s
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#039;", "'").replace("&nbsp;", " ")

    // ───────────── 文件详情 ─────────────

    fun detail(hash: String, pwd: String = ""): Detail {
        var url = base() + "ajax.php?act=fileinfo&hash=" + hash
        if (pwd.isNotEmpty()) url += "&pwd=" + Http.enc(pwd)
        val r = Http.get(url)

        if (r.ok && r.body.trimStart().startsWith("{")) {
            when (Json.long(r.body, "code", -99)) {
                -4L -> { /* No Act：旧版站点没有这个接口，往下走 HTML 回退 */ }
                -2L -> return Detail(ok = true, hash = hash, needPwd = true,
                    error = Json.str(r.body, "msg") ?: "需要密码")
                0L -> {
                    val type = Json.str(r.body, "type") ?: ""
                    val d = Json.str(r.body, "downurl") ?: ""
                    return Detail(
                        ok = true,
                        name = Json.str(r.body, "name") ?: "",
                        hash = hash,
                        type = type,
                        size = Json.long(r.body, "size"),
                        count = Json.long(r.body, "count"),
                        ip = Json.str(r.body, "ip") ?: "",
                        time = Json.str(r.body, "addtime") ?: "",
                        downloadUrl = d.ifEmpty { base() + "down.php/" + hash + "." + type.ifEmpty { "file" } },
                        viewUrl = Json.str(r.body, "viewurl") ?: "",
                        pageUrl = Json.str(r.body, "pageurl") ?: "",
                        viewType = Json.str(r.body, "view_type") ?: "other",
                        htmlCode = Json.str(r.body, "htmlcode") ?: "",
                        ubbCode = Json.str(r.body, "ubbcode") ?: "",
                        canManage = Json.int(r.body, "is_mine") == 1,
                        blocked = Json.int(r.body, "block") > 0
                    )
                }
                else -> return Detail(error = Json.str(r.body, "msg") ?: "文件不存在")
            }
        }
        return legacyDetail(hash)
    }

    /**
     * 旧版详情页解析。
     * 真实结构：
     *   <th>下载次数：</td><td>43</td>
     *   <th>文件大小：</td><td>2.53 MB (2657450 字节)</td>
     *   <th>上传时间：</td><td>2026-11-19 12:50:10</td>
     *   <th>上传者IP：</td><td>114.254.1.*</td>
     *   下载按钮 href="./down.php/HASH.ext"
     */
    private fun legacyDetail(hash: String): Detail {
        val h = Http.get(base() + "file.php?hash=" + hash)
        if (!h.ok) return Detail(error = h.error.ifEmpty { "HTTP ${h.code}" })
        val html = h.body

        fun grab(p: String): String =
            Regex(p, RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1)?.trim() ?: ""

        // 页面明确提示不存在时直接返回错误，别给用户一个空壳
        if (html.contains("文件不存在") || html.contains("File Not Found")) {
            return Detail(error = "文件不存在或已被删除")
        }

        val downHref = Regex("href=\"[./]*down\\.php/([0-9a-fA-F]{32})\\.([0-9a-zA-Z]+)")
            .find(html)
        val ext = downHref?.groupValues?.get(2) ?: ""
        // ── 新版详情页（2026-12 改版）：<dl class="fv-kv"><div><dt>文件名称</dt><dd>名字</dd></div> ──
        fun kv(label: String): String =
            grab("<dt>" + Regex.escape(label) + "</dt>\\s*<dd>(.*?)</dd>")
                .replace(Regex("<[^>]+>"), "")
                .trim()

        val modernName = grab("<span class=\"fv-title\">\\s*<b>([^<]+)</b>")
            .ifEmpty { grab("<b>([^<]+)</b>") }
            .ifEmpty { kv("文件名称") }
            .trim()

        // <dd>105.59 KB <small>(108129 字节)</small></dd> —— 中间有 <small>，不能用 [^<]
        val modernSize = grab("<dt>文件大小</dt>\\s*<dd>[^(]*\\(([0-9]+)\\s*字节\\)")
            .toLongOrNull() ?: 0L

        // ── 旧版详情页 ──
        val legacySize = grab("文件大小：</td><td[^>]*>[^<(]*\\(([0-9]+)\\s*字节\\)")
            .toLongOrNull() ?: 0L
        val legacyName = grab("elsetext\"><p>([^（(<]+)")
            .ifEmpty { grab("<h[1-4][^>]*>([^<]+)</h[1-4]>") }
            .trim()

        val name = modernName.ifEmpty { legacyName }
        val sizeBytes = if (modernSize > 0) modernSize else legacySize

        val count = grab("<dt>下载次数</dt>\\s*<dd>(\\d+)").toLongOrNull()
            ?: grab("下载次数：</td><td[^>]*>(\\d+)").toLongOrNull() ?: 0L
        val ip = kv("上传者 IP").ifEmpty { kv("上传者IP") }
            .ifEmpty { grab("上传者IP：</td><td[^>]*>([^<]*)") }
        val time = kv("上传时间")
            .ifEmpty { grab("上传时间：</td><td[^>]*>([^<]*)") }

        return Detail(
            ok = true,
            name = name,
            hash = hash,
            type = ext,
            size = sizeBytes,
            count = count,
            ip = ip,
            time = time,
            downloadUrl = base() + "down.php/" + hash + "." + ext.ifEmpty { "file" },
            viewUrl = base() + "view.php/" + hash + "." + ext.ifEmpty { "file" },
            pageUrl = base() + "file.php?hash=" + hash,
            viewType = when (ext.lowercase()) {
                "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg" -> "image"
                "mp4", "webm", "mov", "m4v", "3gp" -> "video"
                "mp3", "wav", "ogg", "m4a", "flac", "aac" -> "audio"
                else -> "other"
            },
            canManage = html.contains("delete_confirm()"),
            needPwd = html.contains("请输入密码"),
            blocked = html.contains("文件已被冻结") || html.contains("File is blocked")
        )
    }

    // ───────────── 文本内容预览 ─────────────

    fun textContent(hash: String, pwd: String = ""): Pair<Boolean, String> {
        var url = base() + "ajax.php?act=filecontent&hash=" + hash
        if (pwd.isNotEmpty()) url += "&pwd=" + Http.enc(pwd)
        val r = Http.get(url)
        if (r.ok && r.body.trimStart().startsWith("{")) {
            val code = Json.long(r.body, "code", -1)
            if (code == 0L) return true to (Json.str(r.body, "content") ?: "")
            if (code != -4L) return false to (Json.str(r.body, "msg") ?: "读取失败")
            // -4 = No Act，旧版没有这个接口，落到下面的直取
        }
        // 回退：直接取文件流
        val raw = Http.get(base() + "view.php/" + hash + "." + "txt")
        if (raw.ok) return true to raw.body
        return false to "该文件不支持在线预览"
    }

    // ───────────── 删除（回收站） ─────────────

    fun delete(hash: String): Pair<Boolean, String> {
        val token = csrf()
        if (token.isEmpty()) return false to "拿不到 CSRF 令牌"
        val r = Http.postForm(
            base() + "ajax.php?act=deleteFile",
            mapOf("csrf_token" to token, "hash" to hash)
        )
        if (!r.body.trimStart().startsWith("{")) {
            // 非 JSON：可能是登录失效被重定向，或站点报错，绝不能当成功
            return false to ("删除失败：" + (r.error.ifEmpty { "HTTP ${r.code}" }))
        }
        val code = Json.long(r.body, "code", -1)
        val msg = Json.str(r.body, "msg") ?: ""
        return (code == 0L) to msg.ifEmpty { if (code == 0L) "已移入回收站" else "删除失败" }
    }

    // ───────────── 文件是否存在 ─────────────

    fun exists(hash: String, ext: String): Boolean {
        return try {
            val r = Http.get(base() + "down.php/" + hash + "." + (ext.ifEmpty { "file" }))
            r.code != 404 && r.code != 410
        } catch (e: Exception) { true }
    }

    /**
     * 修改文件访问权限（走资料库 settings）。
     * @param private 1=私密 0=公开
     */
    fun setPrivate(id: Long, private: Int): Pair<Boolean, String> {
        if (id <= 0) return false to "无效文件"
        val body = "{\"id\":$id,\"private\":$private}"
        val r = Http.postJson(base() + "library_api.php?act=settings", body)
        if (!r.body.trimStart().startsWith("{")) return false to r.error.ifEmpty { "HTTP ${r.code}" }
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已保存" else "保存失败")
    }

    /**
     * 修改文件访问权限（隐藏 / 密码）。
     * @param hide true=隐藏（不在公开列表）
     * @param pwd 密码（纯字母数字，最多32位），null 表示不加密
     */
    fun setFileAccess(hash: String, hide: Boolean, pwd: String?): Pair<Boolean, String> {
        val token = csrf()
        if (token.isEmpty()) return false to "无法获取 CSRF 令牌"
        val form = java.util.LinkedHashMap<String, String>()
        form["csrf_token"] = token
        form["hash"] = hash
        form["show"] = if (hide) "0" else "1"
        form["ispwd"] = if (pwd != null) "1" else "0"
        if (pwd != null) form["pwd"] = pwd
        val r = Http.postForm(base() + "ajax.php?act=fileEdit", form)
        if (!r.body.trimStart().startsWith("{")) return false to "修改失败（HTTP ${r.code}）"
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已保存" else "修改失败")
    }

    /**
     * 读取自己文件的当前访问设置（隐藏状态 + 密码）。
     * 只有文件所有者能读，未登录或非本人返回错误。
     */
    fun fileAccess(hash: String): Triple<Boolean, Boolean, String> {
        val d = accessInfo(hash)
        return Triple(d.ok, d.hide, d.pwd)
    }

    /** 文件访问信息（含 file id，移动等操作需要） */
    data class AccessInfo(
        val ok: Boolean = false,
        val id: Long = 0,
        val hide: Boolean = false,
        val pwd: String = ""
    )

    fun accessInfo(hash: String): AccessInfo {
        val r = Http.get(base() + "ajax.php?act=fileAccess&hash=" + hash)
        if (!r.body.trimStart().startsWith("{")) return AccessInfo()
        if (Json.long(r.body, "code", -1) != 0L) return AccessInfo()
        return AccessInfo(
            ok = true,
            id = Json.long(r.body, "id"),
            hide = Json.int(r.body, "hide") == 1,
            pwd = Json.str(r.body, "pwd") ?: ""
        )
    }
}