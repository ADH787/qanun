package com.qanunnative.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.qanunnative.app.MainActivity
import com.qanunnative.app.R
import com.qanunnative.app.data.Extras
import com.qanunnative.app.data.Theory
import java.util.Locale

/** Home-screen widget with the day's maqam in the app's language. */
class MaqamWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) update(context, appWidgetManager, id)
    }

    companion object {
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MaqamWidgetProvider::class.java))
            for (id in ids) update(context, manager, id)
        }

        private fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val sp = context.getSharedPreferences("qanun", Context.MODE_PRIVATE)
            val lang = sp.getString("language", "system") ?: "system"
            val arabic = lang == "ar" || (lang == "system" && Locale.getDefault().language == "ar")
            val maqam = Extras.maqamOfDay()
            val views = RemoteViews(context.packageName, R.layout.widget_maqam)
            views.setTextViewText(R.id.widget_caption, if (arabic) "مقام اليوم" else "MAQAM OF THE DAY")
            views.setTextViewText(
                R.id.widget_name,
                if (arabic) maqam.arabic.ifBlank { maqam.name } else "${maqam.name} · ${maqam.arabic}",
            )
            views.setTextViewText(R.id.widget_mood, if (arabic) maqam.moodAr else maqam.mood)
            views.setTextViewText(
                R.id.widget_family,
                if (arabic) "عائلة ${maqam.familyAr} · ${Extras.rootName(maqam.rootPc, "letters")} · افتح قانون"
                else "${maqam.family} family · root ${Extras.rootName(maqam.rootPc, "letters")} · open Qanun",
            )
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pending = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
