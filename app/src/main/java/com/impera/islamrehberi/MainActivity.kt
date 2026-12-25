package com.impera.islamrehberi

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.widget.*
import androidx.core.app.ActivityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
    private var latitude=40.55
    private var longitude=34.95
    private var prayers=listOf<Prayer>()
    private var currentPage="Vakitler"
    private var compassView: CompassView?=null
    private var directionText: TextView?=null
    private var counterText: TextView?=null
    private var countdownText: TextView?=null
    private val countdownHandler=Handler(Looper.getMainLooper())
    private val countdownRunnable=object:Runnable { override fun run(){ updateCountdown(); countdownHandler.postDelayed(this,1000) } }
    private var tasbihCount=0
    private val green=Color.rgb(13,48,42)
    private val green2=Color.rgb(22,75,63)
    private val gold=Color.rgb(213,177,101)
    private val cream=Color.rgb(247,243,231)
    private val ink=Color.rgb(29,55,48)
    private val accent=Color.rgb(51,137,111)

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor=green
        window.navigationBarColor=green
        if(Build.VERSION.SDK_INT>=29) {
            window.isNavigationBarContrastEnforced=false
            window.isStatusBarContrastEnforced=false
        }
        sensorManager=getSystemService(SENSOR_SERVICE) as SensorManager
        tasbihCount=getPreferences(MODE_PRIVATE).getInt("tasbih_count",0)
        createChannel()
        buildShell()
        requestPermissionsIfNeeded()
        findLocationAndLoad()
    }

    private fun createChannel(){
        if(Build.VERSION.SDK_INT>=26){
            val c=NotificationChannel(channel,"Namaz vakti bildirimleri",NotificationManager.IMPORTANCE_HIGH).apply {
                description="Namaz vakti hatırlatmaları"
                enableVibration(true)
                lockscreenVisibility=Notification.VISIBILITY_PUBLIC
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(c)
        }
    }

    private fun rounded(colors:IntArray, radius:Float=24f, stroke:Int=0): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR,colors).apply {
            cornerRadius=radius
            if(stroke!=0) setStroke(dp(1),stroke)
        }
    private fun dp(v:Int)= (v*resources.displayMetrics.density).toInt()

    private fun buildShell(){
        root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            background=rounded(intArrayOf(Color.rgb(250,247,237),Color.rgb(232,239,224)),0f)
            clipToPadding=false
        }
        // Android 15 edge-to-edge: reserve system-bar space so the title never sits under the clock/status icons.
        ViewCompat.setOnApplyWindowInsetsListener(root){ view, insets ->
            val bars=insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(0,bars.top,0,0)
            insets
        }

        val header=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            gravity=Gravity.CENTER
            setPadding(dp(16),dp(12),dp(16),dp(16))
            background=rounded(intArrayOf(green,green2),0f)
        }
        val title=TextView(this).apply {
            text="☾   İSLAM REHBERİ"
            textSize=24f
            setTextColor(gold)
            gravity=Gravity.CENTER
            typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD)
            letterSpacing=.04f
        }
        val subtitle=TextView(this).apply {
            text="Vakit • Huzur • İbadet"
            textSize=12f
            setTextColor(Color.rgb(226,213,177))
            gravity=Gravity.CENTER
            setPadding(0,dp(3),0,0)
        }
        header.addView(title); header.addView(subtitle)
        root.addView(header,LinearLayout.LayoutParams(-1,-2))

        val scroll=ScrollView(this).apply { clipToPadding=false; isFillViewport=false }
        content=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(15),dp(16),dp(15),dp(22))
        }
        scroll.addView(content)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))

        val nav=LinearLayout(this).apply {
            orientation=LinearLayout.HORIZONTAL
            gravity=Gravity.CENTER
            setPadding(dp(8),dp(9),dp(8),dp(10))
            background=rounded(intArrayOf(green2,green),0f)
        }
        val items=listOf(Triple("Vakitler","☼","Vakitler"),Triple("Kıble","🧭","Kıble"),Triple("İbadet","📿","İbadet"),Triple("Dualar","✧","Dualar"))
        items.forEach { (label,icon,page) ->
            val item=LinearLayout(this).apply {
                orientation=LinearLayout.VERTICAL
                gravity=Gravity.CENTER
                setPadding(dp(4),dp(7),dp(4),dp(7))
                background=rounded(intArrayOf(green2,green2),18f)
                setOnClickListener { showPage(page) }
            }
            item.addView(TextView(this).apply { text=icon; textSize=23f; gravity=Gravity.CENTER; setTextColor(gold) })
            item.addView(TextView(this).apply { text=label; textSize=12f; gravity=Gravity.CENTER; setTextColor(Color.WHITE); typeface=android.graphics.Typeface.DEFAULT_BOLD })
            val lp=LinearLayout.LayoutParams(0,dp(62),1f); lp.setMargins(dp(3),0,dp(3),0)
            nav.addView(item,lp)
        }
        root.addView(nav,LinearLayout.LayoutParams(-1,-2))
        setContentView(root)
        ViewCompat.requestApplyInsets(root)
        showPage("Vakitler")
    }

    private fun card(title:String, body:String="", emoji:String="✦"): LinearLayout {
        val box=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(16),dp(15),dp(16),dp(16))
            background=rounded(intArrayOf(Color.WHITE,Color.rgb(255,253,247)),22f,Color.rgb(231,216,177))
            elevation=dp(2).toFloat()
        }
        val head=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        head.addView(TextView(this).apply {
            text=emoji; textSize=20f; setTextColor(gold); gravity=Gravity.CENTER
            background=rounded(intArrayOf(green2,green),30f)
            val p=LinearLayout.LayoutParams(dp(38),dp(38)); p.marginEnd=dp(10); layoutParams=p
        })
        head.addView(TextView(this).apply {
            text=title; textSize=18f; setTextColor(green); typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD)
        },LinearLayout.LayoutParams(0,-2,1f))
        box.addView(head)
        if(body.isNotBlank()) box.addView(TextView(this).apply {
            text=body; textSize=15.5f; setTextColor(ink); setLineSpacing(dp(3).toFloat(),1f)
            setPadding(0,dp(10),0,0)
        })
        val p=LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(12); content.addView(box,p)
        return box
    }

    private fun actionButton(label:String, icon:String, colors:IntArray=intArrayOf(48,129,104), action:()->Unit){
        val b=TextView(this).apply {
            text="$icon   $label"; textSize=15f; gravity=Gravity.CENTER
            setTextColor(Color.WHITE); typeface=android.graphics.Typeface.DEFAULT_BOLD
            setPadding(dp(14),dp(17),dp(14),dp(17))
            background=rounded(intArrayOf(Color.rgb(colors[0],colors[1],colors[2]),green2),30f,gold)
            elevation=dp(4).toFloat()
            setOnClickListener{action()}
        }
        val lp=LinearLayout.LayoutParams(-1,dp(58)); lp.setMargins(dp(3),dp(3),dp(3),dp(13)); content.addView(b,lp)
    }

    private fun showPage(page:String){
        currentPage=page
        content.removeAllViews()
        compassView=null; directionText=null; counterText=null; countdownText=null
        when(page){
            "Vakitler" -> {
                card("Selâmün aleyküm","Gününüz hayırlı ve bereketli olsun. Allah ibadetlerinizi kabul etsin.","☾")
                card("Konum","Konum izni verilmişse cihazınızın son bilinen konumu kullanılır.","⌖")
                if(prayers.isEmpty()) {
                    card("Namaz vakitleri","Namaz vakitleri internet bağlantısı ve konum izniyle otomatik yüklenir. Bağlantı sağlandığında kendiliğinden güncellenecek.","◷")
                    val waiting=card("Bir sonraki vakte kalan süre","Vakit bilgisi alınıyor…","⌛")
                    countdownText=TextView(this).apply { text="--:--:--"; textSize=34f; gravity=Gravity.CENTER; setTextColor(green); typeface=android.graphics.Typeface.DEFAULT_BOLD; setPadding(0,dp(14),0,dp(8)) }
                    waiting.addView(countdownText)
                }
                else {
                    val next=nextPrayerTarget()?.first
                    val prayerCard=card("Bugünün namaz vakitleri","Vakitler bulunduğunuz konuma göre hesaplanır.","◷")
                    prayers.forEach { prayer ->
                        val active=prayer.name==next?.name
                        val line=LinearLayout(this).apply {
                            orientation=LinearLayout.HORIZONTAL
                            gravity=Gravity.CENTER_VERTICAL
                            setPadding(dp(13),dp(11),dp(13),dp(11))
                            background=rounded(
                                if(active) intArrayOf(Color.rgb(225,241,226),Color.rgb(241,246,229))
                                else intArrayOf(Color.rgb(248,247,240),Color.rgb(255,255,255)),18f,
                                if(active) gold else Color.rgb(235,232,220)
                            )
                        }
                        line.addView(TextView(this).apply {
                            text=if(active) "✦  ${prayer.name}" else "◦  ${prayer.name}"
                            textSize=15f; setTextColor(if(active) green2 else ink)
                            typeface=android.graphics.Typeface.DEFAULT_BOLD
                        },LinearLayout.LayoutParams(0,-2,1f))
                        line.addView(TextView(this).apply {
                            text=prayer.time; textSize=18f; setTextColor(if(active) Color.rgb(160,117,35) else green)
                            typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD)
                        })
                        val rowLp=LinearLayout.LayoutParams(-1,-2); rowLp.topMargin=dp(7)
                        prayerCard.addView(line,rowLp)
                    }
                    val countdownCard=card("Bir sonraki vakte kalan süre","Sıradaki namaz vaktine kalan zamanı canlı olarak gösterir.","⌛")
                    countdownText=TextView(this).apply {
                        text="Hesaplanıyor…"; textSize=30f; gravity=Gravity.CENTER
                        setTextColor(green); typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD)
                        setPadding(0,dp(13),0,dp(5))
                    }
                    countdownCard.addView(countdownText)
                    countdownCard.addView(TextView(this).apply {
                        text="Vakit: ${next?.name ?: "—"}"; textSize=14f; gravity=Gravity.CENTER
                        setTextColor(green2); setPadding(0,0,0,dp(4))
                    })
                    updateCountdown()
                }
                card("Mübarek günler",specialDays(),"✧")
                card("Namaz rekâtları","Sabah: 2 sünnet + 2 farz\nÖğle: 4 ilk sünnet + 4 farz + 2 son sünnet\nİkindi: 4 sünnet + 4 farz\nAkşam: 3 farz + 2 son sünnet\nYatsı: 4 ilk sünnet + 4 farz + 2 son sünnet + 3 vitir","☪")
                card("Hava durumu","Bu sürümde canlı hava durumu servisi henüz bağlı değil.","☁")
            }
            "Kıble" -> {
                card("Canlı kıble pusulası","Telefonu yere paralel ve düz tutun. Telefonun üst kenarını çevirerek altın oku kıble yönüyle hizalayın. Metal ve mıknatıslardan uzak durun.","🧭")
                val compass=CompassView(this).apply { setAzimuth(azimuth); setQibla(qiblaDirection().toFloat()) }
                compassView=compass
                content.addView(compass,LinearLayout.LayoutParams(-1,dp(300)))
                directionText=TextView(this).apply {
                    text="Kıble ${qiblaDirection().roundToInt()}°  •  Telefon ${azimuth.roundToInt()}°"
                    textSize=16f; gravity=Gravity.CENTER; setTextColor(green)
                    setPadding(0,dp(8),0,dp(14))
                }
                content.addView(directionText)
                card("Pusula doğruluğu","Pusula sensörü olmayan cihazlarda canlı yön gösterimi çalışmaz. Sensör kalibrasyonu için telefonu havada sekiz çizer gibi hareket ettirin.","ⓘ")
            }
            "İbadet" -> {
                card("Abdest nasıl alınır?","1. Niyet edilir ve besmele çekilir.\n2. Eller bileklere kadar üç kez yıkanır.\n3. Ağız ve burun üç kez temizlenir.\n4. Yüz üç kez yıkanır.\n5. Kollar dirseklerle birlikte üç kez yıkanır.\n6. Baş mesh edilir, kulaklar mesh edilir.\n7. Ayaklar topuklarla birlikte üç kez yıkanır.","💧")
                card("Namazın temel sırası","Niyet → İftitah tekbiri → Kıyam ve kıraat → Rükû → Secde → Oturuş → Selâm. Ayrıntılar mezhebe göre farklılık gösterebilir.","☪")
                card("Namaz sonrası tesbihat","Her zikir 33 defa tekrarlanır. Sayaç aşağıda sırayla ilerler.","📿")
                val stages=listOf("Sübhanallah","Elhamdülillah","Allahu Ekber")
                val stage=tasbihCount/33
                val within=tasbihCount%33
                val displayStage=if(stage>=3) 2 else stage
                val ring=LinearLayout(this).apply {
                    orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER
                    setPadding(dp(12),dp(20),dp(12),dp(20))
                    background=rounded(intArrayOf(Color.rgb(226,242,231),Color.rgb(250,245,224)),28f,gold)
                }
                ring.addView(TextView(this).apply { text="۞"; textSize=24f; setTextColor(gold); gravity=Gravity.CENTER })
                counterText=TextView(this).apply {
                    text=if(tasbihCount>=99) "99" else within.toString()
                    textSize=52f; gravity=Gravity.CENTER; setTextColor(green)
                    typeface=android.graphics.Typeface.create("sans-serif-light",android.graphics.Typeface.NORMAL)
                }
                ring.addView(counterText)
                ring.addView(TextView(this).apply {
                    text=if(tasbihCount>=99) "Tesbihat tamamlandı" else "${stages[displayStage]}  •  ${within}/33"
                    textSize=17f; gravity=Gravity.CENTER; setTextColor(green2)
                    typeface=android.graphics.Typeface.DEFAULT_BOLD
                })
                content.addView(ring,LinearLayout.LayoutParams(-1,dp(190)))
                actionButton("TESBİH ÇEK  •  +1","●"){ incrementTasbih() }
                actionButton("SIRADAKİ ZİKRE GEÇ","»",intArrayOf(174,126,54)){
                    tasbihCount=((tasbihCount/33)+1).coerceAtMost(3)*33
                    saveTasbih(); showPage("İbadet")
                }
                actionButton("SAYACI SIFIRLA","↺",intArrayOf(130,83,76)){
                    tasbihCount=0; saveTasbih(); showPage("İbadet")
                }
            }
            "Dualar" -> {
                card("Günün duası","Rabbimiz! Bize dünyada iyilik, ahirette de iyilik ver ve bizi ateş azabından koru. (Bakara 2:201)","☾")
                card("Bereket duası","Allahümme bârik lenâ fî mâ razaktenâ ve kınâ azâben-nâr.","✧")
                card("Korunma duası","Bismillâhillezî lâ yedurru measmihi şey’ün fil ardı ve lâ fissemâi ve hüves-semîul alîm.","🛡")
                card("Şifa duası","Allahümme rabben-nâs, ezhibi’l-be’se, işfi ente’ş-Şâfî. Lâ şifâe illâ şifâük.","♡")
                card("Nazar için","Felak ve Nâs sûreleri ile Âyet’el-Kürsî okunabilir.","✧")
                card("Namaz sonrası zikir","33 defa Sübhanallah, 33 defa Elhamdülillah, 33 defa Allahu Ekber.","📿")
            }
        }
    }

    private fun incrementTasbih(){
        if(tasbihCount<99) tasbihCount++
        saveTasbih()
        val within=tasbihCount%33
        val stage=tasbihCount/33
        val names=listOf("Sübhanallah","Elhamdülillah","Allahu Ekber")
        counterText?.text=if(tasbihCount>=99) "99" else within.toString()
        // Refresh the whole tesbih page to update the stage caption after each 33-count cycle.
        if(tasbihCount==33 || tasbihCount==66 || tasbihCount==99) showPage("İbadet")
    }
    private fun saveTasbih(){getPreferences(MODE_PRIVATE).edit().putInt("tasbih_count",tasbihCount).apply()}

    private fun specialDays():String {
        val h=android.icu.util.IslamicCalendar()
        val month=h.get(android.icu.util.Calendar.MONTH)+1
        val day=h.get(android.icu.util.Calendar.DAY_OF_MONTH)
        val names=mapOf(1 to "Muharrem",2 to "Safer",3 to "Rebiülevvel",4 to "Rebiülahir",5 to "Cemaziyelevvel",6 to "Cemaziyelahir",7 to "Recep",8 to "Şaban",9 to "Ramazan",10 to "Şevval",11 to "Zilkade",12 to "Zilhicce")
        return "Hicrî tarih: $day ${names[month] ?: ""}\nKandil ve bayram günleri için resmî dinî takvimle doğrulama yapılmalıdır."
    }

    private fun requestPermissionsIfNeeded(){
        val list=mutableListOf<String>()
        if(ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.ACCESS_FINE_LOCATION)
        if(Build.VERSION.SDK_INT>=33 && ActivityCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.POST_NOTIFICATIONS)
        if(list.isNotEmpty()) ActivityCompat.requestPermissions(this,list.toTypedArray(),44)
        if(Build.VERSION.SDK_INT>=31 && !getSystemService(AlarmManager::class.java).canScheduleExactAlarms()){
            try { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)) } catch(_:Exception){}
        }
    }

    private fun findLocationAndLoad(){
        if(ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
            requestPermissionsIfNeeded(); return
        }
        val cm=getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val network=cm.activeNetwork
        val caps=if(network!=null) cm.getNetworkCapabilities(network) else null
        if(caps==null || !caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)){
            Toast.makeText(this,"Namaz vakitleri için internet bağlantısı gerekli.",Toast.LENGTH_LONG).show(); return
        }
        try {
            val lm=getSystemService(LOCATION_SERVICE) as LocationManager
            val loc=lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if(loc==null){ Toast.makeText(this,"Konum henüz alınamadı. Konum servislerini açıp tekrar uygulamayı başlatın.",Toast.LENGTH_LONG).show(); return }
            latitude=loc.latitude; longitude=loc.longitude
        } catch(_:Exception){ Toast.makeText(this,"Konum alınamadı. Konum iznini ve servislerini kontrol edin.",Toast.LENGTH_LONG).show(); return }
        loadPrayerTimes()
    }

    override fun onRequestPermissionsResult(requestCode:Int, permissions:Array<out String>, grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==44 && grantResults.isNotEmpty() && grantResults.any { it==PackageManager.PERMISSION_GRANTED }) findLocationAndLoad()
    }

    private fun loadPrayerTimes(){
        thread {
            try {
                val date=SimpleDateFormat("dd-MM-yyyy",Locale.US).format(Date())
                val json=JSONObject(URL("https://api.aladhan.com/v1/timings/$date?latitude=$latitude&longitude=$longitude&method=13").readText())
                val t=json.getJSONObject("data").getJSONObject("timings")
                val names=listOf("Fajr" to "İmsak","Dhuhr" to "Öğle","Asr" to "İkindi","Maghrib" to "Akşam","Isha" to "Yatsı")
                prayers=names.map { Prayer(it.second,t.getString(it.first).substringBefore(" ")) }
                getSharedPreferences("prayer_data", MODE_PRIVATE).edit().putString("times", prayers.joinToString("|") { "${it.name},${it.time}" }).apply()
                scheduleAll()
                val serviceIntent=Intent(this, PrayerStatusService::class.java)
                if(Build.VERSION.SDK_INT>=26) startForegroundService(serviceIntent) else startService(serviceIntent)
                runOnUiThread{if(currentPage=="Vakitler") showPage("Vakitler")}
            } catch(_:Exception){runOnUiThread{if(currentPage=="Vakitler") showPage("Vakitler")}}
        }
    }

    private fun nextPrayerTarget():Pair<Prayer,Long>? {
        if(prayers.isEmpty()) return null
        val now=System.currentTimeMillis()
        val candidates=prayers.map { prayer ->
            var target=parseTime(prayer.time)
            if(target<=now) target += 24L*60L*60L*1000L
            prayer to target
        }
        return candidates.minByOrNull { it.second }
    }

    private fun updateCountdown() {
        val view=countdownText ?: return
        val target=nextPrayerTarget()
        if(target==null) {
            view.text="Vakit bilgisi bekleniyor"
            return
        }
        val remaining=(target.second-System.currentTimeMillis()).coerceAtLeast(0L)/1000L
        val hours=remaining/3600L
        val minutes=(remaining%3600L)/60L
        val seconds=remaining%60L
        view.text=String.format(Locale.getDefault(),"%02d:%02d:%02d",hours,minutes,seconds)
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
            val pre=time-10*60*1000
            if(pre>System.currentTimeMillis()) schedule(am,pre,i,0)
            if(time>System.currentTimeMillis()) schedule(am,time,i,1)
        }
    }
    private fun schedule(am:AlarmManager,at:Long,index:Int,kind:Int){
        val pi=PendingIntent.getBroadcast(this,100+index*2+kind,Intent(this,PrayerAlarmReceiver::class.java).putExtra("name",prayers[index].name).putExtra("kind",kind),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        try { if(Build.VERSION.SDK_INT>=23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,pi) else am.setExact(AlarmManager.RTC_WAKEUP,at,pi) }
        catch(_:SecurityException){am.set(AlarmManager.RTC_WAKEUP,at,pi)}
    }

    private fun qiblaDirection():Double{
        val ka=Math.toRadians(21.4225); val ko=Math.toRadians(39.8262)
        val la=Math.toRadians(latitude); val lo=Math.toRadians(longitude)
        return (Math.toDegrees(atan2(sin(ko-lo),cos(la)*tan(ka)-sin(la)*cos(ko-lo)))+360)%360
    }

    override fun onResume(){
        super.onResume()
        countdownHandler.removeCallbacks(countdownRunnable)
        countdownHandler.post(countdownRunnable)
        val rotation=sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if(rotation!=null) sensorManager.registerListener(this,rotation,SensorManager.SENSOR_DELAY_UI)
        else sensorManager.getDefaultSensor(Sensor.TYPE_ORIENTATION)?.let{sensorManager.registerListener(this,it,SensorManager.SENSOR_DELAY_UI)}
    }
    override fun onPause(){super.onPause();sensorManager.unregisterListener(this);countdownHandler.removeCallbacks(countdownRunnable)}
    override fun onSensorChanged(e:SensorEvent){
        if(e.sensor.type==Sensor.TYPE_ROTATION_VECTOR){
            val matrix=FloatArray(9); SensorManager.getRotationMatrixFromVector(matrix,e.values)
            val orientation=FloatArray(3); SensorManager.getOrientation(matrix,orientation)
            azimuth=((Math.toDegrees(orientation[0].toDouble()).toFloat()+360f)%360f)
        } else if(e.sensor.type==Sensor.TYPE_ORIENTATION) azimuth=e.values[0]
        compassView?.setAzimuth(azimuth)
        directionText?.text="Kıble ${qiblaDirection().roundToInt()}°  •  Telefon ${azimuth.roundToInt()}°  •  Çevirin ${(qiblaDirection()-azimuth+360).rem(360.0).roundToInt()}°"
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}

    private inner class CompassView(context:Context):View(context){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        private var phoneAzimuth=0f
        private var qibla=qiblaDirection().toFloat()
        fun setAzimuth(value:Float){phoneAzimuth=value;invalidate()}
        fun setQibla(value:Float){qibla=value;invalidate()}
        override fun onDraw(canvas:Canvas){
            super.onDraw(canvas)
            val cx=width/2f; val cy=height/2f; val radius=min(width,height)*.39f
            paint.style=Paint.Style.FILL; paint.color=Color.rgb(239,232,210); canvas.drawCircle(cx,cy,radius+dp(13),paint)
            paint.style=Paint.Style.STROKE; paint.strokeWidth=dp(2).toFloat(); paint.color=gold; canvas.drawCircle(cx,cy,radius+dp(5),paint)
            paint.strokeWidth=dp(1).toFloat(); paint.color=Color.rgb(196,177,132); canvas.drawCircle(cx,cy,radius-dp(8),paint)
            paint.style=Paint.Style.FILL; paint.textAlign=Paint.Align.CENTER; paint.typeface=android.graphics.Typeface.DEFAULT_BOLD; paint.textSize=dp(14).toFloat(); paint.color=green
            listOf("K" to -90f,"D" to 0f,"G" to 90f,"B" to 180f).forEach{(s,a)-> val rad=Math.toRadians(a.toDouble()); canvas.drawText(s,cx+cos(rad)*(radius-dp(25)),cy+sin(rad)*(radius-dp(25))+dp(5),paint)}
            canvas.save(); canvas.rotate(qibla-phoneAzimuth,cx,cy)
            val path=Path().apply { moveTo(cx,cy-radius+dp(18)); lineTo(cx-dp(12),cy+dp(8)); lineTo(cx,cy); lineTo(cx+dp(12),cy+dp(8)); close() }
            paint.color=Color.rgb(194,143,48); canvas.drawPath(path,paint)
            val lower=Path().apply{moveTo(cx,cy+dp(4));lineTo(cx-dp(10),cy+dp(20));lineTo(cx+dp(10),cy+dp(20));close()}
            paint.color=green2;canvas.drawPath(lower,paint)
            canvas.restore()
            paint.color=green; canvas.drawCircle(cx,cy,dp(6).toFloat(),paint)
            paint.textSize=dp(16).toFloat(); paint.color=green; canvas.drawText("${qibla.roundToInt()}° Kıble",cx,cy+radius+dp(42),paint)
        }
    }
}
