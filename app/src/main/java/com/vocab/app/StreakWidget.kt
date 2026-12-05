package com.vocab.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class StreakWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) render(context, appWidgetManager, id)
    }

    companion object {
        fun render(context: Context, mgr: AppWidgetManager, id: Int) {
            Store.init(context)
            val streak = Store.streak()
            val done = Store.today() > 0
            val rv = RemoteViews(context.packageName, R.layout.widget_streak)
            val who = Store.name.ifBlank { "друг" }
            var away = 0
            while (away < 30 && Store.dayCount(away) == 0) away++
            val state = when {
                done -> 2
                away >= 3 -> 1
                else -> 0
            }
            val rnd = java.util.Random(System.currentTimeMillis() / 1_800_000L)
            val phrases = when (state) {
                2 -> listOf(
                    "$who, отличная работа!",
                    "Серия продолжается",
                    "На сегодня всё, лис гордится тобой",
                    "Завтра ждём снова"
                )
                1 -> listOf(
                    "Я скучаю, $who",
                    "Слова начали забываться…",
                    "Вернёшься сегодня?",
                    "Серия ждёт тебя"
                )
                else -> listOf(
                    "$who, лис ждёт урок",
                    "Пять минут — и серия цела",
                    "Слова сами себя не выучат",
                    "Давай один быстрый урок?"
                )
            }
            val poseBase = intArrayOf(1, 5, 9)[state]
            val pose = poseBase + rnd.nextInt(4)
            val poseId = context.resources.getIdentifier("fox_pose_$pose", "drawable", context.packageName)
            if (poseId != 0) rv.setImageViewResource(R.id.s_fox, poseId)
            rv.setTextViewText(R.id.s_title, "🔥 $streak")
            rv.setTextViewText(R.id.s_sub, phrases[rnd.nextInt(phrases.size)])
            val pi = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            rv.setOnClickPendingIntent(R.id.s_root, pi)
            mgr.updateAppWidget(id, rv)
        }

        fun refresh(context: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(context)
                for (id in mgr.getAppWidgetIds(ComponentName(context, StreakWidget::class.java))) render(context, mgr, id)
            } catch (e: Exception) {
            }
        }
    }
}
