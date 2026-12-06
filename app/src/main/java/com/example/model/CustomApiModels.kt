package com.example.model

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class CustomApiMode(val titleFa: String, val subtitleFa: String) {
    OFFICIAL_TSETMC(
        titleFa = "TSETMC رسمی (پیش‌فرض)",
        subtitleFa = "اتصال مستقیم به سرورهای رسمی بورس تهران بدون تنظیمات اضافه"
    ),
    TSETMC_PROXY_BASE(
        titleFa = "پروکسی / آینه TSETMC",
        subtitleFa = "جایگزینی آدرس cdn.tsetmc.com با سرور پروکسی یا ورکر شخصی شما"
    ),
    DIRECT_JSON_FEED(
        titleFa = "آدرس مستقیم API (شخصی / عمومی)",
        subtitleFa = "دریافت لیست نمادها از هر لینک REST/JSON شخصی یا سرویس عمومی بازار"
    )
}

enum class CustomApiAuthType(val titleFa: String, val defaultHeaderOrParam: String) {
    NONE("بدون کلید", ""),
    BEARER_TOKEN("Bearer Token", "Authorization"),
    HEADER_KEY("هدر اختصاصی", "X-API-Key"),
    QUERY_PARAM("پارامتر آدرس (Query)", "apikey")
}

data class CustomApiConfig(
    val mode: CustomApiMode = CustomApiMode.OFFICIAL_TSETMC,
    val url: String = "",
    val authType: CustomApiAuthType = CustomApiAuthType.NONE,
    val headerOrParamName: String = "",
    val apiKey: String = "",
    val displayName: String = ""
) {
    val isCustomActive: Boolean
        get() = mode != CustomApiMode.OFFICIAL_TSETMC && CustomApiUrlHelper.isValidHttpUrl(url)
}

sealed interface CustomApiTestState {
    data object Idle : CustomApiTestState
    data object Testing : CustomApiTestState
    data class Success(
        val statusCode: Int,
        val latencyMs: Long,
        val parsedSymbolsCount: Int,
        val sampleSymbols: List<String>,
        val message: String
    ) : CustomApiTestState

    data class Failure(
        val statusCode: Int? = null,
        val latencyMs: Long? = null,
        val message: String
    ) : CustomApiTestState
}

object CustomApiUrlHelper {

    fun normalizeUrl(raw: String): String = raw.trim()

    fun isValidHttpUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        }.getOrDefault(false)
    }

    /**
     * Rewrites a canonical https://cdn.tsetmc.com/<path>?<query> URL onto the user's
     * configured proxy/mirror base URL while preserving any base path prefix and
     * raw query parameters (including bracketed TSETMC parameters).
     */
    fun buildProxyTargetUrl(originalUrl: String, proxyBaseUrl: String): String? {
        if (!isValidHttpUrl(proxyBaseUrl)) return null
        return runCatching {
            val orig = URI(originalUrl.trim())
            val base = URI(proxyBaseUrl.trim())
            val baseScheme = base.scheme?.lowercase() ?: return@runCatching null
            val baseHost = base.host ?: return@runCatching null
            val basePort = if (base.port > 0) ":${base.port}" else ""
            val basePath = base.rawPath.orEmpty().trimEnd('/')
            val origPath = orig.rawPath.orEmpty().let { p ->
                if (p.isEmpty()) "" else if (p.startsWith("/")) p else "/$p"
            }
            val querySuffix = orig.rawQuery?.takeIf { it.isNotEmpty() }?.let { "?$it" } ?: ""
            "$baseScheme://$baseHost$basePort$basePath$origPath$querySuffix"
        }.getOrNull()
    }

    fun appendAuthQueryParam(rawUrl: String, config: CustomApiConfig): String {
        if (config.authType != CustomApiAuthType.QUERY_PARAM) return rawUrl
        val key = config.apiKey.trim()
        if (key.isEmpty()) return rawUrl
        val paramName = config.headerOrParamName.trim().ifBlank { "apikey" }
        val encodedName = URLEncoder.encode(paramName, StandardCharsets.UTF_8.name())
        val encodedVal = URLEncoder.encode(key, StandardCharsets.UTF_8.name())
        val separator = if ('?' in rawUrl) "&" else "?"
        return "$rawUrl$separator$encodedName=$encodedVal"
    }

    fun buildAuthHeader(config: CustomApiConfig): Pair<String, String>? {
        val key = config.apiKey.trim()
        if (key.isEmpty()) return null
        return when (config.authType) {
            CustomApiAuthType.NONE, CustomApiAuthType.QUERY_PARAM -> null
            CustomApiAuthType.BEARER_TOKEN -> {
                val value = if (key.startsWith("Bearer ", ignoreCase = true)) key else "Bearer $key"
                "Authorization" to value
            }
            CustomApiAuthType.HEADER_KEY -> {
                val header = config.headerOrParamName.trim().ifBlank { "X-API-Key" }
                header to key
            }
        }
    }
}
