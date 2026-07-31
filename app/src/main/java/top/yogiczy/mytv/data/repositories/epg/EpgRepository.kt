package top.yogiczy.mytv.data.repositories.epg

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import top.yogiczy.mytv.AppGlobal
import top.yogiczy.mytv.data.entities.Epg
import top.yogiczy.mytv.data.entities.EpgList
import top.yogiczy.mytv.data.entities.EpgProgramme
import top.yogiczy.mytv.data.entities.EpgProgrammeList
import top.yogiczy.mytv.data.repositories.FileCacheRepository
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.utils.Logger
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 节目单获取
 *
 * 用的是 IPTV.V4.1.8Z-92.apk 自己那套接口，不再走 xmltv：
 *   POST /live/channelListVer      拿 keyID -> 频道名，节目单是按 keyID 下发的
 *   POST /live/getChannelBillByDate 一次拿回当天所有频道的节目单
 *
 * 两个接口都是 json POST，不需要 token，请求体就是 apk 里 UserInfo.toMap() 那一坨。
 * 服务端要求 userName 和 mac 都非空，因此使用 Android ID 的哈希派生匿名标识，不发送
 * Android ID 原值或真实网卡地址。
 *
 * 只用这两个只读接口，apk 的鉴权（/aaa/ 下）和升级（/upgrade/ 下）通道一概不碰——被下发
 * 恶意代码的是那两条链路。
 */
class EpgRepository : FileCacheRepository("epg-v2.json") {
    private val log = Logger.create(javaClass.simpleName)

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client by lazy { OkHttpClient() }

    private val clientIdentity by lazy {
        val seed = AppGlobal.deviceId.ifBlank {
            listOf(Build.MANUFACTURER, Build.MODEL, Build.DEVICE, Build.FINGERPRINT).joinToString("|")
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("mytv-android-epg:$seed".toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }

        ClientIdentity(
            userName = "mytv-${hex.take(16)}",
            mac = (listOf("02") + hex.drop(16).chunked(2).take(5)).joinToString(":"),
        )
    }

    /**
     * apk UserInfo.toMap() 的等价请求体
     */
    private fun requestBody(extra: Map<String, String> = emptyMap()): String {
        val identity = clientIdentity
        val base = linkedMapOf(
            "tokenCode" to "",
            "appKey" to "",
            "userName" to identity.userName,
            "mac" to identity.mac,
            "deviceType" to Constants.EPG_DEVICE_TYPE,
            "brand" to Build.MANUFACTURER.orEmpty(),
            "model" to Build.MODEL.orEmpty(),
            "siteCode" to Constants.EPG_SITE_CODE,
            "groupingID" to "",
            "boxType" to Constants.EPG_BOX_TYPE,
            "terminalNo" to "",
            "inList" to "",
            "status" to "",
            "cdn" to "1",
            "packageName" to Constants.EPG_PACKAGE_NAME,
            "version" to Constants.EPG_VERSION_CODE,
            "versionName" to Constants.EPG_VERSION_NAME,
            "vermd5" to "",
            "epgGroup" to "",
        )
        base.putAll(extra)
        return json.encodeToString<Map<String, String>>(base.toMap())
    }

    private suspend fun post(path: String, body: String): String = withContext(Dispatchers.IO) {
        val url = Constants.EPG_SERVICE_BASE_URL + path
        log.d("请求节目单接口: $url")

        val request = Request.Builder()
            .url(url)
            .post(body.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("请求失败: ${response.code}")
            response.body?.string() ?: throw Exception("响应为空")
        }
    }

    /**
     * 频道 keyID -> 实时频道信息
     *
     * 节目单里的 channelID 就是这里的 keyID。不能用 channelNo 对，服务端的频道号跟 apk
     * 里那份 assets 快照早就对不上了（比如 21 号在快照里是 CGTN，服务端现在是中国教育-1）。
     */
    private suspend fun fetchChannels(): Map<Long, ChannelItem> {
        val text = post(Constants.EPG_CHANNEL_LIST_PATH, requestBody())
        val response = json.decodeFromString<ChannelListResponse>(text)

        if (response.rtCode != RT_CODE_SUCCESS) {
            throw Exception("获取频道列表失败: ${response.rtCode} ${response.reason.orEmpty()}")
        }

        return (response.data?.channelList ?: emptyList())
            .filter { it.name.isNotBlank() }
            .associateBy { it.keyID }
    }

    /**
     * 当天所有频道的节目单
     */
    private suspend fun fetchBills(date: String): List<BillItem> {
        val text = post(
            Constants.EPG_BILL_BY_DATE_PATH,
            requestBody(mapOf("curDate" to date)),
        )
        val response = json.decodeFromString<BillResponse>(text)

        if (response.rtCode != RT_CODE_SUCCESS) {
            throw Exception("获取节目单失败: ${response.rtCode} ${response.reason.orEmpty()}")
        }

        return response.data?.billList ?: emptyList()
    }

    private suspend fun fetchEpgList(): EpgList = withContext(Dispatchers.Default) {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val channels = fetchChannels()
        val bills = fetchBills(date)

        val dateTimeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        fun parseTime(text: String?): Long {
            if (text.isNullOrBlank()) return 0
            return runCatching { dateTimeFormat.parse(text)?.time ?: 0L }.getOrDefault(0L)
        }

        val epgList = bills
            .groupBy { it.channelID }
            .mapNotNull { (channelId, channelBills) ->
                val channel = channels[channelId] ?: return@mapNotNull null

                val programmes = channelBills
                    .mapNotNull { bill ->
                        val startAt = parseTime(bill.startDate)
                        val endAt = parseTime(bill.endDate)
                        if (startAt <= 0 || endAt <= startAt) return@mapNotNull null

                        EpgProgramme(
                            startAt = startAt,
                            endAt = endAt,
                            title = bill.name.orEmpty(),
                            args = bill.args.orEmpty(),
                        )
                    }
                    .sortedBy { it.startAt }

                if (programmes.isEmpty()) null
                else Epg(
                    channel = channel.name,
                    programmes = EpgProgrammeList(programmes),
                    catchupSource = channel.ruAddress.orEmpty().trim(),
                )
            }

        log.i("解析节目单完成，共${epgList.size}个频道")
        EpgList(epgList)
    }

    suspend fun getEpgList(refreshTimeThreshold: Int) = withContext(Dispatchers.Default) {
        try {
            val beforeRefreshTime =
                Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < refreshTimeThreshold
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

            // 服务端通常在凌晨刷新节目单。新节目单可用前沿用上一天缓存，避免跨午夜时界面变空。
            val cached = getOrRefresh(
                isExpired = { lastModified, cacheData ->
                    val cachedProgrammeCount = cacheData?.let {
                        runCatching {
                            json.decodeFromString<List<Epg>>(it).sumOf { epg -> epg.programmes.size }
                        }.getOrNull()
                    }
                    val invalidOrEmpty = cachedProgrammeCount == null || cachedProgrammeCount == 0
                    invalidOrEmpty || (!beforeRefreshTime &&
                        dateFormat.format(System.currentTimeMillis()) != dateFormat.format(lastModified))
                },
                refreshOp = {
                    Json.encodeToString(fetchEpgList().value)
                },
                shouldCache = { data ->
                    runCatching {
                        json.decodeFromString<List<Epg>>(data)
                            .sumOf { epg -> epg.programmes.size } > 0
                    }.getOrDefault(false)
                },
                useStaleData = { data ->
                    runCatching {
                        json.decodeFromString<List<Epg>>(data.orEmpty())
                            .sumOf { epg -> epg.programmes.size } > 0
                    }.getOrDefault(false)
                },
            )

            EpgList(Json.decodeFromString<List<Epg>>(cached))
        } catch (ex: Exception) {
            log.e("获取节目单失败", ex)
            throw Exception(ex)
        }
    }

    companion object {
        private const val RT_CODE_SUCCESS = "S"
    }

    private data class ClientIdentity(
        val userName: String,
        val mac: String,
    )

    @Serializable
    private data class ChannelListResponse(
        val rtCode: String? = null,
        val reason: String? = null,
        val data: ChannelListData? = null,
    )

    @Serializable
    private data class ChannelListData(
        val channelList: List<ChannelItem> = emptyList(),
    )

    @Serializable
    private data class ChannelItem(
        val keyID: Long = 0,
        val name: String = "",
        val ruAddress: String? = null,
    )

    @Serializable
    private data class BillResponse(
        val rtCode: String? = null,
        val reason: String? = null,
        val data: BillData? = null,
    )

    @Serializable
    private data class BillData(
        val billList: List<BillItem> = emptyList(),
    )

    @Serializable
    private data class BillItem(
        val channelID: Long = 0,
        val name: String? = null,
        val startDate: String? = null,
        val endDate: String? = null,
        /** 回看参数，形如 20260730000000-20260730010000 */
        val args: String? = null,
    )
}
