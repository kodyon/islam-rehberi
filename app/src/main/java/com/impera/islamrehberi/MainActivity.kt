package com.impera.islamrehberi

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import org.json.JSONObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread
import kotlin.math.*

data class Prayer(val name:String,val time:String)
class MainActivity : Activity(), SensorEventListener {
    private val channel="prayer_channel"
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private lateinit var sensorManager: SensorManager
    private var azimuth=0f
    private var latitude=39.9
    private var longitude=32.85
    private var prayers=listOf<Prayer>()
    private val gold=0xffd7b56d.toInt()
    private val green=0xff102d27.toInt()
    private val cream=0xfff6f1e6.toInt()

    override fun onCreate(savedInstanceState:Bundle?) { super.onCreate(savedInstanceState)
        window.statusBarColor=green; window.navigationBarColor=green
        sensorManager=getSystemService(SENSOR_SERVICE) as SensorManager
        createChannel()
        buildShell()
        requestPermissionsIfNeeded()
        findLocationAndLoad()
    }
    private fun createChannel(){
        val c=NotificationChannel(channel,"Namaz vakti bildirimleri",NotificationManager.IMPORTANCE_HIGH).apply {
            description="Namaz vakti hatırlatmaları"; enableVibration(true); lockscreenVisibility=Notification.VISIBILITY_PUBLIC
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(c)
    }
    private fun buildShell(){
        root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setBackgroundColor(cream) }
        val header=TextView(this).apply { text="☾  İSLAM REHBERİ"; textSize=23f; setTextColor(gold); gravity=Gravity.CENTER; setPadding(12,22,12,18); setBackgroundColor(green); typeface=android.graphics.Typeface.DEFAULT_BOLD }
        root.addView(header)
        val scroll=ScrollView(this); content=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,14,16,20) }; scroll.addView(content); root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val nav=LinearLayout(this).apply { setBackgroundColor(green); gravity=Gravity.CENTER; orientation=LinearLayout.HORIZONTAL }
        listOf("Vakitler","Kıble","İbadet","Dualar").forEach { label -> val b=Button(this).apply { text=label; textSize=11f; setTextColor(gold); setBackgroundColor(green); setOnClickListener { showPage(label) } }; nav.addView(b,LinearLayout.LayoutParams(0,-2,1f)) }
        root.addView(nav); setContentView(root); showPage("Vakitler")
    }
    private fun card(title:String, body:String=""): LinearLayout {
        val box=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(16,14,16,14); setBackgroundColor(0xffffffff.toInt()) }
        val t=TextView(this).apply { text=title; textSize=18f; setTextColor(green); typeface=android.graphics.Typeface.DEFAULT_BOLD }
        box.addView(t)
        if(body.isNotBlank()) box.addView(TextView(this).apply { text=body; textSize=15f; setTextColor(0xff333333.toInt()); setPadding(0,8,0,0) })
        val p=LinearLayout.LayoutParams(-1,-2); p.bottomMargin=12; content.addView(box,p); return box
    }
    private fun button(label:String, action:()->Unit){ Button(this).apply { text=label; setOnClickListener{action()}; content.addView(this,LinearLayout.LayoutParams(-1,-2)) } }
    private fun showPage(page:String){
        content.removeAllViews()
        when(page){
            "Vakitler" -> {
                card("Selâmün aleyküm","Gününüz hayırlı ve bereketli olsun.")
                card("Konum","Konum bilgisi alınıyor…")
                if(prayers.isEmpty()) card("Namaz vakitleri","Vakitleri görmek için konum izni verin ve internet bağlantınızı kontrol edin.")
                else {
                    val next=prayers.firstOrNull { parseTime(it.time)>Calendar.getInstance().timeInMillis }
                    card("Bugünün namaz vakitleri",prayers.joinToString("\n"){"${it.name.padEnd(10)}  ${it.time}"}+"\n\nSıradaki vakit: ${next?.name ?: "Yarın"}")
                }
                card("Yaklaşan mübarek günler",specialDays())
                card("Namaz rekâtları","Sabah: 2 sünnet + 2 farz\nÖğle: 4 ilk sünnet + 4 farz + 2 son sünnet\nİkindi: 4 sünnet + 4 farz\nAkşam: 3 farz + 2 son sünnet\nYatsı: 4 ilk sünnet + 4 farz + 2 son sünnet + 3 vitir")
                card("Hava durumu","Hava durumu için konum ve internet bağlantısı gerekir. Bu sürümde hava durumu servisi henüz bağlanmadı.")
                button("Vakitleri yenile"){findLocationAndLoad()}
                button("Bildirim izinlerini kontrol et"){requestPermissionsIfNeeded()}
            }
            "Kıble" -> {
                card("Kıble pusulası","Telefonu düz tutun ve metal/mıknatıs kaynaklarından uzaklaştırın. Pusula sensörü bulunmayan cihazlarda yön gösterilemeyebilir.")
                val compass=TextView(this).apply { text="🧭\n${qiblaDirection().roundToInt()}°"; textSize=36f; gravity=Gravity.CENTER; setTextColor(green); setPadding(20,40,20,40) }; content.addView(compass)
                val delta=((qiblaDirection()-azimuth+360)%360)
                card("Yön bilgisi","Kıble açısı: ${qiblaDirection().roundToInt()}°\nTelefon yönü: ${azimuth.roundToInt()}°\nÇevirmeniz gereken açı: ${delta.roundToInt()}°")
            }
            "İbadet" -> {
                card("Abdest nasıl alınır?","1. Niyet edilir ve besmele çekilir.\n2. Eller bileklere kadar üç kez yıkanır.\n3. Ağız ve burun üç kez temizlenir.\n4. Yüz üç kez yıkanır.\n5. Kollar dirseklerle birlikte üç kez yıkanır.\n6. Baş mesh edilir, kulaklar ve ense mesh edilir.\n7. Ayaklar topuklarla birlikte üç kez yıkanır.")
                card("Namazın temel sırası","Niyet → İftitah tekbiri → Kıyam ve kıraat → Rükû → Secde → Oturuş → Selâm. Ayrıntılar mezhebe göre farklılık gösterebilir.")
                card("Namaz sonrası tesbihat","33 × Sübhanallah\n33 × Elhamdülillah\n33 × Allahu Ekber\nArdından tehlil duası okunabilir.")
                var count=0
                val counter=TextView(this).apply { text="Tesbih sayacı: 0 / 33"; textSize=20f; gravity=Gravity.CENTER; setTextColor(green); setPadding(8,16,8,16) }; content.addView(counter)
                button("Tesbih çek"){ count++; if(count>33) count=1; counter.text="Tesbih sayacı: $count / 33" }
                button("Sayacı sıfırla"){count=0;counter.text="Tesbih sayacı: 0 / 33"}
            }
            "Dualar" -> {
                card("Günün duası","Rabbimiz! Bize dünyada iyilik, ahirette de iyilik ver ve bizi ateş azabından koru. (Bakara 2:201)")
                card("Bereket duası","Allahümme bârik lenâ fî mâ razaktenâ ve kınâ azâben-nâr. (Anlamı: Allah’ım, bizi rızıklandırdıklarını bereketli kıl ve bizi ateş azabından koru.)")
                card("Korunma duası","Bismillâhillezî lâ yedurru measmihi şey’ün fil ardı ve lâ fissemâi ve hüves-semîul alîm.")
                card("Şifa duası","Allahümme rabben-nâs, ezhibi’l-be’se, işfi ente’ş-Şâfî. Lâ şifâe illâ şifâük.")
                card("Nazar için","Felak ve Nâs sûreleri ile Âyet’el-Kürsî okunabilir.")
                card("Namaz sonrası zikir","33 defa Sübhanallah, 33 defa Elhamdülillah, 33 defa Allahu Ekber.")
            }
        }
    }
    private fun specialDays():String {
        val h=android.icu.util.IslamicCalendar()
        val month=h.get(android.icu.util.Calendar.MONTH)+1; val day=h.get(android.icu.util.Calendar.DAY_OF_MONTH)
        val names=mapOf(1 to "Muharrem",2 to "Safer",3 to "Rebiülevvel",4 to "Rebiülahir",5 to "Cemaziyelevvel",6 to "Cemaziyelahir",7 to "Recep",8 to "Şaban",9 to "Ramazan",10 to "Şevval",11 to "Zilkade",12 to "Zilhicce")
        return "Hicrî tarih: $day ${names[month] ?: ""}\nRamazan ve kandil tarihleri hicrî takvime göre değişir. Resmî takvimle doğrulayınız."
    }
    private fun requestPermissionsIfNeeded(){
        val list=mutableListOf<String>()
        if(ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if(Build.VERSION.SDK_INT>=33 && ActivityCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.POST_NOTIFICATIONS)
        if(list.isNotEmpty()) ActivityCompat.requestPermissions(this,list.toTypedArray(),44)
        if(Build.VERSION.SDK_INT>=31 && !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()){
            // Kullanıcı isterse sistem ayarlarından kesin alarm iznini açabilir.
            try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) } catch(_:Exception){}
        }
    }
    private fun findLocationAndLoad(){
        try {
            val lm=getSystemService(LOCATION_SERVICE) as LocationManager
            if(ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissionsIfNeeded();return}
            val loc=lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if(loc!=null){latitude=loc.latitude;longitude=loc.longitude}
        } catch(_:Exception){}
        loadPrayerTimes()
    }
    private fun loadPrayerTimes(){
        thread {
            try {
                val date=SimpleDateFormat("dd-MM-yyyy",Locale.US).format(Date())
                val json=JSONObject(URL("https://api.aladhan.com/v1/timings/$date?latitude=$latitude&longitude=$longitude&method=13").readText())
                val t=json.getJSONObject("data").getJSONObject("timings")
                val names=listOf("Fajr" to "İmsak","Dhuhr" to "Öğle","Asr" to "İkindi","Maghrib" to "Akşam","Isha" to "Yatsı")
                prayers=names.map { Prayer(it.second,t.getString(it.first).substringBefore(" ")) }
                scheduleAll()
                runOnUiThread{showPage("Vakitler")}
            } catch(e:Exception){runOnUiThread{showPage("Vakitler")}}
        }
    }
    private fun parseTime(s:String):Long {
        val parts=s.split(":"); val c=Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY,parts[0].toInt());c.set(Calendar.MINUTE,parts[1].toInt());c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0)
        return c.timeInMillis
    }
    private fun scheduleAll(){
        val am=getSystemService(ALARM_SERVICE) as AlarmManager
        prayers.forEachIndexed { i,p ->
            val time=parseTime(p.time)
            val pre=if(time-10*60*1000>System.currentTimeMillis())time-10*60*1000 else if(time>System.currentTimeMillis())time-10*60*1000 else -1
            if(pre>0) schedule(am,pre,i,0)
            if(time>System.currentTimeMillis()) schedule(am,time,i,1)
        }
    }
    private fun schedule(am:AlarmManager,at:Long,index:Int,kind:Int){
        val pi=PendingIntent.getBroadcast(this,100+index*2+kind,Intent(this,PrayerAlarmReceiver::class.java).putExtra("name",prayers[index].name).putExtra("kind",kind),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try { if(Build.VERSION.SDK_INT>=23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi) else am.setExact(AlarmManager.RTC_WAKEUP,at,pi) }
        catch(_:SecurityException){am.set(AlarmManager.RTC_WAKEUP,at,pi)}
    }
    private fun qiblaDirection():Double{
        val ka=Math.toRadians(21.4225); val ko= Math.toRadians(39.8262); val la=Math.toRadians(latitude); val lo=Math.toRadians(longitude)
        return (Math.toDegrees(atan2(sin(ko-lo),cos(la)*tan(ka)-sin(la)*cos(ko-lo)))+360)%360
    }
    override fun onResume(){super.onResume(); sensorManager.getDefaultSensor(Sensor.TYPE_ORIENTATION)?.also{sensorManager.registerListener(this,it,SensorManager.SENSOR_DELAY_UI)}}
    override fun onPause(){super.onPause();sensorManager.unregisterListener(this)}
    override fun onSensorChanged(e:SensorEvent){if(e.sensor.type==Sensor.TYPE_ORIENTATION) azimuth=e.values[0]}
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
}
