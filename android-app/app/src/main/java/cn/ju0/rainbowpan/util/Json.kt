package cn.ju0.rainbowpan.util

/**
 * 极简 JSON 读取工具。
 * 站点接口返回的结构都很扁平，用正则 + 单层数组切分足够，避免为了几十行 JSON 引入 Gson/Moshi
 * 这两个库在 R8 下还要额外 keep 规则，反而更麻烦。
 */
object Json {

    /** 取字符串值，自动反转义 */
    fun str(json: String?, key: String): String? {
        if (json == null) return null
        val re = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
        val m = re.find(json) ?: return null
        return unescape(m.groupValues[1])
    }

    /** 取原始标量（数字 / true / false / null） */
    fun raw(json: String?, key: String): String? {
        if (json == null) return null
        val re = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(-?[0-9]+(?:\\.[0-9]+)?|true|false|null)")
        return re.find(json)?.groupValues?.get(1)
    }

    fun long(json: String?, key: String, def: Long = 0): Long {
        val v = raw(json, key) ?: return def
        if (v == "null") return def
        return v.toLongOrNull() ?: v.toDoubleOrNull()?.toLong() ?: def
    }

    fun int(json: String?, key: String, def: Int = 0): Int = long(json, key, def.toLong()).toInt()

    fun bool(json: String?, key: String): Boolean {
        val v = raw(json, key) ?: return false
        return v == "true" || v == "1"
    }

    fun dbl(json: String?, key: String, def: Double = 0.0): Double {
        val v = raw(json, key) ?: return def
        if (v == "null") return def
        return v.toDoubleOrNull() ?: def
    }

    /** 取某个键对应的一层对象数组，切成 [{...}, {...}] */
    fun objArray(json: String?, key: String): List<String> {
        val out = ArrayList<String>()
        if (json == null) return out
        val k = json.indexOf("\"" + key + "\"")
        if (k < 0) return out
        val lb = json.indexOf('[', k)
        if (lb < 0) return out
        var depth = 0
        var start = -1
        var inStr = false
        var esc = false
        var i = lb
        while (i < json.length) {
            val c = json[i]
            if (inStr) {
                when {
                    esc -> esc = false
                    c == '\\' -> esc = true
                    c == '"' -> inStr = false
                }
            } else {
                when (c) {
                    '"' -> inStr = true
                    '{' -> { if (depth == 0) start = i; depth++ }
                    '}' -> {
                        depth--
                        if (depth == 0 && start >= 0) {
                            out.add(json.substring(start, i + 1))
                            start = -1
                        }
                    }
                    ']' -> if (depth == 0) return out
                }
            }
            i++
        }
        return out
    }

    /** 取字符串数组 ["a","b"] */
    fun strArray(json: String?, key: String): List<String> {
        val out = ArrayList<String>()
        if (json == null) return out
        val k = json.indexOf("\"" + key + "\"")
        if (k < 0) return out
        val lb = json.indexOf('[', k)
        if (lb < 0) return out
        val rb = json.indexOf(']', lb)
        if (rb < 0) return out
        val seg = json.substring(lb + 1, rb)
        Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(seg).forEach {
            out.add(unescape(it.groupValues[1]))
        }
        return out
    }

    fun unescape(s: String): String {
        if (s.isEmpty()) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c != '\\' || i + 1 >= s.length) { sb.append(c); i++; continue }
            when (val n = s[i + 1]) {
                'n' -> sb.append('\n')
                't' -> sb.append('\t')
                'r' -> sb.append('\r')
                'b' -> sb.append('\b')
                'f' -> sb.append('\u000C')
                '"' -> sb.append('"')
                '\\' -> sb.append('\\')
                '/' -> sb.append('/')
                'u' -> {
                    if (i + 5 < s.length) {
                        val hex = s.substring(i + 2, i + 6)
                        sb.append(hex.toIntOrNull(16)?.toChar() ?: '?')
                        i += 4
                    }
                }
                else -> sb.append(n)
            }
            i += 2
        }
        return sb.toString()
    }

    /** 转义成 JSON 字符串字面量（不含外层引号） */
    fun escape(s: String): String {
        val sb = StringBuilder()
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (c < ' ') sb.append("\\u%04x".format(c.code)) else sb.append(c)
            }
        }
        return sb.toString()
    }
}

/** 人类可读的文件大小 */
fun humanSize(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.size - 1) { v /= 1024; i++ }
    return if (i == 0) "$bytes B" else String.format(java.util.Locale.US, "%.2f %s", v, units[i])
}
