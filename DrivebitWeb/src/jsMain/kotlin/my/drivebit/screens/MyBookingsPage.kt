package my.drivebit.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import kotlinx.datetime.Instant
import my.drivebit.analytics.reachYandexGoalContractDownloadClick
import my.drivebit.analytics.reachYandexGoalContractSignClick
import my.drivebit.analytics.reachYandexGoalContractSignFail
import my.drivebit.analytics.reachYandexGoalContractSignOk
import my.drivebit.analytics.reachYandexGoalPayClick
import my.drivebit.components.CenteredFormContainer
import my.drivebit.components.Column
import my.drivebit.components.ExtensionEndDateTimeField
import my.drivebit.components.FormSection
import my.drivebit.components.Loader
import my.drivebit.components.PageHeader
import my.drivebit.components.Row
import my.drivebit.components.bookingActionRowStyle
import my.drivebit.components.TextError
import my.drivebit.components.TextSmallBodyGray
import my.drivebit.components.TextSmartHeader
import my.drivebit.components.VerificationBadgeRow
import my.drivebit.design.CSSColors
import my.drivebit.navigation.LocalNavigationController
import my.drivebit.network.services.BookingDTO
import my.drivebit.network.services.InspectionActType
import my.drivebit.network.services.canShowSignContractAsRenter
import my.drivebit.network.services.inspectionActPagePath
import my.drivebit.network.services.inspectionActTitle
import my.drivebit.network.services.pendingExtensionAmountRub
import my.drivebit.network.services.prepaymentButtonLabel
import my.drivebit.network.services.renterFullOrBalanceAmountRub
import my.drivebit.network.services.renterFullOrBalancePaymentLabel
import my.drivebit.network.services.statusAllowsContractDownload
import my.drivebit.network.services.statusAllowsRenterPayment
import my.drivebit.network.services.visibleInspectionActTypes
import my.drivebit.shell.PageWithLogo
import my.drivebit.utils.ContractFunnelRole
import my.drivebit.utils.ContractFunnelSource
import my.drivebit.utils.PaymentFunnelKind
import my.drivebit.utils.PaymentFunnelSource
import my.drivebit.utils.formatRelativeTime
import my.drivebit.utils.mapIso8601ToDateString
import my.drivebit.utils.mapIso8601ToTimeString
import my.drivebit.viewmodels.ContractSignEffect
import my.drivebit.viewmodels.MyBookingsAsRenterViewModel
import my.drivebit.viewmodels.VerificationLabels
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.koin.compose.koinInject

@Composable
fun MyBookingsPage() {
    val viewModel: MyBookingsAsRenterViewModel = koinInject()
    val navigationController = LocalNavigationController.current
    val bookings by viewModel.bookings.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val actionInProgress by viewModel.actionInProgress.collectAsState()
    val extensionDraftBookingId by viewModel.extensionDraftBookingId.collectAsState()
    val extensionNewEndAt by viewModel.extensionNewEndAt.collectAsState()
    val extensionDisabledDates by viewModel.extensionDisabledDates.collectAsState()
    val extensionOccupancyIntervals by viewModel.extensionOccupancyIntervals.collectAsState()
    val extensionOccupancyLoading by viewModel.extensionOccupancyLoading.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.loadBookings()
        while (true) {
            delay(30_000)
            viewModel.refreshBookings()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.signEffects.collect { effect ->
            when (effect) {
                is ContractSignEffect.Ok ->
                    reachYandexGoalContractSignOk(
                        source = ContractFunnelSource.MyBookings,
                        role = ContractFunnelRole.Renter,
                        bookingId = effect.bookingId,
                    )
                is ContractSignEffect.Fail ->
                    reachYandexGoalContractSignFail(
                        source = ContractFunnelSource.MyBookings,
                        role = ContractFunnelRole.Renter,
                        bookingId = effect.bookingId,
                        message = effect.message,
                    )
            }
        }
    }

    PageWithLogo {
        CenteredFormContainer(maxWidth = 600.px) {
            PageHeader {
                TextSmartHeader("Все заявки (${bookings.size})")
            }

            FormSection {
                when {
                    isLoading && bookings.isEmpty() -> Loader()
                    bookings.isEmpty() && error != null -> TextError(error ?: "Ошибка")
                    bookings.isEmpty() -> {
                        Div({
                            style {
                                textAlign("center")
                                padding(32.px)
                                color(CSSColors.Gray600)
                            }
                        }) {
                            Text("У вас пока нет бронирований")
                        }
                    }
                    else -> {
                        Column(gap = 16.px, modifier = { width(100.percent) }) {
                            if (error != null) {
                                TextError(error ?: "Ошибка")
                            }
                            bookings.forEach { booking ->
                                BookingItemCard(
                                    booking = booking,
                                    isActionInProgress = booking.id in actionInProgress,
                                    isExtensionDraft = extensionDraftBookingId == booking.id,
                                    extensionNewEndAt = extensionNewEndAt,
                                    extensionDisabledDates = extensionDisabledDates,
                                    extensionOccupancyIntervals = extensionOccupancyIntervals,
                                    extensionOccupancyLoading = extensionOccupancyLoading,
                                    onExtensionNewEndAtChange = viewModel::updateExtensionNewEndAt,
                                    onStartExtension = { viewModel.startExtensionDraft(booking.id) },
                                    onCancelExtension = viewModel::cancelExtensionDraft,
                                    onSubmitExtension = {
                                        viewModel.submitExtensionRequest(booking.id)
                                    },
                                    onPayExtension = {
                                        reachYandexGoalPayClick(
                                            source = PaymentFunnelSource.MyBookings,
                                            kind = PaymentFunnelKind.Full,
                                            bookingId = booking.id,
                                        )
                                        navigationController?.navigateTo(
                                            "/payment?bookingId=${booking.id}&mode=extension",
                                        )
                                    },
                                    onLeaveReview = {
                                        navigationController?.navigateTo(
                                            "/leave-review?carId=${booking.carId}&bookingId=${booking.id}",
                                        )
                                    },
                                    onPay = {
                                        reachYandexGoalPayClick(
                                            source = PaymentFunnelSource.MyBookings,
                                            kind = PaymentFunnelKind.Full,
                                            bookingId = booking.id,
                                        )
                                        navigationController?.navigateTo("/payment?bookingId=${booking.id}")
                                    },
                                    onPrepay = {
                                        reachYandexGoalPayClick(
                                            source = PaymentFunnelSource.MyBookings,
                                            kind = PaymentFunnelKind.Prepay,
                                            bookingId = booking.id,
                                        )
                                        navigationController?.navigateTo(
                                            "/payment?bookingId=${booking.id}&mode=prepay",
                                        )
                                    },
                                    onSignContract = {
                                        reachYandexGoalContractSignClick(
                                            source = ContractFunnelSource.MyBookings,
                                            role = ContractFunnelRole.Renter,
                                            bookingId = booking.id,
                                        )
                                        viewModel.signContractAsRenter(booking.id)
                                    },
                                    onDownloadContract = {
                                        reachYandexGoalContractDownloadClick(
                                            source = ContractFunnelSource.MyBookings,
                                            bookingId = booking.id,
                                            role = ContractFunnelRole.Renter,
                                        )
                                        navigationController?.navigateTo(
                                            "/download-booking-contract?bookingId=${booking.id}",
                                        )
                                    },
                                    onOpenInspectionAct = { type ->
                                        navigationController?.navigateTo(
                                            inspectionActPagePath(booking.id, type),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingItemCard(
    booking: BookingDTO,
    isActionInProgress: Boolean = false,
    isExtensionDraft: Boolean = false,
    extensionNewEndAt: String = "",
    extensionDisabledDates: Set<String> = emptySet(),
    extensionOccupancyIntervals: List<Pair<String, String>> = emptyList(),
    extensionOccupancyLoading: Boolean = false,
    onExtensionNewEndAtChange: (String) -> Unit = {},
    onStartExtension: () -> Unit = {},
    onCancelExtension: () -> Unit = {},
    onSubmitExtension: () -> Unit = {},
    onPayExtension: () -> Unit = {},
    onLeaveReview: () -> Unit,
    onPay: () -> Unit,
    onPrepay: () -> Unit,
    onSignContract: () -> Unit,
    onDownloadContract: () -> Unit,
    onOpenInspectionAct: (InspectionActType) -> Unit,
) {
    val ownerName = booking.ownerName?.takeIf { it.isNotBlank() } ?: "Владелец"
    val carName =
        listOfNotNull(booking.carBrandName, booking.carModelName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Автомобиль" }
    val shortId = booking.id.takeLast(6)
    val periodStart =
        runCatching {
            "${mapIso8601ToDateString(booking.startAt)} ${mapIso8601ToTimeString(booking.startAt)}"
        }.getOrElse { booking.startAt.take(16) }
    val periodEnd =
        runCatching {
            "${mapIso8601ToDateString(booking.endAt)} ${mapIso8601ToTimeString(booking.endAt)}"
        }.getOrElse { booking.endAt.take(16) }
    val statusDateTime =
        runCatching {
            "${mapIso8601ToDateString(booking.createdAt)}, в ${mapIso8601ToTimeString(booking.createdAt)}"
        }.getOrElse { booking.createdAt }
    val relativeTime = runCatching { formatRelativeTime(Instant.parse(booking.createdAt)) }.getOrElse { "" }
    val canLeaveReview = booking.canLeaveReview
    val canPay = booking.statusAllowsRenterPayment()
    val canDownloadContract = booking.statusAllowsContractDownload()
    val canSignContract = booking.canShowSignContractAsRenter()
    val visibleInspectionActs = booking.visibleInspectionActTypes()
    val canShowInspectionActs = visibleInspectionActs.isNotEmpty()
    val fullPaymentLabel =
        "${booking.renterFullOrBalancePaymentLabel()} (${booking.renterFullOrBalanceAmountRub()} ₽)"

    Column(
        gap = 16.px,
        modifier = {
            width(100.percent)
            property("box-sizing", "border-box")
            padding(16.px)
            borderRadius(12.px)
            border(1.px, LineStyle.Solid, CSSColors.Gray300)
        },
    ) {
        Row(
            gap = 12.px,
            alignItems = AlignItems.Center,
            modifier = { width(100.percent) },
        ) {
            BookingAvatar(name = ownerName)
            Column(
                gap = 4.px,
                modifier = {
                    minWidth(0.px)
                    property("flex", "1 1 0%")
                },
            ) {
                Row(
                    gap = 8.px,
                    alignItems = AlignItems.Center,
                    modifier = { width(100.percent) },
                ) {
                    Span({
                        style {
                            fontSize(16.px)
                            fontWeight("600")
                            color(CSSColors.Black)
                        }
                    }) {
                        Text(ownerName)
                    }
                    StatusTag(text = booking.statusTranslate?.takeIf { it.isNotBlank() } ?: booking.status)
                }
                VerificationBadgeRow(
                    VerificationLabels.forBookingAsRenter(
                        isOwnerVerified = booking.isOwnerVerified,
                        isCarVerified = booking.isCarVerified,
                    ),
                )
                Span({
                    style {
                        fontSize(14.px)
                        color(CSSColors.Gray600)
                    }
                }) {
                    Text(carName)
                }
                Span({
                    style {
                        fontSize(13.px)
                        color(CSSColors.Gray600)
                    }
                }) {
                    Text("#$shortId")
                }
            }
        }

        Column(gap = 8.px) {
            TextSmallBodyGray("ПЕРИОД АРЕНДЫ")
            Span({
                style {
                    fontSize(14.px)
                    color(CSSColors.Black)
                }
            }) {
                Text("$periodStart - $periodEnd")
            }
        }

        Column(gap = 8.px) {
            TextSmallBodyGray("СТАТУС СДЕЛКИ")
            Span({
                style {
                    fontSize(14.px)
                    color(CSSColors.Black)
                }
            }) {
                Text("${booking.statusTranslate?.takeIf { it.isNotBlank() } ?: booking.status}: $statusDateTime")
            }
        }

        val pendingExtension =
            booking.pendingExtensionEndAt?.takeIf { it.isNotBlank() }?.let { endAt ->
                val formatted =
                    runCatching {
                        "${mapIso8601ToDateString(endAt)} ${mapIso8601ToTimeString(endAt)}"
                    }.getOrElse { endAt.take(16) }
                val amount = booking.pendingExtensionAmountRub()
                "Запрос продления до $formatted" + if (amount > 0) " · $amount ₽" else ""
            }
        if (pendingExtension != null) {
            Column(gap = 8.px) {
                TextSmallBodyGray("ПРОДЛЕНИЕ")
                Span({
                    style {
                        fontSize(14.px)
                        color(CSSColors.Black)
                    }
                }) {
                    Text(pendingExtension)
                }
            }
        }

        if (isExtensionDraft) {
            Column(gap = 8.px, modifier = { width(100.percent) }) {
                if (extensionOccupancyLoading) {
                    TextSmallBodyGray("Загрузка доступных дат…")
                }
                ExtensionEndDateTimeField(
                    currentEndAtIso = booking.endAt,
                    disabledDates = extensionDisabledDates,
                    occupancyIntervals = extensionOccupancyIntervals,
                    onIsoChanged = { iso -> onExtensionNewEndAtChange(iso.orEmpty()) },
                )
                Row(
                    gap = 8.px,
                    flexWrap = if (bookingActionRowStyle().wraps) FlexWrap.Wrap else FlexWrap.Nowrap,
                    modifier = { width(100.percent) },
                ) {
                    val canSubmit =
                        !isActionInProgress &&
                            !extensionOccupancyLoading &&
                            extensionNewEndAt.isNotBlank()
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor(if (canSubmit) "pointer" else "default")
                            if (!canSubmit) property("opacity", "0.6")
                        }
                        if (canSubmit) onClick { onSubmitExtension() }
                    }) {
                        Text(if (isActionInProgress) "Отправка..." else "Отправить запрос")
                    }
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.White)
                            color(CSSColors.Blue)
                            border(1.px, LineStyle.Solid, CSSColors.Blue)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onCancelExtension() }
                    }) {
                        Text("Отмена")
                    }
                }
            }
        }

        if (canPay || booking.canPayPrepayment || canLeaveReview || canDownloadContract ||
            canSignContract || booking.canRequestExtension || booking.canPayExtension
        ) {
            Row(
                justifyContent = JustifyContent.FlexStart,
                gap = 8.px,
                flexWrap = if (bookingActionRowStyle().wraps) FlexWrap.Wrap else FlexWrap.Nowrap,
                modifier = { width(100.percent) },
            ) {
                if (booking.canRequestExtension && !isExtensionDraft) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.White)
                            color(CSSColors.Blue)
                            border(1.px, LineStyle.Solid, CSSColors.Blue)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onStartExtension() }
                    }) {
                        Text("Продлить")
                    }
                }
                if (booking.canPayExtension) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onPayExtension() }
                    }) {
                        Text("Оплатить продление (${booking.pendingExtensionAmountRub()} ₽)")
                    }
                }
                if (booking.canPayPrepayment) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onPrepay() }
                    }) {
                        Text(booking.prepaymentButtonLabel())
                    }
                }
                if (canPay) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onPay() }
                    }) {
                        Text(fullPaymentLabel)
                    }
                }
                if (canDownloadContract) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onDownloadContract() }
                    }) {
                        Text("Договор")
                    }
                }
                if (canSignContract) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor(if (isActionInProgress) "default" else "pointer")
                            property("opacity", if (isActionInProgress) "0.6" else "1")
                        }
                        if (!isActionInProgress) {
                            onClick { onSignContract() }
                        }
                    }) {
                        Text(if (isActionInProgress) "Подписание..." else "Подписать договор")
                    }
                }
                if (canLeaveReview) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onLeaveReview() }
                    }) {
                        Text("Оставить отзыв")
                    }
                }
            }
        }

        if (canShowInspectionActs) {
            Row(
                justifyContent = JustifyContent.FlexStart,
                gap = 8.px,
                flexWrap = if (bookingActionRowStyle().wraps) FlexWrap.Wrap else FlexWrap.Nowrap,
                modifier = { width(100.percent) },
            ) {
                visibleInspectionActs.forEach { type ->
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.White)
                            color(CSSColors.Blue)
                            border(1.px, LineStyle.Solid, CSSColors.Blue)
                            borderRadius(8.px)
                            fontSize(14.px)
                            fontWeight("600")
                            cursor("pointer")
                        }
                        onClick { onOpenInspectionAct(type) }
                    }) {
                        Text(inspectionActTitle(type))
                    }
                }
            }
        }

        Row(
            justifyContent = JustifyContent.FlexEnd,
            modifier = { width(100.percent) },
        ) {
            Span({
                style {
                    fontSize(13.px)
                    color(CSSColors.Gray600)
                }
            }) {
                Text(relativeTime)
            }
        }
    }
}

@Composable
private fun BookingAvatar(name: String) {
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    Div({
        style {
            width(48.px)
            height(48.px)
            minWidth(48.px)
            flexShrink(0)
            property("aspect-ratio", "1")
            borderRadius(50.percent)
            display(DisplayStyle.Flex)
            flexDirection(FlexDirection.Column)
            alignItems(AlignItems.Center)
            justifyContent(JustifyContent.Center)
            backgroundColor(CSSColors.Gray300)
            color(CSSColors.Gray600)
            fontSize(18.px)
            fontWeight("700")
        }
    }) {
        Text(initial)
    }
}

@Composable
private fun StatusTag(text: String) {
    val displayText = text.uppercase()
    Span({
        style {
            padding(4.px, 8.px)
            borderRadius(6.px)
            backgroundColor(CSSColors.Gray300)
            color(CSSColors.Gray600)
            fontSize(12.px)
            fontWeight("600")
        }
    }) {
        Text(displayText)
    }
}
