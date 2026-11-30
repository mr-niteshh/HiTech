package com.hitech.data.remote

import com.google.gson.JsonParser
import com.hitech.domain.Resource
import java.io.IOException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

suspend fun <T> safeApiCall(block: suspend () -> T): Resource<T> = try {
    Resource.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    Resource.Error(parseError(e))
} catch (e: IOException) {
    Resource.Error("Cannot reach the server. Check your internet connection.")
} catch (e: Exception) {
    Resource.Error("Something went wrong. Please try again.")
}

/** Backend always answers errors as {"detail": "readable message"}. */
private fun parseError(e: HttpException): String {
    val fallback = when (e.code()) {
        401 -> "Session expired. Please log in again."
        403 -> "You are not allowed to do this."
        404 -> "Not found."
        429 -> "Too many attempts. Please wait and try again."
        in 500..599 -> "Server error. Please try again later."
        else -> "Request failed (${e.code()})."
    }
    return try {
        val raw = e.response()?.errorBody()?.string().orEmpty()
        val detail = JsonParser.parseString(raw).asJsonObject.get("detail")
        if (detail != null && detail.isJsonPrimitive) detail.asString else fallback
    } catch (_: Exception) {
        fallback
    }
}
