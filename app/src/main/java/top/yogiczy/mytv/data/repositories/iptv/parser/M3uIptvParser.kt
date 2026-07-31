package top.yogiczy.mytv.data.repositories.iptv.parser

import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.data.entities.IptvGroup
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.entities.IptvList

class M3uIptvParser : IptvParser {

    override fun isSupport(url: String, data: String): Boolean {
        return data.trimStart()
            .removePrefix("\uFEFF")
            .trimStart()
            .startsWith("#EXTM3U", ignoreCase = true)
    }

    override suspend fun parse(data: String): IptvGroupList {
        val lines = data.lineSequence().toList()
        val iptvList = mutableListOf<IptvResponseItem>()

        lines.forEachIndexed { index, line ->
            val trimmedLine = line.trimStart().removePrefix("\uFEFF").trimStart()
            if (!trimmedLine.startsWith("#EXTINF", ignoreCase = true)) return@forEachIndexed

            val name = trimmedLine.substringAfterLast(',', "").trim()
            if (name.isBlank()) return@forEachIndexed

            val channelName = Regex("tvg-name=\"(.+?)\"").find(trimmedLine)?.groupValues?.get(1) ?: name
            val channelNo = Regex("tvg-chno=\"(.+?)\"").find(trimmedLine)?.groupValues?.get(1) ?: ""
            val groupName = Regex("group-title=\"(.+?)\"").find(trimmedLine)?.groupValues?.get(1) ?: "其他"
            val catchupSource =
                Regex("catchup-source=\"(.+?)\"").find(trimmedLine)?.groupValues?.get(1) ?: ""
            val url = nextUrl(lines, index + 1)
            if (url.isBlank() || url.startsWith("#")) return@forEachIndexed

            iptvList.add(
                IptvResponseItem(
                    name = name.trim(),
                    channelName = channelName.trim(),
                    channelNo = channelNo.trim(),
                    groupName = groupName.trim(),
                    url = url,
                    catchupSource = catchupSource.trim(),
                )
            )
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
                        catchupSource = nameEntry.value.firstOrNull {
                            it.catchupSource.isNotEmpty()
                        }?.catchupSource ?: "",
                    )
                })
            )
        })
    }

    private fun nextUrl(lines: List<String>, startIndex: Int): String {
        for (index in startIndex until lines.size) {
            val candidate = lines[index].trim()
            if (candidate.isBlank()) continue
            if (candidate.startsWith("#")) {
                if (candidate.startsWith("#EXTINF", ignoreCase = true)) break
                continue
            }
            return candidate
        }
        return ""
    }

    private data class IptvResponseItem(
        val name: String,
        val channelName: String,
        val channelNo: String,
        val groupName: String,
        val url: String,
        val catchupSource: String = "",
    )
}
