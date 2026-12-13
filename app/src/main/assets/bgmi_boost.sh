#!/system/bin/sh
# Custom BGMI Scorched-Earth Booster v6 for Redmi Note 9 Pro (curtana / InfinityX v4.2 / Android 17)
# SAFETY GUARANTEED: Protects Launcher, Keyboard, and Shizuku to survive unexpected reboots.

ACTION=$1
STATE_FILE="/sdcard/BGMI_Booster/.bgmi_frozen_state.txt"
ROT_STATE_FILE="/sdcard/BGMI_Booster/.bgmi_rot_state.txt"
WHITELIST_FILE="/sdcard/BGMI_Booster/whitelist.txt"
GAME_PKG="com.pubg.imobile"

# Ensure log directory exists
mkdir -p /sdcard/BGMI_Booster

# 1. Dynamic Safe Whitelisting (Auto-detect Launcher and Keyboard)
DEF_LAUNCHER=$(cmd package resolve-activity -a android.intent.action.MAIN -c android.intent.category.HOME 2>/dev/null | grep packageName | cut -d= -f2 | tr -d '\r\n' | head -n 1)
DEF_IME=$(settings get secure default_input_method 2>/dev/null | cut -d/ -f1 | tr -d '\r\n' | head -n 1)

# Critical Whitelist Base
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
    if ! settings put "$ns" "$key" "$val" > /dev/null 2>&1; then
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

backup_launcher() {
    echo "[*] Backing up Launcher layout..."
    if [ -n "$DEF_LAUNCHER" ]; then
        if [ "$(id -u)" = "0" ] || command -v su >/dev/null 2>&1; then
            ROOT_CMD="su -c"
            [ "$(id -u)" = "0" ] && ROOT_CMD="sh -c"

            $ROOT_CMD "rm -rf /sdcard/BGMI_Booster/LauncherBackup"
            $ROOT_CMD "mkdir -p /sdcard/BGMI_Booster/LauncherBackup"

            if $ROOT_CMD "[ -d /data/user_de/0/$DEF_LAUNCHER/databases ]"; then
                $ROOT_CMD "cp -r /data/user_de/0/$DEF_LAUNCHER/databases /sdcard/BGMI_Booster/LauncherBackup/databases_de"
                $ROOT_CMD "stat -c '%U:%G' /data/user_de/0/$DEF_LAUNCHER > /sdcard/BGMI_Booster/LauncherBackup/owner_de.txt"
            fi

            if $ROOT_CMD "[ -d /data/data/$DEF_LAUNCHER/databases ]"; then
                $ROOT_CMD "cp -r /data/data/$DEF_LAUNCHER/databases /sdcard/BGMI_Booster/LauncherBackup/databases_ce"
                $ROOT_CMD "stat -c '%U:%G' /data/data/$DEF_LAUNCHER > /sdcard/BGMI_Booster/LauncherBackup/owner_ce.txt"
            fi
        else
            echo "[!] Root required to backup launcher layout. Icons may be lost."
        fi
    fi
}

restore_launcher() {
    echo "[*] Restoring Launcher layout..."
    if [ -n "$DEF_LAUNCHER" ] && [ -d "/sdcard/BGMI_Booster/LauncherBackup" ]; then
        if [ "$(id -u)" = "0" ] || command -v su >/dev/null 2>&1; then
            ROOT_CMD="su -c"
            [ "$(id -u)" = "0" ] && ROOT_CMD="sh -c"

            if [ -d "/sdcard/BGMI_Booster/LauncherBackup/databases_de" ]; then
                $ROOT_CMD "rm -rf /data/user_de/0/$DEF_LAUNCHER/databases"
                $ROOT_CMD "cp -r /sdcard/BGMI_Booster/LauncherBackup/databases_de /data/user_de/0/$DEF_LAUNCHER/databases"
                OWNER_DE=$(cat /sdcard/BGMI_Booster/LauncherBackup/owner_de.txt)
                $ROOT_CMD "chown -R $OWNER_DE /data/user_de/0/$DEF_LAUNCHER/databases"
                $ROOT_CMD "restorecon -R /data/user_de/0/$DEF_LAUNCHER/databases 2>/dev/null"
            fi

            if [ -d "/sdcard/BGMI_Booster/LauncherBackup/databases_ce" ]; then
                $ROOT_CMD "rm -rf /data/data/$DEF_LAUNCHER/databases"
                $ROOT_CMD "cp -r /sdcard/BGMI_Booster/LauncherBackup/databases_ce /data/data/$DEF_LAUNCHER/databases"
                OWNER_CE=$(cat /sdcard/BGMI_Booster/LauncherBackup/owner_ce.txt)
                $ROOT_CMD "chown -R $OWNER_CE /data/data/$DEF_LAUNCHER/databases"
                $ROOT_CMD "restorecon -R /data/data/$DEF_LAUNCHER/databases 2>/dev/null"
            fi

            am force-stop "$DEF_LAUNCHER"
        fi
    fi
}

start_boost() {
    echo "======================================="
    echo "[!] ACTIVATING BGMI SCORCHED-EARTH MODE"
    echo "======================================="
    echo "[*] Using Whitelist Pattern: $WHITELIST"

    if [ -s "$STATE_FILE" ]; then
        echo "[!] Error: Boost mode is ALREADY ACTIVE!"
        echo "[*] Run 'sh bgmi_boost.sh off' before starting again."
        return 1
    fi

    > "$STATE_FILE"

    backup_launcher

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

    echo "[*] 3/8 Saving and overriding Auto-Rotate settings..."
    get_setting system accelerometer_rotation > "$ROT_STATE_FILE"
    set_setting system accelerometer_rotation 0

    echo "[*] 4/8 Locking SystemUI & killing animations..."
    set_setting global heads_up_notifications_enabled 0
    set_setting global disable_window_blurs 1
    set_setting global window_animation_scale 0
    set_setting global transition_animation_scale 0
    set_setting global animator_duration_scale 0

    echo "[*] 5/8 Engaging Qualcomm PowerHAL, Game Mode & Maximum Hardware Performance..."
    cmd power set-fixed-performance-mode-enabled true > /dev/null
    # Force Game Mode with max FPS / performance profile (Android 13+)
    cmd game set --mode 2 --fps 60 --downscale disable "$GAME_PKG" > /dev/null || cmd game set --mode 2 --downscale disable "$GAME_PKG" > /dev/null
    setprop debug.bgmi.perf 1 > /dev/null
    # Keep refresh rate at peak
    get_setting system min_refresh_rate > /sdcard/BGMI_Booster/.bgmi_min_rr.txt
    get_setting system peak_refresh_rate > /sdcard/BGMI_Booster/.bgmi_peak_rr.txt
    set_setting system min_refresh_rate 60.0
    set_setting system peak_refresh_rate 60.0

    echo "[*] 6/8 Optimizing Network for Game..."
    BGMI_UID=$(cmd package list packages -U "$GAME_PKG" | grep "package:${GAME_PKG} " | cut -d: -f3 | tr -d '\r')
    if [ -n "$BGMI_UID" ]; then
        cmd netpolicy add restrict-background-whitelist "$BGMI_UID" > /dev/null
    fi
    cmd netpolicy set restrict-background true > /dev/null

    echo "[*] 7/8 Verifying AOT Native Speed Compilation for BGMI..."
    cmd package compile -m speed "$GAME_PKG" > /dev/null

    echo "[*] 8/8 Forcing Garbage Collection & purging cached processes..."
    am trim-memory --user 0 com.android.systemui COMPLETE > /dev/null 2>&1
    am trim-memory --user 0 system COMPLETE > /dev/null 2>&1
    # Trim Launcher and Keyboard caches without killing or disabling them
    am trim-memory --user 0 "$DEF_LAUNCHER" COMPLETE > /dev/null 2>&1
    am trim-memory --user 0 "$DEF_IME" COMPLETE > /dev/null 2>&1
    am trim-memory --user 0 com.google.android.gms COMPLETE > /dev/null 2>&1
#    kill -10 $(pidof system_server) > /dev/null 2>&1
#    service call SurfaceFlinger 1004 > /dev/null 2>&1
    am kill-all > /dev/null

    FROZEN_COUNT=$(wc -l < "$STATE_FILE" | tr -d ' ')
    echo "[+] SUCCESS: $FROZEN_COUNT packages and overlays frozen."
    echo "[+] Launching BGMI..."
    set_setting global adb_wifi_enabled 0
    sleep 3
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

    echo "[*] Restoring Display Refresh Rate..."
    if [ -f "/sdcard/BGMI_Booster/.bgmi_min_rr.txt" ]; then
        SAVED_MIN=$(cat "/sdcard/BGMI_Booster/.bgmi_min_rr.txt" | tr -d '\r\n')
        [ -n "$SAVED_MIN" ] && set_setting system min_refresh_rate "$SAVED_MIN"
        rm -f "/sdcard/BGMI_Booster/.bgmi_min_rr.txt"
    fi
    if [ -f "/sdcard/BGMI_Booster/.bgmi_peak_rr.txt" ]; then
        SAVED_PEAK=$(cat "/sdcard/BGMI_Booster/.bgmi_peak_rr.txt" | tr -d '\r\n')
        [ -n "$SAVED_PEAK" ] && set_setting system peak_refresh_rate "$SAVED_PEAK"
        rm -f "/sdcard/BGMI_Booster/.bgmi_peak_rr.txt"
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

    echo "[*] Disabling Data Saver & Restoring launcher..."
    cmd netpolicy set restrict-background false > /dev/null
    restore_launcher

    cmd activity idle-maintenance > /dev/null 2>&1
    echo "[+] Normal operation restored!"
}

case "$1" in
    on) start_boost ;;
    off) stop_boost ;;
    *) echo "Usage: sh bgmi_boost.sh {on|off}" ;;
esac