/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen

import android.os.Bundle
import com.android.internal.logging.nano.MetricsProto
import com.android.settings.R
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import org.synkaeon.settings.fragments.AeonLabPageFragment

/** The system that the places on the lock screen and the pages to unlock it are from. */
@SearchIndexable
class LockScreenStyleSettings : AeonLabPageFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.lockscreen_style_settings, rootKey)
    }

    override fun getMetricsCategory(): Int = MetricsProto.MetricsEvent.AEONLAB

    companion object {
        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.lockscreen_style_settings)
    }
}
