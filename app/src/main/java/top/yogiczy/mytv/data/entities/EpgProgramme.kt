package top.yogiczy.mytv.data.entities

import kotlinx.serialization.Serializable

/**
 * 频道节目
 */
@Serializable
data class EpgProgramme(
    /**
     * 开始时间（时间戳）
     */
    val startAt: Long = 0,

    /**
     * 结束时间（时间戳）
     */
    val endAt: Long = 0,

    /**
     * 节目名称
     */
    val title: String = "",

    /**
     * 回看参数（apk 下发的 args，形如 20260730000000-20260730010000）
     *
     * 拼在频道的 catchupSource 后面就是这期节目的回看地址；为空表示不可回看。
     */
    val args: String = "",
) {
    companion object {
        /**
         * 是否正在直播
         */
        fun EpgProgramme.isLive() = System.currentTimeMillis() in startAt..<endAt

        /**
         * 节目是否已经播完（回看的前提）
         */
        fun EpgProgramme.isEnded() = System.currentTimeMillis() >= endAt

        /**
         * 节目进度
         */
        fun EpgProgramme.progress(): Float {
            val duration = endAt - startAt
            if (duration <= 0) return 0f

            return ((System.currentTimeMillis() - startAt).toFloat() / duration)
                .coerceIn(0f, 1f)
        }
    }
}
