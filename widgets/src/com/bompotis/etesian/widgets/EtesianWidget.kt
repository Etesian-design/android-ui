package com.bompotis.etesian.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.PersistableBundle
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.Log
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.bompotis.etesian.theme.EtesianBackground
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * A home screen widget in the Etesian look, which is Belle's: a title, then rows of text or a grid of pictures, light
 * or dark as the user's Etesian background is, or as
 * chosen for this one ([EtesianWidgetLookActivity], named as `configure` in the app's widget xml). An app says what is in it ([content]) and calls [update] when that
 * changed; the rest is done here:
 *  - nothing is asked again and again: it is made anew when the app says so, when one of [watched] changed, when its
 *    size, the day, the clock, the language or the background did;
 *  - nothing of that wakes the phone: the day's end is an alarm that waits until the phone is awake anyway.
 *
 * The home screen app takes night resources by its own mode and uses a widget's old views again, so every colour,
 * background and visibility is set each time.
 */
abstract class EtesianWidget : AppWidgetProvider() {
    /** [open]: what a tap adds to the widget's [Content.item] intent. [strong]: bold, such as unread. */
    class Item(val title: String, val detail: String = "", val open: Intent, val picture: Bitmap? = null, val strong: Boolean = false)

    /** The line at the top that looks like a field to search in, and opens the search. */
    class Search(val hint: String, val icon: Int, val open: Intent)

    /**
     * What the widget shows. [open]: the activity behind the title. [item]: the activity behind an item, always named
     * by its class; an item's own [Item.open] is added to it.
     * [head]: a drawable the title stands on in white, such as Belle's orange one for feeds; [mark]: one in front of the
     * strong items of a list.
     */
    class Content(val title: String, val empty: String, val items: List<Item>, val open: Intent, val item: Intent,
                  val grid: Boolean = false, val search: Search? = null, val head: Int = 0, val mark: Int = 0)

    /** Read now; never on the main thread. */
    protected abstract fun content(ctx: Context): Content

    /** The job this widget waits for changes with: a number no other job of the app has. */
    protected abstract val job: Int

    /** Whose changes make the widget anew, beside what [update] is called for. */
    protected open fun watched(ctx: Context): List<Uri> = emptyList()

    final override fun onReceive(ctx: Context, i: Intent) {
        when (i.action) {
            ACTION_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_LOCALE_CHANGED -> again(ctx)
            else -> super.onReceive(ctx, i)
        }
    }
    final override fun onUpdate(ctx: Context, awm: AppWidgetManager, ids: IntArray) = again(ctx)
    final override fun onAppWidgetOptionsChanged(ctx: Context, awm: AppWidgetManager, id: Int, o: Bundle) = again(ctx)
    final override fun onDeleted(ctx: Context, ids: IntArray) = WidgetLooks.forget(ctx, ids)
    final override fun onRestored(ctx: Context, old: IntArray, new: IntArray) = WidgetLooks.moved(ctx, old, new)
    final override fun onDisabled(ctx: Context) = again(ctx)

    private fun again(ctx: Context) {
        val wait = goAsync()
        io.execute { try { make(ctx.applicationContext) } finally { wait?.finish() } }
    }

    internal fun make(ctx: Context) {
        try {
            val awm = AppWidgetManager.getInstance(ctx) ?: return
            val ids = awm.getAppWidgetIds(ComponentName(ctx, javaClass))
            if (ids.isEmpty()) return rest(ctx)
            val c = content(ctx)
            for (id in ids) {
                val style = WidgetLooks.of(ctx, id)
                val sizes = sizes(awm.getAppWidgetOptions(id))
                val fits = sizes.associateWith { WidgetFit.of(it.width, it.height, c.search != null) }
                awm.updateAppWidget(id, if (fits.values.distinct().size == 1) views(ctx, c, style, fits.values.first())
                    else RemoteViews(fits.mapValues { views(ctx, c, style, it.value) }))
            }
            ctx.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, WidgetFit.nextDay(System.currentTimeMillis(), ZoneId.systemDefault()), day(ctx))
            if (ctx.getSystemService(JobScheduler::class.java).getPendingJob(job) == null) wait(ctx)
        } catch (e: Exception) { Log.w(TAG, "${javaClass.simpleName}: $e") }
    }

    private fun day(ctx: Context) = PendingIntent.getBroadcast(ctx, 0, Intent(ctx, javaClass).setAction(ACTION_DAY), PendingIntent.FLAG_IMMUTABLE)

    internal fun wait(ctx: Context) {
        val b = JobInfo.Builder(job, ComponentName(ctx, EtesianWidgetJob::class.java))
            .setExtras(PersistableBundle().apply { putString(EtesianWidgetJob.WIDGET, this@EtesianWidget.javaClass.name) })
            .addTriggerContentUri(JobInfo.TriggerContentUri(Settings.Secure.getUriFor("etesian_light_bg"), 0))
            .setTriggerContentUpdateDelay(500).setTriggerContentMaxDelay(3000)
        watched(ctx).forEach { b.addTriggerContentUri(JobInfo.TriggerContentUri(it, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS)) }
        ctx.getSystemService(JobScheduler::class.java).schedule(b.build())
    }

    /** No widget is placed: nothing is waited for. */
    private fun rest(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java).cancel(day(ctx))
        ctx.getSystemService(JobScheduler::class.java).run { if (getPendingJob(job) != null) cancel(job) }
    }

    // ---- how it looks ----

    private fun views(ctx: Context, c: Content, style: EtesianBackground.Style, fit: WidgetFit): RemoteViews {
        val dark = style.dark
        val strong = strong(ctx, style)
        val soft = soft(ctx, style)
        val rule = rule(style)
        fun shown(on: Boolean) = if (on) View.VISIBLE else View.GONE
        val v = RemoteViews(ctx.packageName, if (c.grid) R.layout.etesian_grid_widget else R.layout.etesian_list_widget)
        v.setInt(android.R.id.background, "setBackgroundResource",
            if (c.head != 0 && !dark) R.drawable.etesian_list_widget_feed else panel(style))
        v.setViewVisibility(R.id.etesian_widget_search, shown(c.search != null))
        c.search?.let { s ->
            v.setInt(R.id.etesian_widget_search, "setBackgroundResource", if (dark) R.drawable.etesian_list_widget_field_dark else R.drawable.etesian_list_widget_field_light)
            v.setImageViewResource(R.id.etesian_widget_search_icon, s.icon)
            v.setInt(R.id.etesian_widget_search_icon, "setColorFilter", soft)
            v.setTextViewText(R.id.etesian_widget_search_text, s.hint)
            v.setTextColor(R.id.etesian_widget_search_text, soft)
            v.setOnClickPendingIntent(R.id.etesian_widget_search, activity(ctx, s.open, "search"))
        }
        v.setViewVisibility(R.id.etesian_widget_head, shown(fit.title))
        v.setTextViewText(R.id.etesian_widget_title, c.title)
        v.setTextColor(R.id.etesian_widget_title, if (c.head != 0) HEAD_TEXT else strong)
        v.setInt(R.id.etesian_widget_head, "setBackgroundResource", c.head)
        v.setOnClickPendingIntent(R.id.etesian_widget_head, activity(ctx, c.open, "open"))
        v.setImageViewResource(R.id.etesian_widget_rule, rule)
        v.setViewVisibility(R.id.etesian_widget_rule, shown((fit.title && c.head == 0 || !fit.title && c.search != null) && fit.items))
        v.setTextViewText(R.id.etesian_widget_empty, c.empty)
        v.setTextColor(R.id.etesian_widget_empty, soft)
        v.setOnClickPendingIntent(R.id.etesian_widget_empty, activity(ctx, c.open, "open"))
        val items = RemoteViews.RemoteCollectionItems.Builder().setViewTypeCount(1)
        c.items.take(MOST).forEachIndexed { i, it -> items.addItem(i.toLong(), item(ctx, c, it, fit, strong, soft, rule, i < c.items.size - 1)) }
        v.setRemoteAdapter(R.id.etesian_widget_items, items.build())
        v.setEmptyView(R.id.etesian_widget_items, R.id.etesian_widget_empty)
        require(c.item.component != null) { "the items' intent must name its activity" }
        // the tapped item adds its own part to this
        v.setPendingIntentTemplate(R.id.etesian_widget_items, PendingIntent.getActivity(ctx, 0,
            Intent(c.item).setIdentifier("${javaClass.name}/item"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE))
        return v
    }

    private fun item(ctx: Context, c: Content, it: Item, fit: WidgetFit, strong: Int, soft: Int, rule: Int, ruled: Boolean): RemoteViews {
        val v = RemoteViews(ctx.packageName, if (c.grid) R.layout.etesian_grid_widget_tile else R.layout.etesian_list_widget_row)
        v.setTextViewText(R.id.etesian_widget_item_title, if (!it.strong) it.title
            else SpannableString(it.title).apply { setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) })
        v.setTextColor(R.id.etesian_widget_item_title, strong)
        val pictured = it.picture != null && (c.grid || fit.pictures)
        v.setViewVisibility(R.id.etesian_widget_item_picture, if (pictured) View.VISIBLE else View.GONE)
        if (pictured) v.setImageViewBitmap(R.id.etesian_widget_item_picture, it.picture)
        if (!c.grid) {
            // an empty place where there is no mark, so that all titles stand in one line
            v.setViewVisibility(R.id.etesian_widget_item_mark, if (c.mark == 0) View.GONE else if (it.strong) View.VISIBLE else View.INVISIBLE)
            v.setImageViewResource(R.id.etesian_widget_item_mark, c.mark)
            v.setTextViewText(R.id.etesian_widget_item_detail, it.detail)
            v.setTextColor(R.id.etesian_widget_item_detail, soft)
            v.setViewVisibility(R.id.etesian_widget_item_detail, if (it.detail.isEmpty()) View.GONE else View.VISIBLE)
            v.setImageViewResource(R.id.etesian_widget_item_rule, rule)
            v.setViewVisibility(R.id.etesian_widget_item_rule, if (ruled) View.VISIBLE else View.GONE)
        }
        v.setContentDescription(R.id.etesian_widget_item, listOf(it.title, it.detail).filter { s -> s.isNotEmpty() }.joinToString(", "))
        v.setOnClickFillInIntent(R.id.etesian_widget_item, it.open)
        return v
    }

    private fun activity(ctx: Context, i: Intent, what: String) = PendingIntent.getActivity(ctx, 0,
        Intent(i).setIdentifier("${javaClass.name}/$what").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    companion object {
        private const val TAG = "EtesianWidget"
        private const val ACTION_DAY = "com.bompotis.etesian.widgets.DAY"
        /** More than anybody scrolls to in a widget; the app has the rest. */
        const val MOST = 25
        /** The title on a coloured head: Belle's warm white. */
        private const val HEAD_TEXT = 0xFFFFF0DA.toInt()
        internal val io = Executors.newSingleThreadExecutor()

        // The parts of the look, for a widget with a layout of the app's own.
        /** The background with its corners. */
        @JvmStatic fun panel(style: EtesianBackground.Style): Int = when (style) {
            EtesianBackground.Style.N9_LIGHT -> R.drawable.etesian_list_widget_light
            EtesianBackground.Style.BLACK -> R.drawable.etesian_list_widget_black
            EtesianBackground.Style.DARK_GREY -> R.drawable.etesian_list_widget_grey
            EtesianBackground.Style.WALLPAPER -> R.drawable.etesian_list_widget_glass
        }
        /** The line under the title. */
        @JvmStatic fun rule(style: EtesianBackground.Style): Int = if (style.dark) R.drawable.etesian_list_widget_rule_dark else R.drawable.etesian_list_widget_rule_light
        @JvmStatic fun strong(ctx: Context, style: EtesianBackground.Style): Int = ctx.getColor(if (style.dark) R.color.etesian_list_widget_text_dark else R.color.etesian_list_widget_text_light)
        @JvmStatic fun soft(ctx: Context, style: EtesianBackground.Style): Int = ctx.getColor(if (style.dark) R.color.etesian_list_widget_soft_dark else R.color.etesian_list_widget_soft_light)

        /** What [widget] shows may be different now. Any thread; nothing happens when none is placed. */
        fun update(ctx: Context, widget: Class<out EtesianWidget>) {
            val app = ctx.applicationContext ?: ctx
            io.execute { widget.getDeclaredConstructor().newInstance().make(app) }
        }

        /** "18:26" today, "5 Nov" before: true until the day is over, when the widget is made anew. */
        fun time(ctx: Context, t: Long): String = android.text.format.DateUtils.formatDateTime(ctx, t,
            if (android.text.format.DateUtils.isToday(t)) android.text.format.DateUtils.FORMAT_SHOW_TIME
            else android.text.format.DateUtils.FORMAT_SHOW_DATE or android.text.format.DateUtils.FORMAT_ABBREV_MONTH or android.text.format.DateUtils.FORMAT_NO_YEAR)

        /** The sizes (dp) the home screen shows the widget in, such as upright and on its side. */
        @Suppress("DEPRECATION")
        private fun sizes(o: Bundle): List<SizeF> {
            val said = o.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().distinct().take(8)
            if (said.isNotEmpty()) return said
            fun dp(k: String, otherwise: Int) = (o.getInt(k).takeIf { it > 0 } ?: otherwise).toFloat()
            return listOf(SizeF(dp(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250), dp(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)),
                SizeF(dp(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 250), dp(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180))).distinct()
        }

        /** [src], cut to the N9's squircle, [dp] wide: small, as everything in a widget goes through the system at once. */
        fun squircle(ctx: Context, src: Bitmap, dp: Int): Bitmap {
            val px = max(1, (dp * ctx.resources.displayMetrics.density).toInt())
            val soft = if (src.config == Bitmap.Config.HARDWARE) src.copy(Bitmap.Config.ARGB_8888, false) else src
            val out = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
            val s = px.toFloat() / minOf(soft.width, soft.height)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            paint.shader = BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(Matrix().apply { setScale(s, s); postTranslate((px - soft.width * s) / 2, (px - soft.height * s) / 2) })
            }
            val r = px / 2.0
            val path = Path()
            for (k in 0 until 120) {
                val a = 2 * Math.PI * k / 120
                val x = r + r * sign(cos(a)) * abs(cos(a)).pow(0.4)
                val y = r + r * sign(sin(a)) * abs(sin(a)).pow(0.4)
                if (k == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
            }
            path.close()
            Canvas(out).drawPath(path, paint)
            return out
        }
    }
}

/** What a widget of a size (dp) has room for. */
data class WidgetFit(val title: Boolean, val items: Boolean, val pictures: Boolean) {
    companion object {
        fun of(width: Float, height: Float, search: Boolean) =
            WidgetFit(title = height >= if (search) 210 else 150, items = !search || height >= 104, pictures = width >= 220)

        /** When the day is over: "18:26" is no longer enough then. */
        fun nextDay(now: Long, zone: ZoneId): Long =
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
    }
}

/** Android starts it when the background or the widget's content changed, also when the app is not running. */
class EtesianWidgetJob : JobService() {
    override fun onStartJob(p: JobParameters): Boolean {
        val widget = p.extras.getString(WIDGET) ?: return false
        EtesianWidget.io.execute {
            runCatching {
                val w = Class.forName(widget).getDeclaredConstructor().newInstance() as EtesianWidget
                w.make(applicationContext)
                jobFinished(p, false)
                // a job for changes runs once: the next change needs the next one, while a widget is there
                if (AppWidgetManager.getInstance(this).getAppWidgetIds(ComponentName(this, w.javaClass)).isNotEmpty()) w.wait(applicationContext)
            }.onFailure { jobFinished(p, false) }
        }
        return true
    }
    override fun onStopJob(p: JobParameters) = false
    companion object { internal const val WIDGET = "widget" }
}
