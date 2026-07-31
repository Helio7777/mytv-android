package top.yogiczy.mytv.data.repositories.iptv.parser

import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.data.entities.IptvGroup
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.entities.IptvList

class TvboxIptvParser : IptvParser {

    override fun isSupport(url: String, data: String): Boolean {
        return data.contains("#genre#")
    }

    override suspend fun parse(data: String): IptvGroupList {
        val lines = data.lineSequence().toList()
        val iptvList = mutableListOf<IptvResponseItem>()

        var groupName: String? = null
        lines.forEach { line ->
            val trimmedLine = line.trim().removePrefix("\uFEFF").trim()
            if (trimmedLine.isBlank() || trimmedLine.startsWith("#")) return@forEach

            if (trimmedLine.contains("#genre#")) {
                groupName = trimmedLine.split(",").first().trim()
            } else {
                val res = trimmedLine.replace("，", ",").split(",", limit = 2)
                if (res.size < 2) return@forEach

                iptvList.addAll(res[1].split("#").mapNotNull { url ->
                    val trimmedUrl = url.trim()
                    if (trimmedUrl.isBlank()) return@mapNotNull null

                    IptvResponseItem(
                        name = res[0].trim(),
                        channelName = res[0].trim(),
                        channelNo = "",
                        groupName = groupName?.trim() ?: "其他",
                        url = trimmedUrl,
                    )
                })
            }
        }

        return IptvGroupList(iptvList.groupBy { it.groupName }.map { groupEntry ->
            IptvGroup(
                name = groupEntry.key,
                iptvList = IptvList(groupEntry.value.groupBy { it.name }.map { nameEntry ->
                    Iptv(
                        name = nameEntry.key,
                        channelName = nameEntry.value.first().channelName,
                        channelNo = nameEntry.value.first().channelNo,
                        urlList = nameEntry.value.map { it.url },
                    )
                }),
            )
        })
    }

    private data class IptvResponseItem(
        val name: String,
        val channelName: String,
        val channelNo: String,
        val groupName: String,
        val url: String,
    )
}
