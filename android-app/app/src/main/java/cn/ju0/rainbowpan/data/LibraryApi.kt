package cn.ju0.rainbowpan.data

import cn.ju0.rainbowpan.Config
import cn.ju0.rainbowpan.net.Http
import cn.ju0.rainbowpan.util.Json

/**
 * 资料库接口（library_api.php）。
 * 回收站、文件夹、私密、分享链接都走这里，需要登录态。
 *
 * 变更类操作（restore / purge / trash）要求同源，Http 默认带的 Referer 就是站点本身，能过校验。
 */
object LibraryApi {

    private fun base() = Config.site

    data class TrashPage(
        val ok: Boolean = false,
        val error: String = "",
        val total: Int = 0,
        val items: List<FileItem> = emptyList()
    )

    /** 回收站列表 */
    fun trash(page: Int = 1): TrashPage {
        val url = base() + "library_api.php?act=list&trash=1&all_folders=1&page=" + page
        val r = Http.get(url)
        if (!r.ok) return TrashPage(error = r.error.ifEmpty { "HTTP ${r.code}" })
        if (!r.body.trimStart().startsWith("{")) return TrashPage(error = "接口返回异常")
        val code = Json.long(r.body, "code", -1)
        if (code != 0L) return TrashPage(error = Json.str(r.body, "msg") ?: "加载失败")
        val items = Json.objArray(r.body, "files").map { o ->
            FileItem(
                id = Json.long(o, "id"),
                name = Json.str(o, "name") ?: "",
                type = Json.str(o, "type") ?: "",
                size = Json.long(o, "size"),
                hash = Json.str(o, "hash") ?: "",
                time = Json.str(o, "deleted_at") ?: "",
                canManage = true
            )
        }
        return TrashPage(
            ok = true,
            total = Json.int(r.body, "total"),
            items = items
        )
    }

    /** 恢复（从回收站取出） */
    fun restore(ids: List<Long>): Pair<Boolean, String> = mutate("restore", ids)

    /** 永久删除 */
    fun purge(ids: List<Long>): Pair<Boolean, String> = mutate("purge", ids)

    private fun mutate(act: String, ids: List<Long>): Pair<Boolean, String> {
        if (ids.isEmpty()) return false to "没有选中文件"
        val body = "{\"ids\":[" + ids.joinToString(",") + "]}"
        val r = Http.postJson(base() + "library_api.php?act=" + act, body)
        if (!r.body.trimStart().startsWith("{"))
            return false to r.error.ifEmpty { "HTTP ${r.code}" }
        val code = Json.long(r.body, "code", -1)
        val msg = Json.str(r.body, "msg") ?: ""
        return (code == 0L) to msg.ifEmpty { if (code == 0L) "成功" else "失败" }
    }

    // ───────────── 分享链接 ─────────────

    data class Share(
        val ok: Boolean = false,
        val error: String = "",
        val token: String = "",
        val tokenId: String = "",
        val expiresAt: String = "",
        val pageUrl: String = "",
        val downUrl: String = "",
        val viewUrl: String = ""
    )

    data class ShareEntry(
        val tokenId: String = "",
        val fileName: String = "",
        val hash: String = "",
        val createdAt: String = "",
        val expiresAt: String = "",
        val expired: Boolean = false,
        val revoked: Boolean = false
    )

    /**
     * 按 hash 找文件 id。
     * shares_create 要的是数字 id，而列表/详情口只有 hash，
     * 所以先翻资料库列表匹配一次。
     */
    /** 按 hash 查资料库里的 file id（公开，移动/权限等功能需要） */
    fun findIdByHash(hash: String): Long {
        for (page in 1..5) {
            val r = Http.get(base() + "library_api.php?act=list&page=$page")
            if (!r.ok || !r.body.trimStart().startsWith("{")) break
            if (Json.long(r.body, "code", -1) != 0L) break
            for (o in Json.objArray(r.body, "files")) {
                if ((Json.str(o, "hash") ?: "") == hash) return Json.long(o, "id")
            }
            val total = Json.int(r.body, "total")
            val pageSize = Json.int(r.body, "page_size", 50)
            if (page * pageSize >= total) break
        }
        return 0
    }

    /** 创建分享链接，days 只能是 0 / 1 / 7 / 30 */
    fun createShare(hash: String, days: Int): Share {
        val id = findIdByHash(hash)
        if (id == 0L) return Share(error = "找不到该文件（可能不在你的名下）")
        val body = "{\"id\":$id,\"days\":$days}"
        val r = Http.postJson(base() + "library_api.php?act=shares_create", body)
        if (!r.body.trimStart().startsWith("{")) return Share(error = r.error.ifEmpty { "HTTP ${r.code}" })
        if (Json.long(r.body, "code", -1) != 0L)
            return Share(error = Json.str(r.body, "msg") ?: "创建失败")
        val page = Json.str(r.body, "url") ?: ""
        val down = Json.str(r.body, "down") ?: ""
        val view = Json.str(r.body, "view") ?: ""
        return Share(
            ok = true,
            token = Json.str(r.body, "token") ?: "",
            tokenId = Json.str(r.body, "token_id") ?: "",
            expiresAt = Json.str(r.body, "expires_at") ?: "",
            pageUrl = if (page.startsWith("http")) page else base() + page,
            downUrl = if (down.startsWith("http")) down else base() + down,
            viewUrl = if (view.startsWith("http")) view else base() + view
        )
    }

    /** 我的分享列表 */
    fun shares(): List<ShareEntry> {
        val r = Http.get(base() + "library_api.php?act=shares_list")
        if (!r.ok || !r.body.trimStart().startsWith("{")) return emptyList()
        if (Json.long(r.body, "code", -1) != 0L) return emptyList()
        return Json.objArray(r.body, "shares").map { o ->
            ShareEntry(
                tokenId = Json.str(o, "token_id") ?: "",
                fileName = Json.str(o, "name") ?: "",
                hash = Json.str(o, "hash") ?: "",
                createdAt = Json.str(o, "created_at") ?: "",
                expiresAt = Json.str(o, "expires_at") ?: "",
                expired = Json.bool(o, "expired"),
                revoked = Json.int(o, "revoked") == 1
            )
        }
    }

    /** 撤销分享 */
    fun revokeShare(tokenId: String): Pair<Boolean, String> {
        if (tokenId.isEmpty()) return false to "无效编号"
        val body = "{\"token\":\"${Json.escape(tokenId)}\"}"
        val r = Http.postJson(base() + "library_api.php?act=shares_revoke", body)
        if (!r.body.trimStart().startsWith("{")) return false to (r.error.ifEmpty { "HTTP ${r.code}" })
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已撤销" else "撤销失败")
    }

    // ───────────── 文件夹 ─────────────

    data class FolderEntry(val id: Long = 0, val name: String = "", val parentId: Long = 0)

    data class ListResult(
        val ok: Boolean = false,
        val error: String = "",
        val files: List<FileItem> = emptyList(),
        val folders: List<FolderEntry> = emptyList(),
        val total: Int = 0
    )

    /** 资料库列表（可按文件夹过滤，trash=1 看回收站） */
    fun listLibrary(folder: Long = 0, trash: Boolean = false, page: Int = 1): ListResult {
        val url = base() + "library_api.php?act=list&folder=" + folder +
            "&page=" + page + (if (trash) "&trash=1&all_folders=1" else "")
        val r = Http.get(url)
        if (!r.ok) return ListResult(error = r.error.ifEmpty { "HTTP ${r.code}" })
        if (!r.body.trimStart().startsWith("{")) return ListResult(error = "接口返回异常")
        if (Json.long(r.body, "code", -1) != 0L)
            return ListResult(error = Json.str(r.body, "msg") ?: "加载失败")

        val files = Json.objArray(r.body, "files").map { o ->
            FileItem(
                id = Json.long(o, "id"),
                name = Json.str(o, "name") ?: "",
                type = Json.str(o, "type") ?: "",
                size = Json.long(o, "size"),
                hash = Json.str(o, "hash") ?: "",
                canManage = true
            )
        }
        val folders = Json.objArray(r.body, "folders").map { o ->
            FolderEntry(
                id = Json.long(o, "id"),
                name = Json.str(o, "name") ?: "",
                parentId = Json.long(o, "parent_id")
            )
        }
        return ListResult(
            ok = true, files = files, folders = folders,
            total = Json.int(r.body, "total")
        )
    }

    /** 新建文件夹 */
    fun createFolder(name: String, parentId: Long = 0): Pair<Boolean, String> {
        if (name.isBlank()) return false to "名称不能为空"
        val body = "{\"name\":\"${Json.escape(name.trim())}\",\"parent_id\":$parentId}"
        val r = Http.postJson(base() + "library_api.php?act=folder_create", body)
        if (!r.body.trimStart().startsWith("{")) return false to (r.error.ifEmpty { "HTTP ${r.code}" })
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已创建" else "创建失败")
    }

    /** 重命名文件夹 */
    fun renameFolder(id: Long, name: String): Pair<Boolean, String> {
        if (id <= 0) return false to "无效文件夹"
        val body = "{\"id\":$id,\"name\":\"${Json.escape(name.trim())}\"}"
        val r = Http.postJson(base() + "library_api.php?act=folder_rename", body)
        if (!r.body.trimStart().startsWith("{")) return false to (r.error.ifEmpty { "HTTP ${r.code}" })
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已重命名" else "重命名失败")
    }

    /** 删除文件夹（必须为空） */
    fun deleteFolder(id: Long): Pair<Boolean, String> {
        if (id <= 0) return false to "无效文件夹"
        val body = "{\"id\":$id}"
        val r = Http.postJson(base() + "library_api.php?act=folder_delete", body)
        if (!r.body.trimStart().startsWith("{")) return false to (r.error.ifEmpty { "HTTP ${r.code}" })
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已删除" else "删除失败")
    }

    /** 移动文件到文件夹 */
    fun moveFiles(ids: List<Long>, folderId: Long): Pair<Boolean, String> {
        if (ids.isEmpty()) return false to "没有选中文件"
        val body = "{\"ids\":[" + ids.joinToString(",") + "],\"folder\":$folderId}"
        val r = Http.postJson(base() + "library_api.php?act=move", body)
        if (!r.body.trimStart().startsWith("{")) return false to (r.error.ifEmpty { "HTTP ${r.code}" })
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已移动" else "移动失败")
    }

    // ───────────── 文件夹分享 ─────────────

    data class FolderShare(
        val ok: Boolean = false,
        val error: String = "",
        val token: String = "",
        val tokenId: String = "",
        val expiresAt: String = "",
        val url: String = ""
    )

    data class FolderShareEntry(
        val tokenId: String = "",
        val folderId: Long = 0,
        val name: String = "",
        val expiresAt: String = "",
        val expired: Boolean = false,
        val revoked: Boolean = false
    )

    /** 创建文件夹分享链接 */
    fun createFolderShare(folderId: Long, days: Int): FolderShare {
        if (folderId <= 0) return FolderShare(error = "无效文件夹")
        val body = "{\"id\":$folderId,\"days\":$days}"
        val r = Http.postJson(base() + "library_api.php?act=folder_share_create", body)
        if (!r.body.trimStart().startsWith("{")) return FolderShare(error = r.error.ifEmpty { "HTTP ${r.code}" })
        if (Json.long(r.body, "code", -1) != 0L)
            return FolderShare(error = Json.str(r.body, "msg") ?: "创建失败")
        val u = Json.str(r.body, "url") ?: ""
        return FolderShare(
            ok = true,
            token = Json.str(r.body, "token") ?: "",
            tokenId = Json.str(r.body, "token_id") ?: "",
            expiresAt = Json.str(r.body, "expires_at") ?: "",
            url = if (u.startsWith("http")) u else base() + u
        )
    }

    /** 我创建的文件夹分享列表 */
    fun folderShares(): List<FolderShareEntry> {
        val r = Http.get(base() + "library_api.php?act=folder_share_list")
        if (!r.ok || !r.body.trimStart().startsWith("{")) return emptyList()
        if (Json.long(r.body, "code", -1) != 0L) return emptyList()
        return Json.objArray(r.body, "shares").map { o ->
            FolderShareEntry(
                tokenId = Json.str(o, "token_id") ?: "",
                folderId = Json.long(o, "folder_id"),
                name = Json.str(o, "name") ?: "",
                expiresAt = Json.str(o, "expires_at") ?: "",
                expired = Json.bool(o, "expired"),
                revoked = Json.int(o, "revoked") == 1
            )
        }
    }

    /** 撤销文件夹分享 */
    fun revokeFolderShare(tokenId: String): Pair<Boolean, String> {
        if (tokenId.isEmpty()) return false to "无效编号"
        val body = "{\"token\":\"${Json.escape(tokenId)}\"}"
        val r = Http.postJson(base() + "library_api.php?act=folder_share_revoke", body)
        if (!r.body.trimStart().startsWith("{")) return false to (r.error.ifEmpty { "HTTP ${r.code}" })
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已撤销" else "撤销失败")
    }

    // ───────────── 文件评论 ─────────────

    data class Comment(
        val id: Long = 0,
        val uid: Int = 0,
        val name: String = "",
        val content: String = "",
        val createdAt: String = "",
        val mine: Boolean = false,
        val canDelete: Boolean = false
    )

    data class CommentList(
        val ok: Boolean = false,
        val error: String = "",
        val comments: List<Comment> = emptyList(),
        val count: Int = 0
    )

    /** 评论列表（按文件 hash 查） */
    fun comments(hash: String): CommentList {
        val r = Http.get(base() + "library_api.php?act=comments_list&hash=" + hash)
        if (!r.ok) return CommentList(error = r.error.ifEmpty { "HTTP ${r.code}" })
        if (!r.body.trimStart().startsWith("{")) return CommentList(error = "接口返回异常")
        val code = Json.long(r.body, "code", -1)
        if (code == 401L) return CommentList(error = "请先登录")
        if (code != 0L) return CommentList(error = Json.str(r.body, "msg") ?: "加载失败")
        val list = Json.objArray(r.body, "comments").map { o ->
            Comment(
                id = Json.long(o, "id"),
                uid = Json.int(o, "uid"),
                name = Json.str(o, "name") ?: "",
                content = Json.str(o, "content") ?: "",
                createdAt = Json.str(o, "created_at") ?: "",
                mine = Json.bool(o, "mine"),
                canDelete = Json.bool(o, "can_delete")
            )
        }
        return CommentList(ok = true, comments = list, count = Json.int(r.body, "count", list.size))
    }

    /** 发评论 */
    fun addComment(hash: String, content: String): Pair<Boolean, String> {
        val text = content.trim()
        if (text.isEmpty()) return false to "评论不能为空"
        if (text.length > 500) return false to "评论最多 500 字"
        val body = "{\"hash\":\"${Json.escape(hash)}\",\"content\":\"${Json.escape(text)}\"}"
        val r = Http.postJson(base() + "library_api.php?act=comment_add", body)
        if (!r.body.trimStart().startsWith("{")) return false to r.error.ifEmpty { "HTTP ${r.code}" }
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已发送" else "发送失败")
    }

    /** 删评论 */
    fun deleteComment(id: Long): Pair<Boolean, String> {
        if (id <= 0) return false to "无效评论"
        val body = "{\"id\":$id}"
        val r = Http.postJson(base() + "library_api.php?act=comment_delete", body)
        if (!r.body.trimStart().startsWith("{")) return false to r.error.ifEmpty { "HTTP ${r.code}" }
        val code = Json.long(r.body, "code", -1)
        return (code == 0L) to (Json.str(r.body, "msg") ?: if (code == 0L) "已删除" else "删除失败")
    }

}
