package local.snapkey

import android.app.*
import android.os.Bundle
import android.content.*
import android.content.res.Configuration
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*
import android.text.*

import java.text.DateFormat
import java.util.Date

class Main:Activity(){
    private val dp get()=resources.displayMetrics.density
    private fun d(x:Int)=(x*dp).toInt()
    private fun color(x:String)=Color.parseColor("#"+x)
    private val mode get()=store.getInt("theme",0)
    private val dark get()=mode==2 || (mode==0 && resources.configuration.uiMode and 48==32)
    private val ink get()=color(if(dark)"E2E2E9" else "1A1B20")
    private val muted get()=color(if(dark)"C3C6D5" else "444853")
    private val paper get()=color(if(dark)"1A1B20" else "F4F3FA")
    private val accent get()=color(if(dark)"AFC6FF" else "2F549B")
    private val tint get()=color(if(dark)"1C448A" else "D9E2FF")
    private fun shape(c:Int,r:Int=22)=GradientDrawable().apply{setColor(c);cornerRadius=d(r).toFloat()}
    private fun LinearLayout.put(v:View,w:Int=-1,h:Int=-2,gap:Int=0,weight:Float=0f){
        addView(v,LinearLayout.LayoutParams(w,if(h>0)d(h) else h,weight).apply{topMargin=d(gap)})
    }
    private fun box(row:Boolean=false,pad:Int=0)=LinearLayout(this).apply{
        orientation=if(row)0 else 1
        gravity=Gravity.CENTER_VERTICAL
        setPadding(d(pad),d(pad),d(pad),d(pad))
    }
    private fun label(s:String,size:Int=15,c:Int=ink,bold:Boolean=false)=TextView(this).apply{
        text=s;textSize=size.toFloat();setTextColor(c)
        typeface=Typeface.create(if(bold)"sans-serif-medium" else "sans-serif",0)
        gravity=Gravity.CENTER_VERTICAL
    }
    private fun chip(s:String,f:()->Unit)=label(s,14,accent,true).apply{
        background=shape(tint,18);gravity=17;setPadding(d(14),0,d(14),0)
        setOnClickListener{f()}
    }
    private fun launch(i:Intent?){
        try{startActivity(i ?: throw ActivityNotFoundException())}
        catch(e:RuntimeException){Toast.makeText(this,"Unavailable. Check your default apps.",1).show()}
    }
    private var screen=0
    private var editing=Gesture.TAP
    private fun appName(g:Gesture):String? = when(val value=choice(g)){
        TORCH->"Torch"
        QR->"QR scanner"
        else -> target(value)?.let {
        packageManager.getActivityInfo(it,0).loadLabel(packageManager).toString()
        }
    }
    private fun save(value:String?){
        store.edit().putString(editing.key,value).apply()
        go(0)
    }
    private val soft get()=color(if(dark)"28292E" else "E8E7EE")
    private val green get()=color(if(dark)"85D8A5" else "1E6F43")
    private val onBlue get()=color(if(dark)"D9E2FF" else "001A43")
    private val enabledKey get()=store.getBoolean("enabled",true)
    private var checking=false
    private var requestedAt=Long.MAX_VALUE
    private val uiHandler=android.os.Handler(android.os.Looper.getMainLooper())
    private fun online()=store.getLong("pulse",-1L)>=requestedAt
    private fun state():String{
        val time=store.getLong("time",0)
        val start=store.getLong("started",0)
        return when {
            !enabledKey->"Shortcuts paused"
            online()->"Listening"+if(time>start)" · "+store.getString("last","") else ""
            checking->"Checking helper…"
            else->"No reply · Check USB setup"
        }
    }
    private fun checkHelper(){
        checking=true
        requestedAt=android.os.SystemClock.elapsedRealtime()
        status?.text=state()
        pool.execute{
            runCatching{java.io.File(getExternalFilesDir(null)!!,"keypair-check").writeText("check")}
        }
        uiHandler.removeCallbacksAndMessages(null)
        uiHandler.postDelayed({checking=false;status?.text=state()},1800)
    }
    private var status:TextView?=null
    // Only timing and enabled flags cross into the helper. App targets stay private.
    private val configWriter=java.util.concurrent.Executors.newSingleThreadExecutor()
    private fun syncTiming(){
        val hold=store.getInt("delay",500)
        val gap=if(choice(Gesture.DOUBLE)==null)0 else store.getInt("gap",220)
        val active=if(enabledKey)1 else 0
        configWriter.execute {
            val folder=getExternalFilesDir(null) ?: return@execute
            runCatching {
                val tmp=java.io.File(folder,"timing.tmp")
                tmp.writeText("$hold $gap $active\n")
                android.system.Os.rename(tmp.path,java.io.File(folder,"timing").path)
            }
        }
    }
    private val listener=SharedPreferences.OnSharedPreferenceChangeListener{_,key->
        if(key=="delay" || key=="gap" || key=="enabled" || key==Gesture.DOUBLE.key)syncTiming()
        status?.text=state()
    }
    override fun onCreate(b:Bundle?){
        super.onCreate(b)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        screen=b?.getInt("page") ?: if(store.getBoolean("intro",false))0 else 1
        editing=Gesture.values()[b?.getInt("gesture")?:0]
        render()
        registerReceiver(changes,IntentFilter().apply{
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        })
        reloadApps()
        store.registerOnSharedPreferenceChangeListener(listener)
    }
    override fun onSaveInstanceState(b:Bundle){super.onSaveInstanceState(b);b.putInt("page",screen);b.putInt("gesture",editing.ordinal)}
    override fun onDestroy(){uiHandler.removeCallbacksAndMessages(null);unregisterReceiver(changes);pool.shutdownNow();configWriter.shutdown();store.unregisterOnSharedPreferenceChangeListener(listener);super.onDestroy()}
    override fun onResume(){super.onResume();syncTiming();checkHelper()}
    override fun onBackPressed(){
        if(screen==0 || (screen==1 && !store.getBoolean("intro",false)))finish()
        else go(when(screen){1->2;else->0})
    }
    private fun go(n:Int){screen=n;render();if(n==0 || n==2)checkHelper()}
    private fun phone(large:Boolean)=object:View(this){
        override fun onDraw(c:Canvas){
            c.translate(width/2f,height/2f)
            val s=dp*(if(large)1.08f else 1f)
            c.scale(s,s)
            val p=Paint(1)
            fun rect(x:Float,y:Float,r:Float,col:Int){p.color=col;c.drawRoundRect(-x,-y,x,y,r,r,p)}
            val edge=color(if(dark)"444853" else "C3C6D5")
            p.color=edge;c.drawRect(30f,-28f,35f,-11f,p);c.drawRect(30f,-5f,35f,8f,p)
            rect(33f,57f,15f,edge);rect(31f,55f,13f,if(dark)Color.BLACK else Color.WHITE)
            rect(27f,51f,10f,color(if(dark)"1E1F24" else "EEEDF4"))
            p.color=edge;c.drawCircle(0f,-30f,10.8f,p)
            p.color=soft;c.drawCircle(0f,-30f,9.5f,p)
            p.color=edge;c.drawCircle(0f,-30f,3.5f,p)
            if(large){p.color=tint;c.drawCircle(-35f,-15f,15f,p)}
            p.color=accent;c.drawRoundRect(-38f,-25f,-32f,-5f,3f,3f,p)
        }
    }
    private fun symbol(s:String,c:Int=muted)=label(s,22,c).apply{gravity=17}
    private fun info(title:String,sub:String,selected:Boolean=false)=box().apply{
        put(label(title,16,if(selected)onBlue else ink,true))
        put(label(sub,13,if(selected)onBlue else muted),gap=5)
    }
    private fun tile(pad:Int=16)=box(true,pad).apply{background=shape(paper,28)}
    private fun LinearLayout.space(n:Int){put(View(this@Main),d(n),1)}
    private fun LinearLayout.footer(){put(View(this@Main),-1,0,20,1f)}
    private fun LinearLayout.header(title:String){
        put(box(true).apply{
            put(symbol("←",ink).apply{contentDescription="Back";setOnClickListener{onBackPressed()}},d(48),48)
            put(label(title,22,ink,true))
        })
    }
    private fun render(){
        status=null
        updatePicker=null
        val page:FrameLayout=if(screen==3) FrameLayout(this) else ScrollView(this).apply{isFillViewport=true}
        page.apply{

            setBackgroundColor(color(if(dark)"121318" else "FAF9FF"))
            setOnApplyWindowInsetsListener{v,i->
                val a=i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(a.left,a.top,a.right,a.bottom);i
            }
        }
        val body=box(false,20).apply{gravity=Gravity.TOP}
        page.addView(body)
        setContentView(page)
        window.insetsController?.setSystemBarsAppearance(if(dark)0 else 24,24)
        with(body){when(screen){1->setup();2->settings();3->picker();else->home()}}
    }
    private fun LinearLayout.toggle(title:String,sub:String,key:String,default:Boolean){
        val on=store.getBoolean(key,default)
        put(tile().apply{
            setPadding(d(24),d(16),d(24),d(16))
            put(info(title,sub),0,-2,0,1f);space(12)
            put(box(true,4).apply{
                background=shape(if(on)accent else soft)
                gravity=Gravity.CENTER_VERTICAL or (if(on)Gravity.END else Gravity.START)
                put(label(if(on)"✓" else "",13,accent).apply{
                    gravity=17;background=shape(if(on) (if(dark)color("002E6B") else Color.WHITE) else muted)
                },d(if(on)24 else 18),if(on)24 else 18)
            },d(52),32)
            contentDescription=title+if(on)" on" else " off"
            setOnClickListener{store.edit().putBoolean(key,!on).apply();render()}
        },gap=16)
    }
    private fun LinearLayout.home(){
        put(box(true).apply{
            put(ImageView(this@Main).apply{setImageDrawable(applicationInfo.loadIcon(packageManager))},d(38),38);space(10);put(label("KeyPair",28,ink,true),0,-2,0,1f)
            put(symbol("⚙").apply{contentDescription="Settings";setOnClickListener{go(2)}},d(48),48)
        })
        put(tile(20).apply{
            minimumHeight=d(160)
            put(box().apply{
                val model=android.os.Build.MODEL
                put(label(if(model.startsWith("CPH")||model.startsWith("PLG"))"OPPO · $model" else model,12,color(if(dark)"D1BCFF" else "5F4C87"),true))
                put(info("Physical Snap Key","Left-edge quick action button"),gap=6)
            },0,-2,0,1f)
            put(phone(false),d(96),120)
        },gap=16)
        toggle("Enable Snap Key","Use your shortcuts while unlocked.","enabled",true)
        fun action(name:String,icon:String,title:String,desc:String,blue:Boolean,f:()->Unit){
            put(label(" $name",14,muted,true),gap=16)
            put(tile().apply{
                if(blue)background=shape(tint,28)
                put(symbol(icon,if(blue)color(if(dark)"EADDFF" else "220E48") else muted).apply{
                    background=shape(if(blue)color(if(dark)"4E3D76" else "EADDFF") else soft)
                },d(44),44)
                space(16);put(info(title,desc,blue),0,-2,0,1f)
                put(symbol("›",accent),d(24),44)
                setOnClickListener{f()}
            },gap=10)
        }
        for(g in Gesture.values()){
            val name=appName(g)
            val title=if(g==Gesture.HOLD) g.title+" · "+store.getInt("delay",500)+" ms" else g.title
            action(title,when(g){Gesture.TAP->"1";Gesture.DOUBLE->"2";Gesture.HOLD->"◷"},name?:"Choose an action",
                if(name==null)"App, QR scanner or torch." else "Tap to change action",g==Gesture.TAP){editing=g;go(3)}
            if(name!=null)put(chip(if(choice(g)==TORCH)"Toggle torch" else "Open "+name){
                val tool=choice(g)
                if(tool==QR || tool==TORCH){launch(Intent(this@Main,Tool::class.java).setAction(tool));return@chip}
                val c=target(choice(g))
                if(c==null){editing=g;go(3)}else launch(Intent.makeMainActivity(c))
            },-1,48,6)
        }
        footer()
        put(box(true).apply{
            space(2)
            status=label(state(),12,muted);put(status!!,0,-2,0,1f)
            put(chip("Setup"){go(1)},-2,48)
        })
    }
    private fun help(){
        AlertDialog.Builder(this).setTitle("USB setup").setMessage("Connect your unlocked phone to your PC. Run Start KeyPair.cmd from the extracted folder after each reboot. In ColorOS, set Snap Key to Nothing. Enable USB debugging and authorize only a trusted PC.\n\nPress and release the key. A tap or hold time on the home screen confirms detection. Test buttons work independently of the helper.\n\nRun Stop KeyPair.cmd to end monitoring. No log is saved.").setPositiveButton("OK",null).show()
    }
    private fun LinearLayout.setup(){
        put(tile().apply{put(phone(true),-1,164)},gap=4)
        put(label("Set up your Snap Key",28,ink,true),gap=24)
        put(label("Set ColorOS → Snap Key → Nothing. Enable USB debugging, connect a trusted Windows PC and approve debugging. No Accessibility permission is needed.",14,muted),gap=12)
        put(tile().apply{
            put(symbol("◎",accent),d(24),40);space(12)
            put(info("Key press detection","Extract the Windows package and run Start KeyPair.cmd after each reboot."),0,-2,0,1f)
            put(chip("Help"){help()},-2,48)
        },gap=24)
        put(tile().apply{
            put(symbol("✦",accent),d(24),40);space(12)
            put(info("Assign three gestures","Choose an app, QR scanner or torch for a tap, double press or hold. Double press adds a short wait to single taps."),0,-2,0,1f)
            
        },gap=12)
        put(chip("App permissions · Camera for torch"){launch(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,android.net.Uri.parse("package:"+packageName)))},-1,48,12)
        status=label(state(),14,muted);put(status!!,gap=16)
        footer()
        put(chip("Get started"){store.edit().putBoolean("intro",true).apply();go(0)}.apply{
            background=shape(accent,28);setTextColor(if(dark)color("002E6B") else Color.WHITE)
        },-1,52)
    }
    private fun LinearLayout.settings(){
        header("Settings")
        fun row(icon:String,title:String,sub:String,gap:Int=4,click:(()->Unit)?=null){
            put(tile().apply{
                if(gap==4)background=shape(paper,10)
                put(symbol(icon),d(24),40);space(14)
                val details=info(title,sub)
                if(title=="Service status")status=details.getChildAt(1) as TextView
                put(details,0,-2,0,1f)
                if(click!=null){put(symbol("›"),d(24),40);setOnClickListener{click()}}
            },gap=gap)
        }
        row("◎","Service status",state(),20){checkHelper()}
        row("◇","Permissions and setup",if(checkSelfPermission(CAMERA)==0)"USB setup · Torch permission granted" else "USB setup · Camera optional for torch"){go(1)}
        row("↻","Background operation","What runs after you unplug your phone"){
            AlertDialog.Builder(this@Main).setTitle("Background operation")
                .setMessage("The USB helper runs on your phone after you disconnect. It stops on reboot. Run Start KeyPair.cmd again if the phone restarts or the listener stops.\n\nPausing shortcuts blocks actions. To stop the listener itself, reconnect and run Stop KeyPair.cmd.\n\nTap Service status to check again.")
                .setPositiveButton("Done",null).show()
        }
        put(box(false,16).apply{
            background=shape(paper,28)
            put(label("◉    Appearance",16,ink,true))
            put(box(true).apply{
                listOf("System","Light","Dark").forEachIndexed{i,s->
                    if(i>0)space(8)
                    put(chip(s){store.edit().putInt("theme",i).apply();render()}.apply{
                        textSize=12f;background=shape(if(mode==i)tint else soft,24)
                        setTextColor(if(mode==i)onBlue else muted)
                        setPadding(0,0,0,0)
                    },0,48,0,1f)
                }
            },gap=14)
        },gap=24)
        row("◷","Double press interval",if(choice(Gesture.DOUBLE)==null)"Off · Single taps run immediately" else store.getInt("gap",220).toString()+" ms · Shorter makes single taps faster",24){
            val gaps=listOf(160,190,220,260,300,350)
            AlertDialog.Builder(this@Main).setTitle("Time between taps").setItems(gaps.map{"$it ms"}.toTypedArray()){_,i->
                store.edit().putInt("gap",gaps[i]).apply();render()
            }.show()
        }
        row("◷","Hold duration",store.getInt("delay",500).toString()+" ms · Fires while held",4){
            val times=listOf(350,500,650,800,1000)
            AlertDialog.Builder(this@Main).setTitle("Hold duration").setItems(times.map{"$it ms"}.toTypedArray()){_,i->
                store.edit().putInt("delay",times[i]).apply();render()
            }.show()
        }
        row("↺","Restore default Snap Key behaviour","Clear all three actions"){
            AlertDialog.Builder(this@Main).setMessage("Clear all actions and reset the hold duration?").setPositiveButton("Reset"){_,_->
                store.edit().remove(Gesture.DOUBLE.key).remove(Gesture.TAP.key).remove(Gesture.HOLD.key).remove("delay").remove("gap").remove("locked").remove("enabled").apply();render()
            }.setNegativeButton("Cancel",null).show()
        }
        row("ⓘ","About KeyPair","Version 1.8 · Website, privacy and terms"){
            val topics=arrayOf("KeyPair website","Privacy policy","Terms of use","USB setup")
            val base="https://keypair-android.sleekpaver256.chatgpt.site/"
            val notes=arrayOf("","What stays on your phone\nKeyPair reads the list of launchable apps to display names and icons in the picker. It stores your selected actions, appearance, hold duration, setup and status timestamps, and the latest gesture and duration in local app storage. It keeps app icons in memory. The Android app has no internet permission, account system, advertising or analytics.\n\nButton detection\nThe USB helper runs with Android shell access. It checks input device capabilities to find the dedicated Snap Key and reads its press and release times. It exchanges commands with KeyPair locally and watches a local status file. It does not record a history of raw input or read screen contents. Pausing shortcuts does not stop the helper.\n\nTorch, scanner and other apps\nThe torch uses Android camera permission to switch the flash. KeyPair does not capture images or video. QR scanning opens a separate scanner on your phone. KeyPair does not receive scanned codes. The scanner, browser and other apps you launch follow their own privacy policies.\n\nWhat you can control\nRevoke camera permission in Android app settings. Run Stop KeyPair.cmd or reboot to stop the helper. Clear KeyPair’s app storage or uninstall it to remove stored preferences. Setup scripts on the computer and inactive helper files in the phone’s temporary directory may remain until you remove them.\n\nThis website\nOpening these pages sends a normal web request to the hosting provider, which may process IP address, browser details and request times. These pages contain no analytics scripts, advertising or contact forms. For privacy questions, contact the distributor through the channel where you obtained KeyPair.","Using KeyPair\nKeyPair is an independent Android utility for assigning shortcuts to a physical button. Use it only on devices you own or have permission to configure. Review the permissions and setup instructions before starting the helper.\n\nUSB debugging\nUse a trusted computer. Authorizing debugging gives that computer extensive access to the phone. You control which computers are authorized. Stop the helper and revoke debugging access when you no longer need it.\n\nCompatibility and safety\nKeyPair was designed for the OPPO Find X9. Hardware and software updates can affect detection, app launching and scanner availability. The helper must be restarted after reboot. Do not rely on KeyPair for emergency access. Keep the torch away from eyes and review QR destinations before opening them.\n\nOther services\nAndroid, OPPO and the apps you choose are independent of KeyPair. Their own terms apply when you use them. KeyPair is not affiliated with or endorsed by OPPO or Google.\n\nChanges and questions\nYou can stop using KeyPair at any time. These terms describe the current release. Updated versions may change features or requirements. For questions, contact the distributor where you obtained your copy. These terms do not limit rights you have under applicable law.")
            fun web(path:String){launch(Intent(Intent.ACTION_VIEW,android.net.Uri.parse(base+path)))}
            AlertDialog.Builder(this@Main).setTitle("KeyPair · 1.8").setItems(topics){_,i->
                when(i){
                    0->web("")
                    3->help()
                    else->AlertDialog.Builder(this@Main).setTitle(topics[i]).setMessage(notes[i])
                        .setPositiveButton("Done",null)
                        .setNeutralButton("Open website"){_,_->web(if(i==1)"privacy.html" else "terms.html")}.show()
                }
            }.show()
        }
    }
    private data class Entry(val label:String,val id:ComponentName) {
        val searchText=(label+" "+id.packageName).lowercase()
    }
    private val pool=java.util.concurrent.Executors.newFixedThreadPool(2)
    private val icons=android.util.LruCache<ComponentName,Bitmap>(64)
    private var entries:List<Entry>?=null
    private var generation=0
    private var updatePicker:(()->Unit)?=null
    private val changes=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){reloadApps()}
    }
    private fun reloadApps(){
        val ticket=++generation
        icons.evictAll()
        pool.execute {
            val pm=packageManager
            val apps=pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
                .filter{it.activityInfo.exported && it.activityInfo.packageName!=packageName}
                .map {
                    val id=ComponentName(it.activityInfo.packageName,it.activityInfo.name)
                    Entry(runCatching{it.loadLabel(pm).toString()}.getOrDefault(id.packageName),id)
                }.sortedBy{it.searchText}
            runOnUiThread {
                if(!isDestroyed && ticket==generation){
                    entries=apps
                    updatePicker?.invoke()
                }
            }
        }
    }
    private inner class AppRow {
        val icon=ImageView(this@Main)
        val name=label("",16,ink,true)
        val check=symbol("✓",accent)
        val root=tile(12).apply{
            tag=this@AppRow
            put(icon,d(44),44)
            space(16)
            put(name,0,-2,0,1f)
            put(check,d(30),44)
        }
        @Volatile var bound:ComponentName?=null
        private var task:java.util.concurrent.Future<*>?=null
        fun bind(entry:Entry,selected:Boolean){
            val id=entry.id
            name.text=entry.label
            name.setTextColor(if(selected)onBlue else ink)
            check.visibility=if(selected)View.VISIBLE else View.GONE
            root.background=shape(if(selected)tint else paper,28)
            task?.cancel(false)
            bound=id
            val cached=icons.get(id)
            icon.setImageBitmap(cached)
            if(cached!=null)return
            val ticket=generation
            val size=d(44)
            task=pool.submit {
                if(bound!=id)return@submit
                val image=runCatching {
                    val drawable=packageManager.getActivityIcon(id).mutate()
                    Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888).also {
                        drawable.setBounds(0,0,size,size)
                        drawable.draw(Canvas(it))
                    }
                }.getOrNull() ?: return@submit
                runOnUiThread {
                    if(!isDestroyed && generation==ticket){
                        icons.put(id,image)
                        if(bound==id)icon.setImageBitmap(image)
                    }
                }
            }
        }
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray){
        super.onRequestPermissionsResult(code,permissions,results)
        if(code==31 && checkSelfPermission(CAMERA)==0)save(TORCH)
    }
    private fun LinearLayout.picker(){
        header(editing.title)
        put(box(true).apply{
            put(chip(if(choice(editing)==QR)"✓ QR scanner" else "QR scanner"){save(QR)},0,48,0,1f)
            space(8)
            put(chip(if(choice(editing)==TORCH)"✓ Torch" else "Torch"){
                if(checkSelfPermission(CAMERA)==0)save(TORCH)
                else AlertDialog.Builder(this@Main).setTitle("Use the torch?")
                    .setMessage("Android requires camera permission to control the flash. KeyPair does not capture photos or video.")
                    .setPositiveButton("Continue"){_,_->requestPermissions(arrayOf(CAMERA),31)}
                    .setNegativeButton("Cancel",null).show()
            },0,48,0,1f)
        },gap=12)
        if(choice(editing)!=null)put(chip("Clear assignment"){save(null)},-1,48,8)
        val search=EditText(this@Main).apply{
            hint="Search apps";setSingleLine();textSize=16f;setTextColor(ink);setHintTextColor(muted)
            background=shape(soft,26);setPadding(d(20),0,d(16),0)
        }
        put(search,-1,52,16)
        val chosen=choice(editing)?.let{ComponentName.unflattenFromString(it)}
        var matches=emptyList<Entry>()
        val adapter=object:BaseAdapter(){
            override fun getCount()=matches.size
            override fun getItem(position:Int)=matches[position]
            override fun getItemId(position:Int)=position.toLong()
            override fun getView(position:Int,convertView:View?,parent:ViewGroup):View{
                val row=convertView?.tag as? AppRow ?: AppRow()
                val entry=getItem(position)
                row.bind(entry,entry.id==chosen)
                return row.root
            }
        }
        val empty=label("Loading apps…",15,muted).apply{gravity=Gravity.CENTER}
        val list=ListView(this@Main).apply{
            divider=android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
            dividerHeight=d(8)
            emptyView=empty
            this.adapter=adapter
            setOnItemClickListener{_,_,i,_->save(matches[i].id.flattenToString())}
        }
        put(FrameLayout(this@Main).apply{addView(empty);addView(list)},-1,0,16,1f)
        fun filter(){
            val q=search.text.toString().trim().lowercase()
            val all=entries.orEmpty()
            matches=if(q.isEmpty())all else all.filter{q in it.searchText}
            empty.text=if(entries==null)"Loading apps…" else "No matching apps"
            adapter.notifyDataSetChanged()
        }
        updatePicker={filter()}
        search.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){}
            override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int){filter();list.setSelection(0)}
            override fun afterTextChanged(s:Editable?){}
        })
        filter()
    }
}





