package top.yogiczy.mytv

import android.content.res.Resources
import java.io.File

/**
 * 应用全局变量
 */
object AppGlobal {
    /**
     * 设备本地标识，仅用于在本机派生匿名的服务请求标识
     */
    var deviceId: String = ""

    /**
     * 缓存目录
     */
    lateinit var cacheDir: File

    /**
     * 应用资源，用于读取内置直播源
     */
    lateinit var resources: Resources
}
