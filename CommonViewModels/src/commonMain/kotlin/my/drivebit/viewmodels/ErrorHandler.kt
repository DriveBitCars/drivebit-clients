package my.drivebit.viewmodels

import my.drivebit.network.NetworkException

object ErrorHandler {
    const val SESSION_EXPIRED_MESSAGE = "Сессия истекла. Войдите снова"
    const val FORBIDDEN_MESSAGE = "Недостаточно прав для этого действия"
    const val SERVER_UNAVAILABLE_MESSAGE = "Сервер временно недоступен. Попробуйте позже"
    const val REQUEST_FAILED_MESSAGE = "Не удалось выполнить запрос"

    fun humanizeApiError(raw: String?): String? {
        val normalized = raw?.trim()?.trim('"')?.takeIf { it.isNotBlank() } ?: return null
        return when {
            normalized.equals("AddressNotFound", ignoreCase = true) ->
                "Адрес не найден. Укажите один город, улицу и дом — без лишних городов в строке."
            normalized.contains("валидированных документов", ignoreCase = true) ->
                "Подтвердить сделку нельзя: загрузите документы в профиле и дождитесь их проверки."
            else -> normalized
        }
    }

    fun isUnauthorized(exception: Throwable): Boolean {
        val network = exception as? NetworkException ?: return false
        return network.statusCodeValue == 401
    }

    fun fallbackForHttpStatus(statusCode: Int): String =
        when (statusCode) {
            401 -> SESSION_EXPIRED_MESSAGE
            403 -> FORBIDDEN_MESSAGE
            in 500..599 -> SERVER_UNAVAILABLE_MESSAGE
            else -> "$REQUEST_FAILED_MESSAGE ($statusCode)"
        }

    fun extractErrorMessage(
        exception: Throwable,
        defaultNetworkError: String = "Ошибка сети",
        defaultGenericError: String = "Произошла ошибка",
    ): String {
        val humanized = humanizeApiError(exception.message)
        if (humanized != null) {
            // Не маскируем явный 401 даже если сервер прислал короткий текст вроде "Unauthorized"
            if (exception is NetworkException &&
                exception.statusCodeValue == 401 &&
                humanized.equals("Unauthorized", ignoreCase = true)
            ) {
                return SESSION_EXPIRED_MESSAGE
            }
            return humanized
        }
        return when (exception) {
            is NetworkException ->
                fallbackForHttpStatus(exception.statusCodeValue).takeIf {
                    exception.statusCodeValue != 0
                } ?: defaultNetworkError
            else -> defaultGenericError
        }
    }
}
