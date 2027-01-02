/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.content.Context
import android.os.Bundle
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.look.SettingsLookController
import com.android.settingslib.search.SearchIndexable
import org.synkaeon.settings.preferences.ComposeDialogHandle
import org.synkaeon.settings.preferences.openListPicker
import org.synkaeon.settings.utils.DeviceSettingStore
import org.synkaeon.settings.utils.NewStylePart
import org.synkaeon.settings.utils.PartState
import org.synkaeon.settings.utils.StylePart
import org.synkaeon.settings.utils.SystemStyle
import org.synkaeon.settings.utils.SystemStyles

/**
 * One look for the whole system, and the look that each part of it has. A part can have another one
 * than the system, and then says so.
 */
@SearchIndexable
class SystemStyleSettings : SettingsPreferenceFragment() {

    private lateinit var store: DeviceSettingStore
    private lateinit var styles: SystemStyles
    private lateinit var thumbs: SystemStyleThumbs
    private lateinit var undo: Preference
    private lateinit var restore: Preference
    private val changer = SystemStyleChanger(this, ::update)
    private val rows = mutableMapOf<StylePart, PartPreference>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.system_style_settings)
        store = DeviceSettingStore(requireContext())
        styles = SystemStyles(store)

        thumbs = SystemStyleThumbs(findPreference(KEY_THUMBS)!!) { style ->
            changer.change { styles.apply(style, styles.chosenParts) }
        }
        undo = findPreference(KEY_UNDO)!!
        undo.setOnPreferenceClickListener {
            changer.change { styles.undo() }
            true
        }
        restore = findPreference(KEY_RESTORE)!!
        restore.setOnPreferenceClickListener {
            changer.change { styles.restoreAll() }
            true
        }
        addParts()
        bindNewParts()
    }

    override fun onResume() {
        super.onResume()
        // A part can be changed on its own page too.
        update()
    }

    private fun addParts() {
        for ((key, parts) in PARTS) {
            val category = findPreference<PreferenceCategory>(key)!!
            parts.forEachIndexed { i, part ->
                val row = PartPreference(requireContext())
                row.key = "system_style_part_" + part.name.lowercase()
                row.title = getText(part.title)
                // Before those in the XML
                row.order = i - parts.size
                row.setOnPreferenceChangeListener { _, value ->
                    val style = SystemStyle.of(value as String).takeIf { value != NewStylePart.FOLLOW }
                    changer.change { styles.set(part, style) }
                    // Shown once it is stored.
                    false
                }
                category.addPreference(row)
                rows[part] = row
            }
        }
    }

    private fun bindNewParts() {
        for (part in NewStylePart.entries) {
            val row = findPreference<ListPreference>(part.setting) ?: continue
            row.setOnPreferenceChangeListener { _, value ->
                if (part == NewStylePart.SHADE) setColorOsShade(value as String)
                // The value is stored after this.
                view?.post {
                    update()
                    if (part == NewStylePart.DIALOGS) SettingsLookController.refreshAll()
                }
                true
            }
        }
    }

    /** The older switch for the ColorOS shade goes with the choice for the shade. */
    private fun setColorOsShade(choice: String) {
        val isOn = NewStylePart.colorOsShadeFor(choice, styles.current)
        Settings.Secure.putInt(requireContext().contentResolver, KEY_COS_SHADE, isOn)
    }

    private fun update() {
        val context = context ?: return
        val style = styles.current
        val name = getText(style.title)
        thumbs.select(style)
        undo.isVisible = styles.canUndo
        restore.isVisible = styles.isMixed
        restore.title = getString(R.string.system_style_restore, name)

        val follow = getString(R.string.system_style_follow_named, name)
        for ((part, row) in rows) {
            val isOwn = styles.isOwn(part)
            val look = styles.lookOf(part)
            val choices =
                SystemStyle.entries.filter { it == SystemStyle.STOCK || part.supports(it) }
            // A part that only another style has would say "Stock" and nothing else.
            row.isVisible = style == SystemStyle.STOCK || part.supports(style) || isOwn
            row.entries = (listOf(follow) + choices.map { getText(it.title) }).toTypedArray()
            row.entryValues =
                (listOf(NewStylePart.FOLLOW) + choices.map { it.value.toString() }).toTypedArray()
            row.value = when {
                isOwn -> look?.value?.toString()
                part.supports(style) && styles.stateOf(part) == PartState.LEFT_OUT ->
                    SystemStyle.STOCK.value.toString()
                else -> NewStylePart.FOLLOW
            }
            val lookName = getText(look?.title ?: R.string.system_style_value_other)
            row.summary = SystemStyle.describe(context, lookName, isOwn)
        }
        for (part in NewStylePart.entries) {
            val own = store[part.key]
            val summary = SystemStyle.describe(context, own, style)
            val row = findPreference<ListPreference>(part.setting)
            if (row != null) {
                row.entries = row.entries.also { it[0] = follow }
                row.summary = summary
            } else if (part == NewStylePart.SETTINGS_LOOK) {
                findPreference<Preference>(KEY_SETTINGS_LOOK)?.summary = summary
            }
        }
    }

    override fun getMetricsCategory(): Int = MetricsEvent.AEONLAB

    /** A row with the look of a part, which opens the list of looks. */
    private class PartPreference(context: Context) : ListPreference(context) {
        private var picker: ComposeDialogHandle? = null

        init {
            isPersistent = false
        }

        override fun onClick() {
            picker = openListPicker(this, picker, marksUnknown = false)
        }

        override fun onDetached() {
            picker?.dismiss()
            super.onDetached()
        }
    }

    companion object {
        private const val KEY_THUMBS = "system_style_thumbs"
        private const val KEY_UNDO = "system_style_undo"
        private const val KEY_RESTORE = "system_style_restore"
        private const val KEY_SETTINGS_LOOK = "settings_look_page"
        private const val KEY_COS_SHADE = "cos_shade"

        /**
         * The parts by the group that they are in. Not here: the ColorOS shade and mobile icons, as
         * the notification shade and the signal icons have a row that goes before them.
         */
        private val PARTS = mapOf(
            "system_style_panels" to listOf(
                StylePart.QUICK_SETTINGS, StylePart.VOLUME, StylePart.MEDIA,
                StylePart.NOTIFICATION_PILE),
            "system_style_status_bar" to listOf(StylePart.NETWORK_TRAFFIC),
            "system_style_lock_screen" to listOf(
                StylePart.SHORTCUTS, StylePart.LOCK_SCREEN_GLASS, StylePart.CHARGING),
        )

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.system_style_settings)
    }
}
