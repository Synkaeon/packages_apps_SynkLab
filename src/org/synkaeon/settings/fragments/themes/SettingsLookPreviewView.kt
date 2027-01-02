/*
 * SPDX-FileCopyrightText: Synkaeon
 * SPDX-License-Identifier: Apache-2.0
 */

package org.synkaeon.settings.fragments.themes

import android.content.Context
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.homepage.HomepageLookHeader
import com.android.settings.widget.HomepageBadge
import com.android.settingslib.look.R as LookR
import com.android.settingslib.look.SettingsLook
import com.android.settingslib.look.SettingsLookChoice
import com.android.settingslib.widget.DrawableStateLayout
import com.android.settingslib.widget.SettingsLookRows
import com.android.settingslib.widget.theme.R as ThemeR
import java.text.NumberFormat

/**
 * A small page of Settings in a look. It is made of the real rows with the theme of that look, so
 * it has the same sizes and colors as the pages.
 */
class SettingsLookPreviewView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    private var choice: SettingsLookChoice? = null

    init {
        orientation = VERTICAL
        val radius = resources.getDimension(R.dimen.preview_card_corner_radius)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        clipToOutline = true
        // The row below names what is picked.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
    }

    /** Shows the page as it will be with [choice]. */
    fun show(choice: SettingsLookChoice) {
        if (this.choice == choice) return
        this.choice = choice
        removeAllViews()

        // The theme of the activity has the look of now, that of the application has none.
        val themed = ContextThemeWrapper(
            context.applicationContext, R.style.Theme_SubSettings_Expressive)
        choice.applyTo(themed.theme, ThemeR.style.ThemeOverlay_SettingsLook_Widgets)
        themed.theme.applyStyle(R.style.SettingsPreferenceTheme_Expressive, false)
        setBackgroundColor(
            themed.obtainStyledAttributes(intArrayOf(android.R.attr.colorBackground)).use {
                it.getColor(0, 0)
            })

        val stockGap =
            resources.getDimensionPixelSize(ThemeR.dimen.settingslib_expressive_space_extrasmall1)
        val rowGap = if (choice.look == SettingsLook.STOCK) stockGap else 0
        val cardGap = SettingsLook.sizeOf(
            themed, LookR.attr.settingsLookGroupGap,
            resources.getDimensionPixelSize(ThemeR.dimen.settingslib_expressive_space_small1))
        setPadding(0, cardGap, 0, cardGap)

        if (choice.look != SettingsLook.STOCK) addTitle(themed)
        // One UI has the search field above the bottom of the page.
        val isSearchLast = choice.look == SettingsLook.ONE_UI
        if (choice.look != SettingsLook.STOCK && !isSearchLast) addSearch(themed, cardGap)
        addRow(themed, android.R.attr.state_first, R.string.display_settings, rowGap,
            icon = R.drawable.ic_homepage_display, key = "top_level_display")
        addRow(themed, android.R.attr.state_last, R.string.power_usage_summary_title, cardGap,
            icon = R.drawable.ic_homepage_battery, key = "top_level_battery",
            value = NumberFormat.getPercentInstance().format(SAMPLE_LEVEL))
        addRow(themed, android.R.attr.state_first, R.string.dark_ui_mode, rowGap, isOn = true)
        addRow(themed, android.R.attr.state_middle, R.string.accelerometer_title, rowGap,
            isOn = false)
        addRow(themed, android.R.attr.state_last, R.string.screen_timeout, 0, isMenu = true,
            value = resources.getTextArray(R.array.screen_timeout_entries).getOrNull(2))
        if (isSearchLast) addSearch(themed, 0, above = cardGap)
    }

    /** The large title of the first page, as it is before scrolling. */
    private fun addTitle(themed: Context) {
        val margin = SettingsLook.sizeOf(themed, LookR.attr.settingsLookHeaderMargin, 0)
        val title = TextView(themed).apply {
            setText(R.string.settings_label)
            setTextColor(
                SettingsLook.colorOf(themed, android.R.attr.textColorPrimary, currentTextColor))
            setTextSize(
                TypedValue.COMPLEX_UNIT_PX,
                SettingsLook.sizeOf(themed, LookR.attr.settingsLookHeaderTextSize, 0).toFloat())
            typeface = Typeface.create(
                typeface,
                SettingsLook.numberOf(themed, LookR.attr.settingsLookHeaderTextWeight, 400f)
                    .toInt(),
                false /* italic */)
            if (SettingsLook.has(themed, LookR.attr.settingsLookHeaderCentered)) {
                gravity = Gravity.CENTER_HORIZONTAL
            }
            setPaddingRelative(margin, margin / 2, margin, margin / 2)
        }
        addView(title, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    /** The search field, which is as wide as the cards or only as wide as its text. */
    private fun addSearch(themed: Context, gapBelow: Int, above: Int = 0) {
        val card = LayoutInflater.from(themed).inflate(R.layout.search_bar, this, false)
        HomepageLookHeader.styleSearch(card.requireViewById(R.id.search_action_bar))
        val side = SettingsLook.sizeOf(themed, LookR.attr.settingsLookSideMargin, 0)
        val isFloating = above > 0
        val width = if (isFloating) LayoutParams.WRAP_CONTENT else LayoutParams.MATCH_PARENT
        addView(card, LayoutParams(width, LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setMargins(side, above, side, gapBelow)
        })
    }

    private fun addRow(
        themed: Context,
        position: Int,
        @StringRes title: Int,
        gapBelow: Int,
        @DrawableRes icon: Int = 0,
        key: String? = null,
        isOn: Boolean? = null,
        value: CharSequence? = null,
        isMenu: Boolean = false,
    ) {
        val inflater = LayoutInflater.from(themed)
        val row = inflater.inflate(ThemeR.layout.settingslib_expressive_preference, this, false)
        SettingsLookRows.adapt(row)
        (row as DrawableStateLayout).extraDrawableState =
            if (icon == 0) intArrayOf(position)
            else intArrayOf(position, ThemeR.attr.state_has_icon_space)
        // The list does this for its rows, see SettingsPreferenceGroupAdapter.
        val padding = Rect()
        row.background.getPadding(padding)
        row.setPadding(padding.left, padding.top, padding.right, padding.bottom)
        row.requireViewById<TextView>(android.R.id.title).text = context.getText(title)
        row.requireViewById<TextView>(android.R.id.summary).apply {
            text = value
            visibility = if (value.isNullOrEmpty()) View.GONE else View.VISIBLE
        }

        if (icon == 0) {
            row.requireViewById<View>(androidx.preference.R.id.icon_frame).visibility = View.GONE
        } else {
            val drawable = themed.getDrawable(icon)
            row.requireViewById<ImageView>(android.R.id.icon)
                .setImageDrawable(HomepageBadge.from(themed, drawable, key) ?: drawable)
        }
        val frame = row.requireViewById<ViewGroup>(android.R.id.widget_frame)
        if (isOn != null) {
            inflater.inflate(ThemeR.layout.settingslib_expressive_preference_switch, frame, true)
            (frame.getChildAt(0) as CompoundButton).isChecked = isOn
        } else {
            frame.visibility = View.GONE
            val preference =
                if (isMenu) ListPreference(themed)
                else Preference(themed).apply { fragment = javaClass.name }
            SettingsLookRows.bind(row, preference)
        }
        (row.layoutParams as LayoutParams).bottomMargin = gapBelow
        addView(row)
    }

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean = true

    private companion object {
        const val SAMPLE_LEVEL = 0.8
    }
}
