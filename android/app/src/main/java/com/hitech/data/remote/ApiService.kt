package com.hitech.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Calls that need NO access token (and must never trigger a token refresh). */
interface AuthApi {
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): TokenResponse

    @POST("auth/refresh")
    suspend fun refresh(@Body body: RefreshRequest): TokenResponse

    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshRequest)
}

/** Calls made with the Bearer token; 401 triggers an automatic refresh + retry. */
interface ApiService {
    @GET("auth/me")
    suspend fun me(): UserDto

    @POST("auth/change-password")
    suspend fun changePassword(@Body body: ChangePasswordRequest): TokenResponse

    // ---- students (teacher only) ----
    @GET("students")
    suspend fun listStudents(
        @Query("search") search: String?,
        @Query("class_name") className: String?,
        @Query("page") page: Int,
        @Query("page_size") pageSize: Int,
    ): PageDto<UserDto>

    @GET("students/classes")
    suspend fun studentClasses(): List<String>

    @GET("students/{id}")
    suspend fun getStudent(@Path("id") id: String): UserDto

    @POST("students")
    suspend fun createStudent(@Body body: StudentCreateRequest): StudentCreatedDto

    @PATCH("students/{id}")
    suspend fun updateStudent(@Path("id") id: String, @Body body: StudentUpdateRequest): UserDto

    @POST("students/{id}/reset-password")
    suspend fun resetStudentPassword(
        @Path("id") id: String,
        @Body body: PasswordResetRequest,
    ): PasswordResetResponse

    @DELETE("students/{id}")
    suspend fun deleteStudent(@Path("id") id: String)

    // ---- teachers (teacher only) ----
    @GET("teachers")
    suspend fun listTeachers(): List<UserDto>

    @POST("teachers")
    suspend fun createTeacher(@Body body: TeacherCreateRequest): UserDto

    @PATCH("teachers/{id}")
    suspend fun updateTeacher(@Path("id") id: String, @Body body: TeacherUpdateRequest): UserDto

    @DELETE("teachers/{id}")
    suspend fun deleteTeacher(@Path("id") id: String)
}
