/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings

import android.view.View
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.Utils
import com.android.settings.core.SubSettingLauncher
import com.android.settings.dashboard.DashboardFragment
import com.android.settings.homepage.HomepageLookHeader
import com.android.settings.overlay.FeatureFactory.Companion.featureFactory
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.widget.LayoutPreference
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.synkaeon.settings.fragments.themes.SystemStyleChanger
import org.synkaeon.settings.fragments.themes.SystemStyleSettings
import org.synkaeon.settings.fragments.themes.SystemStyleThumbs
import org.synkaeon.settings.preferences.CategoryCardPreference
import org.synkaeon.settings.utils.AeonLabStyle
import org.synkaeon.settings.utils.DeviceSettingStore
import org.synkaeon.settings.utils.OptionCatalog
import org.synkaeon.settings.utils.SystemStyles

/** What the start page of Aeon Lab has above its links: the search, the style and the changes. */
internal class StartPage(private val fragment: DashboardFragment) {
    private val context = fragment.requireContext()
    private val store = DeviceSettingStore(context)
    private val styles = SystemStyles(store)
    private val changer = SystemStyleChanger(fragment, ::update)
    private val card = find<LayoutPreference>(KEY_CARD)
    private val name = card.findViewById<TextView>(R.id.system_style_card_name)
    private val undo = card.findViewById<View>(R.id.system_style_card_undo)
    private val thumbs = SystemStyleThumbs(card) { style ->
        changer.change { styles.apply(style, styles.chosenParts) }
    }
    private var counting: Job? = null

    init {
        setUpSearch()
        for (button in listOf(R.id.system_style_card_parts, R.id.system_style_card_undo)) {
            styleButton(card.findViewById(button))
        }
        card.findViewById<View>(R.id.system_style_card_parts).setOnClickListener {
            SubSettingLauncher(context)
                .setDestination(SystemStyleSettings::class.java.name)
                .setSourceMetricsCategory(MetricsEvent.AEONLAB)
                .setTitleRes(R.string.system_style_title)
                .launch()
        }
        undo.setOnClickListener { changer.change { styles.undo() } }
    }

    private fun <T : Preference> find(key: String): T = fragment.findPreference(key)!!

    /** HyperOS has buttons with the corner of its cards, and no pills. */
    private fun styleButton(button: MaterialButton) {
        if (SettingsLook.of(context) != SettingsLook.HYPER_OS) return
        button.cornerRadius =
            (HYPER_OS_BUTTON_CORNER_DP * context.resources.displayMetrics.density).toInt()
    }

    private fun setUpSearch() {
        val activity = fragment.requireActivity()
        val search = featureFactory.searchFeatureProvider
        val row = find<LayoutPreference>(KEY_SEARCH)
        row.isVisible =
            Utils.isPackageEnabled(activity, search.getSettingsIntelligencePkgName(activity))
        if (row.isVisible) {
            val field = row.findViewById<View>(R.id.search_action_bar)
            HomepageLookHeader.styleSearch(field)
            search.initSearchToolbar(activity, field, MetricsEvent.AEONLAB)
        }
    }

    /** Shows what is set now. The pages behind the links can change all of it. */
    fun update() {
        val style = styles.current
        val isMixed = styles.isMixed
        name.setText(if (isMixed) R.string.system_style_mixed else style.title)
        thumbs.select(style.takeUnless { isMixed })
        undo.isEnabled = styles.canUndo
        countChanges()
    }

    private fun countChanges() {
        counting?.cancel()
        counting = fragment.lifecycleScope.launch {
            val count = withContext(Dispatchers.IO) { OptionCatalog(context, store).changed().size }
            if (fragment.isAdded) showChanges(count)
        }
    }

    private fun showChanges(count: Int) {
        val row = find<CategoryCardPreference>(KEY_CHANGES)
        val text =
            context.resources.getQuantityString(R.plurals.changed_options_count, count, count)
        row.value = if (count > 0) String.format("%d", count) else ""
        row.summary = when {
            count == 0 -> context.getText(R.string.changed_options_card_none)
            // A card has no number at its end.
            AeonLabStyle.isMainPageExpressive(context) -> text
            else -> context.getText(R.string.changed_options_card_summary)
        }
    }

    private companion object {
        const val HYPER_OS_BUTTON_CORNER_DP = 16
        const val KEY_SEARCH = "aeonlab_search"
        const val KEY_CARD = "system_style_card"
        const val KEY_CHANGES = "changed_options"
    }
}
