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
    fun quiet(time:LocalTime,start:LocalTime=LocalTime.of(22,0),end:LocalTime=LocalTime.of(8,0)):Boolean = when {
        start==end->false
        start<end->time>=start && time<end
        else->time>=start || time<end
    }
    fun candidates(s:Snapshot,today:LocalDate):List<Pair<String,String>> {
        val result=mutableListOf<Pair<String,String>>()
        fun active(id:String)=s.projects.any { it.id==id && !it.archived }
        fun expiry(key:String,date:String) { val due=runCatching { LocalDate.parse(date) }.getOrNull() ?: return
            if(!today.isBefore(due.minusDays(7))) result+=key to due.toString() }
        s.operations.taskOptions.filter { it.reminder }.forEach { option->
            val task=s.tasks.find { it.id==option.taskId && !it.done } ?: return@forEach
            val p=s.projects.find { it.id==task.projectId && !it.archived } ?: return@forEach
            val due=due(task,option,p) ?: return@forEach
            if(due<=today) result+=task.id to due.toString()
        }
        s.planning.storagePlans.filter { it.reminder=="ON" }.forEach { plan->s.operations.storage.find { it.id==plan.storageId && !it.archived && active(it.projectId) }?.let { expiry("storage:${it.id}",it.endDate) } }
        s.planning.attachmentPlans.filter { it.reminder=="ON" }.forEach { plan->s.operations.attachments.find { it.id==plan.attachmentId && active(it.projectId) }?.let { expiry("document:${it.id}",plan.expiryDate) } }
        s.planning.quotePlans.filter { it.reminder=="ON" }.forEach { plan->s.quotes.find { it.id==plan.quoteId && active(it.projectId) }?.let { expiry("quote:${it.id}",plan.expiryDate) } }
        s.planning.projectPlans.filter { it.reminder=="ON" && it.stage!="COMPLETED" }.forEach { plan->
            val p=s.projects.find { it.id==plan.projectId && !it.archived } ?: return@forEach
            val date=runCatching { LocalDate.parse(p.movingDate) }.getOrNull() ?: return@forEach
            val days=java.time.temporal.ChronoUnit.DAYS.between(today,date)
            if(days in listOf(28L,14L,7L,1L,0L)) result+="project:${p.id}:$days" to date.toString()
            if(days<0 && s.boxes.any { it.projectId==p.id && it.status !in listOf("UNPACKED","ARCHIVED") }) result+="unpacking:${p.id}" to today.with(java.time.DayOfWeek.MONDAY).toString()
        }
        return result
    }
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
        val context=applicationContext
        val preferences=context.preferences.data.first()
        val start=runCatching { LocalTime.parse(preferences[stringPreferencesKey("quiet_start")] ?: "22:00") }.getOrDefault(LocalTime.of(22,0))
        val end=runCatching { LocalTime.parse(preferences[stringPreferencesKey("quiet_end")] ?: "08:00") }.getOrDefault(LocalTime.of(8,0))
        if(ReminderPolicy.quiet(LocalTime.now(),start,end)) return Result.success()
        if(context.getSharedPreferences("reminder-deliveries",Context.MODE_PRIVATE).getLong("snoozeUntil",0)>System.currentTimeMillis()) return Result.success()
        if(Build.VERSION.SDK_INT>=33 && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return Result.success()
        val manager=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(!manager.areNotificationsEnabled()) return Result.success()
        val db=InventoryDatabase.open(context)
        return try { db.withTransaction {
            // Serialize publication with inventory deletion so an older task snapshot
            // cannot repopulate reminder markers after the user's erase completes.
            val snapshot=InventoryRepository(db).snapshot(); val settings=context.preferences.data.first()
            val prefs=context.getSharedPreferences("reminder-deliveries",Context.MODE_PRIVATE)
            val pending=ReminderPolicy.candidates(snapshot,LocalDate.now()).filter { prefs.getString(it.first,null)!=it.second }
            if(pending.isEmpty()) return@withTransaction Result.success()
            val locale=settings[stringPreferencesKey("locale")]
            val localized=if(locale.isNullOrBlank()) context else context.createConfigurationContext(android.content.res.Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(locale)) })
            val channel="moving-checklist"
            manager.createNotificationChannel(NotificationChannel(channel,localized.getString(R.string.reminder_title),NotificationManager.IMPORTANCE_DEFAULT).apply { lockscreenVisibility=Notification.VISIBILITY_PRIVATE })
            val launch=PendingIntent.getActivity(context,0,Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val snooze=PendingIntent.getBroadcast(context,1,Intent(context,ReminderSnoozeReceiver::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            manager.notify(1701,NotificationCompat.Builder(context,channel).setSmallIcon(R.drawable.ic_stat_box)
                .setContentTitle(localized.getString(R.string.reminder_title)).setContentText(localized.getString(R.string.reminder_body))
                .setContentIntent(launch).addAction(0,localized.getString(R.string.snooze_reminders),snooze).setAutoCancel(true).setVisibility(NotificationCompat.VISIBILITY_PRIVATE).build())
            prefs.edit().also { edit->pending.forEach { edit.putString(it.first,it.second) } }.apply()
            Result.success()
        } } catch(_:Exception) { Result.retry() } finally { db.close() }
    }
}

class ReminderSnoozeReceiver:android.content.BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        context.getSharedPreferences("reminder-deliveries",Context.MODE_PRIVATE).edit().clear().putLong("snoozeUntil",System.currentTimeMillis()+24*60*60*1000L).apply()
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(1701)
    }
}
