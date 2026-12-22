package local.snapkey

enum class Gesture(val title:String, val key:String) {
    TAP("Single press","tapApp"),
    DOUBLE("Double press","doubleApp"),
    HOLD("Long press","app");

    companion object {
        fun from(duration:Long, threshold:Int) = if(duration < threshold) TAP else HOLD
    }
}

fun routeFor(choice:String?, enabled:Boolean, locked:Boolean):String =
    when {
        !enabled -> "PAUSED"
        locked -> "LOCKED"
        else -> choice ?: "UNSET"
    }
