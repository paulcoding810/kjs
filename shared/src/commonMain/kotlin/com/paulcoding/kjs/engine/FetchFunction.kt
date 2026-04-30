package com.paulcoding.kjs.engine

import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString

fun HttpClient.fetch(
    url: String,
    params: FetchParams? = null,
): FetchResponse {
    val (method, headers, data) = params ?: FetchParams()
    val isGet = method.uppercase() == "GET"
    val response = runBlocking(Dispatchers.IO) {
        request(url) {
            this.method = HttpMethod(method)
            headers?.forEach { (key, value) ->
                this.headers.append(key, value)
            }
            if (isGet) {
                // Append data as URL query parameters for GET requests
                data?.forEach { (key, value) -> parameter(key, value) }
            } else {
                data?.let { setBody(json.encodeToString(it)) }
            }
        }
    }

    val responseBody = runBlocking(Dispatchers.IO) { response.bodyAsText() }

    return FetchResponse(
        url = url,
        status = response.status.value,
        statusText = response.status.description,
        body = responseBody,
        ok = response.status.value in 200..299
    )
}
