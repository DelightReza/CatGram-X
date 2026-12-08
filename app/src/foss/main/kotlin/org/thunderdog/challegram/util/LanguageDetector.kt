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
import androidx.annotation.Nullable
import me.vkryl.core.lambda.RunnableData

/**
 * Fallback LanguageDetector for FOSS builds.
 * ML Kit is not available in FOSS builds (compileOnly), so this returns failure.
 * The real implementation with ML Kit is in the google source set.
 */
object LanguageDetector {
    @JvmStatic
    fun detectLanguage(context: Context, text: String, onSuccess: RunnableData<String>, @Nullable onFail: RunnableData<Throwable>?) {
        onFail?.runWithData(UnsupportedOperationException("Language detection not available in FOSS build (ML Kit not included)"))
    }
}