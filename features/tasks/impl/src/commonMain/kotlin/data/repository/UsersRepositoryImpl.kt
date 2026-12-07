package data.repository

import KtorClient
import NetworkResult
import data.dto.ServiceUserDto
import data.mapper.toDomain
import domain.model.ServiceUser
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import io.ktor.http.*
import safeNetworkCall

internal class UsersRepositoryImpl(
    client: KtorClient,
) : UsersRepository {
    private val httpClient = client.baseInstance()
    private val cache = mutableMapOf<Int, List<ServiceUser>>()

    override suspend fun loadUsersByService(serviceId: Int): NetworkResult<List<ServiceUser>> {
        cache[serviceId]?.let { return NetworkResult.Success(it) }

        val result = safeNetworkCall {
            httpClient.get {
                expectSuccess = true
                url {
                    protocol = URLProtocol.HTTPS
                    host = KtorClient.DEFAULT_BASE_URL
                    path("help-desk", "v3", "users", "service", serviceId.toString())
                }
            }.body<List<ServiceUserDto>>().mapNotNull { it.toDomain() }
        }

        if (result is NetworkResult.Success) {
            cache[serviceId] = result.data
        }
        return result
    }
}
