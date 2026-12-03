package com.hitech.notify

import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import android.content.Context
import com.hitech.domain.model.Role

/** Receives instant pushes from the server (when Firebase is configured there). */
class PushService : FirebaseMessagingService() {

    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        val title = d["title"] ?: return
        val id = d["id"] ?: System.currentTimeMillis().toString()
        NotifyWorker.show(applicationContext, id, title, d["body"].orEmpty())
        NotifyWorker.remember(applicationContext, id)
    }

    override fun onNewToken(token: String) {
        PushRegistrar.register(applicationContext, token)
    }
}

object PushRegistrar {
    /** Sends this phone's push token to the server for the signed-in student. Safe to call often. */
    fun register(ctx: Context, knownToken: String? = null) {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val deps = EntryPointAccessors.fromApplication(ctx.applicationContext, NotifyWorker.Deps::class.java)
                val session = deps.tokens().session.first() ?: return@launch
                if (session.role != Role.STUDENT) return@launch
                val token = knownToken ?: run {
                    val d = kotlinx.coroutines.CompletableDeferred<String?>()
                    FirebaseMessaging.getInstance().token.addOnCompleteListener { t -> d.complete(if (t.isSuccessful) t.result else null) }
                    d.await()
                } ?: return@launch
                deps.repo().registerDevice(token)
            }
        }
    }
}
