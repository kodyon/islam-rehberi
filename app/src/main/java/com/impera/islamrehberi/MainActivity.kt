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
import android.speech.tts.TextToSpeech
import android.speech.RecognizerIntent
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
    private var accessibilityMode=false
    private var speechEngine:TextToSpeech?=null
    private val splashHandler=Handler(Looper.getMainLooper())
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
        showWelcomeSequence()
    }

    private fun showWelcomeSequence(){
        val splash=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER
            setPadding(dp(28),dp(32),dp(28),dp(32))
            background=GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(7,38,34),Color.rgb(20,76,64),Color.rgb(8,47,42)))
        }
        splash.addView(TextView(this).apply {
            text="☾"; textSize=54f; gravity=Gravity.CENTER; setTextColor(gold)
        })
        splash.addView(TextView(this).apply {
            text="İSLAM REHBERİ"; textSize=27f; gravity=Gravity.CENTER
            setTextColor(gold); typeface=android.graphics.Typeface.DEFAULT_BOLD
            letterSpacing=.08f; setPadding(0,dp(8),0,dp(24))
        })
        val message=TextView(this).apply {
            textSize=23f; gravity=Gravity.CENTER; setTextColor(Color.WHITE)
            typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)
            setLineSpacing(dp(8).toFloat(),1.05f); minHeight=dp(180)
            contentDescription="Uygulama açılış mesajı"
        }
        splash.addView(message,LinearLayout.LayoutParams(-1,-2))
        splash.addView(TextView(this).apply {
            text="Vakit • Huzur • İbadet"; textSize=15f; gravity=Gravity.CENTER
            setTextColor(Color.rgb(226,213,177)); setPadding(0,dp(28),0,0)
        })
        setContentView(splash)
        val lines=listOf(
            "Selâmün aleyküm",
            "Allah’ın rahmeti ve bereketi üzerinize olsun.",
            "Bu uygulama siz değerli vatandaşlarımız için geliştirilmiştir.",
            "Yapımcı: Fatih Buğra Şubaş • Kodyon Yazılım",
            "Bir Allah razı olsun demeniz yeterlidir. Ücret istemez."
        )
        var lineIndex=0
        fun typeLine(){
            if(lineIndex>=lines.size){
                splashHandler.postDelayed({
                    buildShell(); requestPermissionsIfNeeded(); findLocationAndLoad()
                },1600L)
                return
            }
            val line=lines[lineIndex++]
            message.text=""
            var charIndex=0
            val ticker=object:Runnable{
                override fun run(){
                    if(charIndex<line.length){
                        message.append(line[charIndex].toString()); charIndex++
                        splashHandler.postDelayed(this,65L)
                    } else splashHandler.postDelayed({
                        val eraser=object:Runnable{
                            override fun run(){
                                val current=message.text
                                if(current.isNotEmpty()){
                                    message.text=current.substring(0,current.length-1)
                                    splashHandler.postDelayed(this,18L)
                                } else typeLine()
                            }
                        }
                        splashHandler.post(eraser)
                    },1500L)
                }
            }
            splashHandler.post(ticker)
        }
        typeLine()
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
        val items=listOf(Triple("Vakitler","☼","Vakitler"),Triple("Takvim","✧","Takvim"),Triple("Kıble","🧭","Kıble"),Triple("İbadet","📿","İbadet"),Triple("Dualar","☾","Dualar"),Triple("Sesli","♿","Erişilebilirlik"))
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
            text=title; textSize=19f; setTextColor(green); typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD)
        },LinearLayout.LayoutParams(0,-2,1f))
        box.addView(head)
        if(body.isNotBlank()) box.addView(TextView(this).apply {
            text=body; textSize=17f; setTextColor(ink); setLineSpacing(dp(3).toFloat(),1f)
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
                if(prayers.isEmpty()) {
                    val waiting=card("Bir sonraki vakte kalan süre","Namaz vakitleri konumunuza göre yükleniyor…","⌛")
                    countdownText=TextView(this).apply { text="--:--:--"; textSize=34f; gravity=Gravity.CENTER; setTextColor(green); typeface=android.graphics.Typeface.DEFAULT_BOLD; setPadding(0,dp(12),0,dp(8)) }
                    waiting.addView(countdownText)
                    card("Namaz vakitleri","Vakitler internet bağlantısı ve konum bilgisiyle otomatik alınır.","◷")
                } else {
                    val next=nextPrayerTarget()?.first
                    val countdownCard=card("Bir sonraki vakte kalan süre","Sıradaki namaz vaktine kalan zaman","⌛")
                    countdownText=TextView(this).apply { text="--:--:--"; textSize=34f; gravity=Gravity.CENTER; setTextColor(green); typeface=android.graphics.Typeface.DEFAULT_BOLD; setPadding(0,dp(12),0,dp(8)) }
                    countdownCard.addView(countdownText)
                    countdownCard.addView(TextView(this).apply { text="Vakit: ${next?.name ?: "—"}"; textSize=16f; gravity=Gravity.CENTER; setTextColor(green2) })
                    updateCountdown()
                    val prayerCard=card("Bugünün namaz vakitleri","Bulunduğunuz konuma göre hesaplanır.","◷")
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
                }
                card("Namaz rekâtları","Sabah: 2 sünnet + 2 farz\nÖğle: 4 ilk sünnet + 4 farz + 2 son sünnet\nİkindi: 4 sünnet + 4 farz\nAkşam: 3 farz + 2 son sünnet\nYatsı: 4 ilk sünnet + 4 farz + 2 son sünnet + 3 vitir","☪")
                val weatherCard=card("Hava durumu","Güncel hava durumu yükleniyor…","☁")
                loadWeather(weatherCard)
                val access=card("Erişilebilirlik","Görme desteği ve sesli yönlendirme seçenekleri Sesli bölümünde.","♿")
                access.setOnClickListener { showPage("Erişilebilirlik") }
            }
            "Erişilebilirlik" -> {
                card("Görme desteği","Büyük yazı ve sesli okuma desteği. Mikrofon izni yalnızca sesli komut başlatıldığında istenir.","♿")
                actionButton("EKRANI SESLİ OKU","🔊"){ speakOut(buildReadableSummary()) }
                actionButton("SESLE KOMUT VER","🎙"){ startVoiceCommand() }
                actionButton("EN YAKIN CAMİYİ BUL","🕌"){ findNearestMosque(true) }
                card("Sesli yönlendirme","En yakın cami bulunduğunda yürüyüş rotası Google Haritalar üzerinden sesli navigasyonla açılır. Adım adım yönlendirme için Haritalar uygulaması gerekir.","ⓘ")
            }
            "Takvim" -> {
                card("Mübarek günler",specialDays(),"✧")
                card("Geri sayım","Kandil, bayram ve Ramazan tarihleri resmî dinî takvimle doğrulanmalıdır. Bu sürümde kesin tarihli saniye sayacı henüz etkin değildir.","◷")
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
                card("Dualar","Bir duaya dokunarak metnini açabilirsiniz.","☾")
                expandableDua("Günün duası","Rabbimiz! Bize dünyada iyilik, ahirette de iyilik ver ve bizi ateş azabından koru. (Bakara 2:201)")
                expandableDua("Bereket duası","Allahümme bârik lenâ fî mâ razaktenâ ve kınâ azâben-nâr.")
                expandableDua("Korunma duası","Bismillâhillezî lâ yedurru measmihi şey’ün fil ardı ve lâ fissemâi ve hüves-semîul alîm.")
                expandableDua("Şifa duası","Allahümme rabben-nâs, ezhibi’l-be’se, işfi ente’ş-Şâfî. Lâ şifâe illâ şifâük.")
                expandableDua("Nazar için","Felak ve Nâs sûreleri ile Âyet’el-Kürsî okunabilir.")
                expandableDua("Namaz sonrası zikir","33 defa Sübhanallah, 33 defa Elhamdülillah, 33 defa Allahu Ekber.")
            }
        }
    }

    private fun loadWeather(weatherCard:LinearLayout){
        thread {
            try{
                val url="https://api.open-meteo.com/v1/forecast?latitude=$latitude&longitude=$longitude&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m&timezone=auto"
                val current=JSONObject(URL(url).openConnection().apply { connectTimeout=10000; readTimeout=12000 }.getInputStream().bufferedReader().use{it.readText()}).getJSONObject("current")
                val temp=current.optDouble("temperature_2m"); val humidity=current.optInt("relative_humidity_2m"); val wind=current.optDouble("wind_speed_10m")
                val code=current.optInt("weather_code")
                val description=when(code){0->"Açık";1,2->"Az bulutlu";3->"Bulutlu";45,48->"Sisli";51,53,55,61,63,65,80,81,82->"Yağışlı";71,73,75,77,85,86->"Karlı";95,96,99->"Gök gürültülü";else->"Güncel hava"}
                runOnUiThread{
                    if(weatherCard.childCount>1){ weatherCard.removeViewAt(1); weatherCard.addView(TextView(this).apply { text="$description  •  ${temp.roundToInt()} °C\nNem %$humidity  •  Rüzgâr ${wind.roundToInt()} km/sa"; textSize=17f; setTextColor(ink); setPadding(0,dp(12),0,0); setLineSpacing(dp(4).toFloat(),1f) }) }
                }
            }catch(_:Exception){runOnUiThread{if(weatherCard.childCount>1)(weatherCard.getChildAt(1) as? TextView)?.text="Hava durumu bilgisi şu anda alınamadı."}}
        }
    }

    private fun buildReadableSummary():String {
        val next=nextPrayerTarget()?.first?.let { "Sıradaki vakit ${it.name}." } ?: "Namaz vakitleri henüz yüklenmedi."
        val times=prayers.joinToString(". ") { "${it.name}, ${it.time}" }
        return "İslam Rehberi. $next. $times. Görme desteği açıktır. Sesli komut için mikrofon düğmesini kullanabilirsiniz."
    }

    private fun speakOut(text:String){
        if(speechEngine==null){
            speechEngine=TextToSpeech(this){status->
                if(status==TextToSpeech.SUCCESS){
                    speechEngine?.language=Locale("tr","TR")
                    speechEngine?.setSpeechRate(0.88f)
                    speechEngine?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"islam_readout")
                }
            }
        } else speechEngine?.speak(text,TextToSpeech.QUEUE_FLUSH,null,"islam_readout")
    }

    private fun startVoiceCommand(){
        if(ActivityCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.RECORD_AUDIO),45); return
        }
        try{
            val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,"tr-TR")
                putExtra(RecognizerIntent.EXTRA_PROMPT,"Komutunuzu söyleyin. Örneğin: En yakın cami")
            }
            startActivityForResult(intent,46)
        }catch(_:Exception){ speakOut("Bu cihazda ses tanıma hizmeti kullanılamıyor.") }
    }

    private fun handleVoiceCommand(command:String){
        val c=command.lowercase(Locale("tr","TR"))
        when{
            c.contains("en yakın cami") || c.contains("yakındaki cami") -> findNearestMosque(true)
            c.contains("vakit") -> { showPage("Vakitler"); speakOut(buildReadableSummary()) }
            c.contains("kıble") -> { showPage("Kıble"); speakOut("Kıble pusulası açıldı.") }
            c.contains("dua") -> { showPage("Dualar"); speakOut("Dualar sayfası açıldı.") }
            c.contains("takvim") || c.contains("kandil") || c.contains("bayram") -> { showPage("Takvim"); speakOut("Mübarek günler takvimi açıldı.") }
            else -> speakOut("Komutu anlayamadım. En yakın cami, vakitler, kıble, dualar veya takvim diyebilirsiniz.")
        }
    }

    private fun findNearestMosque(speak:Boolean){
        if(ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
            requestPermissionsIfNeeded(); speakOut("Yakındaki camiyi bulmak için konum izni gerekiyor."); return
        }
        thread {
            try{
                val lm=getSystemService(LOCATION_SERVICE) as LocationManager
                val fine=ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
                val loc=(if(fine) lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: throw IllegalStateException("Konum alınamadı")
                val query="[out:json];(node(around:6000,${loc.latitude},${loc.longitude})[amenity=place_of_worship][religion=muslim];way(around:6000,${loc.latitude},${loc.longitude})[amenity=place_of_worship][religion=muslim];);out center tags;"
                val conn=URL("https://overpass-api.de/api/interpreter?data="+java.net.URLEncoder.encode(query,"UTF-8")).openConnection().apply { connectTimeout=12000; readTimeout=15000 }
                val elements=JSONObject(conn.getInputStream().bufferedReader().use{it.readText()}).getJSONArray("elements")
                var bestName="Cami"; var bestLat=0.0; var bestLon=0.0; var bestDistance=Double.MAX_VALUE
                for(i in 0 until elements.length()){
                    val item=elements.getJSONObject(i); val tags=item.optJSONObject("tags") ?: JSONObject()
                    val name=tags.optString("name","").ifBlank { "Yakındaki cami" }
                    val lat=if(item.has("lat")) item.optDouble("lat") else item.optJSONObject("center")?.optDouble("lat") ?: continue
                    val lon=if(item.has("lon")) item.optDouble("lon") else item.optJSONObject("center")?.optDouble("lon") ?: continue
                    val result=FloatArray(1); android.location.Location.distanceBetween(loc.latitude,loc.longitude,lat,lon,result)
                    if(result[0]<bestDistance){bestDistance=result[0].toDouble();bestName=name;bestLat=lat;bestLon=lon}
                }
                if(bestDistance==Double.MAX_VALUE) throw IllegalStateException("Yakınlarda cami bulunamadı")
                runOnUiThread{
                    val distance=bestDistance.roundToInt()
                    if(speak) speakOut("Sana en yakın camiyi buldum. $bestName. Yaklaşık $distance metre uzaklıkta. Yürüyüş rotasını açıyorum.")
                    val nav=Intent(Intent.ACTION_VIEW,android.net.Uri.parse("google.navigation:q=$bestLat,$bestLon&mode=w"))
                    nav.setPackage("com.google.android.apps.maps")
                    try{startActivity(nav)}catch(_:Exception){startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$bestLat,$bestLon&travelmode=walking")))}
                }
            }catch(e:Exception){runOnUiThread{speakOut(e.message ?: "Cami konumu alınamadı. İnternet bağlantınızı kontrol edin.")}}
        }
    }

    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==46 && resultCode==RESULT_OK){
            val phrase=data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if(phrase.isNotBlank()) handleVoiceCommand(phrase)
        }
    }

    private fun expandableDua(title:String,body:String){
        val panel=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; background=rounded(intArrayOf(Color.WHITE,Color.rgb(255,253,247)),20f,Color.rgb(231,216,177)); setPadding(dp(15),dp(13),dp(15),dp(13)) }
        val heading=TextView(this).apply { text="✧   $title   ▾"; textSize=17f; setTextColor(green); typeface=android.graphics.Typeface.DEFAULT_BOLD; contentDescription="$title duasını aç" }
        val detail=TextView(this).apply { text=body; textSize=17f; setTextColor(ink); setLineSpacing(dp(5).toFloat(),1f); setPadding(0,dp(12),0,0); visibility=View.GONE }
        heading.setOnClickListener { detail.visibility=if(detail.visibility==View.VISIBLE) View.GONE else View.VISIBLE; heading.text=if(detail.visibility==View.VISIBLE) "✧   $title   ▴" else "✧   $title   ▾" }
        panel.addView(heading); panel.addView(detail)
        val lp=LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(10); content.addView(panel,lp)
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
        if(ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED) { list.add(Manifest.permission.ACCESS_FINE_LOCATION); list.add(Manifest.permission.ACCESS_COARSE_LOCATION) }
        if(Build.VERSION.SDK_INT>=33 && ActivityCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) list.add(Manifest.permission.POST_NOTIFICATIONS)
        if(list.isNotEmpty()) ActivityCompat.requestPermissions(this,list.toTypedArray(),44)
    }

    private fun findLocationAndLoad(){
        try {
            val lm=getSystemService(LOCATION_SERVICE) as LocationManager
            val fine=ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
            val coarse=ActivityCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)==PackageManager.PERMISSION_GRANTED
            if(!fine && !coarse){requestPermissionsIfNeeded();return}
            val loc=(if(fine) lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) else null) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            if(loc==null){ runOnUiThread { Toast.makeText(this,"Konum henüz alınamadı. Açık alanda tekrar deneyin.",Toast.LENGTH_LONG).show() }; return }
            latitude=loc.latitude;longitude=loc.longitude
        } catch(_:Exception){ runOnUiThread { Toast.makeText(this,"Konum alınamadı. Konum hizmetlerini kontrol edin.",Toast.LENGTH_LONG).show() }; return }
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

    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==44 && grantResults.any{it==PackageManager.PERMISSION_GRANTED}) findLocationAndLoad()
        if(requestCode==45 && grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED) startVoiceCommand()
    }

    override fun onDestroy(){ super.onDestroy(); splashHandler.removeCallbacksAndMessages(null); speechEngine?.shutdown() }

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
            listOf("K" to -90f,"D" to 0f,"G" to 90f,"B" to 180f).forEach{(s,a)-> val rad=Math.toRadians(a.toDouble()); canvas.drawText(s,(cx+cos(rad)*(radius-dp(25))).toFloat(),(cy+sin(rad)*(radius-dp(25))+dp(5)).toFloat(),paint)}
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
