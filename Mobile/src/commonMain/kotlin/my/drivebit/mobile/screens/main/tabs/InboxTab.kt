package my.drivebit.mobile.screens.main.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.Tab
import cafe.adriel.voyager.navigator.tab.TabOptions
import kotlinx.coroutines.delay
import my.drivebit.mobile.screens.main.InspectionActScreen
import my.drivebit.network.services.BookingDTO
import my.drivebit.network.services.BookingStatusGroup
import my.drivebit.network.services.InspectionActType
import my.drivebit.network.services.canShowSignContractAsOwner
import my.drivebit.network.services.inspectionActTitle
import my.drivebit.network.services.ownerRenterPaymentSummaryLines
import my.drivebit.network.services.pendingExtensionAmountRub
import my.drivebit.network.services.visibleInspectionActTypes
import my.drivebit.ui.components.VerificationBadgeRow
import my.drivebit.ui.icons.Icons
import my.drivebit.ui.theme.DrivebitTheme
import my.drivebit.viewmodels.MyBookingsAsOwnerViewModel
import my.drivebit.viewmodels.VerificationLabels
import org.jetbrains.compose.ui.tooling.preview.Preview
import org.koin.compose.koinInject

object InboxTab : Tab {
    override val options: TabOptions
        @Composable
        get() {
            return TabOptions(
                index = 3u,
                title = "Мои сделки",
                icon = rememberVectorPainter(Icons.DealsIcon),
            )
        }

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel: MyBookingsAsOwnerViewModel = koinInject()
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

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(16.dp),
        ) {
            Text(
                text = "Мои сделки (${filteredBookings.size})",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (bookings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = statusGroupFilter == null,
                            onClick = { viewModel.setStatusGroupFilter(null) },
                            label = { Text("Все") },
                        )
                    }
                    items(BookingStatusGroup.entries) { group ->
                        FilterChip(
                            selected = statusGroupFilter == group,
                            onClick = {
                                viewModel.setStatusGroupFilter(
                                    if (statusGroupFilter == group) null else group,
                                )
                            },
                            label = { Text(group.label) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            when {
                isLoading && bookings.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
                bookings.isEmpty() && error != null -> {
                    Text(
                        text = error ?: "Ошибка",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                bookings.isEmpty() -> {
                    Text(
                        text = "У вас пока нет заявок на аренду",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                filteredBookings.isEmpty() -> {
                    Text(
                        text = "Нет сделок в выбранной группе",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> {
                    if (error != null) {
                        Text(
                            text = error ?: "Ошибка",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(filteredBookings, key = { it.id }) { booking ->
                            DealItemCard(
                                booking = booking,
                                isActionInProgress = booking.id in actionInProgress,
                                onConfirm = { viewModel.confirmBooking(booking.id) },
                                onDecline = { viewModel.declineBooking(booking.id) },
                                onAcceptExtension = { viewModel.acceptExtension(booking.id) },
                                onRejectExtension = { viewModel.rejectExtension(booking.id) },
                                onSignContract = { viewModel.signContractAsOwner(booking.id) },
                                onOpenInspectionAct = { type ->
                                    navigator.push(InspectionActScreen(booking.id, type))
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DealItemCard(
    booking: BookingDTO,
    isActionInProgress: Boolean,
    onConfirm: () -> Unit,
    onDecline: () -> Unit,
    onAcceptExtension: () -> Unit = {},
    onRejectExtension: () -> Unit = {},
    onSignContract: () -> Unit = {},
    onOpenInspectionAct: (InspectionActType) -> Unit = {},
) {
    val renterName = booking.renterName?.takeIf { it.isNotBlank() } ?: "Арендатор"
    val carName =
        listOfNotNull(booking.carBrandName, booking.carModelName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Автомобиль" }
    val dateRange = "${booking.startAt.take(10)} — ${booking.endAt.take(10)}"
    val canConfirmOrDecline =
        booking.status.equals("Pending", ignoreCase = true) ||
            booking.status.equals("AwaitingOwnerConfirmation", ignoreCase = true)
    val canSignContract = booking.canShowSignContractAsOwner()
    val visibleInspectionActs = booking.visibleInspectionActTypes()
    val canShowInspectionActs = visibleInspectionActs.isNotEmpty()
    val pendingExtension =
        booking.pendingExtensionEndAt?.takeIf { it.isNotBlank() }?.let { endAt ->
            val amount = booking.pendingExtensionAmountRub()
            "Продление до ${endAt.take(16)}" + if (amount > 0) " · $amount ₽" else ""
        }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = renterName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            VerificationBadgeRow(
                VerificationLabels.forBookingAsOwner(
                    isRenterVerified = booking.isRenterVerified,
                    isCarVerified = booking.isCarVerified,
                ),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = carName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = dateRange,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            booking.ownerRenterPaymentSummaryLines().forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = booking.statusTranslate?.takeIf { it.isNotBlank() } ?: booking.status,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (pendingExtension != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pendingExtension,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (canSignContract) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onSignContract,
                    enabled = !isActionInProgress,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (isActionInProgress) "Подписание..." else "Подписать договор")
                }
            }
            if ((booking.canAcceptExtension || booking.canRejectExtension) && !isActionInProgress) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (booking.canAcceptExtension) {
                        Button(
                            onClick = onAcceptExtension,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Принять продление")
                        }
                    }
                    if (booking.canRejectExtension) {
                        OutlinedButton(
                            onClick = onRejectExtension,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Отклонить продление")
                        }
                    }
                }
            }
            if (canConfirmOrDecline) {
                Spacer(modifier = Modifier.height(12.dp))
                if (isActionInProgress) {
                    Text(
                        text = "Обработка...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onConfirm,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Подтвердить")
                        }
                        OutlinedButton(
                            onClick = onDecline,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Отклонить")
                        }
                    }
                }
            }
            if (canShowInspectionActs) {
                Spacer(modifier = Modifier.height(12.dp))
                visibleInspectionActs.forEach { type ->
                    OutlinedButton(
                        onClick = { onOpenInspectionAct(type) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(inspectionActTitle(type))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
@Preview
fun InboxTabPreview() {
    DrivebitTheme {
        InboxTab.Content()
    }
}
