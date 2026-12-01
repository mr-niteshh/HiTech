package com.hitech.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.hitech.domain.Resource
import kotlinx.coroutines.delay

/** Generic "something loaded from the server" state used by most screens. */
data class Load<T>(val data: T? = null, val loading: Boolean = true, val error: String? = null) {
    fun <R> map(f: (T) -> R): Load<R> = Load(data?.let(f), loading, error)
}

fun <T> Load<T>.with(r: Resource<T>): Load<T> = when (r) {
    is Resource.Success -> Load(r.data, loading = false, error = null)
    is Resource.Error -> Load(data, loading = false, error = r.message)
}

/** Shows a short message at the bottom, then asks the owner to clear it. */
@Composable
fun Toast(message: String?, onShown: () -> Unit) {
    if (message != null) {
        LaunchedEffect(message) {
            delay(2500)
            onShown()
        }
        BSnackbar(message)
    }
}
