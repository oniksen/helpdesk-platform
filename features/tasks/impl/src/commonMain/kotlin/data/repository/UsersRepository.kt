package data.repository

import NetworkResult
import domain.model.ServiceUser

internal interface UsersRepository {
    suspend fun loadUsersByService(serviceId: Int): NetworkResult<List<ServiceUser>>
}
