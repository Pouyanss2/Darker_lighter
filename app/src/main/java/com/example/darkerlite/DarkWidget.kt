package com.example.darkerlite

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.RemoteViews

/** Home-screen widget: − / on-off / + for the dimming bar. */
class DarkWidget : AppWidgetProvider() {

    companion object {
        const val A_TOGGLE = "com.example.darkerlite.W_TOGGLE"
        const val A_UP = "com.example.darkerlite.W_UP"
        const val A_DOWN = "com.example.darkerlite.W_DOWN"

        fun updateAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, DarkWidget::class.java))
                if (ids.isNotEmpty()) mgr.updateAppWidget(ids, build(ctx))
            } catch (_: Exception) {
            }
        }

        private fun pi(ctx: Context, action: String, code: Int): PendingIntent =
            PendingIntent.getBroadcast(
                ctx, code,
                Intent(ctx, DarkWidget::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

        private fun build(ctx: Context): RemoteViews {
            val rv = RemoteViews(ctx.packageName, R.layout.widget_dark)
            val on = Prefs.getBool(ctx, Prefs.OVERLAY_ON, false)
            val dim = Prefs.getInt(ctx, Prefs.DIM, 30)
            rv.setTextViewText(R.id.wPercent, "$dim%")
            rv.setTextViewText(R.id.wState, ctx.getString(if (on) R.string.widget_on else R.string.widget_off))
            rv.setTextViewText(R.id.wToggle, ctx.getString(if (on) R.string.btn_turn_off else R.string.btn_turn_on))
            rv.setOnClickPendingIntent(R.id.wMinus, pi(ctx, A_DOWN, 1))
            rv.setOnClickPendingIntent(R.id.wPlus, pi(ctx, A_UP, 2))
            rv.setOnClickPendingIntent(R.id.wToggle, pi(ctx, A_TOGGLE, 3))
            val open = PendingIntent.getActivity(
                ctx, 4, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.wTitle, open)
            rv.setOnClickPendingIntent(R.id.wPercent, open)
            return rv
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetManager.updateAppWidget(appWidgetIds, build(context))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        try {
            when (intent.action) {
                A_TOGGLE -> toggle(context)
                A_UP -> bump(context, 5)
                A_DOWN -> bump(context, -5)
                else -> return
            }
        } catch (_: Exception) {
        }
        updateAll(context)
    }

    private fun toggle(c: Context) {
        if (!Settings.canDrawOverlays(c)) {
            c.startActivity(Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        }
        if (Prefs.getBool(c, Prefs.OVERLAY_ON, false)) {
            Prefs.putBool(c, Prefs.OVERLAY_ON, false)
            OverlayService.stop(c)
        } else {
            if (Prefs.getInt(c, Prefs.DIM, 30) == 0) Prefs.putInt(c, Prefs.DIM, 30)
            Prefs.putBool(c, Prefs.OVERLAY_ON, true)
            OverlayService.start(c)
        }
    }

    private fun bump(c: Context, delta: Int) {
        val v = (Prefs.getInt(c, Prefs.DIM, 30) + delta).coerceIn(0, 100)
        Prefs.putInt(c, Prefs.DIM, v)
        if (v > 0 && Settings.canDrawOverlays(c) && !Prefs.getBool(c, Prefs.OVERLAY_ON, false)) {
            Prefs.putBool(c, Prefs.OVERLAY_ON, true)
            OverlayService.start(c)
        }
    }
}
