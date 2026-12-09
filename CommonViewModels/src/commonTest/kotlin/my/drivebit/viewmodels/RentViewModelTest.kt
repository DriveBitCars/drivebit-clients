package my.drivebit.viewmodels

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import my.drivebit.network.NetworkException
import my.drivebit.network.services.Booking
import my.drivebit.network.services.BookingCheckoutKind
import my.drivebit.network.services.CheckBookingAvailabilityRequest
import my.drivebit.network.services.CheckBookingAvailabilityResponse
import my.drivebit.network.services.CreateBookingRequest
import my.drivebit.network.services.PayBookingResult
import my.drivebit.network.services.Payment
import my.drivebit.shared.storage.Storage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeStorage(
    var isLoggedIn: Boolean = true,
) : Storage {
    var logoutCalled = false

    override fun isLogined() = isLoggedIn

    override fun saveToken(token: String) {}

    override fun getToken(): String? = null

    override fun saveRefreshToken(token: String) {}

    override fun getRefreshToken(): String? = null

    override fun logout() {
        logoutCalled = true
        isLoggedIn = false
    }

    override fun putString(
        key: String,
        value: String,
    ) {}

    override fun getString(
        key: String,
        defaultValue: String,
    ): String = defaultValue

    override fun contains(key: String): Boolean = false

    override fun remove(key: String) {}
}

private class FakeBooking(
    private val calculateResult: (CheckBookingAvailabilityRequest) -> CheckBookingAvailabilityResponse,
    private val createStatus: String = "Pending",
    private val createError: Exception? = null,
    var myAsRenter: List<my.drivebit.network.services.BookingDTO> = emptyList(),
) : Booking {
    var calculateCalls = mutableListOf<CheckBookingAvailabilityRequest>()
    var createCalls = 0
    val createRequests = mutableListOf<CreateBookingRequest>()

    override suspend fun calculate(request: CheckBookingAvailabilityRequest): CheckBookingAvailabilityResponse {
        calculateCalls.add(request)
        return calculateResult(request)
    }

    override suspend fun getMyAsRenter() = myAsRenter

    override suspend fun getMyAsOwner() = throw NotImplementedError()

    override suspend fun getById(bookingId: String): my.drivebit.network.services.BookingDTO =
        throw NotImplementedError()

    override suspend fun confirmAsOwner(bookingId: String) {}

    override suspend fun declineAsOwner(bookingId: String) {}

    override suspend fun getContract(bookingId: String): my.drivebit.network.services.GetBookingContractResult =
        throw NotImplementedError()

    override suspend fun signContractAsOwner(bookingId: String): my.drivebit.network.services.BookingDTO =
        throw NotImplementedError()

    override suspend fun signContractAsRenter(bookingId: String): my.drivebit.network.services.BookingDTO =
        throw NotImplementedError()

    override suspend fun createAsRenter(
        request: CreateBookingRequest,
    ): my.drivebit.network.services.BookingDTO {
        createCalls += 1
        createRequests.add(request)
        createError?.let { throw it }
        return my.drivebit.network.services.BookingDTO(
            id = "booking-$createCalls",
            carId = request.carId,
            carBrandName = null,
            carModelName = null,
            renterId = "renter-1",
            renterName = null,
            renterPhone = null,
            ownerId = "owner-1",
            ownerName = null,
            ownerPhone = null,
            startAt = request.startAt,
            endAt = request.endAt,
            totalAmount = 0.0,
            status = createStatus,
            statusTranslate = null,
            canPayFullAmount = createStatus.equals("Confirmed", ignoreCase = true),
            createdAt = "2025-02-16T10:00:00Z",
        )
    }
}

private class FakePayment : Payment {
    var registerCalls = 0
    var prepayCalls = 0

    override suspend fun registerBookingPayment(
        bookingId: String,
        returnUrl: String,
        failUrl: String,
    ): PayBookingResult {
        registerCalls++
        return PayBookingResult.Failed("unused in test")
    }

    override suspend fun registerBookingPrepayment(
        bookingId: String,
        returnUrl: String,
        failUrl: String,
    ): PayBookingResult {
        prepayCalls++
        return PayBookingResult.Failed("unused in test")
    }

    override suspend fun registerBookingExtensionPayment(
        bookingId: String,
        returnUrl: String,
        failUrl: String,
    ): PayBookingResult = PayBookingResult.Failed("unused in test")
}

@OptIn(ExperimentalCoroutinesApi::class)
class RentViewModelTest {
    @Test
    fun `onBookClick sets showStartDateError when startDate is null`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 1000.0) },
                )
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertTrue(state.showStartDateError)
            assertFalse(state.showEndDateError)
        }

    @Test
    fun `onBookClick sets showEndDateError when endDate is null`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 1000.0) },
                )
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertFalse(state.showStartDateError)
            assertTrue(state.showEndDateError)
        }

    @Test
    fun `onBookClick sets both errors when both dates are null`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 1000.0) },
                )
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.onBookClick()
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertTrue(state.showStartDateError)
            assertTrue(state.showEndDateError)
        }

    @Test
    fun `onBookClick clears errors when both dates are set`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                )
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            val created = viewModel.state.value as RentState.Book
            assertEquals("booking-1", created.pendingPaymentBookingId)
            assertTrue(created.pendingBookingPaymentUi is PendingBookingPaymentUi.AwaitingOwnerConfirmation)
            assertFalse(created.isCreating)
            assertFalse(created.showStartDateError)
            assertFalse(created.showEndDateError)
            viewModel.requestNavigateToMyBookings()
            assertTrue(viewModel.state.value is RentState.NavigateToMyBookings)
            viewModel.consumeNavigationEvent()
            val state = viewModel.state.value as RentState.Book
            assertFalse(state.showStartDateError)
            assertFalse(state.showEndDateError)
        }

    @Test
    fun `onBookClick sets ReadyToPay when create returns Confirmed`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                    createStatus = "Confirmed",
                )
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            val created = viewModel.state.value as RentState.Book
            assertEquals("booking-1", created.pendingPaymentBookingId)
            assertTrue(created.pendingBookingPaymentUi is PendingBookingPaymentUi.ReadyToPay)
        }

    @Test
    fun `payCreatedBooking does nothing when awaiting owner confirmation`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                )
            val storage = FakeStorage(isLoggedIn = true)
            val payment = FakePayment()
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = payment,
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()
            viewModel.payCreatedBooking(BookingCheckoutKind.FullOrBalance, "https://ok", "https://fail")
            advanceUntilIdle()

            assertEquals(0, payment.registerCalls)
        }

    @Test
    fun `payCreatedBooking calls payment when ReadyToPay`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                    createStatus = "Confirmed",
                )
            val storage = FakeStorage(isLoggedIn = true)
            val payment = FakePayment()
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = payment,
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()
            viewModel.payCreatedBooking(BookingCheckoutKind.FullOrBalance, "https://ok", "https://fail")
            advanceUntilIdle()

            assertEquals(1, payment.registerCalls)
        }

    @Test
    fun `totalAmount and middlePrice are calculated when dates are selected`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 3000.0) },
                )
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-19T10:00:00Z")
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertEquals("3000", state.totalAmount)
            assertEquals("1000", state.middlePrice)
        }

    @Test
    fun `middlePrice is totalAmount when single day rental`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 1500.0) },
                )
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-16T18:00:00Z")
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertEquals("1500", state.totalAmount)
            assertEquals("1500", state.middlePrice)
        }

    @Test
    fun `onBookClick emits NavigateToLogin when not logged in`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                )
            val storage = FakeStorage(isLoggedIn = false)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-123",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.NavigateToLogin
            assertEquals("car-123", state.carId)
        }

    @Test
    fun `onBookClick navigates to login and clears session when create returns 401`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val storage = FakeStorage(isLoggedIn = true)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                    createError = NetworkException(HttpStatusCode.Unauthorized, "Unauthorized"),
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-123",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.NavigateToLogin
            assertEquals("car-123", state.carId)
            assertEquals("2025-02-16T10:00:00Z", state.startDate)
            assertEquals("2025-02-18T10:00:00Z", state.endDate)
            assertTrue(storage.logoutCalled)
            assertFalse(storage.isLoggedIn)
        }

    @Test
    fun `onBookClick navigates to login when create fails with blank message 401`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val storage = FakeStorage(isLoggedIn = true)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                    createError = NetworkException(HttpStatusCode.Unauthorized, ""),
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-123",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            assertTrue(viewModel.state.value is RentState.NavigateToLogin)
            assertTrue(storage.logoutCalled)
            assertFalse(storage.isLoggedIn)
        }

    @Test
    fun `onBookClick shows createError for non-auth booking failures`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val storage = FakeStorage(isLoggedIn = true)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                    createError = NetworkException(HttpStatusCode.BadRequest, "CarAlreadyBookedForSelectedPeriod"),
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-123",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2025-02-16T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2025-02-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertEquals("CarAlreadyBookedForSelectedPeriod", state.createError)
            assertFalse(storage.logoutCalled)
            assertTrue(storage.isLoggedIn)
        }

    @Test
    fun `middlePrice uses pricePerDay from API when present`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(calculateResult = {
                    CheckBookingAvailabilityResponse(
                        isAvailable = true,
                        estimatedPrice = 5400.0,
                        pricePerDay = 2700.0,
                        totalPrice = 5400.0,
                    )
                })
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2026-03-18T22:55:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2026-03-20T18:00:00Z")
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertEquals("5400", state.totalAmount)
            assertEquals("2700", state.middlePrice)
        }

    @Test
    fun `depositAmount is set when estimatedDeposit is non-zero`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(calculateResult = {
                    CheckBookingAvailabilityResponse(
                        isAvailable = true,
                        estimatedPrice = 3000.0,
                        pricePerDay = 1500.0,
                        totalPrice = 3000.0,
                        estimatedDeposit = 10000.0,
                    )
                })
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2026-03-18T10:00:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2026-03-20T10:00:00Z")
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertEquals("10000", state.depositAmount)
        }

    @Test
    fun `depositAmount is empty when estimatedDeposit is zero`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(calculateResult = {
                    CheckBookingAvailabilityResponse(
                        isAvailable = true,
                        estimatedPrice = 5400.0,
                        pricePerDay = 2700.0,
                        totalPrice = 5400.0,
                        estimatedDeposit = 0.0,
                    )
                })
            val storage = FakeStorage(isLoggedIn = true)
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = storage,
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            viewModel.setStartDate("2026-03-18T22:55:00Z")
            advanceUntilIdle()
            viewModel.setEndDate("2026-03-20T18:00:00Z")
            advanceUntilIdle()

            val state = viewModel.state.value as RentState.Book
            assertEquals("", state.depositAmount)
        }

    @Test
    fun `setStartDate with same start does not clear pendingPaymentBookingId after create`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = FakeStorage(isLoggedIn = true),
                    carId = "car-1",
                    coroutineScope = testScope,
                )
            val start = "2025-02-16T10:00:00Z"
            val end = "2025-02-18T10:00:00Z"
            viewModel.setStartDate(start)
            advanceUntilIdle()
            viewModel.setEndDate(end)
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            assertEquals("booking-1", (viewModel.state.value as RentState.Book).pendingPaymentBookingId)

            viewModel.setStartDate(start)
            advanceUntilIdle()

            val after = viewModel.state.value as RentState.Book
            assertEquals("booking-1", after.pendingPaymentBookingId)
            assertTrue(after.pendingBookingPaymentUi is PendingBookingPaymentUi.AwaitingOwnerConfirmation)
        }

    @Test
    fun `refresh clears pending after DeclinedByOwner so same dates can be rebooked`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val start = "2026-12-10T00:00:00Z"
            val end = "2026-12-11T00:00:00Z"
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 4.0) },
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = FakeStorage(isLoggedIn = true),
                    carId = "car-1",
                    coroutineScope = testScope,
                )
            viewModel.setStartDate(start)
            advanceUntilIdle()
            viewModel.setEndDate(end)
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()
            assertEquals("booking-1", (viewModel.state.value as RentState.Book).pendingPaymentBookingId)

            booking.myAsRenter =
                listOf(
                    my.drivebit.network.services.BookingDTO(
                        id = "booking-1",
                        carId = "car-1",
                        renterId = "renter-1",
                        ownerId = "owner-1",
                        startAt = start,
                        endAt = end,
                        totalAmount = 4.0,
                        status = "DeclinedByOwner",
                        statusTranslate = "Отменено владельцем",
                        createdAt = "2026-12-09T10:00:00Z",
                    ),
                )
            viewModel.refreshPendingBookingForCurrentSelection()
            advanceUntilIdle()

            val afterDecline = viewModel.state.value as RentState.Book
            assertNull(afterDecline.pendingPaymentBookingId)
            assertNull(afterDecline.pendingBookingPaymentUi)

            viewModel.onBookClick()
            advanceUntilIdle()
            assertEquals("booking-2", (viewModel.state.value as RentState.Book).pendingPaymentBookingId)
            assertEquals(2, booking.createCalls)
        }

    @Test
    fun `refresh clears stale pending when cancelled booking is absent from list`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val start = "2026-12-10T00:00:00Z"
            val end = "2026-12-11T00:00:00Z"
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 4.0) },
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = FakeStorage(isLoggedIn = true),
                    carId = "car-1",
                    coroutineScope = testScope,
                )
            viewModel.setStartDate(start)
            advanceUntilIdle()
            viewModel.setEndDate(end)
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()
            assertNotNull((viewModel.state.value as RentState.Book).pendingPaymentBookingId)

            booking.myAsRenter = emptyList()
            viewModel.refreshPendingBookingForCurrentSelection()
            advanceUntilIdle()

            val after = viewModel.state.value as RentState.Book
            assertNull(after.pendingPaymentBookingId)
            assertNull(after.pendingBookingPaymentUi)
        }

    @Test
    fun `setInitialDates with same range does not clear pendingPaymentBookingId after create`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = FakeStorage(isLoggedIn = true),
                    carId = "car-1",
                    coroutineScope = testScope,
                )
            val start = "2025-02-16T10:00:00Z"
            val end = "2025-02-18T10:00:00Z"
            viewModel.setInitialDates(start, end)
            advanceUntilIdle()
            viewModel.onBookClick()
            advanceUntilIdle()

            assertEquals("booking-1", (viewModel.state.value as RentState.Book).pendingPaymentBookingId)

            viewModel.setInitialDates(start, end)
            advanceUntilIdle()

            assertEquals("booking-1", (viewModel.state.value as RentState.Book).pendingPaymentBookingId)
        }

    @Test
    fun `tryConsumeAutoBookAfterLogin returns true only once`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val viewModel =
                RentViewModelImpl(
                    booking =
                        FakeBooking(
                            calculateResult = {
                                CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0)
                            },
                        ),
                    payment = FakePayment(),
                    storage = FakeStorage(isLoggedIn = true),
                    carId = "car-1",
                    coroutineScope = testScope,
                )

            assertTrue(viewModel.tryConsumeAutoBookAfterLogin())
            assertFalse(viewModel.tryConsumeAutoBookAfterLogin())
            assertFalse(viewModel.tryConsumeAutoBookAfterLogin())
        }

    @Test
    fun `autoBook after login creates booking once with selected dates and pending payment`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = FakeStorage(isLoggedIn = true),
                    carId = "car-otp-return",
                    coroutineScope = testScope,
                )
            val start = "2026-08-01T12:00:00Z"
            val end = "2026-08-03T12:00:00.000Z"
            viewModel.setInitialDates(start, end)
            advanceUntilIdle()

            assertTrue(viewModel.tryConsumeAutoBookAfterLogin())
            viewModel.onBookClick()
            advanceUntilIdle()

            assertEquals(1, booking.createCalls)
            val request = booking.createRequests.single()
            assertEquals("car-otp-return", request.carId)
            assertEquals(start, request.startAt)
            assertEquals(end, request.endAt)

            val book = viewModel.state.value as RentState.Book
            assertEquals("booking-1", book.pendingPaymentBookingId)
            assertNotNull(book.pendingBookingPaymentUi)
            assertNull(book.createError)
            assertFalse(book.isCreating)
            assertFalse(book.showStartDateError)
            assertFalse(book.showEndDateError)

            assertFalse(viewModel.tryConsumeAutoBookAfterLogin())
            viewModel.onBookClick()
            advanceUntilIdle()
            assertEquals(1, booking.createCalls)
        }

    @Test
    fun `second auto book click is ignored while first create is in flight`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val booking =
                FakeBooking(
                    calculateResult = { CheckBookingAvailabilityResponse(isAvailable = true, estimatedPrice = 2000.0) },
                )
            val viewModel =
                RentViewModelImpl(
                    booking = booking,
                    payment = FakePayment(),
                    storage = FakeStorage(isLoggedIn = true),
                    carId = "car-1",
                    coroutineScope = testScope,
                )
            viewModel.setInitialDates("2025-02-16T10:00:00Z", "2025-02-18T10:00:00Z")
            advanceUntilIdle()

            assertTrue(viewModel.tryConsumeAutoBookAfterLogin())
            viewModel.onBookClick()
            assertFalse(viewModel.tryConsumeAutoBookAfterLogin())
            viewModel.onBookClick()
            advanceUntilIdle()

            assertEquals(1, booking.createCalls)
            assertEquals("booking-1", (viewModel.state.value as RentState.Book).pendingPaymentBookingId)
        }
}
