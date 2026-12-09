package com.bipul.fintrack.util.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Utility helper to manage high-priority notification channels and trigger budget alerts.
 */
object NotificationHelper {

    const val CHANNEL_ID = "budget_alerts_channel"
    const val CHANNEL_NAME = "Budget Alerts"
    const val CHANNEL_DESCRIPTION = "High priority notification channel for category budget limit warnings and alerts"

    /**
     * Creates high importance notification channel on Android O+.
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
            }

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            notificationManager?.createNotificationChannel(channel)
        }
    }

    /**
     * Checks if notification permission is granted on Android 13+ (TIRAMISU).
     */
    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Builds and displays a local high-priority notification using NotificationCompat.
     */
    @SuppressLint("MissingPermission")
    fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String
    ) {
        if (!hasNotificationPermission(context)) return

        createNotificationChannel(context)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    /**
     * Triggers budget alert notification (Warning at 80% or Exceeded at 100%).
     */
    fun showBudgetAlert(
        context: Context,
        categoryName: String,
        spentAmount: Double,
        budgetAmount: Double,
        is100Percent: Boolean = false
    ) {
        val percentage = (spentAmount / budgetAmount * 100).toInt()
        val title = if (is100Percent) "Budget Limit Exceeded!" else "Budget Warning (80%)"
        val message = if (is100Percent) {
            "You spent ৳ ${"%.2f".format(spentAmount)} in $categoryName, exceeding your budget limit of ৳ ${"%.2f".format(budgetAmount)} ($percentage%)."
        } else {
            "You spent ৳ ${"%.2f".format(spentAmount)} in $categoryName ($percentage% of your ৳ ${"%.2f".format(budgetAmount)} budget)."
        }
        val notificationId = ((categoryName + if (is100Percent) "_100" else "_80").hashCode() and 0x7FFFFFFF)
        showNotification(context, notificationId, title, message)
    }
}
