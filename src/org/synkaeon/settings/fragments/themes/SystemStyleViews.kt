/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.graphics.Rect
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.android.settings.R
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookController
import com.android.settingslib.widget.LayoutPreference
import com.android.settingslib.widget.theme.R as ThemeR
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.synkaeon.settings.fragments.quicksettings.QsStylePreviewView
import org.synkaeon.settings.utils.SystemStyle
import org.synkaeon.settings.widget.StyleThumbs

/** The four pictures of system_style_thumbs.xml in the card of [row]. Each one is drawn once. */
internal class SystemStyleThumbs(row: LayoutPreference, onPick: (SystemStyle) -> Unit) {

    init {
        val card = row.findViewById<View>(R.id.system_style_card)
        // The background has a padding for rows, which would replace that of the card.
        val padding = Rect(card.paddingLeft, card.paddingTop, card.paddingRight, card.paddingBottom)
        // The row has the space at its sides already, which the background of a look also has.
        card.setBackgroundResource(
            if (SettingsLook.of(card.context) == SettingsLook.STOCK)
                ThemeR.drawable.settingslib_round_background
            else R.drawable.look_card)
        card.setPadding(padding.left, padding.top, padding.right, padding.bottom)
    }

    private val thumbs: Map<SystemStyle, View> = IDS.mapValues { (style, ids) ->
        val title = row.findViewById<TextView>(ids.second)
        row.findViewById<QsStylePreviewView>(ids.first).apply {
            setMini(true)
            setStyle(style.value)
            contentDescription = title.text
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            // The picture says it already.
            title.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            setOnClickListener { onPick(style) }
        }
    }

    /** Marks the picture of [style], or none. */
    fun select(style: SystemStyle?) {
        for ((of, thumb) in thumbs) StyleThumbs.setSelected(thumb, of == style)
    }

    private companion object {
        val IDS = mapOf(
            SystemStyle.STOCK to
                (R.id.system_style_thumb_stock to R.id.system_style_thumb_stock_title),
            SystemStyle.HYPER_OS to
                (R.id.system_style_thumb_hyperos to R.id.system_style_thumb_hyperos_title),
            SystemStyle.ONE_UI to
                (R.id.system_style_thumb_oneui to R.id.system_style_thumb_oneui_title),
            SystemStyle.COLOR_OS to
                (R.id.system_style_thumb_coloros to R.id.system_style_thumb_coloros_title),
        )
    }
}

/** Changes the style of the system from a page, one change after the other. */
internal class SystemStyleChanger(
    private val fragment: Fragment,
    private val onChanged: () -> Unit,
) {
    var isBusy = false
        private set

    fun change(action: () -> Unit) {
        if (isBusy) return
        isBusy = true
        fragment.lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
            } finally {
                isBusy = false
            }
            if (!fragment.isAdded) return@launch
            onChanged()
            // The pages of Settings follow the style too.
            SettingsLookController.refreshAll()
        }
    }
}
