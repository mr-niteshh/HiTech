package com.hitech.domain.model

enum class Role {
    TEACHER, STUDENT;

    companion object {
        fun from(value: String?): Role? = when (value) {
            "teacher" -> TEACHER
            "student" -> STUDENT
            else -> null
        }
    }
}

data class Session(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val username: String,
    val fullName: String,
    val role: Role,
    val isAdmin: Boolean = true,
)

data class Credentials(val username: String, val password: String)
