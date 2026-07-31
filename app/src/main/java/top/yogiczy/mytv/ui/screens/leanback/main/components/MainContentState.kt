package top.yogiczy.mytv.ui.screens.leanback.main.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.data.entities.EpgProgramme
import top.yogiczy.mytv.data.entities.EpgProgramme.Companion.isEnded
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.entities.IptvGroupList.Companion.iptvIdx
import top.yogiczy.mytv.data.entities.IptvGroupList.Companion.iptvList
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.ui.screens.leanback.toast.LeanbackToastState
import top.yogiczy.mytv.ui.screens.leanback.video.LeanbackVideoPlayerState
import top.yogiczy.mytv.ui.screens.leanback.video.rememberLeanbackVideoPlayerState
import top.yogiczy.mytv.ui.utils.SP
import top.yogiczy.mytv.utils.Loggable
import kotlin.math.max

@Stable
class LeanbackMainContentState(
    coroutineScope: CoroutineScope,
    private val videoPlayerState: LeanbackVideoPlayerState,
    private val iptvGroupList: IptvGroupList,
) : Loggable() {
    private var _currentIptv by mutableStateOf(Iptv())
    val currentIptv get() = _currentIptv

    private var _currentIptvUrlIdx by mutableIntStateOf(0)
    val currentIptvUrlIdx get() = _currentIptvUrlIdx

    /**
     * 正在回看的节目，null 表示在看直播
     */
    private var _currentPlaybackProgramme by mutableStateOf<EpgProgramme?>(null)
    val currentPlaybackProgramme get() = _currentPlaybackProgramme
    private var currentPlaybackSource = ""

    val isPlayback get() = _currentPlaybackProgramme != null

    private var _isPanelVisible by mutableStateOf(false)
    var isPanelVisible
        get() = _isPanelVisible
        set(value) {
            _isPanelVisible = value
        }

    private var _isSettingsVisible by mutableStateOf(false)
    var isSettingsVisible
        get() = _isSettingsVisible
        set(value) {
            _isSettingsVisible = value
        }

    private var _isTempPanelVisible by mutableStateOf(false)
    var isTempPanelVisible
        get() = _isTempPanelVisible
        set(value) {
            _isTempPanelVisible = value
        }

    private var _isQuickPanelVisible by mutableStateOf(false)
    var isQuickPanelVisible
        get() = _isQuickPanelVisible
        set(value) {
            _isQuickPanelVisible = value
        }

    private var initialized = false

    init {
        videoPlayerState.onReady {
            coroutineScope.launch {
                val name = _currentIptv.name
                val urlIdx = _currentIptvUrlIdx
                delay(Constants.UI_TEMP_PANEL_SCREEN_SHOW_DURATION)
                if (name == _currentIptv.name && urlIdx == _currentIptvUrlIdx) {
                    _isTempPanelVisible = false
                }
            }

            // 记忆可播放的域名（回看走的是另一套地址，不参与）
            if (!isPlayback) {
                _currentIptv.urlList.getOrNull(_currentIptvUrlIdx)?.let { url ->
                    SP.iptvPlayableHostList += getUrlHost(url)
                }
            }
        }

        videoPlayerState.onError {
            // 回看失败不做换源，直接退回直播
            if (isPlayback) {
                backToLive()
                return@onError
            }

            val failedUrl = _currentIptv.urlList.getOrNull(_currentIptvUrlIdx)
            failedUrl?.let { SP.iptvPlayableHostList -= getUrlHost(it) }

            if (_currentIptvUrlIdx < _currentIptv.urlList.size - 1) {
                changeCurrentIptv(_currentIptv, _currentIptvUrlIdx + 1)
            } else {
                // All known lines have failed. Keep the failed channel selected so
                // the user can choose another line/channel without a stale loading panel.
                _isTempPanelVisible = false
            }
        }

        videoPlayerState.onCutoff {
            val programme = _currentPlaybackProgramme
            if (programme != null) {
                playbackProgramme(_currentIptv, programme, currentPlaybackSource)
            }
            else changeCurrentIptv(_currentIptv, _currentIptvUrlIdx)
        }

        videoPlayerState.onEnded {
            if (isPlayback) {
                backToLive()
                LeanbackToastState.I.showToast("回看结束，已返回直播")
            } else {
                changeCurrentIptv(_currentIptv, _currentIptvUrlIdx)
            }
        }
    }

    fun initialize() {
        if (initialized) return
        initialized = true

        changeCurrentIptv(iptvGroupList.iptvList.getOrElse(SP.iptvLastIptvIdx) {
            iptvGroupList.firstOrNull()?.iptvList?.firstOrNull() ?: Iptv()
        })
    }

    private fun getPrevIptv(): Iptv {
        val currentIndex = iptvGroupList.iptvIdx(_currentIptv)
        return iptvGroupList.iptvList.getOrElse(currentIndex - 1) {
            iptvGroupList.lastOrNull()?.iptvList?.lastOrNull() ?: Iptv()
        }
    }

    private fun getNextIptv(): Iptv {
        val currentIndex = iptvGroupList.iptvIdx(_currentIptv)
        return iptvGroupList.iptvList.getOrElse(currentIndex + 1) {
            iptvGroupList.firstOrNull()?.iptvList?.firstOrNull() ?: Iptv()
        }
    }

    fun changeCurrentIptv(iptv: Iptv, urlIdx: Int? = null) {
        if (iptv == _currentIptv && urlIdx == null && !isPlayback) return
        if (iptv.urlList.none { it.isNotBlank() }) {
            log.w("频道没有可播放地址: ${iptv.name}")
            return
        }

        _isPanelVisible = false

        if (iptv == _currentIptv && urlIdx != _currentIptvUrlIdx && !isPlayback) {
            _currentIptv.urlList.getOrNull(_currentIptvUrlIdx)?.let { url ->
                SP.iptvPlayableHostList -= getUrlHost(url)
            }
        }

        _isTempPanelVisible = true
        _currentPlaybackProgramme = null
        currentPlaybackSource = ""

        _currentIptv = iptv
        SP.iptvLastIptvIdx = iptvGroupList.iptvIdx(_currentIptv)

        _currentIptvUrlIdx = if (urlIdx == null) {
            // 优先从记忆中选择可播放的域名
            max(0, _currentIptv.urlList.indexOfFirst {
                SP.iptvPlayableHostList.contains(getUrlHost(it))
            })
        } else {
            (urlIdx + _currentIptv.urlList.size) % _currentIptv.urlList.size
        }

        val url = iptv.urlList.getOrNull(_currentIptvUrlIdx) ?: run {
            _isTempPanelVisible = false
            log.w("频道没有可用直播地址: ${iptv.name}")
            return
        }
        log.d("播放${iptv.name}（${_currentIptvUrlIdx + 1}/${_currentIptv.urlList.size}）: $url")

        videoPlayerState.prepare(url)
    }

    /**
     * 当前频道是否支持回看
     */
    fun canPlayback(
        iptv: Iptv,
        programme: EpgProgramme,
        catchupSource: String = iptv.catchupSource,
    ): Boolean {
        return iptv.urlList.any { it.isNotBlank() }
            && catchupSource.isNotBlank()
            && programme.args.isNotBlank()
            && programme.isEnded()
    }

    /**
     * 回看节目
     *
     * 地址拼法与原 apk Channel.playChannelBill 一致：ruAddress + 节目的 args。
     */
    fun playbackProgramme(
        iptv: Iptv,
        programme: EpgProgramme,
        catchupSource: String = iptv.catchupSource,
    ) {
        val resolvedCatchupSource = catchupSource.ifBlank { iptv.catchupSource }.trim()
        if (!canPlayback(iptv, programme, resolvedCatchupSource)) {
            LeanbackToastState.I.showToast("当前节目不支持回看")
            return
        }

        _isPanelVisible = false
        _isTempPanelVisible = true

        // 回看别的频道时，频道本身也要跟着切过去，退出回看才能回到这个频道的直播
        if (iptv != _currentIptv) {
            _currentIptv = iptv
            SP.iptvLastIptvIdx = iptvGroupList.iptvIdx(iptv)
            _currentIptvUrlIdx = max(0, iptv.urlList.indexOfFirst {
                SP.iptvPlayableHostList.contains(getUrlHost(it))
            })
        }

        _currentPlaybackProgramme = programme
        currentPlaybackSource = resolvedCatchupSource

        val url = resolvedCatchupSource + programme.args.trim()
        log.d("回看${iptv.name} - ${programme.title}: $url")

        videoPlayerState.prepare(url)
    }

    /**
     * 从回看退回直播
     */
    fun backToLive() {
        if (!isPlayback) return

        _currentPlaybackProgramme = null
        currentPlaybackSource = ""
        val url = _currentIptv.urlList.getOrNull(_currentIptvUrlIdx)
        if (url.isNullOrBlank()) {
            _isTempPanelVisible = false
            log.w("频道没有可用直播地址，无法返回直播: ${_currentIptv.name}")
            return
        }
        log.d("返回直播${_currentIptv.name}: $url")
        videoPlayerState.prepare(url)
    }

    fun changeCurrentIptvToPrev() {
        changeCurrentIptv(getPrevIptv())
    }

    fun changeCurrentIptvToNext() {
        changeCurrentIptv(getNextIptv())
    }
}

@Composable
fun rememberLeanbackMainContentState(
    coroutineScope: CoroutineScope = rememberCoroutineScope(),
    videoPlayerState: LeanbackVideoPlayerState = rememberLeanbackVideoPlayerState(),
    iptvGroupList: IptvGroupList = IptvGroupList(),
) = remember {
    LeanbackMainContentState(
        coroutineScope = coroutineScope,
        videoPlayerState = videoPlayerState,
        iptvGroupList = iptvGroupList,
    )
}

private fun getUrlHost(url: String): String {
    val normalized = url.trim()
    val authority = normalized
        .substringAfter("://", normalized)
        .substringBefore('/')
        .substringBefore('?')
        .substringBefore('#')
        .trim()
    return authority.ifBlank { normalized }.lowercase()
}
