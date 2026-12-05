/*
 * Copyright 2026 Diyan Shah
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.project.expenseapp.quickadd

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import app.project.expenseapp.R

/**
 * Home-screen widget: one tap opens the quick-add box.
 * It picks its layout from the size the launcher actually gives it (in dp), so it looks right on
 * Samsung, Xiaomi/Redmi, Pixel and others: a round + when narrow, the + with text when wider.
 */
class QuickAddWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) {
        update(context, manager, id)
    }

    private fun update(context: Context, manager: AppWidgetManager, id: Int) {
        val views = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+: the launcher switches between these by itself as the widget is resized.
            RemoteViews(
                mapOf(
                    SizeF(40f, 40f) to layout(context, R.layout.widget_quick_add_small),
                    SizeF(WIDE_FROM_DP, 40f) to layout(context, R.layout.widget_quick_add),
                ),
            )
        } else {
            val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, WIDE_FROM_DP.toInt())
            layout(context, if (width >= WIDE_FROM_DP) R.layout.widget_quick_add else R.layout.widget_quick_add_small)
        }
        manager.updateAppWidget(id, views)
    }

    private fun layout(context: Context, layoutId: Int): RemoteViews {
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, QuickAddActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return RemoteViews(context.packageName, layoutId).apply { setOnClickPendingIntent(R.id.widget_root, open) }
    }

    private companion object {
        /** Below this width (dp) only the round + button fits. */
        const val WIDE_FROM_DP = 140f
    }
}
