package com.bompotis.etesian.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import com.bompotis.etesian.theme.EtesianBackground

/** The look one placed widget has: the one chosen for it, or else the user's Etesian background. */
object WidgetLooks {
    private const val PREFS = "etesian_widget_looks"
    /** By name: the number of an enum's entry may change. */
    internal val all = listOf(
        EtesianBackground.Style.N9_LIGHT to R.string.etesian_widget_look_paper,
        EtesianBackground.Style.BLACK to R.string.etesian_widget_look_black,
        EtesianBackground.Style.DARK_GREY to R.string.etesian_widget_look_glass,
        EtesianBackground.Style.WALLPAPER to R.string.etesian_widget_look_clear,
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** What was chosen for the widget; null: nothing, it follows the background. */
    fun chosen(ctx: Context, id: Int): EtesianBackground.Style? = parse(prefs(ctx).getString("$id", null))

    @JvmStatic fun of(ctx: Context, id: Int): EtesianBackground.Style = chosen(ctx, id) ?: EtesianBackground.content(ctx)

    internal fun parse(name: String?) = all.firstOrNull { it.first.name == name }?.first

    internal fun choose(ctx: Context, id: Int, style: EtesianBackground.Style?) =
        prefs(ctx).edit().run { if (style == null) remove("$id") else putString("$id", style.name) }.apply()

    @JvmStatic fun forget(ctx: Context, ids: IntArray) = prefs(ctx).edit().apply { ids.forEach { remove("$it") } }.apply()

    /** The widgets have other numbers after a restore. */
    @JvmStatic fun moved(ctx: Context, old: IntArray, new: IntArray) {
        val looks = old.map { chosen(ctx, it) }
        forget(ctx, old)
        new.forEachIndexed { i, id -> choose(ctx, id, looks.getOrNull(i)) }
    }
}

/** Chooses a widget's look: opened by the home screen when the user edits the widget. */
class EtesianWidgetLookActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        // any app may start this: only a widget of this app has a look here
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(id)?.provider?.takeIf { it.packageName == packageName } ?: return finish()
        setTitle(R.string.etesian_widget_look)
        fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
        val now = WidgetLooks.chosen(this, id)
        val follows = Settings.Secure.getString(contentResolver, "etesian_bottom_bar") != null // an Etesian phone has a background to follow
        val shown = if (now == null && !follows) EtesianBackground.Style.N9_LIGHT else now
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), dp(12)) }
        fun choice(style: EtesianBackground.Style?, name: Int) {
            val look = style ?: EtesianBackground.content(this)
            list.addView(Button(this, null, 0, 0).apply {
                setText(name)
                isAllCaps = false
                gravity = Gravity.CENTER_VERTICAL
                textSize = 17f
                setTextColor(EtesianWidget.strong(this@EtesianWidgetLookActivity, look))
                setBackgroundResource(EtesianWidget.panel(look))
                setPadding(dp(16), dp(4), dp(16), dp(8))
                isSelected = style == shown
                if (isSelected) setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.etesian_list_widget_mark_orange, 0)
                setOnClickListener {
                    WidgetLooks.choose(this@EtesianWidgetLookActivity, id, style)
                    sendBroadcast(Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE).setComponent(provider)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, intArrayOf(id)))
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                    finish()
                }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(60)).apply { topMargin = dp(8) })
        }
        if (follows) choice(null, R.string.etesian_widget_look_background)
        WidgetLooks.all.forEach { (style, name) -> choice(style, name) }
        setContentView(ScrollView(this).apply { addView(list) })
    }
}
