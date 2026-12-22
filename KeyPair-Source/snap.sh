#!/system/bin/sh
dir=/data/local/tmp/local.snapkey
uri=content://local.snapkey.bridge
find_key(){
    for dev in /dev/input/event*; do
        info=$(getevent -p "$dev" 2>/dev/null)
        echo "$info" | grep -q 'name: *"gpio-keys"' || continue
        echo "$info" | grep -Eq 'KEY \(0001\): +02df *$' || continue
        echo "$dev"
        return 0
    done
    return 1
}
alive(){
    read -r pid < "$dir/pid" || return 1
    case "$pid" in ''|*[!0-9]*) return 1;; esac
    [ "$(cat /proc/$pid/comm 2>/dev/null)" = getevent ] &&
        grep -aq '/dev/input/event' /proc/$pid/cmdline
}
stop_reader(){
    if alive 2>/dev/null; then kill "$pid" || return 1; fi
    rm -f "$dir/pid"
}
probe=/sdcard/Android/data/local.snapkey/files/keypair-check
timing=/sdcard/Android/data/local.snapkey/files/timing
load_timing(){
    hold=500; gap=220; active=1
    if [ -r "$timing" ]; then
        read -r h g a < "$timing" || return
        case "$h" in 350|500|650|800|1000) hold=$h;; esac
        case "$g" in 0|160|190|220|260|300|350) gap=$g;; esac
        case "$a" in 0|1) active=$a;; esac
    fi
}
dispatch(){
    [ "$active" = 1 ] || return
    cmd activity start --user current -f 0x10010000 -n local.snapkey/.Tool -a "$1" --ei duration "$2" >/dev/null
}
route_events(){
    pending=
    start=
    method=TAP
    load_timing
    while :; do
        timeout=
        if [ -n "$start" ]; then timeout=$hold
        elif [ -n "$pending" ]; then timeout=$gap
        fi
        if [ -n "$timeout" ]; then
            if [ "$timeout" = 1000 ]; then wait_s=1; else wait_s=0.$timeout; fi
            if ! IFS= read -r -t "$wait_s" line; then
                if [ -n "$start" ]; then
                    # EOF ends monitoring. A real timeout means the key is still down.
                    if ! alive 2>/dev/null; then break; fi
                    start=
                    dispatch HOLD "$hold"
                else
                    dispatch TAP "$pending"
                    pending=
                fi
                continue
            fi
        else
            IFS= read -r line || break
        fi
        set -- ${line#*\[}
        [ "$2" = 0001 ] && [ "$3" = 02df ] || continue
        timestamp=${1%\]}
        sec=${timestamp%.*}
        frac=${timestamp#*.}
        case "$sec$frac" in *[!0-9]*) continue;; esac
        now=$((sec*1000+(1$frac-1000000)/1000))
        case "$4" in
            00000001)
                method=TAP
                if [ -n "$pending" ]; then
                    if [ $((now-released)) -le "$gap" ]; then method=DOUBLE; else dispatch TAP "$pending"; fi
                    pending=
                fi
                load_timing
                start=$now; continue;;
            00000000) [ -n "$start" ] || continue;;
            *) continue;;
        esac
        ms=$((now-start))
        start=
        [ "$ms" -ge 0 ] && [ "$ms" -le 60000 ] || continue
        if [ "$ms" -ge "$hold" ]; then dispatch HOLD "$ms"
        elif [ "$method" = DOUBLE ]; then dispatch DOUBLE "$ms"
        elif [ "$gap" -eq 0 ]; then dispatch TAP "$ms"
        else pending=$ms; released=$now
        fi
    done
}

mode=$1
case "$mode" in
    w*) if [ "$2" = "$probe" ] && alive; then content call --uri "$uri" --method pulse >/dev/null; fi;;
    stop) stop_reader && content call --uri "$uri" --method stop >/dev/null;;
    status) alive;;
    check) find_key && content call --uri "$uri" --method ready | grep -q READY;;
    run)
        dev=$(find_key) || exit 1
        stop_reader || exit 1
        mkdir -p "${probe%/*}"
        touch "$probe"
        chmod 700 "$dir/snap.sh"
        inotifyd "$dir/snap.sh" "$probe:w" &
        watcher=$!
        echo "$watcher" > "$dir/watch"
        ( getevent -qt "$dev" &
          reader=$!
          echo "$reader" > "$dir/pid"
          wait "$reader"
        ) | route_events
        kill "$watcher" 2>/dev/null ;;
esac
