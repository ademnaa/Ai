package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.ProgressPreferences
import com.example.data.model.PrayerCalcMethod
import com.example.data.model.PrayerCitiesCatalog
import com.example.data.model.WorshipLogic
import com.example.data.network.IslamicOnlineService
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.Calendar

object ReminderChannels {
    const val PRAYER = "warattil_prayer_channel"
    const val AZKAR = "warattil_azkar_channel"
    const val WIRD = "warattil_wird_channel"

    fun ensureCreated(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                PRAYER,
                "مواقيت الصلاة والأذان",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تنبيهات دخول أوقات الصلوات الخمس"
                enableVibration(true)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                AZKAR,
                "أذكار الصباح والمساء",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "تذكير يومي بأذكار الصباح والمساء"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(
                WIRD,
                "الورد اليومي والمراجعة",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "تذكير ذكي إذا لم تُكمل وردك أو حفظك اليومي"
                enableVibration(true)
            }
        )
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderChannels.ensureCreated(context)
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                val pending = goAsync()
                Thread {
                    runCatching {
                        runBlocking {
                            val prefs = ProgressPreferences(context).progressFlow.first()
                            ReminderScheduler.syncAll(context, prefs)
                        }
                    }
                    pending.finish()
                }.start()
                return
            }

            ReminderScheduler.ACTION_PRAYER -> {
                val prayerId = intent.getStringExtra(ReminderScheduler.EXTRA_ID) ?: "prayer"
                val name = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "الصلاة"
                val city = intent.getStringExtra(ReminderScheduler.EXTRA_BODY) ?: ""
                showNotification(
                    context = context,
                    channelId = ReminderChannels.PRAYER,
                    notificationId = 1000 + prayerId.hashCode().and(0xFF),
                    title = "حان الآن وقت صلاة $name",
                    body = if (city.isNotBlank()) "حسب توقيت $city — حيّ على الصلاة" else "تقبّل الله طاعتك"
                )
                // Re-schedule next day
                val pending = goAsync()
                Thread {
                    runCatching {
                        runBlocking {
                            val prefs = ProgressPreferences(context).progressFlow.first()
                            ReminderScheduler.syncAll(context, prefs)
                        }
                    }
                    pending.finish()
                }.start()
            }

            ReminderScheduler.ACTION_MORNING_AZKAR -> {
                showNotification(
                    context = context,
                    channelId = ReminderChannels.AZKAR,
                    notificationId = 2001,
                    title = "أذكار الصباح",
                    body = "حصّن يومك بذكر الله وابدأ صباحك بالطمأنينة والبركة."
                )
                ReminderScheduler.scheduleDaily(
                    context,
                    ReminderScheduler.REQ_MORNING,
                    ReminderScheduler.ACTION_MORNING_AZKAR,
                    intent.getIntExtra(ReminderScheduler.EXTRA_HOUR, 7),
                    intent.getIntExtra(ReminderScheduler.EXTRA_MINUTE, 0)
                )
            }

            ReminderScheduler.ACTION_EVENING_AZKAR -> {
                showNotification(
                    context = context,
                    channelId = ReminderChannels.AZKAR,
                    notificationId = 2002,
                    title = "أذكار المساء",
                    body = "لا تنسَ أذكار المساء لتكون في حفظ الله ورعايته هذه الليلة."
                )
                ReminderScheduler.scheduleDaily(
                    context,
                    ReminderScheduler.REQ_EVENING,
                    ReminderScheduler.ACTION_EVENING_AZKAR,
                    intent.getIntExtra(ReminderScheduler.EXTRA_HOUR, 18),
                    intent.getIntExtra(ReminderScheduler.EXTRA_MINUTE, 0)
                )
            }

            ReminderScheduler.ACTION_WIRD_CHECK -> {
                val pending = goAsync()
                Thread {
                    runCatching {
                        runBlocking {
                            val prefs = ProgressPreferences(context).progressFlow.first()
                            if (prefs.wirdReminderEnabled && prefs.dailyAyahsRead < prefs.dailyGoal) {
                                val left = (prefs.dailyGoal - prefs.dailyAyahsRead).coerceAtLeast(1)
                                showNotification(
                                    context = context,
                                    channelId = ReminderChannels.WIRD,
                                    notificationId = 3001,
                                    title = "لم تُكمل وردك اليومي بعد",
                                    body = "تبقّى لك $left آية لتحقيق هدفك اليوم (${prefs.dailyGoal} آية). افتح ورتّل الآن!"
                                )
                            }
                            if (prefs.wirdReminderEnabled) {
                                ReminderScheduler.scheduleDaily(
                                    context,
                                    ReminderScheduler.REQ_WIRD,
                                    ReminderScheduler.ACTION_WIRD_CHECK,
                                    prefs.wirdReminderHour,
                                    prefs.wirdReminderMinute
                                )
                            }
                        }
                    }
                    pending.finish()
                }.start()
            }
        }
    }

    companion object {
        fun showNotification(
            context: Context,
            channelId: String,
            notificationId: Int,
            title: String,
            body: String
        ) {
            ReminderChannels.ensureCreated(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val contentPending = PendingIntent.getActivity(
                context,
                notificationId,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentPending)
                .build()

            runCatching {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
            }
        }
    }
}

object ReminderScheduler {
    const val ACTION_PRAYER = "com.example.warattil.ACTION_PRAYER_REMINDER"
    const val ACTION_MORNING_AZKAR = "com.example.warattil.ACTION_MORNING_AZKAR"
    const val ACTION_EVENING_AZKAR = "com.example.warattil.ACTION_EVENING_AZKAR"
    const val ACTION_WIRD_CHECK = "com.example.warattil.ACTION_WIRD_CHECK"

    const val EXTRA_ID = "extra_id"
    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_BODY = "extra_body"
    const val EXTRA_HOUR = "extra_hour"
    const val EXTRA_MINUTE = "extra_minute"

    const val REQ_MORNING = 4101
    const val REQ_EVENING = 4102
    const val REQ_WIRD = 4103

    private val prayerReqCodes = mapOf(
        "fajr" to 4001,
        "dhuhr" to 4002,
        "asr" to 4003,
        "maghrib" to 4004,
        "isha" to 4005
    )

    fun syncAll(context: Context, prefs: com.example.data.local.UserProgressData) {
        ReminderChannels.ensureCreated(context)

        // Prayer alarms (prefer cached online timings, fallback to astronomical calculation)
        if (prefs.prayerNotificationsEnabled) {
            val city = PrayerCitiesCatalog.findById(prefs.selectedCityId)
            val method = PrayerCalcMethod.fromId(prefs.prayerCalcMethodId)
            val cached = IslamicOnlineService(context).getCachedPrayerTimes(city.id, method.id)
            val entries = cached?.entries ?: WorshipLogic.calculatePrayerTimes(
                lat = city.latitude,
                lng = city.longitude,
                timeZoneId = city.timeZoneId,
                method = method
            ).entries

            entries.filter { it.isObligatory }.forEach { entry ->
                val reqCode = prayerReqCodes[entry.id] ?: return@forEach
                schedulePrayerAlarm(context, reqCode, entry.id, entry.nameArabic, city.nameArabic, entry.hour, entry.minute)
            }
        } else {
            prayerReqCodes.values.forEach { cancel(context, it, ACTION_PRAYER) }
        }

        // Morning Azkar
        if (prefs.morningAzkarEnabled) {
            scheduleDaily(context, REQ_MORNING, ACTION_MORNING_AZKAR, prefs.morningAzkarHour, prefs.morningAzkarMinute)
        } else {
            cancel(context, REQ_MORNING, ACTION_MORNING_AZKAR)
        }

        // Evening Azkar
        if (prefs.eveningAzkarEnabled) {
            scheduleDaily(context, REQ_EVENING, ACTION_EVENING_AZKAR, prefs.eveningAzkarHour, prefs.eveningAzkarMinute)
        } else {
            cancel(context, REQ_EVENING, ACTION_EVENING_AZKAR)
        }

        // Smart Wird / Memorization check
        if (prefs.wirdReminderEnabled) {
            scheduleDaily(context, REQ_WIRD, ACTION_WIRD_CHECK, prefs.wirdReminderHour, prefs.wirdReminderMinute)
        } else {
            cancel(context, REQ_WIRD, ACTION_WIRD_CHECK)
        }
    }

    private fun schedulePrayerAlarm(
        context: Context,
        requestCode: Int,
        prayerId: String,
        prayerName: String,
        cityName: String,
        hour: Int,
        minute: Int
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_PRAYER
            putExtra(EXTRA_ID, prayerId)
            putExtra(EXTRA_TITLE, prayerName)
            putExtra(EXTRA_BODY, cityName)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleNextOccurrence(context, hour, minute, pi)
    }

    fun scheduleDaily(
        context: Context,
        requestCode: Int,
        action: String,
        hour: Int,
        minute: Int
    ) {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleNextOccurrence(context, hour, minute, pi)
    }

    private fun scheduleNextOccurrence(context: Context, hour: Int, minute: Int, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target.timeInMillis, pi)
        }
    }

    private fun cancel(context: Context, requestCode: Int, action: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply { this.action = action }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        am.cancel(pi)
        pi.cancel()
    }

    fun sendTestNotification(context: Context) {
        ReminderReceiver.showNotification(
            context = context,
            channelId = ReminderChannels.WIRD,
            notificationId = 9999,
            title = "تنبيهات ورتّل تعمل بنجاح",
            body = "سنذكّرك بمواقيت الصلاة وأذكار الصباح والمساء ووردك اليومي في أوقاتها بإذن الله."
        )
    }
}
