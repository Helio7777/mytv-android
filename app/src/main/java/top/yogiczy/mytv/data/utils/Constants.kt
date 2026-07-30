package top.yogiczy.mytv.data.utils

/**
 * 常量
 */
object Constants {
    /**
     * 应用 标题
     */
    const val APP_TITLE = "我的电视"

    /**
     * 应用 代码仓库
     */
    const val APP_REPO = "https://github.com/yaoxieyoulei/mytv-android"

    /**
     * IPTV源地址（默认源）
     *
     * 这个地址是"使用内置直播源"的标记：命中它时 IptvRepository 直接读 res/raw/live，
     * 不发起任何网络请求。同一份内容也通过本机 http 服务暴露在这个地址上，方便用
     * 其他播放器拉取。
     */
    const val IPTV_SOURCE_URL = "http://127.0.0.1:10481/live.m3u"

    /**
     * IPTV源缓存时间（毫秒）
     */
    const val IPTV_SOURCE_CACHE_TIME = 1000 * 60 * 60 * 24L // 24小时

    /**
     * 节目单服务地址
     *
     * 取自 apk assets/network.json 的 release 环境 sLive 条目。节目单接口是只读的，
     * 不涉及 apk 的鉴权（sAAA）与升级（sUpgrade）通道。
     */
    const val EPG_SERVICE_BASE_URL = "http://yd-live.hnnrtv.com:32766"

    /**
     * 节目单频道列表接口（拿 keyID、频道名和实时回看地址）
     */
    const val EPG_CHANNEL_LIST_PATH = "/live/channelListVer"

    /**
     * 节目单 按日期取全部频道节目单
     */
    const val EPG_BILL_BY_DATE_PATH = "/live/getChannelBillByDate"

    /** 节目单请求体里的设备信息，对齐 apk 的 UserInfo */
    const val EPG_SITE_CODE = "mobile"
    const val EPG_BOX_TYPE = "multicast"
    const val EPG_DEVICE_TYPE = "STB"
    const val EPG_PACKAGE_NAME = "com.brlf.tvlivelaunch"
    const val EPG_VERSION_CODE = "92"
    const val EPG_VERSION_NAME = "V4.1.8Z"

    /**
     * 节目单刷新时间阈值（小时）
     */
    const val EPG_REFRESH_TIME_THRESHOLD = 2 // 不到2点不刷新

    /**
     * Git最新版本信息
     */
    const val GIT_RELEASE_LATEST_URL =
        "https://api.github.com/repos/yaoxieyoulei/mytv-android/releases/latest"

    /**
     * GitHub加速代理地址
     */
    const val GITHUB_PROXY = "https://mirror.ghproxy.com/"

    /**
     * HTTP请求重试次数
     */
    const val HTTP_RETRY_COUNT = 10L

    /**
     * HTTP请求重试间隔时间（毫秒）
     */
    const val HTTP_RETRY_INTERVAL = 3000L

    /**
     * 播放器 userAgent
     */
    const val VIDEO_PLAYER_USER_AGENT = "ExoPlayer"

    /**
     * 日志历史最大保留条数
     */
    const val LOG_HISTORY_MAX_SIZE = 50

    /**
     * 播放器加载超时
     */
    const val VIDEO_PLAYER_LOAD_TIMEOUT = 1000L * 15 // 15秒

    /**
     * 界面 超时未操作自动关闭界面
     */
    const val UI_SCREEN_AUTO_CLOSE_DELAY = 1000L * 15 // 15秒

    /**
     * 界面 时间显示前后范围
     */
    const val UI_TIME_SHOW_RANGE = 1000L * 30 // 前后30秒

    /**
     * 界面 临时面板界面显示时间
     */
    const val UI_TEMP_PANEL_SCREEN_SHOW_DURATION = 1500L // 1.5秒
}
