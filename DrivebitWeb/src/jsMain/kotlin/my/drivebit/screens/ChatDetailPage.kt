package my.drivebit.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.delay
import my.drivebit.analytics.reachYandexGoalContractDownloadClick
import my.drivebit.analytics.reachYandexGoalContractSignClick
import my.drivebit.analytics.reachYandexGoalContractSignFail
import my.drivebit.analytics.reachYandexGoalContractSignOk
import my.drivebit.analytics.reachYandexGoalPayAlreadyPaid
import my.drivebit.analytics.reachYandexGoalPayClick
import my.drivebit.analytics.reachYandexGoalPayFail
import my.drivebit.analytics.reachYandexGoalPayRedirect
import my.drivebit.components.ActionButton
import my.drivebit.components.Column
import my.drivebit.components.Loader
import my.drivebit.components.MessageTextWithDealsLink
import my.drivebit.components.ParticipantAvatar
import my.drivebit.components.Row
import my.drivebit.components.TextError
import my.drivebit.components.ToolbarBackArrow
import my.drivebit.design.CSSColors
import my.drivebit.network.services.AWAITING_OWNER_CONFIRMATION_PHRASE
import my.drivebit.network.services.BookingDTO
import my.drivebit.network.services.MessageDto
import my.drivebit.network.services.SignContractChatRole
import my.drivebit.network.services.canShowSignContractInChat
import my.drivebit.network.services.contractBookingIdForAction
import my.drivebit.network.services.contractDownloadPagePath
import my.drivebit.network.services.isLeaveReviewForCarAction
import my.drivebit.network.services.leaveReviewBookingIdForAction
import my.drivebit.network.services.leaveReviewCarIdForAction
import my.drivebit.network.services.leaveReviewPagePath
import my.drivebit.network.services.isPayExtensionAction
import my.drivebit.network.services.payBookingIdForAction
import my.drivebit.network.services.pendingExtensionAmountRub
import my.drivebit.network.services.prepaymentButtonLabel
import my.drivebit.network.services.renterFullOrBalanceAmountRub
import my.drivebit.network.services.renterFullOrBalancePaymentLabel
import my.drivebit.network.services.shouldShowLeaveReviewForRenter
import my.drivebit.network.services.shouldShowOpenDealsAction
import my.drivebit.network.services.signContractChatRole
import my.drivebit.network.services.textWithoutOpenDealsPhrase
import my.drivebit.shell.PageWithLogo
import my.drivebit.utils.ContractFunnelRole
import my.drivebit.utils.ContractFunnelSource
import my.drivebit.utils.PaymentFunnelKind
import my.drivebit.utils.PaymentFunnelSource
import my.drivebit.utils.getUrlParameter
import my.drivebit.utils.mapIso8601ToTimeString
import my.drivebit.viewmodels.ButtonState
import my.drivebit.viewmodels.ChatDetailViewModel
import my.drivebit.viewmodels.ChatPayEffect
import my.drivebit.viewmodels.ContractSignEffect
import my.drivebit.viewmodels.UnreadMessagesViewModel
import my.drivebit.viewmodels.VerificationLabels
import my.drivebit.viewmodels.createButtonViewModel
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.disabled
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.koin.compose.currentKoinScope
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

private fun SignContractChatRole.toFunnelRole(): ContractFunnelRole =
    when (this) {
        SignContractChatRole.Owner -> ContractFunnelRole.Owner
        SignContractChatRole.Renter -> ContractFunnelRole.Renter
    }

@Composable
fun ChatDetailPage() {
    val chatId = getUrlParameter("id")
    val unreadMessagesViewModel: UnreadMessagesViewModel = koinInject()
    val hasUnread by unreadMessagesViewModel.hasUnread.collectAsState()

    DisposableEffect(Unit) {
        document.body?.classList?.add("drivebit-chats-scope")
        document.body?.classList?.add("drivebit-chat-thread")
        onDispose {
            document.body?.classList?.remove("drivebit-chat-thread")
            val path = window.location.pathname
            if (!path.startsWith("/chat")) {
                document.body?.classList?.remove("drivebit-chats-scope")
            }
        }
    }

    if (chatId.isBlank()) {
        PageWithLogo(fullBleed = true) {
            ChatPageShell {
                TextError("Не указан ID чата")
            }
        }
        return
    }

    val koinScope = currentKoinScope()
    val viewModel: ChatDetailViewModel =
        remember(chatId) {
            koinScope.get<ChatDetailViewModel>(parameters = { parametersOf(chatId) })
        }
    val chatDetail by viewModel.chatDetail.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()
    val isSending by viewModel.isSending.collectAsState()
    val isPaying by viewModel.isPaying.collectAsState()
    val signActionInProgress by viewModel.signActionInProgress.collectAsState()
    val bookingPaymentById by viewModel.bookingPaymentById.collectAsState()
    var lastChatPayKind by remember { mutableStateOf(PaymentFunnelKind.Full) }
    var lastChatSignRole by remember { mutableStateOf(ContractFunnelRole.Renter) }

    LaunchedEffect(chatId) {
        viewModel.payEffects.collect { effect ->
            when (effect) {
                is ChatPayEffect.OpenCheckout -> {
                    reachYandexGoalPayRedirect(
                        source = PaymentFunnelSource.Chat,
                        kind = lastChatPayKind,
                        bookingId = effect.bookingId,
                    )
                    window.location.href = effect.url
                }
                is ChatPayEffect.ShowInfo -> {
                    if (effect.alreadyPaid) {
                        reachYandexGoalPayAlreadyPaid(
                            source = PaymentFunnelSource.Chat,
                            kind = lastChatPayKind,
                            bookingId = effect.bookingId,
                        )
                    } else {
                        reachYandexGoalPayFail(
                            source = PaymentFunnelSource.Chat,
                            kind = lastChatPayKind,
                            bookingId = effect.bookingId,
                            message = effect.text,
                        )
                    }
                    window.alert(effect.text)
                }
            }
        }
    }

    LaunchedEffect(chatId) {
        viewModel.signEffects.collect { effect ->
            when (effect) {
                is ContractSignEffect.Ok ->
                    reachYandexGoalContractSignOk(
                        source = ContractFunnelSource.Chat,
                        role = lastChatSignRole,
                        bookingId = effect.bookingId,
                    )
                is ContractSignEffect.Fail -> {
                    reachYandexGoalContractSignFail(
                        source = ContractFunnelSource.Chat,
                        role = lastChatSignRole,
                        bookingId = effect.bookingId,
                        message = effect.message,
                    )
                    window.alert(effect.message)
                }
            }
        }
    }

    LaunchedEffect(chatId) {
        viewModel.loadChat()
        viewModel.loadMessages()
    }

    LaunchedEffect(chatId) {
        while (true) {
            delay(10_000)
            viewModel.loadMessages()
        }
    }

    LaunchedEffect(hasUnread) {
        if (hasUnread) {
            viewModel.loadMessages()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            delay(100)
            (document.getElementById("chat-messages-scroll") as? org.w3c.dom.HTMLElement)?.let { el ->
                el.scrollTop = el.scrollHeight.toDouble()
            }
        }
    }

    LaunchedEffect(Unit) {
        val styleId = "chat-panel-overflow-fix"
        val css =
            """
            #chat-panel,
            #chat-messages-scroll {
              overflow-x: hidden !important;
              scrollbar-width: none;
              -ms-overflow-style: none;
            }
            #chat-panel::-webkit-scrollbar,
            #chat-messages-scroll::-webkit-scrollbar {
              display: none !important;
              width: 0 !important;
              height: 0 !important;
            }
            """.trimIndent()
        val existing = document.getElementById(styleId)
        if (existing != null) {
            existing.textContent = css
        } else {
            val style = document.createElement("style")
            style.id = styleId
            style.textContent = css
            document.head?.appendChild(style)
        }
        document.getElementById("chat-messages-scroll-hide-bar")?.remove()
    }

    var messageText by remember { mutableStateOf("") }

    PageWithLogo(fullBleed = true) {
        ChatPageShell {
            Div({
                style {
                    display(DisplayStyle.Flex)
                    flexDirection(FlexDirection.Column)
                    width(100.percent)
                    minWidth(0.px)
                    property("box-sizing", "border-box")
                    property("border-bottom", "1px solid ${CSSColors.Gray6String}")
                    paddingBottom(16.px)
                    marginBottom(4.px)
                }
            }) {
                ToolbarBackArrow(
                    title = chatDetail?.participant?.name?.takeIf { it.isNotBlank() } ?: "Чат",
                    onBackClick = { window.location.href = "/chats" },
                    badges =
                        VerificationLabels.forUser(
                            isPassportVerified = chatDetail?.participant?.isPassportVerified == true,
                            isDriverLicenseVerified = chatDetail?.participant?.isDriverLicenseVerified == true,
                        ),
                )
            }

            Div({
                attr("id", "chat-panel")
                style {
                    display(DisplayStyle.Flex)
                    flexDirection(FlexDirection.Column)
                    flex(1)
                    width(100.percent)
                    maxWidth(100.percent)
                    minWidth(0.px)
                    minHeight(0.px)
                    property("box-sizing", "border-box")
                    property("overflow", "hidden")
                    borderRadius(16.px)
                    backgroundColor(CSSColors.Gray7)
                }
            }) {
                Div({
                    attr("id", "chat-messages-scroll")
                    style {
                        flex(1)
                        minHeight(0.px)
                        minWidth(0.px)
                        width(100.percent)
                        maxWidth(100.percent)
                        property("box-sizing", "border-box")
                        property("overflow-x", "hidden")
                        property("overflow-y", "auto")
                        padding(16.px, 14.px)
                        property("scrollbar-width", "none")
                        property("-ms-overflow-style", "none")
                    }
                }) {
                    when {
                        isLoading && messages.isEmpty() -> {
                            Div({
                                style {
                                    height(100.percent)
                                    minHeight(120.px)
                                    display(DisplayStyle.Flex)
                                    alignItems(AlignItems.Center)
                                    justifyContent(JustifyContent.Center)
                                    padding(32.px)
                                }
                            }) {
                                Loader()
                            }
                        }
                        error != null && messages.isEmpty() -> {
                            Div({
                                style {
                                    height(100.percent)
                                    minHeight(120.px)
                                    display(DisplayStyle.Flex)
                                    alignItems(AlignItems.Center)
                                    justifyContent(JustifyContent.Center)
                                    padding(24.px)
                                }
                            }) {
                                TextError(error ?: "Ошибка")
                            }
                        }
                        else -> {
                            if (error != null) {
                                Div({
                                    style {
                                        marginBottom(12.px)
                                    }
                                }) {
                                    TextError(error ?: "Ошибка")
                                }
                            }
                            Column(
                                gap = 12.px,
                                modifier = {
                                    width(100.percent)
                                    maxWidth(100.percent)
                                    minWidth(0.px)
                                    property("box-sizing", "border-box")
                                },
                            ) {
                                messages.forEach { message ->
                                    val bookingIdForPay = message.payBookingIdForAction()
                                    MessageBubble(
                                        message = message,
                                        participantId = chatDetail?.participant?.id,
                                        participantName = chatDetail?.participant?.name,
                                        participantAvatarUrl = chatDetail?.participant?.avatar,
                                        bookingForPay = bookingIdForPay?.let { bookingPaymentById[it] },
                                        bookingById = bookingPaymentById,
                                        isPaying = isPaying,
                                        signActionInProgress = signActionInProgress,
                                        onPrepayBooking = { bookingId ->
                                            lastChatPayKind = PaymentFunnelKind.Prepay
                                            reachYandexGoalPayClick(
                                                source = PaymentFunnelSource.Chat,
                                                kind = PaymentFunnelKind.Prepay,
                                                bookingId = bookingId,
                                            )
                                            val origin = window.location.origin
                                            viewModel.prepayBooking(
                                                bookingId = bookingId,
                                                returnUrl = "$origin/payment-success",
                                                failUrl = "$origin/payment-failure",
                                            )
                                        },
                                        onPayBooking = { bookingId ->
                                            lastChatPayKind = PaymentFunnelKind.Full
                                            reachYandexGoalPayClick(
                                                source = PaymentFunnelSource.Chat,
                                                kind = PaymentFunnelKind.Full,
                                                bookingId = bookingId,
                                            )
                                            val origin = window.location.origin
                                            viewModel.payBooking(
                                                bookingId = bookingId,
                                                returnUrl = "$origin/payment-success",
                                                failUrl = "$origin/payment-failure",
                                            )
                                        },
                                        onPayExtension = { bookingId ->
                                            lastChatPayKind = PaymentFunnelKind.Full
                                            reachYandexGoalPayClick(
                                                source = PaymentFunnelSource.Chat,
                                                kind = PaymentFunnelKind.Full,
                                                bookingId = bookingId,
                                            )
                                            val origin = window.location.origin
                                            viewModel.payExtension(
                                                bookingId = bookingId,
                                                returnUrl = "$origin/payment-success",
                                                failUrl = "$origin/payment-failure",
                                            )
                                        },
                                        onSignContract = { bookingId, counterpartyUserId ->
                                            val role =
                                                bookingPaymentById[bookingId]
                                                    ?.signContractChatRole(counterpartyUserId)
                                                    ?.toFunnelRole()
                                            if (role != null) {
                                                lastChatSignRole = role
                                                reachYandexGoalContractSignClick(
                                                    source = ContractFunnelSource.Chat,
                                                    role = role,
                                                    bookingId = bookingId,
                                                )
                                            }
                                            viewModel.signContract(
                                                bookingId = bookingId,
                                                counterpartyUserId = counterpartyUserId,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                Div({
                    attr("id", "chat-composer")
                    style {
                        display(DisplayStyle.Flex)
                        flexDirection(FlexDirection.Row)
                        alignItems(AlignItems.Center)
                        gap(10.px)
                        padding(12.px, 12.px)
                        width(100.percent)
                        maxWidth(100.percent)
                        minWidth(0.px)
                        flexShrink(0)
                        property("box-sizing", "border-box")
                        property("overflow-x", "hidden")
                        backgroundColor(CSSColors.White)
                        property("border-top", "1px solid ${CSSColors.Gray6String}")
                        borderRadius(0.px, 0.px, 16.px, 16.px)
                    }
                }) {
                    Input(InputType.Text) {
                        value(messageText)
                        onInput { messageText = it.target.value }
                        onKeyDown { event ->
                            if (event.key == "Enter") {
                                event.preventDefault()
                                if (messageText.isNotBlank()) {
                                    viewModel.sendMessage(messageText.trim())
                                    messageText = ""
                                }
                            }
                        }
                        placeholder("Написать сообщение…")
                        style {
                            flex(1)
                            minWidth(0.px)
                            width(100.percent)
                            property("box-sizing", "border-box")
                            padding(12.px, 16.px)
                            property("border", "1px solid ${CSSColors.Gray6String}")
                            borderRadius(16.px)
                            fontSize(15.px)
                            lineHeight("1.4")
                            fontFamily("Roboto, sans-serif")
                            backgroundColor(CSSColors.Gray7)
                            color(CSSColors.Black)
                            property("outline", "none")
                        }
                    }
                    org.jetbrains.compose.web.dom.Button({
                        if (isSending || messageText.isBlank()) disabled()
                        onClick {
                            if (messageText.isNotBlank()) {
                                viewModel.sendMessage(messageText.trim())
                                messageText = ""
                            }
                        }
                        style {
                            flexShrink(0)
                            height(44.px)
                            padding(0.px, 18.px)
                            backgroundColor(CSSColors.Blue)
                            color(CSSColors.White)
                            property("border", "none")
                            borderRadius(16.px)
                            cursor(if (isSending || messageText.isBlank()) "default" else "pointer")
                            fontSize(15.px)
                            fontWeight("500")
                            fontFamily("Roboto, sans-serif")
                            whiteSpace("nowrap")
                            property("opacity", if (isSending || messageText.isBlank()) "0.55" else "1")
                            property("transition", "opacity 0.15s ease, background-color 0.15s ease")
                        }
                    }) {
                        Text(if (isSending) "…" else "Отправить")
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatPageShell(content: @Composable () -> Unit) {
    Div({
        classes("drivebit-chat-shell")
        style {
            width(100.percent)
            minHeight(100.percent)
            property("min-height", "calc(100vh - 150px)")
            backgroundColor(CSSColors.Gray7)
            paddingTop(24.px)
            paddingBottom(32.px)
            paddingLeft(16.px)
            paddingRight(16.px)
            property("box-sizing", "border-box")
            display(DisplayStyle.Flex)
            justifyContent(JustifyContent.Center)
            fontFamily("Roboto, sans-serif")
        }
    }) {
        Div({
            classes("drivebit-chat-card")
            style {
                width(100.percent)
                maxWidth(800.px)
                minWidth(0.px)
                property("height", "calc(100vh - 198px)")
                property("min-height", "480px")
                display(DisplayStyle.Flex)
                flexDirection(FlexDirection.Column)
                backgroundColor(CSSColors.White)
                borderRadius(24.px)
                padding(20.px, 20.px, 16.px)
                property("box-sizing", "border-box")
                property("overflow", "hidden")
                property("box-shadow", "0 8px 32px rgba(21, 32, 50, 0.06)")
                property("border", "1px solid ${CSSColors.Gray6String}")
                fontFamily("Roboto, sans-serif")
            }
        }) {
            content()
        }
    }
}

@Composable
private fun MessageBubble(
    message: MessageDto,
    participantId: String? = null,
    participantName: String? = null,
    participantAvatarUrl: String? = null,
    bookingForPay: BookingDTO? = null,
    bookingById: Map<String, BookingDTO> = emptyMap(),
    isPaying: Boolean = false,
    signActionInProgress: Set<String> = emptySet(),
    onPrepayBooking: (String) -> Unit = {},
    onPayBooking: (String) -> Unit = {},
    onPayExtension: (String) -> Unit = {},
    onSignContract: (bookingId: String, counterpartyUserId: String) -> Unit = { _, _ -> },
) {
    val isSystemMessage = message.isSystemMessage
    val senderId = message.sender?.id
    val isOwnMessage = participantId != null && senderId != null && senderId != participantId
    val senderName =
        when {
            isSystemMessage -> ""
            isOwnMessage -> "Вы"
            else -> message.sender?.name?.takeIf { it.isNotBlank() } ?: ""
        }
    val text = message.text?.takeIf { it.isNotBlank() } ?: ""
    val timeStr = runCatching { mapIso8601ToTimeString(message.createdAt) }.getOrElse { "" }

    if (isSystemMessage) {
        val bookingIdForPay = message.payBookingIdForAction()
        val bookingIdForContract = message.contractBookingIdForAction()
        val reviewCarId = message.leaveReviewCarIdForAction(bookingById)
        val reviewBookingId = message.leaveReviewBookingIdForAction()
        val showReviewForCar = message.isLeaveReviewForCarAction()
        val showReviewForRenter = message.shouldShowLeaveReviewForRenter()
        val showOpenDeals = message.shouldShowOpenDealsAction()
        val systemMessageText =
            if (showOpenDeals) {
                message.textWithoutOpenDealsPhrase()
            } else {
                text.ifBlank { "Системное сообщение" }
            }
        val payButtonVm = createButtonViewModel()
        val contractButtonVm = createButtonViewModel()
        val signContractButtonVm = createButtonViewModel()
        val reviewCarButtonVm = createButtonViewModel()
        val reviewRenterButtonVm = createButtonViewModel()
        val openDealsButtonVm = createButtonViewModel()
        val bookingForContract = bookingIdForContract?.let { bookingById[it] }
        val showSignContract =
            bookingIdForContract != null &&
                participantId != null &&
                bookingForContract?.canShowSignContractInChat(participantId) == true
        val isSigningContract = bookingIdForContract != null && bookingIdForContract in signActionInProgress
        LaunchedEffect(isPaying) {
            payButtonVm.setState(if (isPaying) ButtonState.Loading else ButtonState.Enabled)
        }
        LaunchedEffect(isSigningContract) {
            signContractButtonVm.setState(
                if (isSigningContract) ButtonState.Loading else ButtonState.Enabled,
            )
        }
        LaunchedEffect(reviewCarId) {
            reviewCarButtonVm.setState(
                when {
                    reviewCarId != null -> ButtonState.Enabled
                    showReviewForCar -> ButtonState.Loading
                    else -> ButtonState.Disabled
                },
            )
        }
        Div({
            style {
                display(DisplayStyle.Flex)
                justifyContent(JustifyContent.Center)
                width(100.percent)
                maxWidth(100.percent)
                minWidth(0.px)
                property("box-sizing", "border-box")
                padding(2.px, 4.px)
            }
        }) {
            Div({
                style {
                    padding(12.px, 16.px)
                    backgroundColor(CSSColors.White)
                    borderRadius(16.px)
                    textAlign("center")
                    color(CSSColors.Gray600)
                    fontSize(14.px)
                    lineHeight("1.45")
                    fontFamily("Roboto, sans-serif")
                    width(100.percent)
                    maxWidth(100.percent)
                    property("box-sizing", "border-box")
                    property("overflow-wrap", "anywhere")
                    property("border", "1px solid ${CSSColors.Gray6String}")
                    property("box-shadow", "0 2px 8px rgba(21, 32, 50, 0.04)")
                }
            }) {
                Column(
                    gap = 10.px,
                    modifier = {
                        width(100.percent)
                        alignItems(AlignItems.Center)
                    },
                ) {
                    MessageTextWithDealsLink(text = systemMessageText)
                    if (showOpenDeals) {
                        Div({
                            style {
                                width(100.percent)
                                maxWidth(280.px)
                            }
                        }) {
                            ActionButton(
                                text = AWAITING_OWNER_CONFIRMATION_PHRASE.trimEnd('.'),
                                enabledColor = CSSColors.Blue,
                                viewModel = openDealsButtonVm,
                                onClick = {
                                    window.location.href = "/my-deals"
                                },
                            )
                        }
                    }
                    if (bookingIdForPay != null) {
                        val payExtension = message.isPayExtensionAction()
                        val fullPayLabel =
                            when {
                                payExtension ->
                                    bookingForPay?.let { booking ->
                                        "Оплатить продление (${booking.pendingExtensionAmountRub()} ₽)"
                                    } ?: "Оплатить продление"
                                else ->
                                    bookingForPay?.let { booking ->
                                        "${booking.renterFullOrBalancePaymentLabel()} (${booking.renterFullOrBalanceAmountRub()} ₽)"
                                    } ?: "Оплатить"
                            }
                        Column(gap = 8.px, modifier = { width(100.percent); maxWidth(280.px) }) {
                            if (!payExtension && bookingForPay?.canPayPrepayment == true) {
                                ActionButton(
                                    text = bookingForPay.prepaymentButtonLabel(),
                                    enabledColor = CSSColors.Blue,
                                    viewModel = payButtonVm,
                                    onClick = { onPrepayBooking(bookingIdForPay) },
                                )
                            }
                            ActionButton(
                                text = fullPayLabel,
                                enabledColor = CSSColors.Blue,
                                viewModel = payButtonVm,
                                onClick = {
                                    if (payExtension) {
                                        onPayExtension(bookingIdForPay)
                                    } else {
                                        onPayBooking(bookingIdForPay)
                                    }
                                },
                            )
                        }
                    }
                    if (bookingIdForContract != null) {
                        Div({
                            style {
                                width(100.percent)
                                maxWidth(280.px)
                            }
                        }) {
                            ActionButton(
                                text = "Скачать договор",
                                enabledColor = CSSColors.Blue,
                                viewModel = contractButtonVm,
                                onClick = {
                                    reachYandexGoalContractDownloadClick(
                                        source = ContractFunnelSource.Chat,
                                        bookingId = bookingIdForContract,
                                    )
                                    window.location.href = contractDownloadPagePath(bookingIdForContract)
                                },
                            )
                        }
                    }
                    if (showSignContract) {
                        Div({
                            style {
                                width(100.percent)
                                maxWidth(280.px)
                            }
                        }) {
                            ActionButton(
                                text = if (isSigningContract) "Подписание..." else "Подписать договор",
                                enabledColor = CSSColors.Blue,
                                viewModel = signContractButtonVm,
                                onClick = {
                                    onSignContract(bookingIdForContract!!, participantId!!)
                                },
                            )
                        }
                    }
                    if (showReviewForCar) {
                        Div({
                            style {
                                width(100.percent)
                                maxWidth(280.px)
                            }
                        }) {
                            ActionButton(
                                text = if (reviewCarId != null) "Оставить отзыв" else "Загрузка…",
                                enabledColor = CSSColors.Blue,
                                viewModel = reviewCarButtonVm,
                                onClick = {
                                    reviewCarId?.let { carId ->
                                        window.location.href = leaveReviewPagePath(carId, reviewBookingId)
                                    }
                                },
                            )
                        }
                    }
                    if (showReviewForRenter) {
                        Div({
                            style {
                                width(100.percent)
                                maxWidth(280.px)
                            }
                        }) {
                            ActionButton(
                                text = "Оставить отзыв об арендаторе",
                                enabledColor = CSSColors.Blue,
                                viewModel = reviewRenterButtonVm,
                                onClick = {
                                    window.location.href = "/my-deals"
                                },
                            )
                        }
                    }
                }
            }
        }
        return
    }

    val showOpponentAvatar = !isOwnMessage && participantId != null
    val bubbleBg = if (isOwnMessage) Color("#E8F0FF") else CSSColors.White
    val nameLabel = if (isOwnMessage) "" else senderName

    Div({
        style {
            display(DisplayStyle.Flex)
            flexDirection(FlexDirection.Row)
            alignItems(AlignItems.FlexEnd)
            justifyContent(if (isOwnMessage) JustifyContent.FlexEnd else JustifyContent.FlexStart)
            gap(8.px)
            width(100.percent)
            maxWidth(100.percent)
            minWidth(0.px)
            property("box-sizing", "border-box")
        }
    }) {
        if (showOpponentAvatar) {
            ParticipantAvatar(
                userId = participantId,
                name = participantName?.takeIf { it.isNotBlank() } ?: "Собеседник",
                initialAvatarUrl = participantAvatarUrl,
                size = 32.px,
            )
        }
        Div({
            style {
                padding(10.px, 14.px)
                backgroundColor(bubbleBg)
                if (isOwnMessage) {
                    borderRadius(16.px, 16.px, 4.px, 16.px)
                } else {
                    borderRadius(16.px, 16.px, 16.px, 4.px)
                    property("border", "1px solid ${CSSColors.Gray6String}")
                }
                minWidth(0.px)
                property("max-width", if (showOpponentAvatar) "calc(100% - 40px)" else "78%")
                property("box-sizing", "border-box")
                property("overflow-wrap", "anywhere")
                property("box-shadow", "0 2px 8px rgba(21, 32, 50, 0.05)")
            }
        }) {
            Column(
                gap = 4.px,
                modifier = {
                    minWidth(0.px)
                    maxWidth(100.percent)
                    property("box-sizing", "border-box")
                },
            ) {
                if (nameLabel.isNotBlank()) {
                    Span({
                        style {
                            fontSize(12.px)
                            color(CSSColors.Blue)
                            fontWeight("600")
                            fontFamily("Roboto, sans-serif")
                        }
                    }) {
                        Text(nameLabel)
                    }
                }
                Span({
                    style {
                        fontSize(15.px)
                        lineHeight("1.45")
                        color(CSSColors.Black)
                        fontFamily("Roboto, sans-serif")
                        property("word-break", "break-word")
                        property("overflow-wrap", "anywhere")
                    }
                }) {
                    MessageTextWithDealsLink(text = text)
                }
                Span({
                    style {
                        fontSize(11.px)
                        color(CSSColors.Gray600)
                        alignSelf(AlignSelf.FlexEnd)
                        fontFamily("Roboto, sans-serif")
                    }
                }) {
                    Text(timeStr)
                }
            }
        }
    }
}
