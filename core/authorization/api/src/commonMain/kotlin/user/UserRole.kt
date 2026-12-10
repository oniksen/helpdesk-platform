package user

enum class UserRole(val description: String) {
    EMPLOYEE("Работник"),
    DISPATCHER("Диспетчер"),
    MANAGER("Менеджер"),
    DEPARTMENT_HEAD("Руководитель отдела"),
    COMPANY_DIRECTOR("Директор компании"),
    HOLDING_DIRECTOR("Директор холдинга"),
}