package com.hitech.data.repository

import com.hitech.data.remote.ApiService
import com.hitech.data.remote.TeacherCreateRequest
import com.hitech.data.remote.TeacherUpdateRequest
import com.hitech.data.remote.UserDto
import com.hitech.data.remote.safeApiCall
import com.hitech.domain.Resource
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TeacherRepository @Inject constructor(private val api: ApiService) {
    suspend fun list(): Resource<List<UserDto>> = safeApiCall { api.listTeachers() }

    suspend fun create(fullName: String, username: String, password: String): Resource<UserDto> =
        safeApiCall { api.createTeacher(TeacherCreateRequest(fullName, username, password)) }

    suspend fun setActive(id: String, active: Boolean): Resource<UserDto> =
        safeApiCall { api.updateTeacher(id, TeacherUpdateRequest(active)) }

    suspend fun delete(id: String): Resource<Unit> = safeApiCall { api.deleteTeacher(id) }
}
