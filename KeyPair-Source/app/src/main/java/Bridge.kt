package local.snapkey

import android.app.KeyguardManager
import android.content.*
import android.database.Cursor
import android.net.Uri
import android.os.*

val Context.store get() = getSharedPreferences("snap",0)
fun Context.choice(g:Gesture):String? = store.getString(g.key,null)
fun Context.target(saved:String?): ComponentName? {
    if(saved==null)return null
    val c = ComponentName.unflattenFromString(saved) ?: return null
    return c.takeIf { packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER).setPackage(c.packageName),0)
        .any { it.activityInfo.name == c.className && it.activityInfo.exported } }
}

class Bridge : ContentProvider() {
    override fun onCreate() = true
    override fun call(method:String,arg:String?,extras:Bundle?):Bundle {
        check(Binder.getCallingUid()==2000)
        val ctx = context!!
        val p = ctx.store
        val result = Bundle()
        if(method=="ready"){
            p.edit().putLong("started",System.currentTimeMillis()).apply()
            result.putString("route","READY")
            return result
        }
        if(method=="pulse" || method=="stop"){
            p.edit().putLong("pulse",if(method=="pulse")SystemClock.elapsedRealtime() else -1L).apply()
            result.putString("route","OK")
            return result
        }
        if(method !in listOf("press","single","pair"))return result
        val duration = arg?.toLongOrNull()?.takeIf { it in 0..60000 } ?: return result
        if(!ctx.getSystemService(PowerManager::class.java)!!.isInteractive) return result
        val detected=Gesture.from(duration,p.getInt("delay",500))
        val gesture=if(method=="pair" && detected==Gesture.TAP)Gesture.DOUBLE else detected
        val locked=ctx.getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked
        val enabled=p.getBoolean("enabled",true)
        if(method=="press" && gesture==Gesture.TAP && ctx.choice(Gesture.DOUBLE)!=null && !locked && enabled){
            result.putString("route","WAIT")
            return result
        }
        val saved=ctx.choice(gesture)
        val choice=if(saved==QR || saved==TORCH)saved else ctx.target(saved)?.flattenToString()
        val route=routeFor(choice,enabled,locked)
        p.edit().putString("last",gesture.title+" · "+duration+" ms")
            .putLong("time",System.currentTimeMillis()).apply()
        result.putString("route",route)
        return result
    }
    override fun query(u:Uri,p:Array<out String>?,s:String?,a:Array<out String>?,o:String?):Cursor?=null
    override fun getType(u:Uri):String?=null
    override fun insert(u:Uri,v:ContentValues?):Uri?=null
    override fun delete(u:Uri,s:String?,a:Array<out String>?)=0
    override fun update(u:Uri,v:ContentValues?,s:String?,a:Array<out String>?)=0
}


