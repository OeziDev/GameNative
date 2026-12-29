package app.gamenative.utils

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException

/**
 * OeziPlay is a personal build. The GameNative API serves official GameNative builds only
 * (https://gamenative.app/api-terms), so nothing here may call it. Callers already treat a
 * failed request as "no data" and carry on with local defaults.
 */
object OfficialApiGuard : Interceptor {
    private val blockedHosts = setOf("api.gamenative.app", "relay.gamenative.app")

    override fun intercept(chain: Interceptor.Chain): Response {
        val host = chain.request().url.host
        if (host in blockedHosts) throw IOException("$host serves official GameNative builds only")
        return chain.proceed(chain.request())
    }
}
