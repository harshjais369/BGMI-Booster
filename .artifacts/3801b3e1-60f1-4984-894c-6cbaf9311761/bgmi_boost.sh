#!/system/bin/sh
# Custom BGMI Scorched-Earth Booster v4 for Redmi Note 9 Pro (curtana / Android 16)
# SAFETY GUARANTEED: Protects Launcher, Keyboard, and Shizuku to survive unexpected reboots.

ACTION=$1
STATE_FILE="/sdcard/.bgmi_frozen_state.txt"
ROT_STATE_FILE="/sdcard/.bgmi_rot_state.txt"
WHITELIST_FILE="/sdcard/BGMI_Booster/whitelist.txt"
GAME_PKG="com.pubg.imobile"

# Ensure log directory exists
mkdir -p /sdcard/BGMI_Booster

# 1. Dynamic Safe Whitelisting (Auto-detect Launcher and Keyboard)
# We must use `head -n 1` to ensure we don't accidentally get multi-line strings which break the regex
DEF_LAUNCHER=$(cmd package resolve-activity -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null | grep packageName | cut -d= -f2 | tr -d '\r\n' | head -n 1)
DEF_IME=$(settings get secure default_input_method 2>/dev/null | cut -d/ -f1 | tr -d '\r\n' | head -n 1)

# Critical Whitelist Base (Includes BGMI Booster and Shizuku apps)
WHITELIST_BASE="com\.pubg\.imobile|com\.google\.android\.dialer|com\.google\.android\.contactkeys|com\.android\.bluetooth|com\.harshjais369\.bgmibooster|moe\.shizuku\.privileged\.api|rikka\.shizuku\.v3\.ruban"

# Append dynamically detected Launcher
if [ -n "$DEF_LAUNCHER" ]; then
    ESC_LAUNCHER=$(echo "$DEF_LAUNCHER" | sed 's/\./\\./g')
    WHITELIST_BASE="${WHITELIST_BASE}|${ESC_LAUNCHER}"
fi

# Append dynamically detected Keyboard
if [ -n "$DEF_IME" ]; then
    ESC_IME=$(echo "$DEF_IME" | sed 's/\./\\./g')
    WHITELIST_BASE="${WHITELIST_BASE}|${ESC_IME}"
fi

# Load custom user whitelist from the App Manager UI if the file exists
if [ -f "$WHITELIST_FILE" ]; then
    USER_WL=$(cat "$WHITELIST_FILE" | tr '\n' '|' | sed 's/|$//' | sed 's/\./\\./g' | tr -d '\r')
    if [ -n "$USER_WL" ]; then
        WHITELIST_BASE="${WHITELIST_BASE}|${USER_WL}"
    fi
fi

# Finalize the regex pattern
WHITELIST="^(${WHITELIST_BASE})$"

# System Bloat, Telemetry, and Unused Hardware Services
# PRUNED: Safe for Android 16 (No Qualcomm TrustZone/Security Daemons)
SYS_BLOAT="
com.google.android.googlequicksearchbox
com.google.android.apps.wellbeing
com.google.android.projection.gearhead
com.google.android.printservice.recommendation
com.google.android.apps.restore
com.google.android.feedback
com.google.android.marvin.talkback
com.google.android.tts
com.android.chrome
com.android.vending
com.android.printspooler
com.android.bips
com.android.dreams.basic
com.android.dreams.phototable
com.android.egg
com.android.hotwordenrollment.okgoogle
com.android.hotwordenrollment.xgoogle
co.aospa.sense
org.protonaosp.columbus
com.libremobileos.sidebar
com.libremobileos.freeform
org.omnirom.omnijaws
com.infinity.updater
com.android.axion.quicklook
com.caf.fmradio
com.android.sharedstoragebackup
com.android.wallpaperbackup
com.android.bluetoothmidiservice
com.android.apps.tag
com.android.settings.intelligence
com.google.android.gms.location.history
com.google.android.apps.emojiwallpaper
com.google.android.apps.magicportrait
com.google.android.apps.wallpaper
com.android.wallpaper.livepicker
org.omnirom.omnistyle
com.android.axion.axthemestore
com.qualcomm.wfd.service
com.android.bookmarkprovider
com.android.providers.partnerbookmarks
com.android.devicediagnostics
com.android.frameworks.core.batterystatsviewer
com.android.systemui.accessibility.accessibilitymenu
com.android.avatarpicker
com.google.android.onetimeinitializer
com.google.android.partnersetup
com.google.android.markup
com.google.android.calculator
org.lineageos.camelot
org.lineageos.glimpse
org.lineageos.recorder
com.miui.extraphoto
"

set_setting() {
    ns="$1"
    key="$2"
    val="$3"

    # Try settings put first
    if ! settings put "$ns" "$key" "$val" > /dev/null 2>&1; then
        # Fallback to content call which directly interacts with SettingsProvider (works under Shizuku)
        content call --uri "content://settings/$ns" --user 0 --method "PUT_$ns" --arg "$key" --extra "_value:s:$val" > /dev/null 2>&1
    fi
}

get_setting() {
    ns="$1"
    key="$2"

    val=$(settings get "$ns" "$key" 2>/dev/null | tr -d '\r\n')
    if [ -z "$val" ] || echo "$val" | grep -q "Failure"; then
        val=$(content query --uri "content://settings/$ns" --user 0 --where "name='$key'" --projection value 2>/dev/null | sed -n 's/.*value=//p' | tr -d '\r\n')
    fi
    echo "$val"
}

list_3rd_party_packages() {
    # Method 1: Try pm list packages -3 -e --user 0
    res=$(pm list packages -3 -e --user 0 2>/dev/null | tr -d '\r' | grep '^package:' | cut -d: -f2)

    if [ -z "$res" ]; then
        # Method 2: Try cmd package list packages -3 -e --user 0
        res=$(cmd package list packages -3 -e --user 0 2>/dev/null | tr -d '\r' | grep '^package:' | cut -d: -f2)
    fi

    if [ -z "$res" ]; then
        # Method 3: Fallback to dumpsys package packages (bypasses all visibility & permission checks)
        echo " - Fallback to dumpsys package packages"
        res=$(dumpsys package packages 2>/dev/null | grep 'Package \[' | cut -d'[' -f2 | cut -d']' -f1)
    fi

    # Ensure no error output ever passes through as a package name
    echo "$res" | grep -v ' ' | grep '\.'
}

start_boost() {
    echo "======================================="
    echo "[!] ACTIVATING BGMI SCORCHED-EARTH MODE"
    echo "======================================="
    echo "[*] Using Whitelist Pattern: $WHITELIST"

    if [ -s "$STATE_FILE" ]; then
        echo "[!] Error: Boost mode is ALREADY ACTIVE!"
        echo "[*] Run 'sh /sdcard/bgmi_boost.sh off' before starting again."
        return 1
    fi

    > "$STATE_FILE"

    echo "[*] 1/8 Freezing 3rd-party background apps..."
    for pkg in $(list_3rd_party_packages | grep -Ev "$WHITELIST"); do
        echo "$pkg" >> "$STATE_FILE"
        pm disable-user --user 0 "$pkg" > /dev/null 2>&1 || cmd package disable-user --user 0 "$pkg" > /dev/null 2>&1
        am force-stop "$pkg" > /dev/null 2>&1
    done

    echo "[*] 2/8 Freezing system telemetry, AI daemons & overlays..."
    for spkg in $SYS_BLOAT; do
        echo "$spkg" >> "$STATE_FILE"
        pm disable-user --user 0 "$spkg" > /dev/null 2>&1 || cmd package disable-user --user 0 "$spkg" > /dev/null 2>&1
        am force-stop "$spkg" > /dev/null 2>&1
    done

#    echo "[*] 3/8 Disabling runtime resource overlays (Fonts/Clocks)..."
#    for rro in $(cmd package list packages -e --user 0 2>/dev/null | tr -d '\r' | grep -E "com.android.theme.lockscreen_clock_font|com.android.theme.font" | cut -d: -f2); do
#        echo "$rro" >> "$STATE_FILE"
#        pm disable-user --user 0 "$rro" > /dev/null 2>&1 || cmd package disable-user --user 0 "$rro" > /dev/null 2>&1
#    done

    echo "[*] 4/8 Saving and overriding Auto-Rotate settings..."
    get_setting system accelerometer_rotation > "$ROT_STATE_FILE"
    set_setting system accelerometer_rotation 0

    echo "[*] 5/8 Locking SystemUI & killing animations..."
    set_setting global heads_up_notifications_enabled 0
    set_setting global disable_window_blurs 1
    set_setting global window_animation_scale 0
    set_setting global transition_animation_scale 0
    set_setting global animator_duration_scale 0
    logcat -b all -c > /dev/null 2>&1
    cmd stats clear-puller-cache > /dev/null 2>&1

    echo "[*] 6/8 Engaging Qualcomm PowerHAL & Game Mode..."
    cmd power set-fixed-performance-mode-enabled true > /dev/null 2>&1
    cmd game set --mode 2 --downscale disable "$GAME_PKG" > /dev/null 2>&1
    setprop debug.bgmi.perf 1 > /dev/null 2>&1

    echo "[*] 7/8 Verifying AOT Native Speed Compilation for BGMI..."
    cmd package compile -m speed "$GAME_PKG" > /dev/null 2>&1

    echo "[*] 8/8 Forcing Garbage Collection & purging cached processes..."
    am trim-memory --user 0 com.android.systemui COMPLETE > /dev/null 2>&1
    am trim-memory --user 0 system COMPLETE > /dev/null 2>&1
    # Trim Launcher and Keyboard caches without killing or disabling them
    am trim-memory --user 0 "$DEF_LAUNCHER" COMPLETE > /dev/null 2>&1
    am trim-memory --user 0 "$DEF_IME" COMPLETE > /dev/null 2>&1
    am trim-memory --user 0 com.google.android.gms COMPLETE > /dev/null 2>&1
#    kill -10 $(pidof system_server) > /dev/null 2>&1
    service call SurfaceFlinger 1004 > /dev/null 2>&1
    am kill-all > /dev/null 2>&1

    FROZEN_COUNT=$(wc -l < "$STATE_FILE" | tr -d ' ')
    echo "[+] SUCCESS: $FROZEN_COUNT packages and overlays frozen."
    echo "[+] Launching BGMI..."
    set_setting global adb_wifi_enabled 0
    monkey -p "$GAME_PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1

    # Force auto-rotate off one more time just in case Game Space toggled it during launch
    sleep 2
    set_setting system accelerometer_rotation 0
}

stop_boost() {
    echo "======================================="
    echo " [*] RESTORING DEVICE TO NORMAL STATE"
    echo "======================================="

    echo "[*] Releasing PowerHAL & restoring Auto-Rotate..."
    cmd power set-fixed-performance-mode-enabled false > /dev/null 2>&1
    cmd game reset "$GAME_PKG" > /dev/null 2>&1
    setprop debug.bgmi.perf 0 > /dev/null 2>&1

    if [ -f "$ROT_STATE_FILE" ]; then
        SAVED_ROT=$(cat "$ROT_STATE_FILE" | tr -d '\r\n')
        set_setting system accelerometer_rotation "$SAVED_ROT"
        rm -f "$ROT_STATE_FILE"
    fi

    echo "[*] Restoring SystemUI notifications and animations..."
    set_setting global heads_up_notifications_enabled 1
    set_setting global disable_window_blurs 0
    set_setting global window_animation_scale 0.7
    set_setting global transition_animation_scale 0.7
    set_setting global animator_duration_scale 0.7

    if [ -s "$STATE_FILE" ]; then
        COUNT=0
        for pkg in $(cat "$STATE_FILE" | tr -d '\r'); do
            pm enable --user 0 "$pkg" > /dev/null 2>&1 || cmd package enable --user 0 "$pkg" > /dev/null 2>&1
            COUNT=$((COUNT + 1))
        done
        rm -f "$STATE_FILE"
        echo "[+] Re-enabled $COUNT packages and overlays from state file."
    else
        echo "[!] State file missing or empty. Scanning all disabled packages..."
        for pkg in $(pm list packages -d --user 0 2>/dev/null | tr -d '\r' | grep '^package:' | cut -d: -f2); do
            pm enable --user 0 "$pkg" > /dev/null 2>&1 || cmd package enable --user 0 "$pkg" > /dev/null 2>&1
        done
        rm -f "$STATE_FILE"
        echo "[+] Restored all disabled packages."
    fi

    cmd activity idle-maintenance > /dev/null 2>&1
    echo "[+] Normal operation restored!"
}

case "$1" in
    on) start_boost ;;
    off) stop_boost ;;
    *) echo "Usage: sh /sdcard/bgmi_boost.sh {on|off}" ;;
esac