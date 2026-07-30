package top.yogiczy.mytv.data.utils

/**
 * 频道名与节目单频道名的匹配
 *
 * 节目单是从 apk 那套接口拿的，下发的频道名跟 apk assets 里的频道名同源（都是"中央一
 * 套高清""都市频道高清"这种），所以绝大多数直接相等就能匹配上。
 *
 * 这里只做两件保守的事：去掉清晰度后缀再比一次，以及一张很小的别名表（服务端改过名的
 * 那几个）。不做"去掉'频道'二字"之类的模糊处理——"新闻频道""电视剧频道"这类名字在全国
 * 范围内会撞车，宁可匹配不上也不要匹配错。
 */
object ChannelNameMapping {

    /** 频道名 -> 节目单里的频道名 */
    private val nameToEpg = mapOf(
        "炫动卡通" to "哈哈炫动",
        "中国教育-1" to "中国教育1台",
    )

    private val normalizedCache = mutableMapOf<String, List<String>>()

    private fun stripQuality(name: String) = name
        .replace("高清", "")
        .replace("标清", "")
        .trim()

    private fun candidates(name: String): List<String> {
        return normalizedCache.getOrPut(name) {
            val list = mutableListOf(name)

            nameToEpg[name]?.let { if (it !in list) list.add(it) }
            stripQuality(name).let { if (it.isNotEmpty() && it !in list) list.add(it) }

            list
        }
    }

    fun isMatch(channelName: String, epgChannel: String): Boolean {
        if (channelName == epgChannel) return true
        if (epgChannel in candidates(channelName)) return true

        // 两边都去掉清晰度后缀再比，覆盖"黑龙江高清" ←→ "黑龙江卫视高清"之外的大小写/后缀差异
        val strippedEpg = stripQuality(epgChannel)
        return strippedEpg.isNotEmpty() && strippedEpg in candidates(channelName)
    }
}
