package com.hitech.data.repository

import com.hitech.data.local.TokenStore
import com.hitech.data.remote.ApiService
import com.hitech.data.remote.AuthApi
import com.hitech.data.remote.ChangePasswordRequest
import com.hitech.data.remote.LoginRequest
import com.hitech.data.remote.RefreshRequest
import com.hitech.data.remote.UserDto
import com.hitech.data.remote.safeApiCall
import com.hitech.domain.Resource
import com.hitech.domain.model.Role
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class AuthRepository @Inject constructor(
    private val authApi: AuthApi,
    private val api: ApiService,
    private val store: TokenStore,
) {
    suspend fun login(username: String, password: String, remember: Boolean): Resource<Unit> {
        return when (val r = safeApiCall { authApi.login(LoginRequest(username.trim().lowercase(), password)) }) {
            is Resource.Error -> r
            is Resource.Success -> {
                if (Role.from(r.data.user.role) == null) {
                    Resource.Error("This account type is not supported.")
                } else {
                    store.saveLogin(r.data, remember)
                    Resource.Success(Unit)
                }
            }
        }
    }

    suspend fun logout() {
        val s = store.session.first()
        if (s != null) safeApiCall { authApi.logout(RefreshRequest(s.refreshToken)) } // best effort
        store.clear()
    }

    suspend fun me(): Resource<UserDto> = safeApiCall { api.me() }

    suspend fun changePassword(old: String, new: String): Resource<Unit> {
        return when (val r = safeApiCall { api.changePassword(ChangePasswordRequest(old, new)) }) {
            is Resource.Error -> r
            is Resource.Success -> {
                store.saveTokens(r.data) // server rotated the tokens; stay signed in on this device
                Resource.Success(Unit)
            }
        }
    }
}
