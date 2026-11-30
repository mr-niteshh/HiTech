package com.hitech.data.repository

import com.hitech.data.remote.ApiService
import com.hitech.data.remote.PageDto
import com.hitech.data.remote.PasswordResetRequest
import com.hitech.data.remote.StudentCreateRequest
import com.hitech.data.remote.StudentCreatedDto
import com.hitech.data.remote.StudentUpdateRequest
import com.hitech.data.remote.UserDto
import com.hitech.data.remote.safeApiCall
import com.hitech.domain.Resource
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StudentRepository @Inject constructor(private val api: ApiService) {

    suspend fun list(search: String?, className: String?, page: Int, pageSize: Int = 20): Resource<PageDto<UserDto>> =
        safeApiCall { api.listStudents(search?.trim()?.ifEmpty { null }, className, page, pageSize) }

    suspend fun classes(): Resource<List<String>> = safeApiCall { api.studentClasses() }

    suspend fun get(id: String): Resource<UserDto> = safeApiCall { api.getStudent(id) }

    suspend fun create(req: StudentCreateRequest): Resource<StudentCreatedDto> =
        safeApiCall { api.createStudent(req) }

    suspend fun update(id: String, req: StudentUpdateRequest): Resource<UserDto> =
        safeApiCall { api.updateStudent(id, req) }

    /** Returns the generated password when [newPassword] is null. */
    suspend fun resetPassword(id: String, newPassword: String?): Resource<String?> =
        when (val r = safeApiCall { api.resetStudentPassword(id, PasswordResetRequest(newPassword)) }) {
            is Resource.Error -> r
            is Resource.Success -> Resource.Success(r.data.generatedPassword ?: newPassword)
        }

    suspend fun delete(id: String): Resource<Unit> = safeApiCall { api.deleteStudent(id) }
}
