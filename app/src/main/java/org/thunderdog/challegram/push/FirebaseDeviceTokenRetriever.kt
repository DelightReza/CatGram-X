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

import android.content.Context
import tgx.bridge.DeviceTokenRetriever
import tgx.bridge.TokenRetrieverListener

/**
 * Fallback FirebaseDeviceTokenRetriever for FOSS builds.
 * The real implementation is in the google source set.
 * This stub returns isAvailable = false so the push system falls back to native push.
 */
class FirebaseDeviceTokenRetriever : DeviceTokenRetriever("firebase-foss-fallback") {
    override fun isAvailable(context: Context): Boolean = false

    override fun performInitialization(context: Context): Boolean = false

    override fun fetchDeviceToken(context: Context, listener: TokenRetrieverListener) {
        listener.onTokenRetrievalError("FIREBASE_UNAVAILABLE", null)
    }
}
