package cn.ju0.rainbowpan.data

import android.content.Context
import cn.ju0.rainbowpan.util.Json

/**
 * 本机浏览记录与收藏。
 *
 * 存在 SharedPreferences 里的一行 JSON 数组，最多保留 200 条。
 * 只记必要字段（hash / 名称 / 类型 / 大小 / 时间），不存文件内容。
 */
object Records {

    private const val SP = "rainbow_records"
    private const val K_HISTORY = "history"
    private const val K_FAV = "favorite"
    private const val MAX = 200

    data class Entry(
        val hash: String = "",
        val name: String = "",
        val type: String = "",
        val size: Long = 0,
        val at: Long = 0
    )

    fun history(ctx: Context): List<Entry> = load(ctx, K_HISTORY)
    fun favorites(ctx: Context): List<Entry> = load(ctx, K_FAV)

    /** 记一条浏览：时间戳更新，同 hash 去重并提到最前 */
    fun visit(ctx: Context, item: FileItem) {
        if (item.hash.isEmpty()) return
        val list = history(ctx).toMutableList()
        list.removeAll { it.hash == item.hash }
        list.add(
            0,
            Entry(item.hash, item.name, item.type, item.size, System.currentTimeMillis())
        )
        save(ctx, K_HISTORY, list.take(MAX))
    }

    fun isFavorite(ctx: Context, hash: String): Boolean =
        favorites(ctx).any { it.hash == hash }

    /** 切换收藏，返回切换后的状态 */
    fun toggleFavorite(ctx: Context, item: FileItem): Boolean {
        if (item.hash.isEmpty()) return false
        val list = favorites(ctx).toMutableList()
        val exists = list.any { it.hash == item.hash }
        if (exists) {
            list.removeAll { it.hash == item.hash }
            save(ctx, K_FAV, list)
            return false
        }
        list.add(
            0,
            Entry(item.hash, item.name, item.type, item.size, System.currentTimeMillis())
        )
        save(ctx, K_FAV, list.take(MAX))
        return true
    }

    fun clearHistory(ctx: Context) = save(ctx, K_HISTORY, emptyList())

    fun remove(ctx: Context, key: String, hash: String) {
        val list = load(ctx, key).toMutableList()
        list.removeAll { it.hash == hash }
        save(ctx, key, list)
    }

    private fun load(ctx: Context, key: String): List<Entry> {
        val raw = ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).getString(key, "") ?: ""
        if (raw.isEmpty()) return emptyList()
        return try {
            Json.objArray("{\"v\":$raw}", "v").map { o ->
                Entry(
                    hash = Json.str(o, "h") ?: "",
                    name = Json.str(o, "n") ?: "",
                    type = Json.str(o, "t") ?: "",
                    size = Json.long(o, "s"),
                    at = Json.long(o, "a")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(ctx: Context, key: String, list: List<Entry>) {
        val json = list.joinToString(",", "[", "]") { e ->
            "{\"h\":\"${Json.escape(e.hash)}\",\"n\":\"${Json.escape(e.name)}\"," +
                "\"t\":\"${Json.escape(e.type)}\",\"s\":${e.size},\"a\":${e.at}}"
        }
        ctx.getSharedPreferences(SP, Context.MODE_PRIVATE).edit().putString(key, json).apply()
    }

    /** 转成列表页能直接用的 FileItem */
    fun toItem(e: Entry) = FileItem(
        hash = e.hash, name = e.name, type = e.type, size = e.size
    )
}