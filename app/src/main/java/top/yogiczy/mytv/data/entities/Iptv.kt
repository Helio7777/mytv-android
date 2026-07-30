package top.yogiczy.mytv.data.entities

import androidx.compose.runtime.Immutable

/**
 * 直播源
 */
@Immutable
data class Iptv(
    /**
     * 直播源名称
     */
    val name: String = "",

    /**
     * 频道名称，用于查询节目单
     */
    val channelName: String = "",

    /**
     * 频道号（tvg-chno），用于EPG匹配
     */
    val channelNo: String = "",

    /**
     * 播放地址
     */
    val urlList: List<String> = emptyList(),

    /**
     * 回看地址前缀（apk 里的 ruAddress，已经以 playseek= 结尾）
     *
     * 回看地址 = catchupSource + 节目的 args（形如 20260730000000-20260730010000），
     * 与原 apk Channel.playChannelBill 的拼法一致。为空表示该频道不支持回看。
     */
    val catchupSource: String = "",
) {
    companion object {
        val EXAMPLE = Iptv(
            name = "CCTV-1",
            channelName = "cctv1",
            urlList = listOf(
                "http://dbiptv.sn.chinamobile.com/PLTV/88888890/224/3221226231/index.m3u8",
                "http://[2409:8087:5e01:34::20]:6610/ZTE_CMS/00000001000000060000000000000131/index.m3u8?IAS",
            ),
        )
    }
}