package my.drivebit.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.browser.document
import kotlinx.browser.window
import my.drivebit.design.CSSColors
import my.drivebit.network.services.CarItem
import my.drivebit.web.buildCarDetailUrl
import org.jetbrains.compose.web.attributes.disabled
import org.jetbrains.compose.web.css.AlignItems
import org.jetbrains.compose.web.css.DisplayStyle
import org.jetbrains.compose.web.css.JustifyContent
import org.jetbrains.compose.web.css.Position
import org.jetbrains.compose.web.css.alignItems
import org.jetbrains.compose.web.css.backgroundColor
import org.jetbrains.compose.web.css.borderRadius
import org.jetbrains.compose.web.css.color
import org.jetbrains.compose.web.css.cursor
import org.jetbrains.compose.web.css.display
import org.jetbrains.compose.web.css.fontSize
import org.jetbrains.compose.web.css.fontWeight
import org.jetbrains.compose.web.css.height
import org.jetbrains.compose.web.css.justifyContent
import org.jetbrains.compose.web.css.left
import org.jetbrains.compose.web.css.marginBottom
import org.jetbrains.compose.web.css.marginTop
import org.jetbrains.compose.web.css.percent
import org.jetbrains.compose.web.css.position
import org.jetbrains.compose.web.css.px
import org.jetbrains.compose.web.css.right
import org.jetbrains.compose.web.css.top
import org.jetbrains.compose.web.css.width
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLElement
import org.w3c.dom.events.Event

private const val SIMILAR_TRACK_ID = "db-similar-cars-track"
private const val SIMILAR_MOBILE_SENTINEL_ID = "db-similar-cars-sentinel"

@Composable
@Suppress("FunctionName")
fun SimilarCarsSection(
    cars: List<CarItem>,
    loading: Boolean = false,
    loadingMore: Boolean = false,
    hasMore: Boolean = false,
    startDate: String? = null,
    endDate: String? = null,
    onLoadMore: () -> Unit = {},
) {
    if (!loading && cars.isEmpty()) {
        return
    }

    var viewportWidth by remember { mutableStateOf(window.innerWidth) }
    DisposableEffect(Unit) {
        val onResize: (Event) -> Unit = { viewportWidth = window.innerWidth }
        window.addEventListener("resize", onResize)
        onDispose { window.removeEventListener("resize", onResize) }
    }

    val useCarousel = viewportWidth > 700
    val visibleCount =
        when {
            viewportWidth > 1100 -> 3
            viewportWidth > 700 -> 2
            else -> 1
        }

    Column(
        gap = 16.px,
        attrs = {
            classes("db-similar-cars")
            style {
                width(100.percent)
                marginTop(8.px)
            }
        },
    ) {
        H3({
            style {
                marginBottom(0.px)
                fontSize(22.px)
                fontWeight(600)
                color(CSSColors.Black)
            }
        }) {
            Text("Похожие автомобили")
        }

        when {
            loading && cars.isEmpty() -> {
                if (useCarousel) {
                    SimilarCarsSkeletonRow(count = visibleCount)
                } else {
                    CarsGridSkeleton(cardCount = 3)
                }
            }

            useCarousel -> {
                SimilarCarsCarousel(
                    cars = cars,
                    visibleCount = visibleCount,
                    loadingMore = loadingMore,
                    hasMore = hasMore,
                    startDate = startDate,
                    endDate = endDate,
                    onLoadMore = onLoadMore,
                )
            }

            else -> {
                CarsGrid(
                    cars = cars,
                    carHref = { car ->
                        buildCarDetailUrl(
                            carId = car.id,
                            startDate = startDate,
                            endDate = endDate,
                        )
                    },
                )
                if (loadingMore) {
                    CarsGridSkeleton(cardCount = 3)
                }
                Div({ attr("id", SIMILAR_MOBILE_SENTINEL_ID) })
                DisposableEffect(hasMore, loadingMore, cars.size) {
                    if (!hasMore) {
                        return@DisposableEffect onDispose { }
                    }
                    val onScroll: (Event) -> Unit = {
                        if (!loadingMore) {
                            val sentinel =
                                document.getElementById(SIMILAR_MOBILE_SENTINEL_ID) as? HTMLElement
                            if (sentinel != null) {
                                val rect = sentinel.getBoundingClientRect()
                                if (rect.top < window.innerHeight + 240) {
                                    onLoadMore()
                                }
                            }
                        }
                    }
                    window.addEventListener("scroll", onScroll, true)
                    onScroll(js("{}").unsafeCast<Event>())
                    onDispose {
                        window.removeEventListener("scroll", onScroll, true)
                    }
                }
            }
        }
    }
}

@Composable
@Suppress("FunctionName")
private fun SimilarCarsSkeletonRow(count: Int) {
    Div({
        classes("db-similar-cars__track", "db-similar-cars__track--skeleton")
        attr("data-visible-count", count.toString())
        attr("role", "status")
        attr("aria-label", "Загрузка похожих автомобилей")
    }) {
        repeat(count) {
            SimilarCarsSkeletonCard()
        }
    }
}

@Composable
@Suppress("FunctionName")
private fun SimilarCarsSkeletonCard() {
    Div({
        classes("db-similar-cars__slide", "db-similar-cars__skeleton-card")
        attr("aria-hidden", "true")
    }) {
        Div({ classes("drivebit-cars-grid-static__image") })
        Div({
            classes(
                "drivebit-cars-grid-static__line",
                "drivebit-cars-grid-static__line--title",
            )
        })
        Div({
            classes(
                "drivebit-cars-grid-static__line",
                "drivebit-cars-grid-static__line--price",
            )
        })
    }
}

@Composable
@Suppress("FunctionName")
private fun SimilarCarsCarousel(
    cars: List<CarItem>,
    visibleCount: Int,
    loadingMore: Boolean,
    hasMore: Boolean,
    startDate: String?,
    endDate: String?,
    onLoadMore: () -> Unit,
) {
    var canScrollLeft by remember { mutableStateOf(false) }
    var canScrollRight by remember { mutableStateOf(cars.size > visibleCount || hasMore) }

    fun track(): HTMLElement? = document.getElementById(SIMILAR_TRACK_ID) as? HTMLElement

    fun updateArrows() {
        val el = track() ?: return
        val maxScroll = (el.scrollWidth - el.clientWidth).coerceAtLeast(0)
        canScrollLeft = el.scrollLeft > 2
        canScrollRight = el.scrollLeft < maxScroll - 2 || hasMore
        if (hasMore && !loadingMore && el.scrollLeft >= maxScroll - 48) {
            onLoadMore()
        }
    }

    fun scrollByPage(direction: Int) {
        val el = track() ?: return
        val maxScroll = (el.scrollWidth - el.clientWidth).coerceAtLeast(0)
        if (direction > 0 && el.scrollLeft >= maxScroll - 8 && hasMore) {
            onLoadMore()
        }
        el.scrollBy(el.clientWidth.toDouble() * direction, 0.0)
        window.setTimeout({ updateArrows() }, 350)
    }

    DisposableEffect(cars.size, visibleCount, hasMore, loadingMore) {
        val el = track()
        val onScroll: (Event) -> Unit = { updateArrows() }
        el?.addEventListener("scroll", onScroll)
        window.setTimeout({ updateArrows() }, 0)
        onDispose {
            el?.removeEventListener("scroll", onScroll)
        }
    }

    Div({
        classes("db-similar-cars__viewport")
        style {
            position(Position.Relative)
            width(100.percent)
        }
    }) {
        Div({
            attr("id", SIMILAR_TRACK_ID)
            classes("db-similar-cars__track")
            attr("data-visible-count", visibleCount.toString())
        }) {
            cars.forEachIndexed { index, car ->
                Div({
                    classes("db-similar-cars__slide")
                }) {
                    CarItemSmall(
                        car = car,
                        href =
                            buildCarDetailUrl(
                                carId = car.id,
                                startDate = startDate,
                                endDate = endDate,
                            ),
                        gridIndex = index,
                    )
                }
            }
            if (loadingMore) {
                repeat(visibleCount) {
                    SimilarCarsSkeletonCard()
                }
            }
        }

        if (cars.size > visibleCount || hasMore) {
            SimilarCarsArrowButton(
                direction = -1,
                enabled = canScrollLeft,
                onClick = { scrollByPage(-1) },
            )
            SimilarCarsArrowButton(
                direction = 1,
                enabled = canScrollRight,
                onClick = { scrollByPage(1) },
            )
        }
    }
}

@Composable
@Suppress("FunctionName")
private fun SimilarCarsArrowButton(
    direction: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val isLeft = direction < 0
    Button({
        classes("db-similar-cars__arrow")
        if (isLeft) {
            classes("db-similar-cars__arrow--left")
        } else {
            classes("db-similar-cars__arrow--right")
        }
        if (!enabled) {
            disabled()
        }
        onClick {
            it.preventDefault()
            if (enabled) {
                onClick()
            }
        }
        style {
            position(Position.Absolute)
            top(40.percent)
            if (isLeft) {
                left((-18).px)
            } else {
                right((-18).px)
            }
            width(40.px)
            height(40.px)
            borderRadius(50.percent)
            backgroundColor(CSSColors.White)
            display(DisplayStyle.Flex)
            alignItems(AlignItems.Center)
            justifyContent(JustifyContent.Center)
            cursor(if (enabled) "pointer" else "default")
            property("border", "1px solid ${CSSColors.Gray6String}")
            property("box-shadow", "0 4px 12px rgba(21, 32, 50, 0.12)")
            property("z-index", "2")
            property("transform", "translateY(-50%)")
            if (!enabled) {
                property("opacity", "0.4")
            }
        }
    }) {
        Div({
            style {
                width(10.px)
                height(10.px)
                property("border-top", "2px solid ${CSSColors.BlackString}")
                property("border-right", "2px solid ${CSSColors.BlackString}")
                property(
                    "transform",
                    if (isLeft) "rotate(-135deg)" else "rotate(45deg)",
                )
                if (isLeft) {
                    property("margin-left", "3px")
                } else {
                    property("margin-right", "3px")
                }
            }
        })
    }
}
