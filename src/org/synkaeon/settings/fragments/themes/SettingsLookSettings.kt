/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.os.Bundle
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.TwoStatePreference
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookChoice
import com.android.settingslib.look.SettingsLookController
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.widget.LayoutPreference
import org.synkaeon.settings.fragments.AeonLabPageFragment
import org.synkaeon.settings.utils.SystemStyle

/** How the pages of Settings are drawn, with a small page to see it. */
@SearchIndexable
class SettingsLookSettings : AeonLabPageFragment() {

    private lateinit var look: ListPreference
    private lateinit var gray: TwoStatePreference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.settings_look_settings)
        look = findPreference(SettingsLook.SETTING)!!
        gray = findPreference(SettingsLook.SETTING_GRAY)!!
        for (preference in listOf(look, gray)) {
            preference.setOnPreferenceChangeListener { changed, value ->
                val own = if (changed == look) value.toString().toInt() else ownLook()
                update(own, if (changed == gray) value as Boolean else gray.isChecked)
                // The value is stored after this.
                view?.post { SettingsLookController.refreshAll() }
                true
            }
        }
    }

    override fun onResume() {
        super.onResume()
        update(ownLook(), gray.isChecked)
        // The page can have been reset.
        view?.post { SettingsLookController.refreshAll() }
    }

    private fun ownLook(): Int = look.value?.toIntOrNull() ?: SettingsLook.FOLLOW

    private fun update(own: Int, isGray: Boolean) {
        val choice = SettingsLookChoice.read { key, default ->
            when (key) {
                SettingsLook.SETTING -> own
                SettingsLook.SETTING_GRAY -> if (isGray) 1 else 0
                else -> Settings.Secure.getInt(requireContext().contentResolver, key, default)
            }
        }
        look.summary = SystemStyle.describe(
            requireContext(), own.toString(),
            SystemStyle.of(Settings.Secure.getString(
                requireContext().contentResolver, SystemStyle.SETTING)))
        gray.isEnabled = choice.look != SettingsLook.STOCK
        findPreference<LayoutPreference>(KEY_PREVIEW)
            ?.findViewById<SettingsLookPreviewView>(R.id.settings_look_preview)
            ?.show(choice)
    }

    override fun getMetricsCategory(): Int = MetricsEvent.AEONLAB

    companion object {
        private const val KEY_PREVIEW = "settings_look_preview"

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.settings_look_settings)
    }
}
