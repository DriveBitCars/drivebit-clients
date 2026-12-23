package my.drivebit.network.services

import kotlin.test.Test
import kotlin.test.assertEquals

class BookingOwnerPaymentTest {
    @Test
    fun ownerRenterPaymentSummaryLines_unpaidShowsOnlyUnpaidLine() {
        val booking =
            booking(
                status = "Confirmed",
                totalAmountWithDeposit = 12000.0,
            )

        assertEquals(0, booking.renterPaidAmountRub())
        assertEquals(listOf("Не оплачено 12000 руб."), booking.ownerRenterPaymentSummaryLines())
    }

    @Test
    fun ownerRenterPaymentSummaryLines_prepaidShowsPaidAndUnpaidLines() {
        val booking =
            booking(
                status = "PrePaid",
                prepaymentAmount = 3000.0,
                prepaymentPaidAt = "2026-05-28T12:00:00Z",
                totalAmountWithDeposit = 12000.0,
                balanceDueAmount = 9000.0,
            )

        assertEquals(3000, booking.renterPaidAmountRub())
        assertEquals(
            listOf(
                "Арендатор оплатил 3000 руб.",
                "Не оплачено 9000 руб.",
            ),
            booking.ownerRenterPaymentSummaryLines(),
        )
    }

    @Test
    fun ownerRenterPaymentSummaryLines_fullPaymentHidesUnpaidLine() {
        val booking =
            booking(
                status = "ContractSignedByBoth",
                paidAt = "2026-05-28T13:00:00Z",
                prepaymentAmount = 3000.0,
                prepaymentPaidAt = "2026-05-28T12:00:00Z",
                totalAmountWithDeposit = 12000.0,
                balanceDueAmount = 0.0,
            )

        assertEquals(12000, booking.renterPaidAmountRub())
        assertEquals(listOf("Арендатор оплатил 12000 руб."), booking.ownerRenterPaymentSummaryLines())
    }

    @Test
    fun renterPaidAmountRub_fallsBackToPaidStatusesWhenPaidAtMissing() {
        val booking =
            booking(
                status = "Paid",
                totalAmountWithDeposit = 12000.0,
            )

        assertEquals(12000, booking.renterPaidAmountRub())
        assertEquals(listOf("Арендатор оплатил 12000 руб."), booking.ownerRenterPaymentSummaryLines())
    }

    @Test
    fun renterPaidAmountRub_doesNotTreatSignedContractAsPaid() {
        val booking =
            booking(
                status = "ContractSignedByBoth",
                totalAmountWithDeposit = 12000.0,
            )

        assertEquals(0, booking.renterPaidAmountRub())
        assertEquals(listOf("Не оплачено 12000 руб."), booking.ownerRenterPaymentSummaryLines())
    }

    private fun booking(
        status: String,
        paidAt: String? = null,
        prepaymentPaidAt: String? = null,
        prepaymentAmount: Double = 0.0,
        totalAmountWithDeposit: Double = 0.0,
        balanceDueAmount: Double = 0.0,
    ): BookingDTO =
        BookingDTO(
            id = "550e8400-e29b-41d4-a716-446655440000",
            carId = "660e8400-e29b-41d4-a716-446655440001",
            renterId = "770e8400-e29b-41d4-a716-446655440002",
            ownerId = "880e8400-e29b-41d4-a716-446655440003",
            startAt = "2026-05-28T10:00:00Z",
            endAt = "2026-05-30T10:00:00Z",
            totalAmount = 10000.0,
            deposit = 2000.0,
            totalAmountWithDeposit = totalAmountWithDeposit,
            prepaymentAmount = prepaymentAmount,
            balanceDueAmount = balanceDueAmount,
            prepaymentPaidAt = prepaymentPaidAt,
            paidAt = paidAt,
            status = status,
            createdAt = "2026-05-27T10:00:00Z",
        )
}
