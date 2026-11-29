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
package tgx.extension.foss

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import tgx.bridge.PushManagerBridge

/**
 * Broadcast receiver to restart the FOSS push service on device boot.
 */
class FossBootReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    PushManagerBridge.log("FOSS push: boot received, restarting service")

    // Start the push service
    val serviceIntent = Intent(context, FossPushService::class.java)
    context.startForegroundService(serviceIntent)
  }
}