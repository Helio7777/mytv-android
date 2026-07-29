package top.yogiczy.mytv.data.utils

object ChannelNameMapping {

    private val nameToEpg = mapOf(
        "中央一套高清" to "CCTV1",
        "中央二套高清" to "CCTV2",
        "中央三套高清" to "CCTV3",
        "中央四套高清" to "CCTV4",
        "中央五套高清" to "CCTV5",
        "中央六套高清" to "CCTV6",
        "中央七套高清" to "CCTV7",
        "中央八套高清" to "CCTV8",
        "中央九套高清" to "CCTV9",
        "中央十套高清" to "CCTV10",
        "中央十一套" to "CCTV11",
        "中央十二高清" to "CCTV12",
        "中央新闻" to "CCTV13",
        "中央少儿高清" to "CCTV14",
        "中央音乐" to "CCTV15",
        "中央十六套" to "CCTV16",
        "中央十七高清" to "CCTV17",
        "CCTV5+高清" to "CCTV5+",
        "中国教育-1" to "中国教育1台",
        "梨园频道" to "梨园",
        "国学频道" to "国学",
        "卡酷动画" to "哈哈炫动",
        "黑龙江高清" to "黑龙江卫视",
    )

    private val normalizedCache = mutableMapOf<String, List<String>>()

    private fun normalizedNames(name: String): List<String> {
        return normalizedCache.getOrPut(name) {
            val list = mutableListOf(name)
            val mapped = nameToEpg[name]
            if (mapped != null && mapped != name) list.add(mapped)
            val stripped = name
                .replace("高清", "")
                .replace("标清", "")
                .replace("频道", "")
                .trim()
            if (stripped != name && stripped !in list) list.add(stripped)
            list
        }
    }

    fun isMatch(channelName: String, epgChannel: String): Boolean {
        if (channelName == epgChannel) return true
        return epgChannel in normalizedNames(channelName)
    }
}
