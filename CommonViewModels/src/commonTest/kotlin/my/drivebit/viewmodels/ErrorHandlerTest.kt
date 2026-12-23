package my.drivebit.viewmodels

import io.ktor.http.HttpStatusCode
import my.drivebit.network.NetworkException
import kotlin.test.Test
import kotlin.test.assertEquals

class ErrorHandlerTest {
    @Test
    fun `humanizeApiError maps AddressNotFound to Russian message`() {
        assertEquals(
            "Адрес не найден. Укажите один город, улицу и дом — без лишних городов в строке.",
            ErrorHandler.humanizeApiError("AddressNotFound"),
        )
    }

    @Test
    fun `extractErrorMessage humanizes NetworkException`() {
        val message =
            ErrorHandler.extractErrorMessage(
                NetworkException(HttpStatusCode.BadRequest, "AddressNotFound"),
            )
        assertEquals(
            "Адрес не найден. Укажите один город, улицу и дом — без лишних городов в строке.",
            message,
        )
    }

    @Test
    fun `extractErrorMessage humanizes missing validated documents message`() {
        val message =
            ErrorHandler.extractErrorMessage(
                NetworkException(
                    HttpStatusCode.OK,
                    "Владелец не может подтвердить бронирование: нет валидированных документов",
                ),
            )
        assertEquals(
            "Подтвердить сделку нельзя: загрузите документы в профиле и дождитесь их проверки.",
            message,
        )
    }

    @Test
    fun `extractErrorMessage passes through unknown api message`() {
        val message =
            ErrorHandler.extractErrorMessage(
                NetworkException(HttpStatusCode.BadRequest, "Сделка уже подтверждена"),
            )
        assertEquals("Сделка уже подтверждена", message)
    }

    @Test
    fun `extractErrorMessage uses session fallback for blank 401`() {
        val message =
            ErrorHandler.extractErrorMessage(
                NetworkException(HttpStatusCode.Unauthorized, ""),
            )
        assertEquals(ErrorHandler.SESSION_EXPIRED_MESSAGE, message)
    }

    @Test
    fun `extractErrorMessage maps Unauthorized text on 401 to session message`() {
        val message =
            ErrorHandler.extractErrorMessage(
                NetworkException(HttpStatusCode.Unauthorized, "Unauthorized"),
            )
        assertEquals(ErrorHandler.SESSION_EXPIRED_MESSAGE, message)
    }

    @Test
    fun `extractErrorMessage uses forbidden fallback for blank 403`() {
        val message =
            ErrorHandler.extractErrorMessage(
                NetworkException(HttpStatusCode.Forbidden, ""),
            )
        assertEquals(ErrorHandler.FORBIDDEN_MESSAGE, message)
    }

    @Test
    fun `extractErrorMessage uses server unavailable for blank 502`() {
        val message =
            ErrorHandler.extractErrorMessage(
                NetworkException(HttpStatusCode.BadGateway, ""),
            )
        assertEquals(ErrorHandler.SERVER_UNAVAILABLE_MESSAGE, message)
    }

    @Test
    fun `isUnauthorized detects only 401`() {
        assertEquals(
            true,
            ErrorHandler.isUnauthorized(NetworkException(HttpStatusCode.Unauthorized, "")),
        )
        assertEquals(
            false,
            ErrorHandler.isUnauthorized(NetworkException(HttpStatusCode.Forbidden, "")),
        )
    }
}
