package com.noah060315.oneuimusic.data

import android.util.Log
import com.metrolist.innertubex.InnerTubeLogger
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.innertubex.extraction.potoken.WebViewPoTokenService
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Runs BotGuard attestation in the isolated `:potoken` process with a dedicated OkHttp
 * connection pool and timeouts tuned for YouTube's desktop watch page and interpreter fetch.
 */
class OneUiPoTokenService : WebViewPoTokenService() {

    override val logger: InnerTubeLogger = InnerTubeLogger { event ->
        when (event.level) {
            InnerTubeLogLevel.WARN -> Log.w("InnerTubeX/${event.tag}", event.message)
            InnerTubeLogLevel.ERROR -> Log.e("InnerTubeX/${event.tag}", event.message)
            else -> Unit
        }
    }

    override fun createHttpClient(): HttpClient {
        val okHttpClient = OkHttpClient.Builder()
            .dns(Ipv4PreferredDns())
            .connectionPool(ConnectionPool(5, 5, TimeUnit.MINUTES))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return HttpClient(OkHttp) {
            expectSuccess = false
            engine {
                preconfigured = okHttpClient
            }
            install(HttpTimeout) {
                requestTimeoutMillis = 25_000L
                connectTimeoutMillis = 15_000L
                socketTimeoutMillis = 25_000L
            }
        }
    }
}
