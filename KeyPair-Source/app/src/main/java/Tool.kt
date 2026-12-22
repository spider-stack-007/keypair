package local.snapkey

import android.app.*
import android.content.*
import android.hardware.camera2.*
import android.os.*
import android.widget.Toast

const val QR="QR"
const val TORCH="TORCH"
const val CAMERA="android.permission.CAMERA"

class Tool:Activity(){
    private val handler=Handler(Looper.getMainLooper())
    private val manager by lazy { getSystemService(CameraManager::class.java)!! }
    private var callback:CameraManager.TorchCallback?=null
    private fun done(message:String?=null){
        handler.removeCallbacksAndMessages(null)
        callback?.let { manager.unregisterTorchCallback(it) }
        callback=null
        if(message!=null)Toast.makeText(this,message,Toast.LENGTH_SHORT).show()
        finish()
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        if(state!=null || getSystemService(KeyguardManager::class.java)!!.isKeyguardLocked){finish();return}
        val gesture=Gesture.values().find{it.name==intent.action}
        var action=intent.action
        if(gesture!=null){
            if(!store.getBoolean("enabled",true) || !getSystemService(PowerManager::class.java)!!.isInteractive){
                done();return
            }
            val duration=intent.getIntExtra("duration",0)
            store.edit().putString("last",gesture.title+" · "+duration+" ms")
                .putLong("time",System.currentTimeMillis()).apply()
            action=choice(gesture)
            if(action!=QR && action!=TORCH){
                val app=target(action)
                if(app==null){done();return}
                try{
                    startActivity(Intent.makeMainActivity(app).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
                    done()
                }catch(_:RuntimeException){done("Unable to open app")}
                return
            }
        }
        if(action==QR){
            val options=listOf(
                Intent("com.google.android.gms.mlkit_barcode_ui.SCAN_QR_CODE").setPackage("com.google.android.gms"),
                Intent("coloros.intent.action.OSEE_BASE").setPackage("com.coloros.baseocrscanner"))
            for(i in options){
                try{startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));done();return}
                catch(_:RuntimeException){}
            }
            done("No compatible QR scanner found")
        }else if(action==TORCH){
            if(checkSelfPermission(CAMERA)!=0)requestPermissions(arrayOf(CAMERA),7) else toggle()
        }else finish()
    }
    override fun onRequestPermissionsResult(code:Int,permissions:Array<out String>,results:IntArray){
        super.onRequestPermissionsResult(code,permissions,results)
        if(checkSelfPermission(CAMERA)==0)toggle() else done("Camera permission is needed for the torch")
    }
    private fun toggle(){
        try{
            val id=manager.cameraIdList.firstOrNull {
                val c=manager.getCameraCharacteristics(it)
                c[CameraCharacteristics.FLASH_INFO_AVAILABLE]==true &&
                    c[CameraCharacteristics.LENS_FACING]==CameraCharacteristics.LENS_FACING_BACK
            } ?: return done("No rear torch found")
            callback=object:CameraManager.TorchCallback(){
                override fun onTorchModeChanged(cameraId:String,enabled:Boolean){
                    if(cameraId!=id || callback==null)return
                    manager.unregisterTorchCallback(this)
                    callback=null
                    try{manager.setTorchMode(id,!enabled);done()}
                    catch(_:Exception){done("Torch unavailable. Close the camera and retry.")}
                }
            }
            manager.registerTorchCallback(callback!!,handler)
            handler.postDelayed({done("Torch busy. Close the camera and retry.")},1500)
        }catch(_:Exception){done("Torch unavailable")}
    }
    override fun onDestroy(){
        handler.removeCallbacksAndMessages(null)
        callback?.let{manager.unregisterTorchCallback(it)}
        callback=null
        super.onDestroy()
    }
}
