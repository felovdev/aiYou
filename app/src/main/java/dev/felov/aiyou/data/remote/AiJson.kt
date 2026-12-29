package dev.felov.aiyou.data.remote

import kotlinx.serialization.json.Json

object AiJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        encodeDefaults = true
    }
}

