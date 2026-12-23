package my.drivebit.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BookingActionRowStyleTest {
    @Test
    fun `booking action buttons wrap onto the next line on narrow screens`() {
        val style = bookingActionRowStyle()
        assertEquals("wrap", style.flexWrap)
        assertTrue(style.wraps)
    }
}
