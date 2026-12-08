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
package org.thunderdog.challegram.util

import android.content.Context
import android.os.Build
import androidx.annotation.Nullable
import com.google.mlkit.common.sdkinternal.MlKitContext
import com.google.mlkit.nl.languageid.LanguageIdentification
import me.vkryl.core.lambda.RunnableData
import org.thunderdog.challegram.Log

object LanguageDetector {
    @JvmStatic
    fun detectLanguage(context: Context, text: String, onSuccess: RunnableData<String>, @Nullable onFail: RunnableData<Throwable>?) {
        detectLanguage(context, text, onSuccess, onFail, false)
    }

    private fun detectLanguage(context: Context, text: String, onSuccess: RunnableData<String>, @Nullable onFail: RunnableData<Throwable>?, initializeFirst: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) {
            onFail?.runWithData(IllegalStateException("Not available on this Android version."))
            return
        }

        try {
            if (initializeFirst) {
                MlKitContext.zza(context)
            }
            LanguageIdentification.getClient()
                .identifyLanguage(text)
                .addOnSuccessListener { str ->
                    onSuccess.runWithData(str)
                }
                .addOnFailureListener { e ->
                    onFail?.runWithData(e)
                }
        } catch (t: Throwable) {
            if (t is IllegalStateException && !initializeFirst) {
                detectLanguage(context, text, onSuccess, onFail, true)
                return
            }
            Log.w("LanguageDetector failure", t)
            onFail?.runWithData(t)
        }
    }
}