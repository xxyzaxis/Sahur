// shared/src/jvmCommonMain/kotlin/com/sahur/app/platform/Http.jvm.kt
package com.sahur.app.platform

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.ProxyBuilder
import io.ktor.client.engine.okhttp.OkHttp

actual fun httpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp) { config(this) }

actual fun httpClientOverSocks(host: String, port: Int, config: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(OkHttp) {
        engine { proxy = ProxyBuilder.socks(host, port) }
        config(this)
    }
