package com.paulcoding.kjs.engine

import com.fleeksoft.ksoup.Ksoup
import kotlinx.serialization.Serializable

@Serializable
data class FetchParams(
    val method: String = "GET",
    val headers: Map<String, String>? = null,
    val data: Map<String, String>? = null,
)

class FetchResponse(
    val url: String,
    val status: Int,
    val statusText: String,
    val body: String,
    val ok: Boolean,
) {
    fun html() = Ksoup.parse(body, url)
    fun text() = body
}

