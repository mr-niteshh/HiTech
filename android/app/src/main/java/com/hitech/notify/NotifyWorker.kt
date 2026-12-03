package com.hitech.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.hitech.MainActivity
import com.hitech.data.local.TokenStore
import com.hitech.data.repository.SchoolRepository
import com.hitech.domain.Resource
import com.hitech.domain.model.Role
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Checks for new notifications roughly every 15 minutes (Android's minimum for background work)
 * and shows them as normal phone notifications. Students only.
 */
class NotifyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun repo(): SchoolRepository
        fun tokens(): TokenStore
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Deps::class.java)
        val session = deps.tokens().session.first() ?: return Result.success()
        if (session.role != Role.STUDENT) return Result.success()
        PushRegistrar.register(applicationContext) // keeps the server's copy of this phone's push token fresh

        val r = deps.repo().notifications(null, true, 20)
        if (r !is Resource.Success) return Result.success() // offline or signed out: try again next time

        val prefs = applicationContext.getSharedPreferences("hitech_notify", Context.MODE_PRIVATE)
        val items = r.data.items.sortedBy { it.id } // ids are time-ordered
        val last = prefs.getString("last_id", null)
        if (last == null) { // first run: remember what is already there, notify only about newer items
            prefs.edit().putString("last_id", items.lastOrNull()?.id ?: "").apply()
            return Result.success()
        }
        val fresh = items.filter { it.id > last }
        if (fresh.isEmpty()) return Result.success()

        for (n in fresh.takeLast(5)) show(applicationContext, n.id, n.title, n.body)
        prefs.edit().putString("last_id", fresh.last().id).apply()
        return Result.success()
    }

    companion object {
        const val CHANNEL = "hitech_alerts"

        /** Shows one phone notification (no-op when notifications are off or not permitted). */
        fun show(ctx: Context, id: String, title: String, body: String) {
            if (!canNotify(ctx)) return
            ensureChannel(ctx)
            val open = PendingIntent.getActivity(
                ctx, 0,
                Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val note = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(ctx).notify(id.hashCode(), note) } // SecurityException if revoked
        }

        /** Remembers the newest id that was shown so the periodic check does not repeat it. */
        fun remember(ctx: Context, id: String) {
            val prefs = ctx.getSharedPreferences("hitech_notify", Context.MODE_PRIVATE)
            val last = prefs.getString("last_id", null)
            if (last == null || id > last) prefs.edit().putString("last_id", id).apply()
        }

        fun canNotify(ctx: Context): Boolean =
            NotificationManagerCompat.from(ctx).areNotificationsEnabled() &&
                (Build.VERSION.SDK_INT < 33 ||
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

        fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "School alerts", NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { description = "Homework, attendance, notices and fee updates" },
                )
            }
        }

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<NotifyWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("hitech_notify", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
