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
 *
 * File created on 05/04/2015 at 08:53
 */
package org.thunderdog.challegram

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.work.Configuration
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import org.thunderdog.challegram.push.FirebaseDeviceTokenRetriever
import org.thunderdog.challegram.push.NativePushService
import org.thunderdog.challegram.service.PushHandler
import org.thunderdog.challegram.telegram.TdlibManager
import org.thunderdog.challegram.unsorted.AppContext
import org.thunderdog.challegram.unsorted.DeviceTokenRetrieverInstance
import org.thunderdog.challegram.unsorted.Settings
import org.thunderdog.challegram.util.text.CodeHighlighter
import tgx.bridge.*
import tgx.extension.TelegramXExtension
import tgx.flavor.TgxApplication

class BaseApplication : TgxApplication(), Configuration.Provider {
  companion object {
    lateinit var scope: CoroutineScope
  }

  override fun onCreate() {
    super.onCreate()
    scope = MainScope()

    // For FOSS builds, use native push only; for Google builds, use Firebase with fallback
    val isFossBuild = BuildConfig.FOSS_BUILD
    val defaultTokenRetriever: DeviceTokenRetriever = if (isFossBuild) {
      // FOSS build: use native push token retriever (no Firebase)
      object : DeviceTokenRetriever("native-push") {
        override fun isAvailable(context: Context): Boolean = true
        override fun performInitialization(context: Context): Boolean = true
        override fun fetchDeviceToken(context: Context, listener: TokenRetrieverListener) {
          // Native push service handles token retrieval
          listener.onTokenRetrievalError("NATIVE_PUSH_PENDING", null)
        }
      }
    } else {
      // Google build: use Firebase
      FirebaseDeviceTokenRetriever()
    }

    PushManagerBridge.initialize(
      scope,
      object : PushManagerFactory {
        override fun onCreatePushManager(): PushManager = PushHandler()
      },
      object : DeviceTokenRetrieverFactory {
        override fun onCreateNewTokenRetriever(context: Context): DeviceTokenRetriever {
          val tokenRetriever = TelegramXExtension.createNewTokenRetriever(context)
          return tokenRetriever?.takeIf {
            !BuildConfig.EXPERIMENTAL && (
              Settings.instance().isExperimentEnabled(Settings.EXPERIMENT_FLAG_FORCE_ALTERNATIVE_PUSH_SERVICE) ||
              !defaultTokenRetriever.isAvailable(applicationContext)
            )
          } ?: defaultTokenRetriever
        }
      }
    )

    AppContext.init(applicationContext)

    if (!BuildConfig.EXPERIMENTAL && !isFossBuild) {
      val deviceTokenRetriever = DeviceTokenRetrieverInstance.get()
      TelegramXExtension.configure(this, deviceTokenRetriever)
      if (deviceTokenRetriever !is FirebaseDeviceTokenRetriever) {
        try {
          FirebaseMessaging.getInstance().isAutoInitEnabled = false
        } catch (e: Throwable) {
          // Firebase might not be available
        }
      }
    }

    // Start native push service for FOSS builds immediately
    // The service runs independently and handles push notifications without needing a device token
    if (isFossBuild) {
      val intent = Intent(this, NativePushService::class.java)
      ContextCompat.startForegroundService(this, intent)
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    TdlibManager.trimMemory(level)
    CodeHighlighter.trimMemory(level)
  }

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder().build()
}