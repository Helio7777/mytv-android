package top.yogiczy.mytv.data.repositories.iptv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import top.yogiczy.mytv.AppGlobal
import top.yogiczy.mytv.R
import top.yogiczy.mytv.data.entities.Iptv
import top.yogiczy.mytv.data.entities.IptvGroup
import top.yogiczy.mytv.data.entities.IptvGroupList
import top.yogiczy.mytv.data.entities.IptvList
import top.yogiczy.mytv.data.repositories.FileCacheRepository
import top.yogiczy.mytv.data.repositories.iptv.parser.IptvParser
import top.yogiczy.mytv.data.utils.Constants
import top.yogiczy.mytv.utils.Logger

/**
 * 直播源获取
 */
class IptvRepository : FileCacheRepository("iptv.txt") {
    private val log = Logger.create(javaClass.simpleName)

    /**
     * 读取内置直播源（从 IPTV.V4.1.8Z-92.apk 的 assets/channelData.json 提取）
     *
     * 直接读 raw 资源，不走网络也不落缓存：内置源随 apk 一起发布，既不需要等本地
     * http 服务起来，也不会因为缓存过期而去连任何服务器。
     */
    private suspend fun readBuiltInSource() = withContext(Dispatchers.IO) {
        log.d("读取内置直播源")

        AppGlobal.resources.openRawResource(R.raw.live).bufferedReader().use { it.readText() }
    }

    /**
     * 获取远程直播源数据
     */
    private suspend fun fetchSource(sourceUrl: String) = withContext(Dispatchers.IO) {
        log.d("获取远程直播源: $sourceUrl")

        val client = OkHttpClient()
        val request = Request.Builder().url(sourceUrl).build()

        try {
            with(client.newCall(request).execute()) {
                if (!isSuccessful) {
                    throw Exception("获取远程直播源失败: $code")
                }

                return@with body?.string() ?: throw Exception("直播源响应为空")
            }
        } catch (ex: Exception) {
            log.e("获取远程直播源失败", ex)
            throw Exception("获取远程直播源失败，请检查网络连接", ex)
        }
    }

    /**
     * 简化规则
     */
    private fun simplifyTest(group: IptvGroup, iptv: Iptv): Boolean {
        return iptv.name.lowercase().startsWith("cctv") || iptv.name.endsWith("卫视")
    }

    /**
     * 获取直播源分组列表
     */
    suspend fun getIptvGroupList(
        sourceUrl: String,
        cacheTime: Long,
        simplify: Boolean = false,
    ): IptvGroupList {
        try {
            val sourceData = if (sourceUrl == Constants.IPTV_SOURCE_URL) {
                readBuiltInSource()
            } else {
                getOrRefresh(cacheTime) { fetchSource(sourceUrl) }
            }

            val parser = IptvParser.instances.first { it.isSupport(sourceUrl, sourceData) }
            val parsedGroupList = parser.parse(sourceData)
            val groupList = IptvGroupList(
                parsedGroupList.map { group ->
                    group.copy(
                        iptvList = IptvList(
                            group.iptvList.map { iptv ->
                                iptv.copy(
                                    urlList = iptv.urlList
                                        .map { it.trim() }
                                        .filter { it.isNotBlank() }
                                )
                            }.filter { iptv -> iptv.urlList.isNotEmpty() }
                        )
                    )
                }.filter { it.iptvList.isNotEmpty() }
            )

            if (groupList.flatMap { it.iptvList }.isEmpty()) {
                throw Exception("直播源中没有可用频道")
            }

            log.i("解析直播源完成：${groupList.size}个分组，${groupList.flatMap { it.iptvList }.size}个频道")

            if (simplify) {
                val simplifiedGroupList = IptvGroupList(groupList.map { group ->
                    IptvGroup(
                        name = group.name, iptvList = IptvList(group.iptvList.filter { iptv ->
                            simplifyTest(group, iptv)
                        })
                    )
                }.filter { it.iptvList.isNotEmpty() })

                if (simplifiedGroupList.flatMap { it.iptvList }.isEmpty()) {
                    throw Exception("精简后的直播源中没有可用频道")
                }
                return simplifiedGroupList
            }

            return groupList
        } catch (ex: Exception) {
            // A cached HTML/error response must not block playback for the full cache period.
            if (sourceUrl != Constants.IPTV_SOURCE_URL) clearCache()
            log.e("获取直播源失败", ex)
            throw Exception(ex)
        }
    }
}
