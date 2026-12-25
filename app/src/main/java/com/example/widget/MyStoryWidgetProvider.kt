package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.model.Question
import com.example.data.questions.QuestionBank

class MyStoryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val question = loadCurrentWidgetQuestion(context)
        appWidgetIds.forEach { widgetId ->
            updateWidgetView(context, appWidgetManager, widgetId, question)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_NEXT_QUESTION) {
            val current = loadCurrentWidgetQuestion(context)
            val next = QuestionBank.randomQuestion(excludingId = current.id)
            saveCurrentWidgetQuestion(context, next)
            pushUpdate(context, next)
        }
    }

    companion object {
        const val ACTION_NEXT_QUESTION = "com.example.widget.ACTION_NEXT_QUESTION"
        const val EXTRA_QUESTION_ID = "extra_question_id"
        const val EXTRA_OPEN_EDITOR = "extra_open_editor"
        private const val PREFS_NAME = "my_story_widget_prefs"
        private const val KEY_QUESTION_ID = "widget_question_id"

        fun loadCurrentWidgetQuestion(context: Context): Question {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val savedId = prefs.getString(KEY_QUESTION_ID, null)
            return savedId?.let { QuestionBank.byId(it) } ?: QuestionBank.dailyQuestion()
        }

        fun saveCurrentWidgetQuestion(context: Context, question: Question) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString(KEY_QUESTION_ID, question.id).apply()
        }

        fun pushUpdate(context: Context, question: Question) {
            saveCurrentWidgetQuestion(context, question)
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, MyStoryWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { widgetId ->
                updateWidgetView(appContext, manager, widgetId, question)
            }
        }

        private fun updateWidgetView(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            question: Question
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_my_story)
            views.setTextViewText(R.id.widget_category, question.category.shortName)
            views.setTextViewText(R.id.widget_question, question.text)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUESTION_ID, question.id)
                putExtra(EXTRA_OPEN_EDITOR, false)
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 1,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

            val writeIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUESTION_ID, question.id)
                putExtra(EXTRA_OPEN_EDITOR, true)
            }
            val writePending = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 2,
                writeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_answer, writePending)

            val nextIntent = Intent(context, MyStoryWidgetProvider::class.java).apply {
                action = ACTION_NEXT_QUESTION
            }
            val nextPending = PendingIntent.getBroadcast(
                context,
                appWidgetId * 10 + 3,
                nextIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_btn_next, nextPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
