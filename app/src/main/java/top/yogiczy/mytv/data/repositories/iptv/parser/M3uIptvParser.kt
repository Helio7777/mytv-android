package top.yogiczy.mytv.data.repositories.iptv.parser

import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.data.entities.IptvGroup
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.entities.IptvList

class M3uIptvParser : IptvParser {

    override fun isSupport(url: String, data: String): Boolean {
        return data.startsWith("#EXTM3U")
    }

    override suspend fun parse(data: String): IptvGroupList {
        val lines = data.split("\r\n", "\n")
        val iptvList = mutableListOf<IptvResponseItem>()

        lines.forEachIndexed { index, line ->
            if (!line.startsWith("#EXTINF")) return@forEachIndexed

            val name = line.split(",").last()
            val channelName = Regex("tvg-name=\"(.+?)\"").find(line)?.groupValues?.get(1) ?: name
            val channelNo = Regex("tvg-chno=\"(.+?)\"").find(line)?.groupValues?.get(1) ?: ""
            val groupName = Regex("group-title=\"(.+?)\"").find(line)?.groupValues?.get(1) ?: "其他"
            val catchupSource =
                Regex("catchup-source=\"(.+?)\"").find(line)?.groupValues?.get(1) ?: ""

            iptvList.add(
                IptvResponseItem(
                    name = name.trim(),
                    channelName = channelName.trim(),
                    channelNo = channelNo.trim(),
                    groupName = groupName.trim(),
                    url = lines[index + 1].trim(),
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

    private data class IptvResponseItem(
        val name: String,
        val channelName: String,
        val channelNo: String,
        val groupName: String,
        val url: String,
        val catchupSource: String = "",
    )
}