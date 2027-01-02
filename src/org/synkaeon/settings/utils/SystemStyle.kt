/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.utils

import android.content.Context
import android.provider.Settings
import android.util.Log
import androidx.annotation.StringRes
import com.android.settings.R
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * A look for the whole system. The values are those of Settings.System.QS_PANEL_STYLE and the same
 * as in com.android.systemui.style.SystemStyle.
 */
enum class SystemStyle(val value: Int, @StringRes val title: Int) {
    STOCK(0, R.string.system_style_stock),
    HYPER_OS(8, R.string.qs_panel_style_hyperos),
    ONE_UI(7, R.string.qs_panel_style_oneui),
    COLOR_OS(2, R.string.qs_panel_style_coloros);

    companion object {
        /** A secure setting of each user, which [NewStylePart]s follow. */
        const val SETTING = "system_style"

        /** What the parts had before the first style, a secure setting of each user. */
        const val SETTING_BACKUP = "system_style_backup"

        /** What was set before the last change of the style, a secure setting of each user. */
        const val SETTING_UNDO = "system_style_undo"

        fun of(value: String?): SystemStyle =
            entries.firstOrNull { it.value.toString() == value } ?: STOCK

        /**
         * The name of the look that a [NewStylePart] with the setting [own] has while the system
         * has the style [system], and a mark if it is another one.
         */
        @JvmStatic
        fun describe(context: Context, own: String?, system: SystemStyle): CharSequence {
            val follows = own == null || own == NewStylePart.FOLLOW
            val style = if (follows) system else of(own)
            return describe(context, context.getText(style.title), style != system)
        }

        /** [name], and a mark if it [isOwn] and not what the style of the system has. */
        fun describe(context: Context, name: CharSequence, isOwn: Boolean): CharSequence =
            if (isOwn) context.getString(R.string.system_style_value_own, name) else name
    }
}

/**
 * A part that is older than the system style. It keeps its own settings, and a style writes them.
 * [table] has the value of each setting for ColorOS, One UI and HyperOS, in this order.
 *
 * The parts of ColorOS are all written, also as 0, since a part without a value follows
 * cos_experience. That one is left alone: it turns on parts that are not in this list too.
 */
enum class StylePart(
    @StringRes val title: Int,
    private val table: Map<SettingKey, List<Int?>>,
    /** Whether it is ticked before the user chose. */
    val isTicked: Boolean = true,
    /** What is turned off while a style has the part, and comes back with what was there before. */
    val replaced: List<SettingKey> = emptyList(),
) {
    QUICK_SETTINGS(
        R.string.quick_settings_title,
        mapOf(SettingKey.system("qs_panel_style") to listOf(2, 7, 8)),
    ),
    SHADE(
        R.string.system_style_part_shade,
        mapOf(SettingKey.secure("cos_shade") to listOf(1, 0, 0)),
    ),
    VOLUME(
        R.string.aeonlab_volume_title,
        mapOf(
            SettingKey.secure("volume_panel_style") to listOf(4, 2, 8),
            SettingKey.secure("cos_volume") to listOf(1, 0, 0),
        ),
    ),
    MEDIA(
        R.string.system_style_part_media,
        mapOf(
            SettingKey.secure("cos_media") to listOf(1, 0, 0),
            SettingKey.system("media_waveform_seekbar") to listOf(4, 0, 0),
        ),
    ),
    MOBILE_ICONS(
        R.string.coloros_experience_mobile_icons_title,
        mapOf(SettingKey.secure("cos_mobile_icons") to listOf(1, 0, 0)),
    ),
    NETWORK_TRAFFIC(
        R.string.system_style_part_network_traffic,
        mapOf(SettingKey.system("network_traffic_style") to listOf(2, 3, 1)),
    ),
    SHORTCUTS(
        R.string.system_style_part_shortcuts,
        mapOf(SettingKey.secure("lockscreen_shortcut_style") to listOf(1, 2, 3)),
    ),
    /** The clock with its date, at the place and in the size of the system. */
    LOCK_SCREEN_CLOCK(
        R.string.system_style_part_clock,
        mapOf(
            SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_STYLE) to
                listOf(107, 108, 106),
        ),
        // SystemUI turns the clock of Google off when one of ours is chosen.
        replaced = listOf(SettingKey.secure(Settings.Secure.LOCK_SCREEN_CUSTOM_CLOCK_FACE)),
    ),
    /** One UI shows only the icons until they are tapped. */
    LOCK_SCREEN_NOTIFICATIONS(
        R.string.lockscreen_notification_layout_title,
        mapOf(SettingKey.secure("lockscreen_notification_layout") to listOf(null, 2, null)),
    ),
    LOCK_SCREEN_GLASS(
        R.string.coloros_experience_lockscreen_glass_title,
        mapOf(SettingKey.secure("cos_lockscreen_glass") to listOf(1, 0, 0)),
    ),
    CHARGING(
        R.string.system_style_part_charging,
        mapOf(SettingKey.system("charging_plug_animation") to listOf(4, 1, 5)),
    ),
    NOTIFICATION_PILE(
        R.string.coloros_experience_notification_pile_title,
        mapOf(SettingKey.secure("cos_notification_pile") to listOf(1, null, null)),
        isTicked = false,
    );

    val keys: Set<SettingKey>
        get() = table.keys

    /** All settings that have to be kept to bring back what was there before. */
    val kept: Set<SettingKey>
        get() = table.keys + replaced

    fun supports(style: SystemStyle): Boolean = valuesFor(style).isNotEmpty()

    /** What [style] writes, nothing if it does not have this part. */
    fun valuesFor(style: SystemStyle): Map<SettingKey, String> {
        val column = COLUMNS.indexOf(style)
        if (column < 0) return emptyMap()
        return table.mapNotNull { (key, row) -> row[column]?.let { key to it.toString() } }.toMap()
    }

    /** Whether [style] has a look of its own for this part, and not the stock one. */
    fun hasOwnLook(style: SystemStyle): Boolean = valuesFor(style).values.any { it != "0" }

    private companion object {
        val COLUMNS = listOf(SystemStyle.COLOR_OS, SystemStyle.ONE_UI, SystemStyle.HYPER_OS)
    }
}

/**
 * A part that came with the system style. Its [setting] is the value of a [SystemStyle], and while
 * it is not set or [FOLLOW], the system or Settings takes the style of the system. So a style writes
 * nothing here.
 */
enum class NewStylePart(val setting: String, @StringRes val title: Int) {
    /** What is around the notifications. cos_shade goes before it, see [colorOsShadeFor]. */
    SHADE("shade_style", R.string.system_style_part_notification_shade),
    NOTIFICATION_CARDS("notification_card_style", R.string.system_style_part_notification_cards),
    HEADS_UP("heads_up_card_style", R.string.system_style_part_heads_up),
    TOAST("toast_style", R.string.system_style_part_toast),
    LOCK_SCREEN("lock_screen_style", R.string.lockscreen_style_title),
    POWER_MENU("power_menu_style", R.string.power_menu_title),
    DIALOGS("dialog_style", R.string.system_style_part_dialogs),
    SETTINGS_LOOK("settings_look", R.string.settings_look_title),
    STATUS_BAR_BATTERY("status_bar_battery_look", R.string.system_style_part_status_bar_battery),
    STATUS_BAR_SIGNAL("status_bar_signal_look", R.string.system_style_part_status_bar_signal),
    STATUS_BAR_CLOCK("status_bar_clock_look", R.string.system_style_part_status_bar_clock);

    val key: SettingKey
        get() = SettingKey.secure(setting)

    companion object {
        const val FOLLOW = "-1"

        /**
         * What cos_shade has to be for [choice] in [SHADE] while the system has the style [system].
         * That switch also brings the glass of ColorOS, so SystemUI takes it before the choice.
         */
        fun colorOsShadeFor(choice: String?, system: SystemStyle): Int {
            val style = if (choice == FOLLOW) system else SystemStyle.of(choice)
            return if (style == SystemStyle.COLOR_OS) 1 else 0
        }
    }
}

/** How a part stands to the chosen style. */
enum class PartState { APPLIED, CHANGED_BY_HAND, LEFT_OUT }

/** Applies a [SystemStyle] to the settings in [store], and takes it back. */
class SystemStyles(private val store: SettingStore) {

    /** What the [parts] with a style had before, null for a setting that was not set. */
    private class Backup(
        val parts: MutableSet<StylePart> = linkedSetOf(),
        val values: MutableMap<SettingKey, String?> = linkedMapOf(),
    )

    val current: SystemStyle
        get() = SystemStyle.of(store[STYLE])

    /** Whether the parts have different looks, as the user changed some of them or left them out. */
    val isMixed: Boolean
        get() {
            val style = current
            val isOwn = NewStylePart.entries.any {
                val own = store[it.key]
                own != null && own != NewStylePart.FOLLOW && SystemStyle.of(own) != style
            }
            if (isOwn) return true
            return StylePart.entries.any(::isOwn)
        }

    /** The parts that take the next style: those with the style of now, or the usual ones. */
    val chosenParts: Set<StylePart>
        get() {
            val style = current
            return StylePart.entries.filterTo(linkedSetOf()) {
                if (it.supports(style)) stateOf(it) != PartState.LEFT_OUT else it.isTicked
            }
        }

    /** Whether there is a change of the style that [undo] can take back. */
    val canUndo: Boolean
        get() = readUndo().isNotEmpty()

    fun stateOf(part: StylePart): PartState {
        val written = part.valuesFor(current)
        return when {
            part !in readBackup().parts -> PartState.LEFT_OUT
            written.all { (key, value) -> store[key] == value } -> PartState.APPLIED
            else -> PartState.CHANGED_BY_HAND
        }
    }

    /** The look that [part] has now, or null for one that no style has. */
    fun lookOf(part: StylePart): SystemStyle? {
        fun has(style: SystemStyle) =
            part.supports(style) && part.valuesFor(style).all { (key, value) -> store[key] == value }

        val style = current
        return when {
            has(style) -> if (part.hasOwnLook(style)) style else SystemStyle.STOCK
            part.keys.all { (store[it] ?: "0") == "0" } -> SystemStyle.STOCK
            else -> SystemStyle.entries.firstOrNull { part.hasOwnLook(it) && has(it) }
        }
    }

    /** Whether [part] has something else than the style of the system. */
    fun isOwn(part: StylePart): Boolean {
        val style = current
        if (!part.supports(style)) return lookOf(part) != SystemStyle.STOCK
        return when (stateOf(part)) {
            PartState.APPLIED -> false
            PartState.CHANGED_BY_HAND -> true
            // A style leaves out what is not ticked, unless the user wants it.
            PartState.LEFT_OUT ->
                part.isTicked &&
                    lookOf(part) != if (part.hasOwnLook(style)) style else SystemStyle.STOCK
        }
    }

    /**
     * Gives the [parts] the look of [style], and those with a style that are not in [parts] what
     * they had before. [SystemStyle.STOCK] gives every part back what it had before the first style,
     * except what was changed since.
     */
    fun apply(style: SystemStyle, parts: Set<StylePart>) = recorded {
        if (style == SystemStyle.STOCK) giveAllBack() else applyStyle(style, parts)
    }

    /** Gives one [part] the look of [style], or that of the system for null. */
    fun set(part: StylePart, style: SystemStyle?) = recorded {
        val system = current
        when {
            part.supports(system) && (style == null || style == system) -> {
                val backup = readBackup()
                if (backup.parts.add(part)) {
                    part.kept.forEach { backup.values[it] = store[it] }
                    writeBackup(backup)
                }
                write(part, system)
            }
            style == SystemStyle.STOCK -> part.keys.forEach { store.put(it, "0") }
            style != null -> write(part, style)
            else -> part.keys.forEach { store.put(it, null) }
        }
    }

    /** Gives all parts the style of the system again. */
    fun restoreAll() = recorded {
        for (part in NewStylePart.entries) {
            if (store[part.key] != null) store.put(part.key, null)
        }
        val style = current
        if (style == SystemStyle.STOCK) {
            StylePart.entries.flatMap { it.keys }.forEach {
                if (store[it] != null) store.put(it, null)
            }
        } else {
            applyStyle(style, chosenParts + StylePart.entries.filter { it.isTicked })
        }
    }

    private fun write(part: StylePart, style: SystemStyle) {
        part.replaced.forEach { store.put(it, "0") }
        part.valuesFor(style).forEach { (key, value) -> store.put(key, value) }
    }

    /** Keeps what [change] changes for [undo]. */
    private fun recorded(change: () -> Unit) {
        val before = SettingValues.read(store, CHANGED_BY_A_STYLE)
        val lastUndo = store[UNDO]
        // Kept first, so that nothing is lost if this ends halfway.
        store.put(UNDO, SettingValues.toJson(before).toString())
        change()
        // Only what this changed, as undo must not touch what the user changes elsewhere.
        val changed = before.filter { (key, value) -> store[key] != value }
        val isSame = changed.keys.all { it == BACKUP }
        store.put(UNDO, if (isSame) lastUndo else SettingValues.toJson(changed).toString())
    }

    /** Brings back exactly what was set before the last change of a style here. */
    fun undo() {
        SettingValues.write(store, readUndo())
        store.put(UNDO, null)
    }

    private fun readUndo(): Map<SettingKey, String?> {
        val text = store[UNDO] ?: return emptyMap()
        return try {
            val values = SettingValues.fromJson(JSONObject(text), CHANGED_BY_A_STYLE)
            // In the order of the set, which has the style last.
            CHANGED_BY_A_STYLE.filter { it in values }.associateWith { values[it] }
        } catch (e: JSONException) {
            Log.w(TAG, "Cannot read what was set before the last change", e)
            emptyMap()
        }
    }

    /** The setting of the style comes last, as the new parts follow it. */
    private fun applyStyle(style: SystemStyle, parts: Set<StylePart>) {
        val before = current
        val backup = readBackup()
        val applied = parts.filterTo(linkedSetOf()) { it.supports(style) }
        val dropped = backup.parts - applied
        for (part in applied - backup.parts) {
            part.kept.forEach { backup.values[it] = store[it] }
        }
        // Kept first, so that nothing is lost if this ends halfway.
        backup.parts += applied
        writeBackup(backup)

        dropped.forEach { giveBack(it, before, backup) }
        applied.forEach { write(it, style) }
        backup.parts -= dropped
        writeBackup(backup)
        store.put(STYLE, style.value.toString())
    }

    private fun giveAllBack() {
        val backup = readBackup()
        val before = current
        backup.parts.forEach { giveBack(it, before, backup) }
        store.put(BACKUP, null)
        store.put(STYLE, null)
    }

    /** A part that was changed by hand after [style] keeps the choice of the user. */
    private fun giveBack(part: StylePart, style: SystemStyle, backup: Backup) {
        if (part.valuesFor(style).all { (key, value) -> store[key] == value }) {
            part.kept.forEach { store.put(it, backup.values[it]) }
        }
        part.kept.forEach { backup.values.remove(it) }
    }

    private fun readBackup(): Backup {
        val backup = Backup()
        val text = store[BACKUP] ?: return backup
        try {
            val json = JSONObject(text)
            val names = json.getJSONArray(JSON_PARTS)
            val values = json.getJSONObject(JSON_VALUES)
            for (i in 0 until names.length()) {
                // Only what is in the table, whatever a restored file has.
                val part = StylePart.entries.firstOrNull { it.name == names.optString(i) } ?: continue
                backup.parts += part
                for (key in part.kept) {
                    val name = key.toString()
                    backup.values[key] =
                        if (!values.has(name) || values.isNull(name)) null
                        else values.getString(name)
                }
            }
        } catch (e: JSONException) {
            Log.w(TAG, "Cannot read what the parts had before", e)
        }
        return backup
    }

    private fun writeBackup(backup: Backup) {
        val values = JSONObject()
        backup.values.forEach { (key, value) -> values.put(key.toString(), value ?: JSONObject.NULL) }
        val json = JSONObject()
            .put(JSON_PARTS, JSONArray(backup.parts.map { it.name }))
            .put(JSON_VALUES, values)
        store.put(BACKUP, json.toString())
    }

    private companion object {
        const val TAG = "AeonLabSystemStyle"
        const val JSON_PARTS = "parts"
        const val JSON_VALUES = "values"
        val STYLE = SettingKey.secure(SystemStyle.SETTING)
        val BACKUP = SettingKey.secure(SystemStyle.SETTING_BACKUP)
        val UNDO = SettingKey.secure(SystemStyle.SETTING_UNDO)

        /** All that is written here, the setting of the style last. */
        val CHANGED_BY_A_STYLE: Set<SettingKey> =
            StylePart.entries.flatMapTo(linkedSetOf()) { it.kept } +
                NewStylePart.entries.map { it.key } + BACKUP + STYLE
    }
}
