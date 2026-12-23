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
import my.drivebit.components.CenteredFormContainer
import my.drivebit.components.Column
import my.drivebit.components.FormSection
import my.drivebit.components.HorizontalScrollRow
import my.drivebit.components.Loader
import my.drivebit.components.PageHeader
import my.drivebit.components.Row
import my.drivebit.components.bookingActionRowStyle
import my.drivebit.components.TextError
import my.drivebit.components.TextSmallBodyGray
import my.drivebit.components.TextSmartHeader
import my.drivebit.components.VerificationBadgeRow
import my.drivebit.components.filterChipStyle
import my.drivebit.design.CSSColors
import my.drivebit.navigation.LocalNavigationController
import my.drivebit.network.services.BookingDTO
import my.drivebit.network.services.BookingStatusGroup
import my.drivebit.network.services.InspectionActType
import my.drivebit.network.services.canShowSignContractAsOwner
import my.drivebit.network.services.inspectionActPagePath
import my.drivebit.network.services.inspectionActTitle
import my.drivebit.network.services.ownerRenterPaymentSummaryLines
import my.drivebit.network.services.pendingExtensionAmountRub
import my.drivebit.network.services.statusAllowsContractDownload
import my.drivebit.network.services.visibleInspectionActTypes
import my.drivebit.shell.PageWithLogo
import my.drivebit.utils.ContractFunnelRole
import my.drivebit.utils.ContractFunnelSource
import my.drivebit.utils.formatRelativeTime
import my.drivebit.utils.mapIso8601ToDateString
import my.drivebit.utils.mapIso8601ToTimeString
import my.drivebit.viewmodels.ContractSignEffect
import my.drivebit.viewmodels.MyBookingsAsOwnerViewModel
import my.drivebit.viewmodels.VerificationLabels
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.koin.compose.koinInject

@Composable
fun MyDealsPage() {
    val viewModel: MyBookingsAsOwnerViewModel = koinInject()
    val navigationController = LocalNavigationController.current
    val bookings by viewModel.bookings.collectAsState()
    val filteredBookings by viewModel.filteredBookings.collectAsState()
    val statusGroupFilter by viewModel.statusGroupFilter.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val actionInProgress by viewModel.actionInProgress.collectAsState()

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
                        source = ContractFunnelSource.MyDeals,
                        role = ContractFunnelRole.Owner,
                        bookingId = effect.bookingId,
                    )
                is ContractSignEffect.Fail ->
                    reachYandexGoalContractSignFail(
                        source = ContractFunnelSource.MyDeals,
                        role = ContractFunnelRole.Owner,
                        bookingId = effect.bookingId,
                        message = effect.message,
                    )
            }
        }
    }

    PageWithLogo {
        CenteredFormContainer(maxWidth = 600.px) {
            PageHeader {
                TextSmartHeader("Мои сделки (${filteredBookings.size})")
            }

            if (bookings.isNotEmpty()) {
                DealsStatusFilterRow(
                    selected = statusGroupFilter,
                    onSelect = viewModel::setStatusGroupFilter,
                )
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
                            Text("У вас пока нет заявок на аренду")
                        }
                    }
                    filteredBookings.isEmpty() -> {
                        Div({
                            style {
                                textAlign("center")
                                padding(32.px)
                                color(CSSColors.Gray600)
                            }
                        }) {
                            Text("Нет сделок в выбранной группе")
                        }
                    }
                    else -> {
                        Column(gap = 16.px, modifier = { width(100.percent) }) {
                            if (error != null) {
                                TextError(error ?: "Ошибка")
                            }
                            filteredBookings.forEach { booking ->
                                DealItemCard(
                                    booking = booking,
                                    isActionInProgress = booking.id in actionInProgress,
                                    onConfirm = { viewModel.confirmBooking(booking.id) },
                                    onDecline = { viewModel.declineBooking(booking.id) },
                                    onAcceptExtension = { viewModel.acceptExtension(booking.id) },
                                    onRejectExtension = { viewModel.rejectExtension(booking.id) },
                                    onSignContract = {
                                        reachYandexGoalContractSignClick(
                                            source = ContractFunnelSource.MyDeals,
                                            role = ContractFunnelRole.Owner,
                                            bookingId = booking.id,
                                        )
                                        viewModel.signContractAsOwner(booking.id)
                                    },
                                    onDownloadContract = {
                                        reachYandexGoalContractDownloadClick(
                                            source = ContractFunnelSource.MyDeals,
                                            bookingId = booking.id,
                                            role = ContractFunnelRole.Owner,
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
private fun DealsStatusFilterRow(
    selected: BookingStatusGroup?,
    onSelect: (BookingStatusGroup?) -> Unit,
) {
    HorizontalScrollRow(gap = 8.px, modifier = {
        marginTop(12.px)
        marginBottom(12.px)
    }) {
        DealStatusChip(
            label = "Все",
            isSelected = selected == null,
            onClick = { onSelect(null) },
        )
        BookingStatusGroup.entries.forEach { group ->
            DealStatusChip(
                label = group.label,
                isSelected = selected == group,
                onClick = { onSelect(if (selected == group) null else group) },
            )
        }
    }
}

@Composable
private fun DealStatusChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val style = filterChipStyle(isSelected)
    Div({
        style {
            padding(8.px, 12.px)
            backgroundColor(if (style.background == "blue") CSSColors.Blue else CSSColors.White)
            borderRadius(8.px)
            border(
                1.px,
                LineStyle.Solid,
                if (style.border == "blue") CSSColors.Blue else CSSColors.Gray300,
            )
            cursor("pointer")
            property("flex-shrink", "0")
            property("white-space", "nowrap")
            color(if (style.text == "white") CSSColors.White else CSSColors.Blue)
            fontSize(14.px)
        }
        onClick { onClick() }
    }) {
        Text(label)
    }
}

@Composable
private fun DealItemCard(
    booking: BookingDTO,
    isActionInProgress: Boolean,
    onConfirm: () -> Unit,
    onDecline: () -> Unit,
    onAcceptExtension: () -> Unit,
    onRejectExtension: () -> Unit,
    onSignContract: () -> Unit,
    onDownloadContract: () -> Unit,
    onOpenInspectionAct: (InspectionActType) -> Unit,
) {
    val renterName = booking.renterName?.takeIf { it.isNotBlank() } ?: "Арендатор"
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
    val canConfirmOrDecline =
        booking.status.equals("Pending", ignoreCase = true) ||
            booking.status.equals("AwaitingOwnerConfirmation", ignoreCase = true)
    val canDownloadContract = booking.statusAllowsContractDownload()
    val canSignContract = booking.canShowSignContractAsOwner()
    val visibleInspectionActs = booking.visibleInspectionActTypes()
    val canShowInspectionActs = visibleInspectionActs.isNotEmpty()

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
            DealAvatar(name = renterName)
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
                        Text(renterName)
                    }
                    DealStatusTag(text = booking.statusTranslate?.takeIf { it.isNotBlank() } ?: booking.status)
                }
                VerificationBadgeRow(
                    VerificationLabels.forBookingAsOwner(
                        isRenterVerified = booking.isRenterVerified,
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

        Column(gap = 8.px) {
            TextSmallBodyGray("ОПЛАТА")
            booking.ownerRenterPaymentSummaryLines().forEach { line ->
                Span({
                    style {
                        fontSize(14.px)
                        color(CSSColors.Black)
                    }
                }) {
                    Text(line)
                }
            }
        }

        if (canDownloadContract || canSignContract) {
            Row(
                gap = 8.px,
                flexWrap = if (bookingActionRowStyle().wraps) FlexWrap.Wrap else FlexWrap.Nowrap,
                modifier = { width(100.percent) },
            ) {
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
            }
        }

        if (canShowInspectionActs) {
            Row(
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

        if ((booking.canAcceptExtension || booking.canRejectExtension) && !isActionInProgress) {
            Row(
                gap = 8.px,
                flexWrap = if (bookingActionRowStyle().wraps) FlexWrap.Wrap else FlexWrap.Nowrap,
                modifier = { width(100.percent) },
            ) {
                if (booking.canAcceptExtension) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(6.px)
                            cursor("pointer")
                            fontSize(14.px)
                            fontWeight("600")
                        }
                        onClick { onAcceptExtension() }
                    }) {
                        Text("Принять продление")
                    }
                }
                if (booking.canRejectExtension) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Gray600)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(6.px)
                            cursor("pointer")
                            fontSize(14.px)
                            fontWeight("600")
                        }
                        onClick { onRejectExtension() }
                    }) {
                        Text("Отклонить продление")
                    }
                }
            }
        }

        Row(
            justifyContent = JustifyContent.SpaceBetween,
            alignItems = AlignItems.Center,
            flexWrap = if (bookingActionRowStyle().wraps) FlexWrap.Wrap else FlexWrap.Nowrap,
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
            if (canConfirmOrDecline && !isActionInProgress) {
                Row(
                    gap = 8.px,
                    flexWrap = if (bookingActionRowStyle().wraps) FlexWrap.Wrap else FlexWrap.Nowrap,
                ) {
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(6.px)
                            cursor("pointer")
                            fontSize(14.px)
                            fontWeight("600")
                        }
                        onClick { onConfirm() }
                    }) {
                        Text("Подтвердить")
                    }
                    Button({
                        style {
                            padding(8.px, 16.px)
                            backgroundColor(CSSColors.Gray600)
                            color(CSSColors.White)
                            border(0.px)
                            borderRadius(6.px)
                            cursor("pointer")
                            fontSize(14.px)
                            fontWeight("600")
                        }
                        onClick { onDecline() }
                    }) {
                        Text("Отклонить")
                    }
                }
            }
            if (canConfirmOrDecline && isActionInProgress) {
                Span({
                    style {
                        fontSize(14.px)
                        color(CSSColors.Gray600)
                    }
                }) {
                    Text("Обработка...")
                }
            }
        }
    }
}

@Composable
private fun DealAvatar(name: String) {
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
private fun DealStatusTag(text: String) {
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
