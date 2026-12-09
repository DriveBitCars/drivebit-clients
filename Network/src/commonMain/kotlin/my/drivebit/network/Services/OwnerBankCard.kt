package my.drivebit.network.services

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNames
import my.drivebit.network.DEFAULT_BASE_URL
import my.drivebit.network.NetworkException
import my.drivebit.network.parseResponse

interface OwnerBankCardApi {
    suspend fun getCurrent(): OwnerBankCardDto?

    suspend fun getHistory(): List<OwnerBankCardDto>

    suspend fun setCurrent(
        cardNumber: String,
        holderFullName: String,
    ): OwnerBankCardDto
}

@Serializable
data class OwnerBankCardDto(
    @SerialName("id")
    @JsonNames("id", "Id")
    val id: String = "",
    @SerialName("cardNumber")
    @JsonNames("cardNumber", "CardNumber")
    val cardNumber: String = "",
    @SerialName("maskedCardNumber")
    @JsonNames("maskedCardNumber", "MaskedCardNumber")
    val maskedCardNumber: String = "",
    @SerialName("holderFullName")
    @JsonNames("holderFullName", "HolderFullName")
    val holderFullName: String = "",
    @SerialName("isCurrent")
    @JsonNames("isCurrent", "IsCurrent")
    val isCurrent: Boolean = false,
    @SerialName("createdAt")
    @JsonNames("createdAt", "CreatedAt")
    val createdAt: String = "",
    @SerialName("replacedAt")
    @JsonNames("replacedAt", "ReplacedAt")
    val replacedAt: String? = null,
)

@Serializable
data class UpsertOwnerBankCardRequest(
    @SerialName("cardNumber")
    val cardNumber: String,
    @SerialName("holderFullName")
    val holderFullName: String,
)

class OwnerBankCardApiImpl(
    private val httpClient: HttpClient,
) : OwnerBankCardApi {
    override suspend fun getCurrent(): OwnerBankCardDto? =
        try {
            httpClient.get("${DEFAULT_BASE_URL}OwnerBankCard/current").parseResponse()
        } catch (e: NetworkException) {
            if (e.statusCode == HttpStatusCode.NotFound) null else throw e
        }

    override suspend fun getHistory(): List<OwnerBankCardDto> {
        val response = httpClient.get("${DEFAULT_BASE_URL}OwnerBankCard/history")
        return response.parseResponse()
    }

    override suspend fun setCurrent(
        cardNumber: String,
        holderFullName: String,
    ): OwnerBankCardDto {
        val response =
            httpClient.put("${DEFAULT_BASE_URL}OwnerBankCard/current") {
                contentType(ContentType.Application.Json)
                setBody(UpsertOwnerBankCardRequest(cardNumber = cardNumber, holderFullName = holderFullName))
            }
        return response.parseResponse()
    }
}
