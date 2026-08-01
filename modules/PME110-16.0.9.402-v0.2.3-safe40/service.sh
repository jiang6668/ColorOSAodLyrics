#!/system/bin/sh
MODDIR=${0%/*}
PATCH_APK="$MODDIR/files/SystemUI.apk"
TARGET_APK="/system_ext/priv-app/SystemUI/SystemUI.apk"
EMPTY_OAT="$MODDIR/files/empty_oat"
LOG="$MODDIR/service.log"
log_line() { echo "$(date '+%F %T') $*" >> "$LOG"; }
i=0
while [ "$(getprop sys.boot_completed)" != "1" ] && [ "$i" -lt 180 ]; do sleep 2; i=$((i + 1)); done
[ "$(getprop sys.boot_completed)" = "1" ] || { log_line "abort: boot_completed timeout"; exit 1; }
sleep 40
[ -f "$PATCH_APK" ] || { log_line "missing patch apk"; exit 1; }
mkdir -p "$EMPTY_OAT"
mount -o bind "$PATCH_APK" "$TARGET_APK" 2>>"$LOG" || { log_line "apk bind failed"; exit 1; }
log_line "apk bind ok"
mount -o bind "$EMPTY_OAT" /system_ext/priv-app/SystemUI/oat 2>>"$LOG" || log_line "oat bind failed"
sleep 2
killall com.android.systemui 2>>"$LOG"
log_line "requested SystemUI restart"
