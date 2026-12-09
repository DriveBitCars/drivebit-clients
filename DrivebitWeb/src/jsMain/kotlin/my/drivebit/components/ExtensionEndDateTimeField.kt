@file:Suppress("ktlint:standard:no-wildcard-imports")

package my.drivebit.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import my.drivebit.design.CSSColors
import my.drivebit.design.CSSTypography
import my.drivebit.design.applyTypography
import my.drivebit.utils.availableEndHourOptions
import my.drivebit.utils.bookingHourTimeOptionValues
import my.drivebit.utils.formatIsoDateForDisplay
import my.drivebit.utils.localDateAndTimeToIsoInstant
import my.drivebit.utils.matchOrFirstHourOption
import my.drivebit.utils.parseOccupancyIntervalsEpochMs
import my.drivebit.viewmodels.DateTimeFieldViewModel
import org.jetbrains.compose.web.attributes.disabled
import org.jetbrains.compose.web.attributes.selected
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Img
import org.jetbrains.compose.web.dom.Option
import org.jetbrains.compose.web.dom.Select
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLSelectElement
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
@Composable
@Suppress("FunctionName")
fun ExtensionEndDateTimeField(
    currentEndAtIso: String,
    disabledDates: Set<String>,
    occupancyIntervals: List<Pair<String, String>>,
    onIsoChanged: (String?) -> Unit,
) {
    val viewModel = remember { DateTimeFieldViewModel() }
    val state by viewModel.state.collectAsState()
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
                    .toString()
            }.getOrElse { currentEndAtIso.take(10) }
        }

    val hourOptions =
        remember(state.date, currentEndAtIso, occupancyEpochMs) {
            val date = state.date ?: return@remember emptyList()
            availableEndHourOptions(
                dateIso = date,
                startAtIso = currentEndAtIso,
                allHours = allHours,
                occupancy = occupancyEpochMs,
                timeZone = tz,
            )
        }

    LaunchedEffect(hourOptions, state.date, state.time) {
        val date = state.date ?: return@LaunchedEffect
        if (hourOptions.isEmpty()) {
            onIsoChanged(null)
            return@LaunchedEffect
        }
        val next = matchOrFirstHourOption(state.time, hourOptions) ?: return@LaunchedEffect
        if (next != state.time) {
            viewModel.setTime(next)
        }
        onIsoChanged(localDateAndTimeToIsoInstant(date, next, tz))
    }

    val dateText = state.date?.let { formatIsoDateForDisplay(it) } ?: "дата"
    val timeSelectable = state.date != null && hourOptions.isNotEmpty()

    Div({
        style {
            border(1.px, LineStyle.Solid, CSSColors.Gray300)
            borderRadius(8.px)
            padding(12.px, 14.px)
            width(100.percent)
            property("box-sizing", "border-box")
        }
    }) {
        Row(alignItems = AlignItems.Center, gap = 8.px) {
            Span({
                style {
                    applyTypography(CSSTypography.Styles.body)
                    fontSize(CSSTypography.FontSize.sm)
                    fontWeight(CSSTypography.FontWeight.medium)
                    color(CSSColors.Blue)
                }
            }) {
                Text("по")
            }
            Div({
                style {
                    flex(1)
                    display(DisplayStyle.Flex)
                    gap(8.px)
                    flexWrap(FlexWrap.Wrap)
                }
            }) {
                Div({
                    style {
                        cursor("pointer")
                        padding(4.px, 8.px)
                        borderRadius(6.px)
                    }
                    onClick { viewModel.openCalendar() }
                }) {
                    Row(alignItems = AlignItems.Center, gap = 4.px) {
                        Span({
                            style {
                                applyTypography(CSSTypography.Styles.body)
                                fontSize(CSSTypography.FontSize.base)
                                fontWeight(CSSTypography.FontWeight.medium)
                                color(if (state.date != null) CSSColors.Black else CSSColors.Gray600)
                            }
                        }) {
                            Text(dateText)
                        }
                        Img(
                            src = "/images/arrow-bottom.svg",
                            alt = "",
                            attrs = {
                                style {
                                    width(12.px)
                                    height(8.px)
                                }
                            },
                        )
                    }
                }
                Select(
                    attrs = {
                        if (!timeSelectable) disabled()
                        onChange { event ->
                            val v = (event.target as HTMLSelectElement).value
                            val picked = v.takeIf { it.isNotBlank() }
                            viewModel.setTime(picked)
                            val date = state.date
                            if (date != null && picked != null) {
                                onIsoChanged(localDateAndTimeToIsoInstant(date, picked, tz))
                            } else {
                                onIsoChanged(null)
                            }
                        }
                        style {
                            minWidth(108.px)
                            padding(6.px, 8.px)
                            borderRadius(6.px)
                            border(1.px, LineStyle.Solid, CSSColors.Gray300)
                            applyTypography(CSSTypography.Styles.body)
                            fontSize(CSSTypography.FontSize.sm)
                            color(CSSColors.Black)
                            property("background-color", CSSColors.WhiteString)
                            cursor(if (timeSelectable) "pointer" else "not-allowed")
                            if (!timeSelectable) property("opacity", "0.6")
                        }
                    },
                ) {
                    val current = state.time.orEmpty()
                    if (hourOptions.isEmpty()) {
                        Option(value = "", attrs = { selected() }) {
                            Text("нет времени")
                        }
                    } else {
                        hourOptions.forEach { value ->
                            Option(
                                value = value,
                                attrs = {
                                    if (current == value) selected()
                                },
                            ) {
                                Text(value)
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.date != null && hourOptions.isEmpty()) {
        Span({
            style {
                applyTypography(CSSTypography.Styles.body)
                fontSize(CSSTypography.FontSize.xs)
                color(CSSColors.Red)
                marginTop(4.px)
            }
        }) {
            Text("Нет доступного времени на эту дату")
        }
    }

    BookingDatePickerForDateTime(
        label = "Новая дата окончания",
        viewModel = viewModel,
        minDate = minDate,
        disabledDates = disabledDates,
        defaultTime = "12:00",
        onDateTimeChanged = { date, time ->
            if (date == null || time == null) {
                onIsoChanged(null)
            } else {
                onIsoChanged(localDateAndTimeToIsoInstant(date, time, tz))
            }
        },
    )
}
