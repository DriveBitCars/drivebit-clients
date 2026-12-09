package my.drivebit.viewmodels

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import my.drivebit.network.services.Car
import my.drivebit.network.services.OwnerBankCardApi
import my.drivebit.network.services.OwnerBankCardDto

data class OwnerBankCardUiState(
    val visible: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val current: OwnerBankCardDto? = null,
    val history: List<OwnerBankCardDto> = emptyList(),
    val cardNumberInput: String = "",
    val holderFullNameInput: String = "",
    val isEditing: Boolean = false,
    val error: String? = null,
)

interface OwnerBankCardViewModel {
    val state: StateFlow<OwnerBankCardUiState>

    fun load()

    fun updateCardNumber(value: String)

    fun updateHolderFullName(value: String)

    fun startEditing()

    fun cancelEditing()

    fun save()
}

class OwnerBankCardViewModelImpl(
    private val api: OwnerBankCardApi,
    private val carApi: Car,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
) : OwnerBankCardViewModel {
    private val _state = MutableStateFlow(OwnerBankCardUiState())
    override val state: StateFlow<OwnerBankCardUiState> = _state.asStateFlow()

    override fun load() {
        coroutineScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val myCars =
                runCatching { carApi.getMyCars() }
                    .getOrElse { emptyList() }
            if (myCars.isEmpty()) {
                _state.value = OwnerBankCardUiState(visible = false)
                return@launch
            }

            val current = runCatching { api.getCurrent() }.getOrElse { e ->
                _state.update {
                    it.copy(
                        visible = true,
                        isLoading = false,
                        error =
                            ErrorHandler.extractErrorMessage(
                                exception = e,
                                defaultNetworkError = "Ошибка сети",
                                defaultGenericError = "Не удалось загрузить карту",
                            ),
                    )
                }
                return@launch
            }
            val history = runCatching { api.getHistory() }.getOrDefault(emptyList())
            _state.update {
                it.copy(
                    visible = true,
                    isLoading = false,
                    current = current,
                    history = history.filterNot { card -> card.isCurrent },
                    cardNumberInput = "",
                    holderFullNameInput = current?.holderFullName.orEmpty(),
                    isEditing = current == null,
                    error = null,
                )
            }
        }
    }

    override fun updateCardNumber(value: String) {
        _state.update { it.copy(cardNumberInput = formatCardNumberInput(value)) }
    }

    override fun updateHolderFullName(value: String) {
        _state.update { it.copy(holderFullNameInput = value.take(200)) }
    }

    override fun startEditing() {
        val current = _state.value.current
        _state.update {
            it.copy(
                isEditing = true,
                cardNumberInput = "",
                holderFullNameInput = current?.holderFullName.orEmpty(),
                error = null,
            )
        }
    }

    override fun cancelEditing() {
        _state.update {
            it.copy(
                isEditing = it.current == null,
                cardNumberInput = "",
                holderFullNameInput = it.current?.holderFullName.orEmpty(),
                error = null,
            )
        }
    }

    override fun save() {
        val snapshot = _state.value
        if (snapshot.isSaving) return
        coroutineScope.launch {
            _state.update { it.copy(isSaving = true, error = null) }
            runCatching {
                api.setCurrent(
                    cardNumber = snapshot.cardNumberInput.filter { it.isDigit() },
                    holderFullName = snapshot.holderFullNameInput,
                )
            }.onSuccess { saved ->
                val history = runCatching { api.getHistory() }.getOrDefault(listOf(saved))
                _state.update {
                    it.copy(
                        isSaving = false,
                        current = saved,
                        history = history.filterNot { card -> card.isCurrent },
                        isEditing = false,
                        cardNumberInput = "",
                        holderFullNameInput = saved.holderFullName,
                        error = null,
                    )
                }
            }.onFailure { e ->
                _state.update {
                    it.copy(
                        isSaving = false,
                        error =
                            ErrorHandler.extractErrorMessage(
                                exception = e,
                                defaultNetworkError = "Ошибка сети",
                                defaultGenericError = "Не удалось сохранить карту",
                            ),
                    )
                }
            }
        }
    }

    companion object {
        fun formatCardNumberInput(value: String): String {
            val digits = value.filter { it.isDigit() }.take(16)
            return digits.chunked(4).joinToString(" ")
        }
    }
}
