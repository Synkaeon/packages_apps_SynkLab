/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.preferences

import android.content.Context
import android.content.res.TypedArray
import android.util.AttributeSet
import com.android.settingslib.look.SettingsLook

/** More rows on the first page of Settings. A look has them as long as the user chose nothing. */
class FirstPageRowsPreference(context: Context, attrs: AttributeSet?) :
    SecureSettingSwitchPreference(context, attrs) {

    override fun onGetDefaultValue(a: TypedArray, index: Int): Any =
        SettingsLook.of(context) != SettingsLook.STOCK
}
