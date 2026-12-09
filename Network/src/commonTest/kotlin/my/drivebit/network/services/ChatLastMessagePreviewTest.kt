package my.drivebit.network.services

import kotlin.test.Test
import kotlin.test.assertEquals

class ChatLastMessagePreviewTest {
    @Test
    fun `previewText prefers non-blank text`() {
        val message =
            ChatLastMessageDto(
                id = "1",
                text = "Привет",
                createdAt = "2026-12-09T00:00:00Z",
                senderId = "u1",
                isSystemMessage = true,
                systemMessageType = SystemMessageType.BookingActive,
            )
        assertEquals("Привет", message.previewText())
    }

    @Test
    fun `previewText falls back to system type label when text blank`() {
        val message =
            ChatLastMessageDto(
                id = "1",
                text = "   ",
                createdAt = "2026-12-09T00:00:00Z",
                senderId = "u1",
                isSystemMessage = true,
                systemMessageType = SystemMessageType.BookingExtensionRequested,
            )
        assertEquals("Запрос на продление бронирования", message.previewText())
    }

    @Test
    fun `previewText uses generic system label without type`() {
        val message =
            ChatLastMessageDto(
                id = "1",
                text = null,
                createdAt = "2026-12-09T00:00:00Z",
                senderId = "u1",
                isSystemMessage = true,
                systemMessageType = null,
            )
        assertEquals("Системное сообщение", message.previewText())
    }

    @Test
    fun `previewText empty for blank user message`() {
        val message =
            ChatLastMessageDto(
                id = "1",
                text = "",
                createdAt = "2026-12-09T00:00:00Z",
                senderId = "u1",
                isSystemMessage = false,
            )
        assertEquals("", message.previewText())
    }
}
