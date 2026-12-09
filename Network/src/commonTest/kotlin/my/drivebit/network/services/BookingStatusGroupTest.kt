package my.drivebit.network.services

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BookingStatusGroupTest {
    @Test
    fun `maps pending and legacy awaiting to New`() {
        assertEquals(BookingStatusGroup.New, bookingStatusGroup("Pending"))
        assertEquals(BookingStatusGroup.New, bookingStatusGroup("AwaitingOwnerConfirmation"))
    }

    @Test
    fun `maps in-progress statuses to Active`() {
        listOf(
            "Confirmed",
            "PrePaid",
            "Paid",
            "ContractSignedByOwner",
            "ContractSignedByRenter",
            "ContractSignedByBoth",
            "Active",
        ).forEach { status ->
            assertEquals(BookingStatusGroup.Active, bookingStatusGroup(status), status)
        }
    }

    @Test
    fun `maps completed to Completed`() {
        assertEquals(BookingStatusGroup.Completed, bookingStatusGroup("Completed"))
    }

    @Test
    fun `maps cancelled-like statuses to Cancelled`() {
        listOf(
            "DeclinedByRenter",
            "DeclinedByOwner",
            "Expired",
            "PaymentExpired",
            "Refunded",
            "Cancelled",
            "Canceled",
        ).forEach { status ->
            assertEquals(BookingStatusGroup.Cancelled, bookingStatusGroup(status), status)
        }
    }

    @Test
    fun `cancelled-like and completed bookings are terminal for renter rebook`() {
        listOf(
            "DeclinedByRenter",
            "DeclinedByOwner",
            "Expired",
            "PaymentExpired",
            "Refunded",
            "Cancelled",
            "Canceled",
            "Completed",
        ).forEach { status ->
            assertTrue(booking("x", status).isTerminalRenterBooking(), status)
        }
        assertFalse(booking("y", "Pending").isTerminalRenterBooking())
        assertFalse(booking("y", "Confirmed").isTerminalRenterBooking())
    }

    @Test
    fun `filter keeps only selected group`() {
        val bookings =
            listOf(
                booking("1", "Pending"),
                booking("2", "Active"),
                booking("3", "Completed"),
                booking("4", "DeclinedByOwner"),
            )
        val active = bookings.filterByStatusGroup(BookingStatusGroup.Active)
        assertEquals(listOf("2"), active.map { it.id })
        assertTrue(bookings.filterByStatusGroup(null).size == 4)
    }

    private fun booking(
        id: String,
        status: String,
    ) = BookingDTO(
        id = id,
        carId = "c",
        renterId = "r",
        ownerId = "o",
        startAt = "2026-01-01T00:00:00Z",
        endAt = "2026-01-02T00:00:00Z",
        totalAmount = 0.0,
        status = status,
        createdAt = "2026-01-01T00:00:00Z",
    )
}
