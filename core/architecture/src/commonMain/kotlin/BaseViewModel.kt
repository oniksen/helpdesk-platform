import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * Базовая ViewModel с состоянием и одноразовыми эффектами.
 *
 * @param initialState Начальное состояние экрана.
 * @param errorTextMapper Резолвер пользовательских текстов ошибок, принадлежащий фиче.
 * Через него ViewModel получает готовый текст для UI и не работает с ресурсами напрямую.
 */
abstract class BaseViewModel<State, Effect>(
    private val initialState: State,
    protected val errorTextMapper: ErrorTextMapper,
) {
    protected val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    val uiState: StateFlow<State>
        field = MutableStateFlow(initialState)
    val effect: SharedFlow<Effect>
        field = MutableSharedFlow<Effect>(
            replay = 1,
            extraBufferCapacity = 0,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )

    /**
     * Отправить новое [State] состояние в UI.
     *
     * @param block Использовать только для конструирования объекта, без чтения и записи
     * какого-либо mutable состояния ViewModel. Только в этом случае метод действительно потокобезопасен.
     * */
    protected fun updateState(block: State.() -> State) {
        uiState.update { block(uiState.value) }
    }

    /**
     * Отправить новое [Effect] состояние в UI.
     *
     * @param block Использовать только для конструирования объекта, без чтения и записи
     * какого-либо mutable состояния ViewModel. Только в этом случае метод действительно потокобезопасен.
     * */
    protected fun updateEffect(block: () -> Effect) {
        effect.tryEmit(block())
    }

    /**
     * Преобразовать [Throwable] в пользовательский текст через [errorTextMapper].
     */
    protected suspend fun Throwable.toUserMessage(): String = errorTextMapper.map(this)

    /**
     * Получить пользовательский текст по ключу ресурса [userMessageKey].
     */
    protected suspend fun userMessageOf(userMessageKey: String): String =
        errorTextMapper.map(userMessageKey)

    /**
     * Вернуть данные успешного ответа либо обработать ошибку и вернуть `null`.
     *
     * @param callableError Вызывается при [NetworkResult.Error] с полученным [AppException].
     * Тип ошибки сохраняется, чтобы ViewModel могла различать критические и некритические ошибки.
     */
    protected suspend fun <T> NetworkResult<T>.getResultOrSendEffect(
        callableError: suspend (AppException) -> Unit,
    ): T? {
        return when (this) {
            is NetworkResult.Success -> this.data
            is NetworkResult.Error -> {
                callableError(this.exception)
                null
            }
        }
    }
}
