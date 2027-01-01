package dev.felov.aiyou.ui.i18n

import android.content.Context
import android.content.res.Resources
import dev.felov.aiyou.R
import dev.felov.aiyou.core.i18n.localizedResources
import dev.felov.aiyou.domain.model.AiErrorType
import dev.felov.aiyou.domain.model.AiYouException
import dev.felov.aiyou.domain.model.AttachmentLimits
import dev.felov.aiyou.domain.repository.SettingsRepository

/**
 * Переводит структурированные ошибки в текст на языке приложения.
 */
class UiMessageResolver(
    private val baseContext: Context,
    private val settingsRepository: SettingsRepository,
) {
    fun resolve(error: Throwable): String {
        val resources = resources()
        return when (error) {
            is AiYouException -> resolve(error, resources)
            is IllegalArgumentException -> error.message?.takeIf { it.isNotBlank() }
                ?: resources.getString(R.string.error_generic)
            else -> resources.getString(R.string.error_generic)
        }
    }

    fun profileMissing(): String = resources().getString(R.string.error_profile_missing)

    fun emptyResponse(): String = resources().getString(R.string.error_empty_response)

    fun regenerateFailed(): String = resources().getString(R.string.error_regenerate_failed)

    fun editFailed(): String = resources().getString(R.string.error_edit_failed)

    fun retryFailed(): String = resources().getString(R.string.error_retry_failed)

    private fun resources(): Resources =
        localizedResources(baseContext, settingsRepository.settings.value.language)

    private fun resolve(error: AiYouException, resources: Resources): String =
        when (error.type) {
            AiErrorType.PROFILE_MISSING -> resources.getString(R.string.error_profile_missing)
            AiErrorType.BASE_URL_EMPTY -> resources.getString(R.string.error_base_url_empty)
            AiErrorType.BASE_URL_INVALID -> resources.getString(R.string.error_base_url_invalid)
            AiErrorType.MODEL_MISSING -> resources.getString(R.string.error_model_missing)
            AiErrorType.NO_USER_MESSAGE -> resources.getString(R.string.error_no_user_message)
            AiErrorType.EMPTY_RESPONSE -> resources.getString(R.string.error_empty_response)
            AiErrorType.REGENERATE_FAILED -> resources.getString(R.string.error_regenerate_failed)
            AiErrorType.EDIT_FAILED -> resources.getString(R.string.error_edit_failed)
            AiErrorType.HTTP_BAD_REQUEST -> withDetail(
                resources.getString(R.string.error_http_bad_request),
                error.detail,
            )
            AiErrorType.HTTP_UNAUTHORIZED -> resources.getString(R.string.error_http_unauthorized)
            AiErrorType.HTTP_PAYMENT_REQUIRED -> resources.getString(R.string.error_http_payment_required)
            AiErrorType.HTTP_FORBIDDEN -> withDetail(
                resources.getString(R.string.error_http_forbidden),
                error.detail,
            )
            AiErrorType.HTTP_NOT_FOUND -> withDetail(
                resources.getString(R.string.error_http_not_found),
                error.detail,
            )
            AiErrorType.HTTP_TIMEOUT -> resources.getString(R.string.error_http_timeout)
            AiErrorType.HTTP_PAYLOAD_TOO_LARGE -> resources.getString(R.string.error_http_payload_too_large)
            AiErrorType.HTTP_RATE_LIMITED -> resources.getString(R.string.error_http_rate_limited)
            AiErrorType.HTTP_UNPROCESSABLE -> withDetail(
                resources.getString(R.string.error_http_unprocessable),
                error.detail,
            )
            AiErrorType.HTTP_SERVER_ERROR -> resources.getString(
                R.string.error_http_server,
                error.statusCode ?: 0,
            )
            AiErrorType.HTTP_UNKNOWN -> resources.getString(
                R.string.error_http_unknown,
                error.statusCode ?: 0,
            )
            AiErrorType.NETWORK_TIMEOUT -> resources.getString(R.string.error_network_timeout)
            AiErrorType.NETWORK_UNKNOWN_HOST -> resources.getString(R.string.error_network_unknown_host)
            AiErrorType.NETWORK_CONNECT -> resources.getString(R.string.error_network_connect)
            AiErrorType.NETWORK_SSL -> resources.getString(R.string.error_network_ssl)
            AiErrorType.NETWORK_GENERIC -> resources.getString(R.string.error_network_generic)
            AiErrorType.STREAM_CORRUPTED -> resources.getString(R.string.error_stream_corrupted)
            AiErrorType.PROVIDER_ERROR -> withDetail(
                resources.getString(R.string.error_provider),
                error.detail,
            )
            AiErrorType.ATTACHMENT_TOO_MANY -> resources.getString(
                R.string.error_attachment_too_many,
                AttachmentLimits.MAX_FILES_PER_MESSAGE,
            )
            AiErrorType.ATTACHMENT_TOO_LARGE -> resources.getString(
                R.string.error_attachment_too_large,
                error.detail ?: "file",
                (AttachmentLimits.MAX_FILE_BYTES / MEGABYTE).toInt(),
            )
            AiErrorType.ATTACHMENT_TOTAL_TOO_LARGE -> resources.getString(
                R.string.error_attachment_total_too_large,
                (AttachmentLimits.MAX_TOTAL_BYTES / MEGABYTE).toInt(),
            )
            AiErrorType.ATTACHMENT_READ_FAILED -> resources.getString(
                R.string.error_attachment_read_failed,
                error.detail ?: "file",
            )
            AiErrorType.GENERIC -> resources.getString(R.string.error_generic)
        }

    private fun withDetail(base: String, detail: String?): String =
        if (detail.isNullOrBlank()) base else "$base $detail"

    private companion object {
        const val MEGABYTE = 1024L * 1024L
    }
}
