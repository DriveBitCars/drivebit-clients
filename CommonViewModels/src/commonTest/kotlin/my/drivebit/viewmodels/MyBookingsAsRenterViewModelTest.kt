package my.drivebit.viewmodels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import my.drivebit.network.services.Booking
import my.drivebit.network.services.BookingDTO
import my.drivebit.network.services.CarAvailability
import my.drivebit.network.services.CarAvailabilityBlock
import my.drivebit.network.services.CheckBookingAvailabilityRequest
import my.drivebit.network.services.CheckBookingAvailabilityResponse
import my.drivebit.network.services.CreateAvailabilityBlockRequest
import my.drivebit.network.services.CreateBookingRequest
import my.drivebit.network.services.GetBookingContractResult
import my.drivebit.network.services.PayBookingResult
import my.drivebit.network.services.Payment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class RenterFakeBooking(
    var renterBookings: List<BookingDTO> = emptyList(),
) : Booking {
    override suspend fun calculate(request: CheckBookingAvailabilityRequest): CheckBookingAvailabilityResponse =
        throw NotImplementedError()

    override suspend fun getMyAsRenter(): List<BookingDTO> = renterBookings

    override suspend fun getMyAsOwner(): List<BookingDTO> = throw NotImplementedError()

    override suspend fun getById(bookingId: String): BookingDTO = throw NotImplementedError()

    override suspend fun createAsRenter(request: CreateBookingRequest): BookingDTO = throw NotImplementedError()

    override suspend fun confirmAsOwner(bookingId: String) = throw NotImplementedError()

    override suspend fun declineAsOwner(bookingId: String) = throw NotImplementedError()

    override suspend fun signContractAsOwner(bookingId: String): BookingDTO = throw NotImplementedError()

    override suspend fun signContractAsRenter(bookingId: String): BookingDTO = throw NotImplementedError()

    override suspend fun getContract(bookingId: String): GetBookingContractResult = throw NotImplementedError()
}

private class RenterFakePayment : Payment {
    override suspend fun registerBookingPayment(
        bookingId: String,
        returnUrl: String,
        failUrl: String,
    ): PayBookingResult = PayBookingResult.Failed("unused")

    override suspend fun registerBookingPrepayment(
        bookingId: String,
        returnUrl: String,
        failUrl: String,
    ): PayBookingResult = PayBookingResult.Failed("unused")

    override suspend fun registerBookingExtensionPayment(
        bookingId: String,
        returnUrl: String,
        failUrl: String,
    ): PayBookingResult = PayBookingResult.Failed("unused")
}

private class RenterFakeCarAvailability(
    var blocks: List<CarAvailabilityBlock> = emptyList(),
    var lastCarId: String? = null,
) : CarAvailability {
    override suspend fun getBlocks(
        carId: String,
        from: String?,
        to: String?,
    ): List<CarAvailabilityBlock> {
        lastCarId = carId
        return blocks
    }

    override suspend fun createBlock(request: CreateAvailabilityBlockRequest): CarAvailabilityBlock =
        throw NotImplementedError()

    override suspend fun deleteBlock(blockId: String) = throw NotImplementedError()
}

private fun renterSampleBooking(
    id: String = "booking-1",
    carId: String = "car-1",
): BookingDTO =
    BookingDTO(
        id = id,
        carId = carId,
        renterId = "renter-1",
        ownerId = "owner-1",
        startAt = "2026-06-07T08:00:00Z",
        endAt = "2026-06-10T12:00:00Z",
        totalAmount = 10.0,
        status = "Active",
        createdAt = "2026-06-07T07:00:00Z",
        canRequestExtension = true,
    )

@OptIn(ExperimentalCoroutinesApi::class)
class MyBookingsAsRenterViewModelTest {
    @Test
    fun `startExtensionDraft loads occupancy excluding current booking and sets disabled dates`() =
        runTest(StandardTestDispatcher()) {
            val booking = renterSampleBooking()
            val fakeBooking = RenterFakeBooking(renterBookings = listOf(booking))
            val fakeAvailability =
                RenterFakeCarAvailability(
                    blocks =
                        listOf(
                            CarAvailabilityBlock(
                                id = booking.id,
                                startAt = booking.startAt,
                                endAt = booking.endAt,
                                blockType = "Booking",
                            ),
                            CarAvailabilityBlock(
                                id = "other-booking",
                                startAt = "2026-06-12T00:00:00Z",
                                endAt = "2026-06-14T00:00:00Z",
                                blockType = "Booking",
                            ),
                        ),
                )
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val viewModel =
                MyBookingsAsRenterViewModelImpl(
                    booking = fakeBooking,
                    payment = RenterFakePayment(),
                    carAvailability = fakeAvailability,
                    coroutineScope = testScope,
                )

            viewModel.loadBookings()
            advanceUntilIdle()
            viewModel.startExtensionDraft(booking.id)
            advanceUntilIdle()

            assertEquals(booking.id, viewModel.extensionDraftBookingId.value)
            assertEquals("car-1", fakeAvailability.lastCarId)
            assertFalse(viewModel.extensionOccupancyLoading.value)
            assertEquals(
                listOf("2026-06-12T00:00:00Z" to "2026-06-14T00:00:00Z"),
                viewModel.extensionOccupancyIntervals.value,
            )
            assertTrue("2026-06-12" in viewModel.extensionDisabledDates.value)
            assertTrue("2026-06-13" in viewModel.extensionDisabledDates.value)
            assertTrue(
                viewModel.extensionOccupancyIntervals.value.none {
                    it.first == booking.startAt && it.second == booking.endAt
                },
            )
        }

    @Test
    fun `cancelExtensionDraft clears occupancy state`() =
        runTest(StandardTestDispatcher()) {
            val booking = renterSampleBooking()
            val fakeBooking = RenterFakeBooking(renterBookings = listOf(booking))
            val fakeAvailability =
                RenterFakeCarAvailability(
                    blocks =
                        listOf(
                            CarAvailabilityBlock(
                                id = "other",
                                startAt = "2026-06-12T00:00:00Z",
                                endAt = "2026-06-13T00:00:00Z",
                            ),
                        ),
                )
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val viewModel =
                MyBookingsAsRenterViewModelImpl(
                    booking = fakeBooking,
                    payment = RenterFakePayment(),
                    carAvailability = fakeAvailability,
                    coroutineScope = testScope,
                )

            viewModel.loadBookings()
            advanceUntilIdle()
            viewModel.startExtensionDraft(booking.id)
            advanceUntilIdle()
            viewModel.updateExtensionNewEndAt("2026-06-11T18:00:00Z")
            viewModel.cancelExtensionDraft()

            assertEquals(null, viewModel.extensionDraftBookingId.value)
            assertEquals("", viewModel.extensionNewEndAt.value)
            assertTrue(viewModel.extensionDisabledDates.value.isEmpty())
            assertTrue(viewModel.extensionOccupancyIntervals.value.isEmpty())
            assertFalse(viewModel.extensionOccupancyLoading.value)
        }
}
