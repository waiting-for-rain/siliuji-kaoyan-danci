package com.waitingforrain.cetvocab

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

// 本地复习提醒：AlarmManager 非精确闹钟 + 本地通知，无网络、无第三方推送。
object Reminder {
    const val CHANNEL = "cet-reminder"
    fun nextTriggerMs(time: String, now: Long = System.currentTimeMillis()): Long {
        val p = time.split(":"); val h = p.getOrNull(0)?.toIntOrNull() ?: 20
        val m = p.getOrNull(1)?.toIntOrNull() ?: 0
        val c = Calendar.getInstance().apply {
            timeInMillis = now; set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }
    private fun pending(ctx: Context): PendingIntent {
        val intent = Intent(ctx, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(ctx, 42, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun schedule(ctx: Context, time: String) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.set(AlarmManager.RTC_WAKEUP, nextTriggerMs(time), pending(ctx))
        } catch (e: Exception) { }
    }
    fun cancel(ctx: Context) {
        try {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.cancel(pending(ctx))
        } catch (e: Exception) { }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent?) {
        try {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel(Reminder.CHANNEL,
                    "复习提醒", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val open = PendingIntent.getActivity(ctx, 43,
                Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(ctx, Reminder.CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("我的四六级")
                .setContentText("到复习时间啦，背完今天的词再休息。")
                .setContentIntent(open).setAutoCancel(true).build()
            nm.notify(42, n)
            // 明天同一时间再提醒（读本机 prefs）
            val prefsText = try {
                java.io.File(ctx.filesDir, "prefs.json").takeIf { it.exists() }?.readText()
            } catch (e: Exception) { null }
            val prefs = org.json.JSONObject(prefsText ?: "{}")
            if (prefs.optString("cet-reminder") == "on")
                Reminder.schedule(ctx, prefs.optString("cet-reminder-time").ifEmpty { "20:00" })
        } catch (e: Exception) { }
    }
}
