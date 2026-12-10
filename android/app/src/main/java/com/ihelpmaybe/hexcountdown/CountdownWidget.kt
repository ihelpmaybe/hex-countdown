package com.ihelpmaybe.hexcountdown

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class CountdownWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val snap = StakeStore.load(context)?.let { StakeStore.refreshStatusesLocally(it) }
        push(context, snap, manager, ids)
    }

    companion object {
        fun push(context: Context, snap: SnapshotCache?) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CountdownWidget::class.java))
            if (ids.isEmpty()) return
            push(context, snap, manager, ids)
        }

        private fun push(
            context: Context,
            snap: SnapshotCache?,
            manager: AppWidgetManager,
            ids: IntArray,
        ) {
            val views = render(context, snap)
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun render(context: Context, snap: SnapshotCache?): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_countdown)
            val face = NextStake.face(snap)
            views.setTextViewText(R.id.w_brand, "HEX")
            views.setTextViewText(R.id.w_primary, face.primary)
            views.setTextViewText(R.id.w_unit, face.unit)
            views.setTextViewText(R.id.w_secondary, face.caption)
            views.setTextColor(
                R.id.w_primary,
                if (face.urgent) context.getColor(R.color.hex_hot) else context.getColor(R.color.ink),
            )
            views.setTextColor(
                R.id.w_secondary,
                if (face.urgent) context.getColor(R.color.hex_hot) else context.getColor(R.color.pulse_pink),
            )
            val open = Intent(context, MainActivity::class.java)
            val tap = PendingIntent.getActivity(
                context,
                0,
                open,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, tap)
            return views
        }
    }
}
