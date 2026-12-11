package my.drivebit.network.services

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CarSimilarCarsTest {
    @Test
    fun `getSimilarCars parses paged result and forwards page and booking dates`() =
        runTest {
            var requestedUrl = ""
            val engine =
                MockEngine { request ->
                    requestedUrl = request.url.toString()
                    respond(
                        content =
                            """
                            {
                              "items": [
                                {
                                  "id": "car-2",
                                  "year": 2021,
                                  "dailyRate": 1200,
                                  "general": {
                                    "brandName": "Kia",
                                    "modelName": "Rio",
                                    "year": 2021,
                                    "seats": 5,
                                    "mileage": 1000,
                                    "address": {}
                                  }
                                }
                              ],
                              "page": 2,
                              "pageSize": 5,
                              "totalCount": 12,
                              "totalPages": 3
                            }
                            """.trimIndent(),
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }
            val car: Car = CarImpl(httpClient)

            val result =
                car.getSimilarCars(
                    carId = "car-1",
                    page = 2,
                    pageSize = 5,
                    bookingStart = "2026-12-20T10:00:00Z",
                    bookingEnd = "2026-12-25T10:00:00Z",
                )

            assertEquals(1, result.items.size)
            assertEquals("car-2", result.items[0].id)
            assertEquals(2, result.page)
            assertEquals(3, result.totalPages)
            assertTrue(requestedUrl.contains("Car/car-1/similar"))
            assertTrue(requestedUrl.contains("page=2"))
            assertTrue(requestedUrl.contains("pageSize=5"))
            assertTrue(requestedUrl.contains("BookingStart="))
            assertTrue(requestedUrl.contains("BookingEnd="))
        }
}
