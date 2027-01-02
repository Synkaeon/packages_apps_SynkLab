/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences

import android.content.Context
import android.util.AttributeSet
import androidx.preference.Preference
import com.android.settings.R

/**
 * A secure setting with a short text that the user writes. The summary shows it, or the
 * android:summary of the row while it is empty. At most android:maxLength characters are stored.
 */
class SecureSettingTextPreference(context: Context, attrs: AttributeSet?) :
    Preference(context, attrs) {
    private val maxLength =
        attrs?.getAttributeIntValue(ANDROID_NS, "maxLength", Int.MAX_VALUE) ?: Int.MAX_VALUE
    private val emptySummary = summary

    val text: String
        get() = getPersistedString(null).orEmpty()

    init {
        preferenceDataStore = SecureSettingsStore(context.contentResolver)
    }

    override fun onSetInitialValue(defaultValue: Any?) = showText()

    override fun onClick() {
        showTextInputDialog(
            context = context,
            title = title.toString(),
            message = null,
            initialText = text,
            confirmText = context.getString(R.string.lock_editor_save),
            dismissText = context.getString(android.R.string.cancel),
            maxLength = maxLength,
        ) { entered ->
            val new = entered.trim()
            if (callChangeListener(new)) {
                persistString(new)
                showText()
            }
        }
    }

    private fun showText() {
        summary = text.ifBlank { emptySummary }
    }

    private companion object {
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }
}
