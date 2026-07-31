package top.yogiczy.mytv.utils

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okio.BufferedSource
import okio.ForwardingSource
import okio.buffer
import java.io.File
import java.io.FileOutputStream

object Downloader : Loggable() {
    suspend fun downloadTo(url: String, filePath: String, onProgressCb: ((Int) -> Unit)?) =
        withContext(Dispatchers.IO) {
            log.d("下载文件: $url")
            val interceptor = Interceptor { chain ->
                val originalResponse = chain.proceed(chain.request())
                originalResponse.newBuilder()
                    .body(DownloadResponseBody(originalResponse, onProgressCb)).build()
            }

            val client = OkHttpClient.Builder().addNetworkInterceptor(interceptor).build()
            val request = okhttp3.Request.Builder().url(url).build()

            try {
                with(client.newCall(request).execute()) {
                    if (!isSuccessful) {
                        throw Exception("下载文件失败: $code")
                    }

                    val file = File(filePath)
                    val responseBody = body ?: throw Exception("下载响应为空")
                    FileOutputStream(file).use { fos -> fos.write(responseBody.bytes()) }
                }
            } catch (ex: Exception) {
                log.e("下载文件失败", ex)
                throw Exception("下载文件失败，请检查网络连接", ex)
            }
        }

    private class DownloadResponseBody(
        private val originalResponse: okhttp3.Response,
        private val onProgressCb: ((Int) -> Unit)?,
    ) : okhttp3.ResponseBody() {
        override fun contentLength() = originalResponse.body?.contentLength() ?: -1L

        override fun contentType() = originalResponse.body?.contentType()

        override fun source(): BufferedSource {
            val responseBody = originalResponse.body
                ?: throw IllegalStateException("下载响应为空")

            return object : ForwardingSource(responseBody.source()) {
                var totalBytesRead = 0L

                override fun read(sink: okio.Buffer, byteCount: Long): Long {
                    val bytesRead = super.read(sink, byteCount)
                    totalBytesRead += if (bytesRead != -1L) bytesRead else 0
                    val length = contentLength()
                    val progress = if (length > 0) {
                        (totalBytesRead * 100 / length).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    onProgressCb?.invoke(progress)
                    return bytesRead
                }
            }.buffer()
        }
    }
}
