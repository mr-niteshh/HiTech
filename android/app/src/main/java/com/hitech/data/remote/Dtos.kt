package com.hitech.data.remote

import com.google.gson.annotations.SerializedName

data class LoginRequest(val username: String, val password: String)

data class RefreshRequest(@SerializedName("refresh_token") val refreshToken: String)

data class ChangePasswordRequest(
    @SerializedName("old_password") val oldPassword: String,
    @SerializedName("new_password") val newPassword: String,
)

data class UserDto(
    val id: String,
    val username: String,
    @SerializedName("full_name") val fullName: String,
    val role: String,
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("roll_no") val rollNo: String? = null,
    @SerializedName("class_name") val className: String? = null,
    val section: String? = null,
    @SerializedName("parent_phone") val parentPhone: String? = null,
)

data class TokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("refresh_token") val refreshToken: String,
    val user: UserDto,
)

data class PageDto<T>(
    val items: List<T>,
    val total: Int,
    val page: Int,
    @SerializedName("page_size") val pageSize: Int,
)

// Gson skips null fields, so optional fields are simply left out of the JSON body.
data class StudentCreateRequest(
    @SerializedName("full_name") val fullName: String,
    @SerializedName("roll_no") val rollNo: String,
    @SerializedName("class_name") val className: String,
    val section: String,
    @SerializedName("parent_phone") val parentPhone: String,
    val username: String,
    val password: String? = null,
)

data class StudentUpdateRequest(
    @SerializedName("full_name") val fullName: String? = null,
    @SerializedName("roll_no") val rollNo: String? = null,
    @SerializedName("class_name") val className: String? = null,
    val section: String? = null,
    @SerializedName("parent_phone") val parentPhone: String? = null,
    @SerializedName("is_active") val isActive: Boolean? = null,
)

data class StudentCreatedDto(
    val student: UserDto,
    @SerializedName("generated_password") val generatedPassword: String? = null,
)

data class PasswordResetRequest(@SerializedName("new_password") val newPassword: String? = null)

data class PasswordResetResponse(
    @SerializedName("generated_password") val generatedPassword: String? = null,
)

data class TeacherCreateRequest(
    @SerializedName("full_name") val fullName: String,
    val username: String,
    val password: String,
)

data class TeacherUpdateRequest(@SerializedName("is_active") val isActive: Boolean? = null)
