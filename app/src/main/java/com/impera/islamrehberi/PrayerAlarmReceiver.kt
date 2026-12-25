package com.impera.islamrehberi
import android.app.*
import android.content.*
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
class PrayerAlarmReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent){
  val name=intent.getStringExtra("name") ?: "Namaz"
  val kind=intent.getIntExtra("kind",0)
  val title=if(kind==0) "$name vaktine 10 dakika kaldı" else "$name vakti"
  val text=if(kind==0) "Hazırlanmanız için hatırlatma. Tamam'a basana kadar hatırlatmalar devam eder." else "$name namazı vakti girdi."
  val done=PendingIntent.getBroadcast(context,900+name.hashCode(),Intent(context,ReminderActionReceiver::class.java).putExtra("name",name),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val n=NotificationCompat.Builder(context,"prayer_channel").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(text).setPriority(NotificationCompat.PRIORITY_MAX).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).setAutoCancel(false).addAction(0,"Tamam",done).build()
  try{NotificationManagerCompat.from(context).notify(name.hashCode(),n)}catch(_:SecurityException){}
  if(kind==1){
   val alarm=context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
   val sound=PendingIntent.getBroadcast(context,1200+name.hashCode(),Intent(context,AdhanSoundReceiver::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   try{alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+1000,sound)}catch(_:Exception){}
  } else {
   val repeat=PendingIntent.getBroadcast(context,1300+name.hashCode(),Intent(context,ReminderRepeatReceiver::class.java).putExtra("name",name).putExtra("count",1),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
   try{(context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+120000,repeat)}catch(_:Exception){}
  }
 }
}
class ReminderActionReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){NotificationManagerCompat.from(c).cancel((i.getStringExtra("name")?:"").hashCode())}}
class ReminderRepeatReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){
 val name=i.getStringExtra("name")?:return; val count=i.getIntExtra("count",1)
 if(count>3)return
 val pi=PendingIntent.getBroadcast(c,900+name.hashCode(),Intent(c,ReminderActionReceiver::class.java).putExtra("name",name),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
 val n=NotificationCompat.Builder(c,"prayer_channel").setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("$name vakti yaklaşıyor").setContentText("Hatırlatma $count/3 — Tamam'a basın.").setPriority(NotificationCompat.PRIORITY_MAX).setVisibility(NotificationCompat.VISIBILITY_PUBLIC).addAction(0,"Tamam",pi).build()
 try{NotificationManagerCompat.from(c).notify(name.hashCode(),n)}catch(_:Exception){}
 if(count<3){val next=PendingIntent.getBroadcast(c,1400+name.hashCode(),Intent(c,ReminderRepeatReceiver::class.java).putExtra("name",name).putExtra("count",count+1),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);try{(c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,System.currentTimeMillis()+120000,next)}catch(_:Exception){}}
}}
class AdhanSoundReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){
 // Kendi lisanslı 10 saniyelik ezan kaydınızı app/src/main/res/raw/adhan.mp3 yoluna ekleyin.
 // Dosya eklendiğinde burada MediaPlayer ile oynatılabilir; bu başlangıç sürümü sistem bildirim sesini kullanır.
 val uri=android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_NOTIFICATION)
 try{android.media.RingtoneManager.getRingtone(c,uri)?.play()}catch(_:Exception){}
}}
class BootReceiver:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){
 // Yeniden başlatma sonrasında konum ve vakitler uygulama ilk açıldığında yeniden planlanır.
}}
