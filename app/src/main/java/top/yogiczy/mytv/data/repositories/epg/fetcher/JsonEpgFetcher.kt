package top.yogiczy.mytv.data.repositories.epg.fetcher

import okhttp3.Response

class JsonEpgFetcher : EpgFetcher {
    override fun isSupport(url: String): Boolean {
        return url.endsWith(".json") || url.contains("format=json")
    }

    override fun fetch(response: Response): String {
        return response.body!!.string()
    }
}
