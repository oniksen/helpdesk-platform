package domain.model

internal data class Sort(
    val param: SortParam,
    val order: Order = Order.ASC,
)