package com.hitech.utils

import com.hitech.data.remote.UserDto

/** "Class 10-A • Roll 12" */
fun UserDto.classLabel(): String {
    val parts = mutableListOf<String>()
    if (!className.isNullOrBlank()) parts += "Class $className" + (section?.let { "-$it" } ?: "")
    if (!rollNo.isNullOrBlank()) parts += "Roll $rollNo"
    return parts.joinToString(" • ")
}
