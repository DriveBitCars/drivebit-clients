package my.drivebit.viewmodels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import my.drivebit.network.services.Car
import my.drivebit.network.services.CarAddress
import my.drivebit.network.services.CarCreateRequest
import my.drivebit.network.services.CarDetailResponse
import my.drivebit.network.services.CarGeneral
import my.drivebit.network.services.CarItem
import my.drivebit.network.services.CarResponse
import my.drivebit.network.services.CarSearchResponse
import my.drivebit.network.services.OwnerBankCardApi
import my.drivebit.network.services.OwnerBankCardDto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private class FakeOwnerBankCardApi : OwnerBankCardApi {
    var current: OwnerBankCardDto? = null
    var history: MutableList<OwnerBankCardDto> = mutableListOf()

    override suspend fun getCurrent(): OwnerBankCardDto? = current

    override suspend fun getHistory(): List<OwnerBankCardDto> = history.toList()

    override suspend fun setCurrent(
        cardNumber: String,
        holderFullName: String,
    ): OwnerBankCardDto {
        current?.let { old ->
            history.add(0, old.copy(isCurrent = false, replacedAt = "2026-01-01T00:00:00Z"))
        }
        val digits = cardNumber.filter { it.isDigit() }
        val saved =
            OwnerBankCardDto(
                id = "card-new",
                cardNumber = digits,
                maskedCardNumber = "**** **** **** ${digits.takeLast(4)}",
                holderFullName = holderFullName,
                isCurrent = true,
                createdAt = "2026-01-02T00:00:00Z",
            )
        current = saved
        history = history.filterNot { it.isCurrent }.toMutableList()
        history.add(0, saved)
        return saved
    }
}

private class FakeCarForBankCard(
    private val cars: List<CarItem>,
) : Car {
    override suspend fun getCar(id: String): CarDetailResponse = throw NotImplementedError()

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
    ): CarSearchResponse = throw NotImplementedError()

    override suspend fun getMyCars(): List<CarItem> = cars

    override suspend fun createCar(request: CarCreateRequest): CarResponse = throw NotImplementedError()

    override suspend fun createOrUpdateCar(
        request: CarCreateRequest,
        carId: String?,
    ): CarResponse = throw NotImplementedError()

    override suspend fun deleteCar(carId: String) = throw NotImplementedError()
}

private fun carItem(id: String = "car-1"): CarItem =
    CarItem(
        id = id,
        year = 2020,
        price = 5000.0,
        general =
            CarGeneral(
                brandName = "Audi",
                modelName = "A4",
                vin = "",
                seats = 5,
                address = CarAddress(geoLat = 0.0, geoLon = 0.0),
            ),
    )

@OptIn(ExperimentalCoroutinesApi::class)
class OwnerBankCardViewModelTest {
    @Test
    fun `load hides section when user has no cars`() =
        runTest(StandardTestDispatcher()) {
            val viewModel =
                OwnerBankCardViewModelImpl(
                    api = FakeOwnerBankCardApi(),
                    carApi = FakeCarForBankCard(emptyList()),
                    coroutineScope = CoroutineScope(SupervisorJob() + coroutineContext),
                )

            viewModel.load()
            advanceUntilIdle()

            assertFalse(viewModel.state.value.visible)
        }

    @Test
    fun `load shows section and current card when owner has cars`() =
        runTest(StandardTestDispatcher()) {
            val api =
                FakeOwnerBankCardApi().apply {
                    current =
                        OwnerBankCardDto(
                            id = "c1",
                            cardNumber = "4111111111111111",
                            maskedCardNumber = "**** **** **** 1111",
                            holderFullName = "Иван Иванов",
                            isCurrent = true,
                            createdAt = "2026-01-01T00:00:00Z",
                        )
                    history.add(current!!)
                }
            val viewModel =
                OwnerBankCardViewModelImpl(
                    api = api,
                    carApi = FakeCarForBankCard(listOf(carItem())),
                    coroutineScope = CoroutineScope(SupervisorJob() + coroutineContext),
                )

            viewModel.load()
            advanceUntilIdle()

            assertTrue(viewModel.state.value.visible)
            assertEquals("Иван Иванов", viewModel.state.value.current?.holderFullName)
            assertFalse(viewModel.state.value.isEditing)
        }

    @Test
    fun `save stores new card as current`() =
        runTest(StandardTestDispatcher()) {
            val viewModel =
                OwnerBankCardViewModelImpl(
                    api = FakeOwnerBankCardApi(),
                    carApi = FakeCarForBankCard(listOf(carItem())),
                    coroutineScope = CoroutineScope(SupervisorJob() + coroutineContext),
                )

            viewModel.load()
            advanceUntilIdle()
            assertTrue(viewModel.state.value.isEditing)

            viewModel.updateCardNumber("4111 1111 1111 1111")
            viewModel.updateHolderFullName("Пётр Петров")
            viewModel.save()
            advanceUntilIdle()

            assertNull(viewModel.state.value.error)
            assertEquals("4111111111111111", viewModel.state.value.current?.cardNumber)
            assertEquals("Пётр Петров", viewModel.state.value.current?.holderFullName)
            assertFalse(viewModel.state.value.isEditing)
        }

    @Test
    fun `updateCardNumber groups digits by four with spaces and caps at 16 digits`() =
        runTest(StandardTestDispatcher()) {
            val viewModel =
                OwnerBankCardViewModelImpl(
                    api = FakeOwnerBankCardApi(),
                    carApi = FakeCarForBankCard(listOf(carItem())),
                    coroutineScope = CoroutineScope(SupervisorJob() + coroutineContext),
                )

            viewModel.updateCardNumber("41111111abcd11111111extra")
            assertEquals("4111 1111 1111 1111", viewModel.state.value.cardNumberInput)

            viewModel.updateCardNumber("2202")
            assertEquals("2202", viewModel.state.value.cardNumberInput)

            viewModel.updateCardNumber("22022002")
            assertEquals("2202 2002", viewModel.state.value.cardNumberInput)
        }
}
