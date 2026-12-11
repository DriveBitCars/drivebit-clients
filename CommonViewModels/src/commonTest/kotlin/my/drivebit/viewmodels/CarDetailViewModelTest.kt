package my.drivebit.viewmodels

import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import my.drivebit.network.NetworkException
import my.drivebit.network.services.Car
import my.drivebit.network.services.CarAddress
import my.drivebit.network.services.CarAvailability
import my.drivebit.network.services.CarAvailabilityBlock
import my.drivebit.network.services.CarDetailResponse
import my.drivebit.network.services.CarDTOPagedResult
import my.drivebit.network.services.CarGeneral
import my.drivebit.network.services.CarItem
import my.drivebit.network.services.CarPhotoItem
import my.drivebit.network.services.CreateReviewRequest
import my.drivebit.network.services.CreatedReviewDTO
import my.drivebit.network.services.Photo
import my.drivebit.network.services.Review
import my.drivebit.network.services.ReviewListDTO
import my.drivebit.network.services.ReviewListItemDTO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class MockCarServiceForDetail : Car {
    var shouldThrowError = false
    var shouldThrowNetworkException = false
    var errorMessage = "Network error"
    var networkExceptionStatusCode: HttpStatusCode = HttpStatusCode.InternalServerError
    var similarCars: List<CarItem> = emptyList()
    var similarCarsShouldFail = false
    var lastSimilarBookingStart: String? = null
    var lastSimilarBookingEnd: String? = null
    var similarCarsCallCount = 0

    var carResponse: CarDetailResponse =
        CarDetailResponse(
            id = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a",
            hourlyRate = 100.0,
            dailyRate = 332.0,
            general =
                my.drivebit.network.services.CarGeneral(
                    brandName = "Adam",
                    modelName = "Revo",
                    year = 0,
                    licensePlate = "УАААК",
                    vin = "",
                    seats = 0,
                    mileage = 0,
                    description = null,
                    address =
                        CarAddress(
                            geoLat = 47.1968624,
                            geoLon = 39.6330034,
                        ),
                ),
            chassis =
                my.drivebit.network.services.CarChassis(
                    horsePower = 0,
                    engineVolume = 4.0,
                    hasStartStopSystem = false,
                    engineType = "Diesel",
                    engineTypeTranslate = "Дизель",
                    transmissionType = "Automatic",
                    transmissionTranslate = "Автоматическая",
                    driveType = "AllWheel",
                    driveTypeTranslate = "Полный",
                    steeringWheelSide = "Left",
                    steeringWheelSideTranslate = "Слева",
                ),
            body =
                my.drivebit.network.services.CarBody(
                    bodyType = "Crossover",
                    bodyTypeTranslate = "Кроссовер",
                    color = "White",
                    colorTranslate = "Белый",
                    carRoofType = "Hardtop",
                    carRoofTypeTranslate = "Сплошная",
                ),
            brandName = "Adam",
            modelName = "Revo",
            bodyType = "Crossover",
            bodyTypeTranslate = "Кроссовер",
            driveType = "AllWheel",
            driveTypeTranslate = "Полный",
            engineType = "Diesel",
            engineTypeTranslate = "Дизель",
            engineVolume = 4.0,
            productionYear = 0,
            seatsCount = 0,
            licensePlate = "УАААК",
            ValidAddressString = "Ростов-на-Дону, Жлобинский 25",
            photos =
                listOf(
                    CarPhotoItem(
                        id = 11,
                        url =
                            "http://155.212.170.94:9000/publicbct/cars/" +
                                "a575c0b1-3736-475f-a4a8-5a87cfbdb18a/" +
                                "28005139-1f22-497d-84d8-6cba79b978f0_compressed.jpg",
                        uploadDate = "2026-01-04T19:23:58.147478Z",
                        carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a",
                    ),
                    CarPhotoItem(
                        id = 12,
                        url =
                            "http://155.212.170.94:9000/publicbct/cars/" +
                                "a575c0b1-3736-475f-a4a8-5a87cfbdb18a/" +
                                "c876fa26-2a58-4ec2-8b3a-82c84d0fef53_compressed.jpg",
                        uploadDate = "2026-01-04T19:24:26.05663Z",
                        carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a",
                    ),
                    CarPhotoItem(
                        id = 14,
                        url =
                            "http://155.212.170.94:9000/publicbct/cars/" +
                                "a575c0b1-3736-475f-a4a8-5a87cfbdb18a/" +
                                "4c39d7ba-f09f-4514-b80f-662024e56395_compressed.jpg",
                        uploadDate = "2026-01-04T20:07:05.060429Z",
                        carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a",
                    ),
                    CarPhotoItem(
                        id = 16,
                        url =
                            "http://155.212.170.94:9000/publicbct/cars/" +
                                "a575c0b1-3736-475f-a4a8-5a87cfbdb18a/" +
                                "64fe5ca8-6d7a-4a08-8a0a-17f0a0f86511_compressed.jpg",
                        uploadDate = "2026-01-05T18:23:35.866216Z",
                        carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a",
                    ),
                ),
        )

    override suspend fun search(
        cityId: String,
        dateFrom: String?,
        dateTo: String?,
        availableMileagePerDayKmMin: Int?,
        dailyPriceMin: Int?,
        dailyPriceMax: Int?,
        yearMin: Int?,
        yearMax: Int?,
        seatsMin: Int?,
        seatsMax: Int?,
        bodyTypes: List<String>?,
        engineTypes: List<String>?,
        colors: List<String>?,
        brandId: Int?,
        modelId: Int?,
        driveTypes: List<String>?,
        allowedTravelDestinations: List<String>?,
        geoLat: Double?,
        geoLon: Double?,
        radiusKm: Double?,
        page: Int,
        pageSize: Int,
    ) = throw NotImplementedError()

    override suspend fun getMyCars(): List<my.drivebit.network.services.CarItem> = throw NotImplementedError()

    override suspend fun getCar(id: String): CarDetailResponse {
        if (id.isBlank()) {
            throw IllegalArgumentException("Car ID cannot be empty")
        }
        if (shouldThrowNetworkException) {
            throw NetworkException(networkExceptionStatusCode, errorMessage)
        }
        if (shouldThrowError) {
            throw Exception(errorMessage)
        }
        return carResponse.copy(id = id)
    }

    override suspend fun getSimilarCars(
        carId: String,
        page: Int,
        pageSize: Int,
        bookingStart: String?,
        bookingEnd: String?,
        brandId: Int?,
        modelId: Int?,
        yearMin: Int?,
        yearMax: Int?,
    ): CarDTOPagedResult {
        similarCarsCallCount += 1
        lastSimilarBookingStart = bookingStart
        lastSimilarBookingEnd = bookingEnd
        if (similarCarsShouldFail) {
            throw Exception("similar failed")
        }
        return CarDTOPagedResult(
            items = similarCars,
            page = page,
            pageSize = pageSize,
            totalCount = similarCars.size,
            totalPages = if (similarCars.isEmpty()) 0 else 1,
        )
    }

    override suspend fun createCar(
        request: my.drivebit.network.services.CarCreateRequest,
    ): my.drivebit.network.services.CarResponse = throw NotImplementedError()

    override suspend fun createOrUpdateCar(
        request: my.drivebit.network.services.CarCreateRequest,
        carId: String?,
    ): my.drivebit.network.services.CarResponse = throw NotImplementedError()

    override suspend fun deleteCar(carId: String): Unit = throw NotImplementedError()
}

class MockPhotoServiceForDetail : Photo {
    var avatarUrl: String? = "https://example.com/avatar.jpg"

    override suspend fun getAvatar(): my.drivebit.network.services.AvatarResponse =
        my.drivebit.network.services
            .AvatarResponse(url = avatarUrl ?: "")

    override suspend fun getAvatarByUserId(userId: String): my.drivebit.network.services.AvatarResponse? =
        avatarUrl?.let {
            my.drivebit.network.services
                .AvatarResponse(url = it)
        }

    override suspend fun uploadAvatar(
        fileBytes: ByteArray,
        fileName: String,
        contentType: String,
    ): my.drivebit.network.services.AvatarResponse = throw NotImplementedError()

    override suspend fun getCarPhotos(carId: String): List<my.drivebit.network.services.CarPhotoResponse> =
        throw NotImplementedError()

    override suspend fun uploadCarPhotos(
        carId: String,
        fileBytesList: List<ByteArray>,
        fileNames: List<String>,
        contentTypes: List<String>,
    ): List<my.drivebit.network.services.CarPhotoResponse> = throw NotImplementedError()

    override suspend fun deleteCarPhoto(photoId: Int): Unit = throw NotImplementedError()

    override suspend fun reorderCarPhotos(
        carId: String,
        photoIds: List<Int>,
    ): List<my.drivebit.network.services.CarPhotoResponse> = emptyList()
}

class MockCarAvailabilityForDetail : CarAvailability {
    var blocks: List<CarAvailabilityBlock> = emptyList()
    var shouldThrow: Boolean = false

    override suspend fun getBlocks(
        carId: String,
        from: String?,
        to: String?,
    ): List<CarAvailabilityBlock> {
        if (shouldThrow) {
            throw Exception("blocks request failed")
        }
        return blocks
    }

    override suspend fun createBlock(
        request: my.drivebit.network.services.CreateAvailabilityBlockRequest,
    ): CarAvailabilityBlock = throw NotImplementedError()

    override suspend fun deleteBlock(blockId: String): Unit = throw NotImplementedError()
}

class MockReviewForDetail : Review {
    var shouldThrow = false
    var lastRequestedPage: Int? = null
    var response: ReviewListDTO =
        ReviewListDTO(
            reviews = emptyList(),
            totalCount = 0,
            page = 1,
            pageSize = 10,
            totalPages = 0,
        )

    override suspend fun createReview(request: CreateReviewRequest): CreatedReviewDTO = throw NotImplementedError()

    override suspend fun getReviewsByCarId(
        carId: String,
        page: Int,
        pageSize: Int,
        sortBy: String,
        sortOrder: String,
    ): ReviewListDTO {
        if (shouldThrow) {
            throw Exception("reviews failed")
        }
        lastRequestedPage = page
        return response.copy(page = page)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CarDetailViewModelTest {
    @Test
    fun `initial state should be Loading`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability = MockCarAvailabilityForDetail()
            val carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a"
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            val initialState = viewModel.state.value
            assertIs<CarDetailState.Loading>(initialState)
        }

    @Test
    fun `should load car successfully with valid ID`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability = MockCarAvailabilityForDetail()
            val carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a"
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            val successState = state as CarDetailState.Success
            val car = successState.car

            assertEquals(carId, car.id)
            assertEquals("Adam", car.resolvedBrandName())
            assertEquals("Revo", car.resolvedModelName())
            assertEquals(0, car.resolvedProductionYear())
            assertEquals(4, car.photos.size)
            assertEquals(
                "http://155.212.170.94:9000/publicbct/cars/" +
                    "a575c0b1-3736-475f-a4a8-5a87cfbdb18a/" +
                    "28005139-1f22-497d-84d8-6cba79b978f0_compressed.jpg",
                car.photos[0].url,
            )
        }

    @Test
    fun `should load owner info when owner id is present`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val carId = mockCarService.carResponse.id
            val ownerId = "owner-123"
            mockCarService.carResponse =
                mockCarService.carResponse.copy(
                    owner = ownerId,
                    isStsVerified = true,
                    general =
                        mockCarService.carResponse.general.copy(
                            owner = ownerId,
                            ownerName = "Иван Иванов",
                            isOwnerVerified = true,
                        ),
                )
            val mockPhotoService =
                MockPhotoServiceForDetail().apply {
                    avatarUrl = "https://example.com/avatar.jpg"
                }
            val mockCarAvailability = MockCarAvailabilityForDetail()
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            val owner = state.owner
            assertNotNull(owner)
            assertEquals(ownerId, owner.id)
            assertEquals("Иван Иванов", owner.name)
            assertEquals(null, owner.memberSince)
            assertEquals("https://example.com/avatar.jpg", owner.avatarUrl)
            assertEquals(true, owner.isVerified)
            assertEquals(true, state.car.isStsVerified)
        }

    @Test
    fun `should handle empty car ID error`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability = MockCarAvailabilityForDetail()
            val carId = ""
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Error>(state)
            val errorState = state as CarDetailState.Error
            assertEquals("Car ID cannot be empty", errorState.message)
        }

    @Test
    fun `should handle network error`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            mockCarService.shouldThrowNetworkException = true
            mockCarService.networkExceptionStatusCode = HttpStatusCode.NotFound
            mockCarService.errorMessage = "Автомобиль не найден"
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability = MockCarAvailabilityForDetail()
            val carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a"
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Error>(state)
            val errorState = state as CarDetailState.Error
            assertEquals("Автомобиль не найден", errorState.message)
        }

    @Test
    fun `should handle generic error`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            mockCarService.shouldThrowError = true
            mockCarService.errorMessage = "Unexpected error occurred"
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability = MockCarAvailabilityForDetail()
            val carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a"
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Error>(state)
            val errorState = state as CarDetailState.Error
            assertEquals("Unexpected error occurred", errorState.message)
        }

    @Test
    fun `should handle 404 Not Found error`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            mockCarService.shouldThrowNetworkException = true
            mockCarService.networkExceptionStatusCode = HttpStatusCode.NotFound
            mockCarService.errorMessage = "404 Not Found"
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability = MockCarAvailabilityForDetail()
            val carId = "invalid-car-id"
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Error>(state)
            val errorState = state as CarDetailState.Error
            assertEquals("404 Not Found", errorState.message)
        }

    @Test
    fun `should load disabled booking dates from car availability blocks`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability =
                MockCarAvailabilityForDetail().apply {
                    blocks =
                        listOf(
                            CarAvailabilityBlock(
                                startAt = "2026-03-10T10:00:00Z",
                                endAt = "2026-03-12T18:00:00Z",
                            ),
                        )
                }
            val carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a"
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            // 10 и 12 заняты частично — остаются выбираемыми; полностью занят только 11.
            assertEquals(setOf("2026-03-11"), state.disabledBookingDates)
            assertEquals(1, state.bookingOccupancyIntervals.size)
        }

    @Test
    fun `should keep success state when availability blocks request fails`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val mockPhotoService = MockPhotoServiceForDetail()
            val mockCarAvailability =
                MockCarAvailabilityForDetail().apply {
                    shouldThrow = true
                }
            val carId = "a575c0b1-3736-475f-a4a8-5a87cfbdb18a"
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = mockPhotoService,
                    carAvailability = mockCarAvailability,
                    reviewService = MockReviewForDetail(),
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            assertEquals(emptySet(), state.disabledBookingDates)
        }

    @Test
    fun `should load car reviews after car loaded`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val mockReview =
                MockReviewForDetail().apply {
                    response =
                        ReviewListDTO(
                            reviews =
                                listOf(
                                    ReviewListItemDTO(
                                        id = "r1",
                                        authorName = "Анна",
                                        stars = 5,
                                        text = "Отлично",
                                        createdAt = "2026-03-01T12:00:00Z",
                                    ),
                                ),
                            totalCount = 1,
                            page = 1,
                            pageSize = 10,
                            totalPages = 1,
                        )
                }
            val carId = mockCarService.carResponse.id
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = MockPhotoServiceForDetail(),
                    carAvailability = MockCarAvailabilityForDetail(),
                    reviewService = mockReview,
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            assertEquals(1, state.reviews.size)
            assertEquals("Анна", state.reviews[0].authorDisplayName)
            assertEquals(5, state.reviews[0].stars)
            assertEquals(false, state.reviewsLoading)
            assertEquals(null, state.reviewsError)
        }

    @Test
    fun `loadReviewsPage should request given page`() =
        runTest(StandardTestDispatcher()) {
            val testDispatcher = this
            val testScope = CoroutineScope(SupervisorJob() + testDispatcher.coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val mockReview =
                MockReviewForDetail().apply {
                    response =
                        ReviewListDTO(
                            reviews = emptyList(),
                            totalCount = 25,
                            page = 1,
                            pageSize = 10,
                            totalPages = 3,
                        )
                }
            val carId = mockCarService.carResponse.id
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = MockPhotoServiceForDetail(),
                    carAvailability = MockCarAvailabilityForDetail(),
                    reviewService = mockReview,
                    carId = carId,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()
            assertEquals(1, mockReview.lastRequestedPage)

            viewModel.loadReviewsPage(2)
            advanceUntilIdle()

            assertEquals(2, mockReview.lastRequestedPage)
            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            assertEquals(2, state.reviewsPage)
        }

    @Test
    fun `should load similar cars after car detail success`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val mockCarService =
                MockCarServiceForDetail().apply {
                    similarCars =
                        listOf(
                            CarItem(
                                id = "similar-1",
                                general =
                                    CarGeneral(
                                        brandName = "Toyota",
                                        modelName = "Camry",
                                        year = 2020,
                                        seats = 5,
                                        mileage = 10000,
                                        address = CarAddress(),
                                    ),
                            ),
                        )
                }
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = MockPhotoServiceForDetail(),
                    carAvailability = MockCarAvailabilityForDetail(),
                    reviewService = MockReviewForDetail(),
                    carId = mockCarService.carResponse.id,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            assertEquals(1, state.similarCars.size)
            assertEquals("similar-1", state.similarCars[0].id)
            assertEquals(false, state.similarCarsLoading)
        }

    @Test
    fun `similar cars failure should not break car detail`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val mockCarService =
                MockCarServiceForDetail().apply {
                    similarCarsShouldFail = true
                }
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = MockPhotoServiceForDetail(),
                    carAvailability = MockCarAvailabilityForDetail(),
                    reviewService = MockReviewForDetail(),
                    carId = mockCarService.carResponse.id,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            assertTrue(state.similarCars.isEmpty())
            assertEquals(false, state.similarCarsLoading)
        }

    @Test
    fun `loadSimilarCars should pass booking window when both dates set`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val mockCarService = MockCarServiceForDetail()
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = MockPhotoServiceForDetail(),
                    carAvailability = MockCarAvailabilityForDetail(),
                    reviewService = MockReviewForDetail(),
                    carId = mockCarService.carResponse.id,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()

            viewModel.loadSimilarCars(
                bookingStart = "2026-12-20T10:00:00Z",
                bookingEnd = "2026-12-25T10:00:00Z",
            )
            advanceUntilIdle()

            assertEquals("2026-12-20T10:00:00Z", mockCarService.lastSimilarBookingStart)
            assertEquals("2026-12-25T10:00:00Z", mockCarService.lastSimilarBookingEnd)
        }

    @Test
    fun `loadSimilarCars should use cache for same booking window`() =
        runTest(StandardTestDispatcher()) {
            val testScope = CoroutineScope(SupervisorJob() + coroutineContext)
            val mockCarService =
                MockCarServiceForDetail().apply {
                    similarCars =
                        listOf(
                            CarItem(
                                id = "similar-1",
                                general =
                                    CarGeneral(
                                        brandName = "Toyota",
                                        modelName = "Camry",
                                        year = 2020,
                                        seats = 5,
                                        mileage = 10000,
                                        address = CarAddress(),
                                    ),
                            ),
                        )
                }
            val viewModel =
                CarDetailViewModelImpl(
                    carService = mockCarService,
                    photoService = MockPhotoServiceForDetail(),
                    carAvailability = MockCarAvailabilityForDetail(),
                    reviewService = MockReviewForDetail(),
                    carId = mockCarService.carResponse.id,
                    coroutineScope = testScope,
                )

            advanceUntilIdle()
            val afterInit = mockCarService.similarCarsCallCount

            viewModel.loadSimilarCars("2026-12-20T10:00:00Z", "2026-12-25T10:00:00Z")
            advanceUntilIdle()
            viewModel.loadSimilarCars("2026-12-20T10:00:00Z", "2026-12-25T10:00:00Z")
            advanceUntilIdle()

            assertEquals(afterInit + 1, mockCarService.similarCarsCallCount)
            val state = viewModel.state.value
            assertIs<CarDetailState.Success>(state)
            assertEquals(1, state.similarCars.size)
        }
}
