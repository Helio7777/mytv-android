package top.yogiczy.mytv

import android.content.res.Resources
import java.io.File

/**
 * 应用全局变量
 */
object AppGlobal {
    /**
     * 缓存目录
     */
    lateinit var cacheDir: File

    /**
     * 应用资源，用于读取内置直播源
     */
    lateinit var resources: Resources
}