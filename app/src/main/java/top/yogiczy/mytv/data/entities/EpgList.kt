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
                ChannelNameMapping.isMatch(iptv.channelName, epg.channel)
            }
        }

        fun EpgList.currentProgrammes(iptv: Iptv): EpgProgrammeCurrent? {
            return findByChannel(iptv)?.currentProgrammes()
        }

        fun EpgList.catchupSource(iptv: Iptv): String {
            return findByChannel(iptv)?.catchupSource.orEmpty()
                .ifBlank { iptv.catchupSource }
        }
    }
}
