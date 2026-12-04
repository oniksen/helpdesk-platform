package domain.model

internal data class ServiceUser(
    val id: Int,
    val name: String?,
    val surname: String?,
    val patronymic: String?,
    val services: List<Int>,
    val buildings: List<Int>,
    val accessLevel: String?,
    val groups: List<Int>,
) {
    val fullName: String
        get() = listOfNotNull(surname, name, patronymic)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")

    val shortName: String
        get() {
            val parts = mutableListOf<String>()
            surname?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add(it) }
            name?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("${it.first()}.") }
            patronymic?.trim()?.takeIf { it.isNotEmpty() }?.let { parts.add("${it.first()}.") }
            return parts.joinToString(" ")
        }
}
