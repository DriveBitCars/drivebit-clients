package my.drivebit.mobile.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import my.drivebit.utils.availableEndHourOptions
import my.drivebit.utils.bookingHourTimeOptionValues
import my.drivebit.utils.formatIsoDateForDisplay
import my.drivebit.utils.localDateAndTimeToIsoInstant
import my.drivebit.utils.matchOrFirstHourOption
import my.drivebit.utils.parseOccupancyIntervalsEpochMs
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalMaterial3Api::class, ExperimentalTime::class)
@Composable
fun ExtensionEndDateTimeField(
    currentEndAtIso: String,
    disabledDates: Set<String>,
    occupancyIntervals: List<Pair<String, String>>,
    onIsoChanged: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tz = remember { TimeZone.currentSystemDefault() }
    val allHours = remember { bookingHourTimeOptionValues() }
    val occupancyEpochMs =
        remember(occupancyIntervals) {
            parseOccupancyIntervalsEpochMs(occupancyIntervals)
        }

    val minDate =
        remember(currentEndAtIso) {
            runCatching {
                Instant
                    .parse(currentEndAtIso)
                    .toLocalDateTime(tz)
                    .date
            }.getOrElse {
                runCatching { LocalDate.parse(currentEndAtIso.take(10)) }.getOrNull()
            }
        }

    var selectedDateIso by remember { mutableStateOf<String?>(null) }
    var selectedTime by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var timeMenuExpanded by remember { mutableStateOf(false) }

    val hourOptions =
        remember(selectedDateIso, currentEndAtIso, occupancyEpochMs) {
            val date = selectedDateIso ?: return@remember emptyList()
            availableEndHourOptions(
                dateIso = date,
                startAtIso = currentEndAtIso,
                allHours = allHours,
                occupancy = occupancyEpochMs,
                timeZone = tz,
            )
        }

    LaunchedEffect(hourOptions, selectedDateIso) {
        val date =
            selectedDateIso ?: run {
                onIsoChanged(null)
                return@LaunchedEffect
            }
        if (hourOptions.isEmpty()) {
            selectedTime = null
            onIsoChanged(null)
            return@LaunchedEffect
        }
        val next = matchOrFirstHourOption(selectedTime, hourOptions) ?: return@LaunchedEffect
        selectedTime = next
        onIsoChanged(localDateAndTimeToIsoInstant(date, next, tz))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "по",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .clickable { showDatePicker = true },
            ) {
                OutlinedTextField(
                    value = selectedDateIso?.let { formatIsoDateForDisplay(it) }.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Дата окончания") },
                    placeholder = { Text("дата") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                )
            }
        }

        Box {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = selectedDateIso != null && hourOptions.isNotEmpty()) {
                            timeMenuExpanded = true
                        },
            ) {
                OutlinedTextField(
                    value = selectedTime.orEmpty(),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Время") },
                    placeholder = { Text(if (selectedDateIso == null) "сначала дата" else "нет времени") },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = false,
                )
            }
            DropdownMenu(
                expanded = timeMenuExpanded && hourOptions.isNotEmpty(),
                onDismissRequest = { timeMenuExpanded = false },
            ) {
                hourOptions.forEach { hour ->
                    DropdownMenuItem(
                        text = { Text(hour) },
                        onClick = {
                            selectedTime = hour
                            timeMenuExpanded = false
                            selectedDateIso?.let { date ->
                                onIsoChanged(localDateAndTimeToIsoInstant(date, hour, tz))
                            }
                        },
                    )
                }
            }
        }

        if (selectedDateIso != null && hourOptions.isEmpty()) {
            Text(
                text = "Нет доступного времени на эту дату",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }

    if (showDatePicker) {
        val initialMillis =
            selectedDateIso
                ?.let {
                    runCatching {
                        LocalDate.parse(it).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds()
                    }.getOrNull()
                }
                ?: minDate?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()
        val datePickerState =
            rememberDatePickerState(
                initialSelectedDateMillis = initialMillis,
                selectableDates =
                    object : SelectableDates {
                        override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                            val date =
                                Instant
                                    .fromEpochMilliseconds(utcTimeMillis)
                                    .toLocalDateTime(TimeZone.UTC)
                                    .date
                            if (minDate != null && date < minDate) return false
                            return date.toString() !in disabledDates
                        }
                    },
            )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val date =
                                Instant
                                    .fromEpochMilliseconds(millis)
                                    .toLocalDateTime(TimeZone.UTC)
                                    .date
                            selectedDateIso = date.toString()
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Выбрать")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Отмена")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
