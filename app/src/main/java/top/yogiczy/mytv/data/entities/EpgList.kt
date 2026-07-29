package top.yogiczy.mytv.data.entities

import androidx.compose.runtime.Immutable
import top.yogiczy.mytv.data.entities.Epg.Companion.currentProgrammes
import top.yogiczy.mytv.data.utils.ChannelNameMapping

@Immutable
data class EpgList(
    val value: List<Epg> = emptyList(),
) : List<Epg> by value {
    companion object {
        fun EpgList.findByChannel(iptv: Iptv): Epg? {
            return firstOrNull { epg ->
                epg.channel == iptv.channelName ||
                    (iptv.channelNo.isNotBlank() && epg.channel == "chno:${iptv.channelNo}") ||
                    ChannelNameMapping.isMatch(iptv.channelName, epg.channel)
            }
        }

        fun EpgList.currentProgrammes(iptv: Iptv): EpgProgrammeCurrent? {
            return findByChannel(iptv)?.currentProgrammes()
        }
    }
}