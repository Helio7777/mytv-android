package top.yogiczy.mytv

import android.app.Application
import android.provider.Settings
import top.yogiczy.mytv.ui.utils.SP

class MyTVApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        UnsafeTrustManager.enableUnsafeTrustManager()
        AppGlobal.deviceId =
            Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        AppGlobal.cacheDir = applicationContext.cacheDir
        AppGlobal.resources = applicationContext.resources
        SP.init(applicationContext)
    }
}
