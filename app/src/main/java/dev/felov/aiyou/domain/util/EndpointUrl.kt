package dev.felov.aiyou.domain.util

import java.net.URI

/**
 * Небольшие операции над Base URL без зависимости от Android/OkHttp.
 */
object EndpointUrl {
    fun hostOf(rawUrl: String): String? {
        val host = runCatching { URI(rawUrl.trim()).host }.getOrNull() ?: return null
        val normalized = host.trim().lowercase().removePrefix("[").removeSuffix("]")
        return normalized.takeIf { it.isNotBlank() }
    }

    fun isValidHttpUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }

    /**
     * Нормализованный origin (scheme://host:port) используется как ключ
     * для хранилища API-ключей: ключ одного провайдера не попадёт на чужой хост.
     */
    fun originOf(rawUrl: String): String? {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase()?.removePrefix("[")?.removeSuffix("]") ?: return null
        if (host.isBlank()) return null
        val port = when {
            uri.port > 0 -> uri.port
            scheme == "https" -> 443
            else -> 80
        }
        return "$scheme://$host:$port"
    }

    fun isLocal(rawUrl: String): Boolean {
        val host = hostOf(rawUrl) ?: return false
        if (host == "localhost" || host == "::1" || host == "0.0.0.0") return true
        if (host.endsWith(".localhost") || host.endsWith(".local")) return true
        return isPrivateIpv4(host)
    }

    private fun isPrivateIpv4(host: String): Boolean {
        val parts = host.split('.').map { it.toIntOrNull() ?: return false }
        if (parts.size != 4 || parts.any { it !in 0..255 }) return false
        return when {
            parts[0] == 127 -> true
            parts[0] == 10 -> true
            parts[0] == 192 && parts[1] == 168 -> true
            parts[0] == 172 && parts[1] in 16..31 -> true
            parts[0] == 169 && parts[1] == 254 -> true
            else -> false
        }
    }
}
