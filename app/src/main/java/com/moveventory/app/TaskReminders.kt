package com.moveventory.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.work.*
import androidx.room.withTransaction
import com.moveventory.app.data.*
import kotlinx.coroutines.flow.first
import java.time.*
import java.util.Locale
import java.util.concurrent.TimeUnit

object ReminderPolicy {
    fun due(task:MovingTask,options:TaskOptions,project:Project):LocalDate? = runCatching {
        if(options.relativeDays!=null) LocalDate.parse(project.movingDate).minusDays(options.relativeDays.toLong())
        else task.dueDate.takeIf { it.isNotBlank() }?.let { LocalDate.parse(it) }
    }.getOrNull()
    fun quiet(time:LocalTime)=time.hour>=22 || time.hour<8
}

object TaskReminders {
    fun configure(context:Context,enabled:Boolean) {
        val manager=WorkManager.getInstance(context)
        if(enabled) manager.enqueueUniquePeriodicWork("moving-task-reminders",ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<TaskReminderWorker>(30,TimeUnit.MINUTES).build())
        else manager.cancelUniqueWork("moving-task-reminders")
    }
}

class TaskReminderWorker(context:Context,parameters:WorkerParameters):CoroutineWorker(context,parameters) {
    override suspend fun doWork():Result {
        if(ReminderPolicy.quiet(LocalTime.now())) return Result.success()
        val context=applicationContext
        if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(!manager.areNotificationsEnabled()) return Result.success()
        val db=InventoryDatabase.open(context)
        return try { db.withTransaction {
            // Serialize publication with inventory deletion so an older task snapshot
            // cannot repopulate reminder markers after the user's erase completes.
            val snapshot=InventoryRepository(db).snapshot(); val settings=context.preferences.data.first()
            val prefs=context.getSharedPreferences("reminder-deliveries",Context.MODE_PRIVATE)
            val pending=snapshot.operations.taskOptions.filter { it.reminder }.mapNotNull { option->
                val task=snapshot.tasks.find { it.id==option.taskId && !it.done } ?: return@mapNotNull null
                val project=snapshot.projects.find { it.id==task.projectId && !it.archived } ?: return@mapNotNull null
                val due=ReminderPolicy.due(task,option,project) ?: return@mapNotNull null
                if(due>LocalDate.now() || prefs.getString(task.id,null)==due.toString()) null else task.id to due.toString()
            }
            if(pending.isEmpty()) return@withTransaction Result.success()
            val locale=settings[stringPreferencesKey("locale")]
            val localized=if(locale.isNullOrBlank()) context else context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(locale)) })
            val channel="moving-checklist"
            manager.createNotificationChannel(NotificationChannel(channel,localized.getString(R.string.reminder_title),NotificationManager.IMPORTANCE_DEFAULT).apply { lockscreenVisibility=Notification.VISIBILITY_PRIVATE })
            val launch=PendingIntent.getActivity(context,0,Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            manager.notify(1701,NotificationCompat.Builder(context,channel).setSmallIcon(R.drawable.ic_stat_box)
                .setContentTitle(localized.getString(R.string.reminder_title)).setContentText(localized.getString(R.string.reminder_body))
                .setContentIntent(launch).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build())
            prefs.edit().also { edit->pending.forEach { edit.putString(it.first,it.second) } }.apply()
            Result.success()
        } } catch(_:Exception) { Result.retry() } finally { db.close() }
    }
}
