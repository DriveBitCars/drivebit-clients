package my.drivebit.components

data class BookingActionRowStyle(
    val flexWrap: String,
) {
    val wraps: Boolean get() = flexWrap != "nowrap"
}

fun bookingActionRowStyle(): BookingActionRowStyle =
    BookingActionRowStyle(
        flexWrap = "wrap",
    )
