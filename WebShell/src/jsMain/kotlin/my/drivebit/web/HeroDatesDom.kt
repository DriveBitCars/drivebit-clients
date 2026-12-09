package my.drivebit.web

import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import my.drivebit.utils.HomeUrlParts
import my.drivebit.utils.buildCitySearchPath
import my.drivebit.utils.buildHomeUrl
import my.drivebit.utils.formatHeroDateDisplay
import my.drivebit.utils.heroEmptyEndPlaceholder
import my.drivebit.utils.heroEmptyStartPlaceholder
import my.drivebit.utils.parseHomeUrl

fun formatHeroDateDisplay(isoDate: String): String = my.drivebit.utils.formatHeroDateDisplay(isoDate)

fun heroEmptyPlaceholderToday(clock: Clock = Clock.System): LocalDate =
    clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date

fun buildHeroSearchUrl(
    startDate: String?,
    endDate: String?,
    citySlug: String = "moskva",
): String {
    val params = mutableListOf<String>()
    startDate?.takeIf { it.isNotEmpty() }?.let { params.add("startDate=${encodeURIComponent(it)}") }
    endDate?.takeIf { it.isNotEmpty() }?.let { params.add("endDate=${encodeURIComponent(it)}") }
    val query = params.joinToString("&").takeIf { it.isNotEmpty() }
    return buildCitySearchPath(citySlug, query)
}

private fun encodeURIComponent(value: String): String = js("encodeURIComponent")(value) as String

fun writeHeroDatesToQuery(
    startDate: String?,
    endDate: String?,
) {
    val current = parseHomeUrl(currentAppLocationHref())
    val updated =
        current.copy(
            startDate = startDate?.takeIf { it.isNotEmpty() },
            endDate = endDate?.takeIf { it.isNotEmpty() },
        )
    val newUrl = buildHomeUrl(updated)
    window.history.replaceState(null, "", newUrl)
    window.dispatchEvent(org.w3c.dom.CustomEvent("drivebit-hero-dates-changed"))
}

fun pushHomeUrl(parts: HomeUrlParts) {
    val newUrl = buildHomeUrl(parts)
    window.history.pushState(null, "", newUrl)
    window.dispatchEvent(org.w3c.dom.CustomEvent("drivebit-home-url-changed"))
}

fun replaceHomeUrl(parts: HomeUrlParts) {
    val newUrl = buildHomeUrl(parts)
    window.history.replaceState(null, "", newUrl)
    window.dispatchEvent(org.w3c.dom.CustomEvent("drivebit-home-url-changed"))
}

fun currentHomeUrlParts(): HomeUrlParts = parseHomeUrl(currentAppLocationHref())

fun updateHeroDateDomDisplays(
    startDate: String?,
    endDate: String?,
) {
    val today = heroEmptyPlaceholderToday()
    updateHeroDateDisplayElement(
        elementId = "drivebit-hero-start-display",
        isoDate = startDate,
        emptyPlaceholder = heroEmptyStartPlaceholder(today),
    )
    updateHeroDateDisplayElement(
        elementId = "drivebit-hero-end-display",
        isoDate = endDate,
        emptyPlaceholder = heroEmptyEndPlaceholder(today),
    )
}

private fun updateHeroDateDisplayElement(
    elementId: String,
    isoDate: String?,
    emptyPlaceholder: String,
) {
    val element = document.getElementById(elementId) ?: return
    if (isoDate.isNullOrEmpty()) {
        element.textContent = emptyPlaceholder
        element.classList.add("is-empty")
    } else {
        element.textContent = formatHeroDateDisplay(isoDate)
        element.classList.remove("is-empty")
    }
}

fun readHeroDatesFromQuery(): Pair<String?, String?> = parseHeroDatesFromQuery(window.location.search)

fun applyHeroDatesFromQueryToDom() {
    val (start, end) = readHeroDatesFromQuery()
    updateHeroDateDomDisplays(start, end)
}
