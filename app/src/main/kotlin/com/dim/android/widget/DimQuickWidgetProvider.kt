package com.dim.android.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.edit
import com.dim.android.MainActivity
import com.dim.android.R

/**
 * AMOLED Black & Gold home-screen widget displaying the latest/pinned note preview
 * alongside one-tap buttons for Quick Dictate, Notes, and Freebies.
 */
class DimQuickWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    for (widgetId in appWidgetIds) {
      updateWidget(context, appWidgetManager, widgetId)
    }
  }

  companion object {
    private const val PREFS_NAME = "dim_widget_cache"
    private const val KEY_NOTE_TITLE = "latest_note_title"
    private const val KEY_NOTE_PREVIEW = "latest_note_preview"

    fun syncLatestNoteSnapshot(context: Context, title: String?, preview: String?) {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      prefs.edit {
        putString(KEY_NOTE_TITLE, title?.trim().orEmpty())
        putString(KEY_NOTE_PREVIEW, preview?.trim().orEmpty())
      }
      refreshAll(context.applicationContext)
    }

    fun refreshAll(context: Context) {
      val manager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, DimQuickWidgetProvider::class.java)
      val ids = manager.getAppWidgetIds(component)
      if (ids.isEmpty()) return
      for (id in ids) {
        updateWidget(context, manager, id)
      }
    }

    private fun updateWidget(
      context: Context,
      manager: AppWidgetManager,
      widgetId: Int,
    ) {
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      val title = prefs.getString(KEY_NOTE_TITLE, "").orEmpty()
      val preview = prefs.getString(KEY_NOTE_PREVIEW, "").orEmpty()

      val views = RemoteViews(context.packageName, R.layout.widget_dim_quick)
      views.setTextViewText(
        R.id.widget_note_title,
        if (title.isNotBlank()) title else "Quick Voice & Notes",
      )
      views.setTextViewText(
        R.id.widget_note_preview,
        if (preview.isNotBlank()) preview else "Tap Dictate to capture a note, or open Freebies.",
      )

      views.setOnClickPendingIntent(
        R.id.widget_btn_dictate,
        buildLaunchPendingIntent(
          context = context,
          requestCode = 401,
          tab = MainActivity.TAB_VOICE,
          voiceSegment = MainActivity.VOICE_SEG_DICTATE,
        ),
      )
      views.setOnClickPendingIntent(
        R.id.widget_btn_notes,
        buildLaunchPendingIntent(
          context = context,
          requestCode = 402,
          tab = MainActivity.TAB_VOICE,
          voiceSegment = MainActivity.VOICE_SEG_NOTES,
        ),
      )
      views.setOnClickPendingIntent(
        R.id.widget_btn_freebies,
        buildLaunchPendingIntent(
          context = context,
          requestCode = 403,
          tab = MainActivity.TAB_RADAR,
          voiceSegment = -1,
        ),
      )
      views.setOnClickPendingIntent(
        R.id.widget_note_container,
        buildLaunchPendingIntent(
          context = context,
          requestCode = 404,
          tab = MainActivity.TAB_VOICE,
          voiceSegment = MainActivity.VOICE_SEG_NOTES,
        ),
      )

      manager.updateAppWidget(widgetId, views)
    }

    private fun buildLaunchPendingIntent(
      context: Context,
      requestCode: Int,
      tab: Int,
      voiceSegment: Int,
    ): PendingIntent {
      val intent =
        Intent(context, MainActivity::class.java).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
          putExtra(MainActivity.EXTRA_OPEN_TAB, tab)
          if (voiceSegment >= 0) {
            putExtra(MainActivity.EXTRA_VOICE_SEGMENT, voiceSegment)
          }
        }
      return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }
  }
}
