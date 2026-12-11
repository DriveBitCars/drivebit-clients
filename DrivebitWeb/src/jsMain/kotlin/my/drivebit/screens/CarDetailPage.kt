package my.drivebit.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import my.drivebit.shell.AppWithHeader
import my.drivebit.components.CarBook
import my.drivebit.components.CarDepositSection
import my.drivebit.components.CarDescription
import my.drivebit.components.CarDetailAddress
import my.drivebit.components.CarInsuranceSection
import my.drivebit.components.CarTravelDestinationsSection
import my.drivebit.components.CarLocationMap
import my.drivebit.components.CarOwnerSection
import my.drivebit.components.CarPhotosSection
import my.drivebit.components.CarRatesSection
import my.drivebit.components.CarReviewsSection
import my.drivebit.components.CarSpecsRow
import my.drivebit.components.CarTitleSection
import my.drivebit.components.Column
import my.drivebit.components.Loader
import my.drivebit.components.ResponsiveContainer
import my.drivebit.components.SimilarCarsSection
import my.drivebit.components.TextError
import my.drivebit.network.services.CarItem
import my.drivebit.utils.END_AT
import my.drivebit.utils.START_AT
import my.drivebit.utils.getUrlParameter
import my.drivebit.viewmodels.CarDetailState
import my.drivebit.viewmodels.CarDetailViewModel
import my.drivebit.viewmodels.CarOwnerUi
import my.drivebit.viewmodels.CarReviewUi
import my.drivebit.viewmodels.RentState
import my.drivebit.viewmodels.RentViewModel
import my.drivebit.viewmodels.VerificationLabels
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.css.DisplayStyle
import org.jetbrains.compose.web.css.FlexDirection
import org.jetbrains.compose.web.css.StyleScope
import org.jetbrains.compose.web.css.alignItems
import org.jetbrains.compose.web.css.display
import org.jetbrains.compose.web.css.flex
import org.jetbrains.compose.web.css.flexDirection
import org.jetbrains.compose.web.css.minWidth
import org.jetbrains.compose.web.css.padding
import org.jetbrains.compose.web.css.percent
import org.jetbrains.compose.web.css.px
import org.jetbrains.compose.web.css.width
import org.jetbrains.compose.web.dom.Div
import org.koin.compose.currentKoinScope
import org.koin.core.parameter.parametersOf

@Composable
@Suppress("FunctionName")
fun CarDetailPage() {
    val carId = getUrlParameter("id")

    if (carId.isBlank()) {
        AppWithHeader {
            ResponsiveContainer { isMobile ->
                Div({
                    style {
                        width(100.percent)
                        if (isMobile) {
                            padding(0.px)
                        } else {
                            padding(20.px)
                        }
                        property("max-width", "1200px")
                        property("margin", "0 auto")
                    }
                }) {
                    TextError("Не указан ID автомобиля")
                }
            }
        }
        return
    }

    val koinScope = currentKoinScope()
    val viewModel: CarDetailViewModel =
        remember(carId) {
            koinScope.get<CarDetailViewModel>(parameters = { parametersOf(carId) })
        }
    val state by viewModel.state.collectAsState()

    AppWithHeader {
        ResponsiveContainer { isMobile ->
            when (val currentState = state) {
                is CarDetailState.Loading -> {
                    Loader()
                }

                is CarDetailState.Error -> {
                    TextError(currentState.message)
                }

                is CarDetailState.Success -> {
                    CarDetailContent(
                        car = currentState.car,
                        owner = currentState.owner,
                        disabledBookingDates = currentState.disabledBookingDates,
                        bookingOccupancyIntervals = currentState.bookingOccupancyIntervals,
                        reviews = currentState.reviews,
                        reviewsPage = currentState.reviewsPage,
                        reviewsTotalPages = currentState.reviewsTotalPages,
                        reviewsTotalCount = currentState.reviewsTotalCount,
                        reviewsLoading = currentState.reviewsLoading,
                        reviewsError = currentState.reviewsError,
                        similarCars = currentState.similarCars,
                        similarCarsLoading = currentState.similarCarsLoading,
                        similarCarsLoadingMore = currentState.similarCarsLoadingMore,
                        similarCarsHasMore = currentState.similarCarsHasMore,
                        onLoadReviewsPage = { viewModel.loadReviewsPage(it) },
                        onBookingDatesChanged = { start, end ->
                            viewModel.loadSimilarCars(start, end)
                        },
                        onLoadMoreSimilarCars = { viewModel.loadMoreSimilarCars() },
                        koinScope = koinScope,
                    )
                }
            }
        }
    }
}

@Composable
@Suppress("FunctionName")
private fun CarDetailContent(
    car: my.drivebit.network.services.CarDetailResponse,
    owner: CarOwnerUi?,
    disabledBookingDates: Set<String>,
    bookingOccupancyIntervals: List<Pair<String, String>>,
    reviews: List<CarReviewUi>,
    reviewsPage: Int,
    reviewsTotalPages: Int,
    reviewsTotalCount: Int,
    reviewsLoading: Boolean,
    reviewsError: String?,
    similarCars: List<CarItem>,
    similarCarsLoading: Boolean,
    similarCarsLoadingMore: Boolean,
    similarCarsHasMore: Boolean,
    onLoadReviewsPage: (Int) -> Unit,
    onBookingDatesChanged: (startAt: String?, endAt: String?) -> Unit,
    onLoadMoreSimilarCars: () -> Unit,
    koinScope: org.koin.core.scope.Scope,
) {
    val rentViewModel =
        remember(car.id) {
            koinScope.get<RentViewModel>(parameters = { parametersOf(car.id) })
        }
    val rentState by rentViewModel.state.collectAsState()
    val bookState = rentState as? RentState.Book
    val selectedStart = bookState?.startDate
    val selectedEnd = bookState?.endDate

    LaunchedEffect(car.id, selectedStart, selectedEnd) {
        onBookingDatesChanged(selectedStart, selectedEnd)
    }

    Column(
        gap = 24.px,
        attrs = { classes("db-car-detail") },
    ) {
        CarPhotosSection(car)

        ResponsiveContainer { isMobile ->
            Div({
                classes("db-car-detail__layout")
                style {
                    display(DisplayStyle.Flex)
                    flexDirection(if (isMobile) FlexDirection.Column else FlexDirection.Row)
                    property("flex-wrap", if (isMobile) "nowrap" else "wrap")
                    alignItems(if (isMobile) AlignItems.Stretch else AlignItems.FlexStart)
                    property("gap", "24px")
                    width(100.percent)
                }
            }) {
                CarDetailInfoColumn(
                    car = car,
                    owner = owner,
                    reviews = reviews,
                    reviewsPage = reviewsPage,
                    reviewsTotalPages = reviewsTotalPages,
                    reviewsTotalCount = reviewsTotalCount,
                    reviewsLoading = reviewsLoading,
                    reviewsError = reviewsError,
                    onLoadReviewsPage = onLoadReviewsPage,
                    modifier =
                        if (isMobile) {
                            null
                        } else {
                            {
                                flex(2)
                                minWidth(0.px)
                            }
                        },
                )
                Div({
                    style {
                        if (isMobile) {
                            width(100.percent)
                        }
                    }
                }) {
                    CarBook(
                        viewModel = rentViewModel,
                        carId = car.id,
                        disabledDates = disabledBookingDates,
                        occupancyIntervals = bookingOccupancyIntervals,
                        initialStartAt = getUrlParameter(START_AT).takeIf { it.isNotBlank() },
                        initialEndAt = getUrlParameter(END_AT).takeIf { it.isNotBlank() },
                    )
                }
            }
        }

        val carLat = car.general.address.geoLat
        val carLon = car.general.address.geoLon

        if (carLat != null && carLon != null && carLat != 0.0 && carLon != 0.0) {
            CarDetailAddress(car.resolvedAddressDisplay())
            CarLocationMap(car = car)
        }

        SimilarCarsSection(
            cars = similarCars,
            loading = similarCarsLoading,
            loadingMore = similarCarsLoadingMore,
            hasMore = similarCarsHasMore,
            startDate = selectedStart?.take(10),
            endDate = selectedEnd?.take(10),
            onLoadMore = onLoadMoreSimilarCars,
        )
    }
}

@Composable
@Suppress("FunctionName")
private fun CarDetailInfoColumn(
    car: my.drivebit.network.services.CarDetailResponse,
    owner: CarOwnerUi?,
    reviews: List<CarReviewUi>,
    reviewsPage: Int,
    reviewsTotalPages: Int,
    reviewsTotalCount: Int,
    reviewsLoading: Boolean,
    reviewsError: String?,
    onLoadReviewsPage: (Int) -> Unit,
    modifier: (StyleScope.() -> Unit)? = null,
) {
    Column(
        gap = 16.px,
        modifier = modifier,
    ) {
        val carName = "${car.resolvedBrandName()} ${car.resolvedModelName()}".trim()
        val carYear = car.resolvedProductionYear()

        CarTitleSection(
            carName = carName,
            carYear = carYear,
            verificationLabels = VerificationLabels.forCarSts(car.isStsVerified),
        )

        CarRatesSection(car)

        CarDepositSection(car)

        CarSpecsRow(car)

        CarDescription(description = car.general.description)

        CarInsuranceSection(car)

        CarTravelDestinationsSection(car)

        owner?.let { ownerInfo ->
            CarOwnerSection(
                name = ownerInfo.name,
                avatarUrl = ownerInfo.avatarUrl,
                memberSince = ownerInfo.memberSince,
                rating = null,
                tripsCount = null,
                verificationLabels = VerificationLabels.forCarOwner(ownerInfo.isVerified),
            )
        }

        CarReviewsSection(
            reviews = reviews,
            loading = reviewsLoading,
            error = reviewsError,
            page = reviewsPage,
            totalPages = reviewsTotalPages,
            totalCount = reviewsTotalCount,
            onLoadPage = onLoadReviewsPage,
        )
    }
}
