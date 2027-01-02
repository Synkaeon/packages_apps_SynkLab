/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.lockscreen.editor

import org.synkaeon.settings.utils.SettingKey

/** What cannot be on the lock screen together. */
object LookRules {
    private val COVERED_BY_DEPTH = listOf(EditorOptions.GLASS_LOCK, EditorOptions.FRAME)

    /**
     * The subject of the depth wallpaper is cut out of the plain picture, so there is no glass and
     * no frame with it. Returns [changes] with what has to be off then.
     *
     * @param stored gives what applies for a setting without a change
     * @param last what the user chose now, which wins. Without it depth wins if it is a change
     */
    fun settle(
        changes: Map<SettingKey, String?>,
        last: SettingKey? = null,
        stored: (SettingKey) -> String?,
    ): Map<SettingKey, String?> {
        val depth = EditorOptions.DEPTH_ENABLED
        fun applies(key: SettingKey) = isOn(if (key in changes) changes[key] else stored(key))

        val covered = COVERED_BY_DEPTH.filter { applies(it) }
        if (!applies(depth) || covered.isEmpty()) return changes
        val depthWins =
            when (last) {
                depth -> true
                in COVERED_BY_DEPTH -> false
                else -> isOn(changes[depth])
            }
        return changes + if (depthWins) covered.associateWith { OFF } else mapOf(depth to OFF)
    }

    private fun isOn(value: String?) = value != null && value != OFF

    private const val OFF = "0"
}
