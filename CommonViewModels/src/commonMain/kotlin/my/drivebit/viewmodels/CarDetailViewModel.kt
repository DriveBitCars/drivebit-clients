package my.drivebit.viewmodels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.drivebit.network.services.Car
import my.drivebit.network.services.CarAvailability
import my.drivebit.network.services.CarDetailResponse
import my.drivebit.network.services.CarItem
import my.drivebit.network.services.Photo
import my.drivebit.network.services.Review
import my.drivebit.network.services.ReviewListItemDTO
import my.drivebit.utils.parseFullyOccupiedDisabledDatesFromIsoIntervals
import kotlin.runCatching

data class CarReviewUi(
    val id: String,
    val authorDisplayName: String,
    val stars: Int,
    val text: String?,
    val createdAtDisplay: String?,
)

sealed interface CarDetailState {
    data object Loading : CarDetailState

    data class Success(
        val car: CarDetailResponse,
        val owner: CarOwnerUi? = null,
        val disabledBookingDates: Set<String> = emptySet(),
        /** ISO start/end интервалы занятости (брони + блоки) для фильтра часов. */
        val bookingOccupancyIntervals: List<Pair<String, String>> = emptyList(),
        val reviews: List<CarReviewUi> = emptyList(),
        val reviewsPage: Int = 1,
        val reviewsTotalPages: Int = 0,
        val reviewsTotalCount: Int = 0,
        val reviewsLoading: Boolean = false,
        val reviewsError: String? = null,
        val similarCars: List<CarItem> = emptyList(),
        val similarCarsLoading: Boolean = false,
        val similarCarsLoadingMore: Boolean = false,
        val similarCarsPage: Int = 0,
        val similarCarsTotalPages: Int = 0,
        val similarCarsHasMore: Boolean = false,
    ) : CarDetailState

    data class Error(
        val message: String,
    ) : CarDetailState
}

data class CarOwnerUi(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val memberSince: String?,
    val isVerified: Boolean = false,
)

interface CarDetailViewModel {
    val state: StateFlow<CarDetailState>

    fun loadReviewsPage(page: Int)

    fun loadSimilarCars(
        bookingStart: String? = null,
        bookingEnd: String? = null,
    )

    fun loadMoreSimilarCars()
}

private const val CAR_DETAIL_REVIEWS_PAGE_SIZE = 10
private const val CAR_DETAIL_SIMILAR_PAGE_SIZE = 9
private const val SIMILAR_CACHE_NO_DATES = "none"

private data class SimilarCarsCacheEntry(
    val cars: List<CarItem>,
    val page: Int,
    val totalPages: Int,
)

class CarDetailViewModelImpl(
    private val carService: Car,
    private val photoService: Photo,
    private val carAvailability: CarAvailability,
    private val reviewService: Review,
    private val carId: String,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : CarDetailViewModel {
    private val viewModelScope = coroutineScope

    private val _state = MutableStateFlow<CarDetailState>(CarDetailState.Loading)
    private val similarCarsCache = mutableMapOf<String, SimilarCarsCacheEntry>()
    private var similarCarsJob: Job? = null
    private var similarBookingStart: String? = null
    private var similarBookingEnd: String? = null
    private var similarCacheKey: String = SIMILAR_CACHE_NO_DATES

    override val state: StateFlow<CarDetailState>
        get() = _state.asStateFlow()

    init {
        viewModelScope.launch {
            _state.update { CarDetailState.Loading }
            runCatching {
                carService.getCar(carId)
            }.onSuccess { car ->
                _state.update {
                    CarDetailState.Success(
                        car = car,
                        reviewsLoading = true,
                        similarCarsLoading = true,
                    )
                }
                loadOwner(
                    ownerId = car.general.owner,
                    ownerName = car.general.ownerName,
                    isVerified = car.general.isOwnerVerified,
                )
                loadBookingBlocks()
                loadReviewsPage(1)
                loadSimilarCars()
            }.onFailure { e ->
                val errorMessage =
                    ErrorHandler.extractErrorMessage(
                        exception = e,
                        defaultNetworkError = "Ошибка сети",
                        defaultGenericError = "Не удалось загрузить информацию об автомобиле",
                    )
                _state.update { CarDetailState.Error(errorMessage) }
            }
        }
    }

    override fun loadSimilarCars(
        bookingStart: String?,
        bookingEnd: String?,
    ) {
        if (carId.isBlank()) {
            return
        }
        val start = bookingStart?.takeIf { it.isNotBlank() }
        val end = bookingEnd?.takeIf { it.isNotBlank() }
        val hasWindow = start != null && end != null
        val cacheKey =
            if (hasWindow) {
                "$start|$end"
            } else {
                SIMILAR_CACHE_NO_DATES
            }

        similarBookingStart = if (hasWindow) start else null
        similarBookingEnd = if (hasWindow) end else null
        similarCacheKey = cacheKey

        similarCarsCache[cacheKey]?.let { cached ->
            _state.update { current ->
                if (current is CarDetailState.Success) {
                    current.copy(
                        similarCars = cached.cars,
                        similarCarsLoading = false,
                        similarCarsLoadingMore = false,
                        similarCarsPage = cached.page,
                        similarCarsTotalPages = cached.totalPages,
                        similarCarsHasMore = cached.page < cached.totalPages,
                    )
                } else {
                    current
                }
            }
            return
        }

        similarCarsJob?.cancel()
        similarCarsJob =
            viewModelScope.launch {
                _state.update { current ->
                    if (current is CarDetailState.Success) {
                        current.copy(
                            similarCarsLoading = true,
                            similarCarsLoadingMore = false,
                            similarCars = emptyList(),
                            similarCarsPage = 0,
                            similarCarsTotalPages = 0,
                            similarCarsHasMore = false,
                        )
                    } else {
                        current
                    }
                }
                val paged =
                    runCatching {
                        carService.getSimilarCars(
                            carId = carId,
                            page = 1,
                            pageSize = CAR_DETAIL_SIMILAR_PAGE_SIZE,
                            bookingStart = similarBookingStart,
                            bookingEnd = similarBookingEnd,
                        )
                    }.getOrNull()
                val cars = paged?.items.orEmpty()
                val page = paged?.page ?: 1
                val totalPages = paged?.totalPages ?: 0
                similarCarsCache[cacheKey] =
                    SimilarCarsCacheEntry(
                        cars = cars,
                        page = page,
                        totalPages = totalPages,
                    )
                _state.update { current ->
                    if (current is CarDetailState.Success) {
                        current.copy(
                            similarCars = cars,
                            similarCarsLoading = false,
                            similarCarsLoadingMore = false,
                            similarCarsPage = page,
                            similarCarsTotalPages = totalPages,
                            similarCarsHasMore = page < totalPages,
                        )
                    } else {
                        current
                    }
                }
            }
    }

    override fun loadMoreSimilarCars() {
        if (carId.isBlank()) {
            return
        }
        val current = _state.value as? CarDetailState.Success ?: return
        if (current.similarCarsLoading || current.similarCarsLoadingMore || !current.similarCarsHasMore) {
            return
        }
        val nextPage = current.similarCarsPage + 1
        similarCarsJob?.cancel()
        similarCarsJob =
            viewModelScope.launch {
                _state.update { state ->
                    if (state is CarDetailState.Success) {
                        state.copy(similarCarsLoadingMore = true)
                    } else {
                        state
                    }
                }
                val paged =
                    runCatching {
                        carService.getSimilarCars(
                            carId = carId,
                            page = nextPage,
                            pageSize = CAR_DETAIL_SIMILAR_PAGE_SIZE,
                            bookingStart = similarBookingStart,
                            bookingEnd = similarBookingEnd,
                        )
                    }.getOrNull()
                val newItems = paged?.items.orEmpty()
                val page = paged?.page ?: current.similarCarsPage
                val totalPages = paged?.totalPages ?: current.similarCarsTotalPages
                _state.update { state ->
                    if (state is CarDetailState.Success) {
                        val merged = state.similarCars + newItems
                        similarCarsCache[similarCacheKey] =
                            SimilarCarsCacheEntry(
                                cars = merged,
                                page = page,
                                totalPages = totalPages,
                            )
                        state.copy(
                            similarCars = merged,
                            similarCarsLoadingMore = false,
                            similarCarsPage = page,
                            similarCarsTotalPages = totalPages,
                            similarCarsHasMore = page < totalPages,
                        )
                    } else {
                        state
                    }
                }
            }
    }

    private fun loadBookingBlocks() {
        if (carId.isBlank()) {
            return
        }
        viewModelScope.launch {
            val blocks =
                runCatching { carAvailability.getBlocks(carId) }
                    .getOrDefault(emptyList())
            val intervals = blocks.map { it.startAt to it.endAt }
            val disabled = parseFullyOccupiedDisabledDatesFromIsoIntervals(intervals)
            _state.update { current ->
                if (current is CarDetailState.Success) {
                    current.copy(
                        disabledBookingDates = disabled,
                        bookingOccupancyIntervals = intervals,
                    )
                } else {
                    current
                }
            }
        }
    }

    private fun loadOwner(
        ownerId: String?,
        ownerName: String?,
        isVerified: Boolean,
    ) {
        if (ownerId.isNullOrBlank()) {
            return
        }

        viewModelScope.launch {
            val owner =
                runCatching {
                    val avatarFromService = photoService.getAvatarByUserId(ownerId)?.url

                    CarOwnerUi(
                        id = ownerId,
                        name = buildOwnerName(ownerName),
                        avatarUrl = avatarFromService,
                        memberSince = null,
                        isVerified = isVerified,
                    )
                }.getOrElse {
                    CarOwnerUi(
                        id = ownerId,
                        name = buildOwnerName(ownerName),
                        avatarUrl = null,
                        memberSince = null,
                        isVerified = isVerified,
                    )
                }

            _state.update { current ->
                if (current is CarDetailState.Success) {
                    current.copy(owner = owner)
                } else {
                    current
                }
            }
        }
    }

    private fun buildOwnerName(ownerName: String?): String = ownerName?.takeIf { it.isNotBlank() } ?: "Владелец"

    override fun loadReviewsPage(page: Int) {
        if (carId.isBlank()) {
            return
        }
        val safePage = page.coerceAtLeast(1)
        viewModelScope.launch {
            _state.update { current ->
                if (current is CarDetailState.Success) {
                    current.copy(
                        reviewsLoading = true,
                        reviewsError = null,
                    )
                } else {
                    current
                }
            }
            runCatching {
                reviewService.getReviewsByCarId(
                    carId = carId,
                    page = safePage,
                    pageSize = CAR_DETAIL_REVIEWS_PAGE_SIZE,
                )
            }.onSuccess { dto ->
                _state.update { current ->
                    if (current is CarDetailState.Success) {
                        current.copy(
                            reviews = dto.reviews.map { mapReviewUi(it) },
                            reviewsPage = dto.page,
                            reviewsTotalPages = dto.totalPages,
                            reviewsTotalCount = dto.totalCount,
                            reviewsLoading = false,
                            reviewsError = null,
                        )
                    } else {
                        current
                    }
                }
            }.onFailure { e ->
                val message =
                    ErrorHandler.extractErrorMessage(
                        exception = e,
                        defaultNetworkError = "Ошибка сети",
                        defaultGenericError = "Не удалось загрузить отзывы",
                    )
                _state.update { current ->
                    if (current is CarDetailState.Success) {
                        current.copy(
                            reviewsLoading = false,
                            reviewsError = message,
                        )
                    } else {
                        current
                    }
                }
            }
        }
    }

    private fun mapReviewUi(dto: ReviewListItemDTO): CarReviewUi =
        CarReviewUi(
            id = dto.id,
            authorDisplayName = dto.authorName?.takeIf { it.isNotBlank() } ?: "Пользователь",
            stars = dto.stars,
            text = dto.text,
            createdAtDisplay = formatReviewDate(dto.createdAt),
        )

    private fun formatReviewDate(iso: String?): String? {
        if (iso.isNullOrBlank()) {
            return null
        }
        val t = iso.indexOf('T')
        return if (t > 0) {
            iso.substring(0, t)
        } else {
            iso
        }
    }
}
