package com.paulcoding.kjs.engine

import kotlinx.serialization.json.Json

val json: Json = Json {
    isLenient = true
    ignoreUnknownKeys = true
}