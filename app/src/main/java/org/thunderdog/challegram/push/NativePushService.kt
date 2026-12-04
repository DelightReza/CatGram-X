/*
 * This file is a part of Telegram X
 * Copyright © 2014 (tgx-android@pm.me)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.thunderdog.challegram.push

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import org.drinkless.tdlib.TdApi
import org.thunderdog.challegram.BuildConfig
import org.thunderdog.challegram.R
import org.thunderdog.challegram.TDLib
import org.thunderdog.challegram.telegram.TdlibManager
import org.thunderdog.challegram.unsorted.AppContext
import org.thunderdog.challegram.unsorted.Settings
import tgx.bridge.DeviceTokenRetriever
import tgx.bridge.PushManagerBridge
import tgx.bridge.TokenRetrieverListener

class NativePushService : Service() {

    companion object {
        private const val CHANNEL_ID = "native_push"
        private const val NOTIFICATION_ID = 1
        private const val TAG = "NativePushService"
    }

    private var isStarted = false
    private var deviceTokenRetriever: DeviceTokenRetriever? = null

    override fun onCreate() {
        super.onCreate()
        if (!BuildConfig.FOSS_BUILD) {
            stopSelf()
            return
        }
        createNotificationChannel()
        val showNotification = Settings.instance().getNewSetting(Settings.SETTING_FLAG_SHOW_PUSH_SERVICE_NOTIFICATION)
        if (showNotification) {
            startForeground(NOTIFICATION_ID, createNotification("Starting native push service..."))
        } else {
            // Use minimal notification to keep service alive without visible notification
            startForeground(NOTIFICATION_ID, createMinimalNotification())
        }
        initializePush()
    }

    private fun createMinimalNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.baseline_notifications_24)
            .setContentTitle("")
            .setContentText("")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setShowWhen(false)
            .setSilent(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "CatGram X Native Push",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Native push notification service for FOSS build"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_SECRET
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(text: String): Notification {
        val intent = Intent(this, org.thunderdog.challegram.MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.baseline_notifications_24)
            .setContentTitle(getString(R.string.AppName))
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .setShowWhen(false)
            .build()
    }

    private fun updateNotification(text: String) {
        val showNotification = Settings.instance().getNewSetting(Settings.SETTING_FLAG_SHOW_PUSH_SERVICE_NOTIFICATION)
        if (showNotification) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(NOTIFICATION_ID, createNotification(text))
        }
    }

    private fun initializePush() {
        AppContext.init(this)
        PushManagerBridge.log("NativePushService: Initializing TDLib service instance")

        // Initialize TDLib service instance
        val tdlibManager = TdlibManager.serviceInstance()
        val serviceTdlib = tdlibManager.serviceTdlib()

        // Keep TDLib connection alive for push notifications
        serviceTdlib.incrementNotificationReferenceCount()

        // Get device token retriever
        deviceTokenRetriever = PushManagerBridge.onCreateNewTokenRetriever(this)

        // Check if token retriever is available
        if (deviceTokenRetriever?.isAvailable(this) == true) {
            deviceTokenRetriever?.initialize(this)
            retrieveDeviceToken()
        } else {
            val errorMsg = "No push token retriever available"
            TDLib.Tag.notifications(errorMsg)
            updateNotification("Error: $errorMsg")
            PushManagerBridge.error(errorMsg, null)
        }
    }

    private fun retrieveDeviceToken() {
        deviceTokenRetriever?.retrieveDeviceToken(this, object : TokenRetrieverListener {
            override fun onTokenRetrievalSuccess(token: TdApi.DeviceToken) {
                PushManagerBridge.log("NativePushService: Device token retrieved successfully")
                TdlibManager.instance().setDeviceToken(token)
                updateNotification("Native push active - token registered")
                // Keep service running
            }

            override fun onTokenRetrievalError(errorKey: String, e: Throwable?) {
                val errorMsg = "Failed to retrieve push token: $errorKey"
                TDLib.Tag.notifications(errorMsg, e)
                updateNotification("Error: $errorMsg")
                PushManagerBridge.error(errorMsg, e)
                // Show persistent error notification with retry action
                showErrorNotification(errorMsg)
            }
        })
    }

    private fun showErrorNotification(error: String) {
        val retryIntent = Intent(this, NativePushService::class.java)
        retryIntent.action = "RETRY_TOKEN"
        val retryPendingIntent = PendingIntent.getService(
            this, 1, retryIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.baseline_notifications_24)
            .setContentTitle("CatGram X Push Error")
            .setContentText(error)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .addAction(R.drawable.baseline_sync_24, "Retry", retryPendingIntent)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID + 1, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "RETRY_TOKEN") {
            retrieveDeviceToken()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        if (isStarted) {
            // Release TDLib reference
            try {
                val tdlibManager = TdlibManager.instance()
                tdlibManager.serviceTdlib().decrementNotificationReferenceCount()
            } catch (e: Exception) {
                Log.e(TAG, "Error releasing TDLib reference", e)
            }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
