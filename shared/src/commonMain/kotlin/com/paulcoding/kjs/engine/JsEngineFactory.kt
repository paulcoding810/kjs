package com.paulcoding.kjs.engine

import io.ktor.client.HttpClient

expect fun createJsEngine(): JsEngine
expect fun createJsEngine(ktorClient: HttpClient): JsEngine
