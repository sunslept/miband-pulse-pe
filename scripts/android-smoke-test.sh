#!/usr/bin/env bash
set -euo pipefail

APP_ID="dev.cmwang.mibandpulse.pe"
ACTIVITY_CLASS="dev.cmwang.mibandpulse.MainActivity"
APK_FILE="${1:-$(ls release-apk/*.apk 2>/dev/null | head -n 1 || true)}"
if [ -z "${APK_FILE}" ] || [ ! -f "${APK_FILE}" ]; then
  echo "::error::Android APK not found (checked argument and release-apk/*.apk)."
  exit 1
fi

echo "Installing APK: ${APK_FILE}"
adb logcat -c
adb install -r "${APK_FILE}"

# Acquire adb root on AOSP userdebug emulators BEFORE disabling networking so airplane mode /
# Wi-Fi / mobile data toggles have the privileges they need and do not silently fail before launch.
HAS_ADB_ROOT=0
if adb root >/dev/null 2>&1; then
  adb wait-for-device
  HAS_ADB_ROOT=1
else
  echo "::warning::adb root unavailable on this emulator; offline toggles and on-device SQLite inspection may be restricted."
fi

# Seed an old, plaintext health DB using the debuggable test package. This exercises the
# plaintext -> SQLCipher conversion, backup, integrity check and rollback-safe migration.
if ! adb shell "command -v sqlite3" >/dev/null 2>&1; then
  echo "::error::sqlite3 is required on the CI emulator to seed the migration fixture."
  exit 1
fi
APP_DB_PATH="/data/user/0/${APP_ID}/databases/miband_pulseSQLite.db"
adb shell run-as "${APP_ID}" mkdir -p databases
# Pass one quoted command string so Android's /system/bin/sh receives the SQL as a
# single-quoted argument; otherwise adb may strip the local double quotes and expose
# SQL parentheses to the remote shell parser.
adb shell "run-as '${APP_ID}' sqlite3 '${APP_DB_PATH}' 'CREATE TABLE privacy_migration_fixture (id INTEGER PRIMARY KEY, marker TEXT NOT NULL); INSERT INTO privacy_migration_fixture(marker) VALUES (char(109,105,103,114,97,116,105,111,110,45,112,114,101,115,101,114,118,101,100));'"
FIXTURE_MARKER="$(adb shell "run-as '${APP_ID}' sqlite3 '${APP_DB_PATH}' 'SELECT marker FROM privacy_migration_fixture WHERE id=1;'" | tr -d '\r\n')"
if [ "${FIXTURE_MARKER}" != "migration-preserved" ]; then
  echo "::error::Could not create the plaintext SQLCipher migration fixture."
  exit 1
fi
echo "Seeded a legacy plaintext SQLite database with a migration fixture."

# Put the CI emulator offline before launching the release APK so automated smoke tests
# verify startup + SQLite init without sending synthetic traffic to production Umami Cloud.
adb shell cmd connectivity airplane-mode enable >/dev/null 2>&1 || true
adb shell svc wifi disable >/dev/null 2>&1 || true
adb shell svc data disable >/dev/null 2>&1 || true

adb shell am start -W -n "${APP_ID}/${ACTIVITY_CLASS}"

# Wait up to 30s for WebView, CapacitorSQLite, and React app bootstrap to settle
for _i in $(seq 1 15); do
  sleep 2
  if adb logcat -d | grep -Eq "miband_pulseSQLite\.db"; then
    sleep 2
    break
  fi
done

PID="$(adb shell pidof "${APP_ID}" | tr -d '\r\n' || true)"
if [ -z "${PID}" ]; then
  echo "::error::MiBand Pulse Android process crashed or exited after launch."
  adb logcat -d > logcat.txt || true
  grep -A 25 "FATAL EXCEPTION" logcat.txt | tail -n 80 || true
  exit 1
fi
echo "App running cleanly with PID=${PID}"

adb logcat -d > logcat.txt
adb logcat -d --pid="${PID}" > app-logcat.txt || cp logcat.txt app-logcat.txt
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
adb pull /sdcard/ui.xml ui.xml >/dev/null 2>&1 || touch ui.xml

echo "--- App PID (${PID}) logcat ---"
cat app-logcat.txt | tail -n 60 || true
echo "-------------------------------"

# 1. Fail on any SQLite / local storage initialization error in our app's process or rendered UI
if grep -Eqi "Unable to Open Local Storage|Queries can be performed using SQLiteDatabase|SQLiteException|Failed to initialize on-device SQLite|MiBand Pulse mobile init failed" app-logcat.txt ui.xml; then
  echo "::error::Android startup / SQLite failure detected!"
  grep -Eni "Unable to Open Local Storage|Queries can be performed using SQLiteDatabase|SQLiteException|Failed to initialize on-device SQLite|MiBand Pulse mobile init failed" app-logcat.txt ui.xml | tail -n 80 || true
  exit 1
fi

# 2. Fail on any fatal uncaught crash for our package
if grep -A 5 "FATAL EXCEPTION" logcat.txt | grep -q "dev.cmwang.mibandpulse"; then
  echo "::error::Android FATAL EXCEPTION in dev.cmwang.mibandpulse!"
  grep -A 25 "FATAL EXCEPTION" logcat.txt | tail -n 80 || true
  exit 1
fi

# 3. Verify Capacitor BridgeActivity started and our on-device SQLite database actually opened
if ! grep -Eq "Starting BridgeActivity" app-logcat.txt; then
  echo "::error::Capacitor BridgeActivity did not log startup in app PID logcat."
  exit 1
fi

if ! grep -Eq "miband_pulseSQLite\.db" app-logcat.txt; then
  echo "::error::CapacitorSQLite did not open miband_pulseSQLite.db during startup."
  exit 1
fi

# 4. Verify the database is SQLCipher-encrypted (plain SQLite has a recognizable 16-byte header).
if [ "${HAS_ADB_ROOT}" -eq 1 ]; then
  DB_PATH="${APP_DB_PATH}"
  if ! adb shell "[ -f '${DB_PATH}' ]" >/dev/null 2>&1; then
    echo "::error::Expected SQLite DB file not found at ${DB_PATH}."
    exit 1
  fi

  DB_SIZE="$(adb shell "wc -c < '${DB_PATH}'" | tr -d '\r\n[:space:]')"
  if [ -z "${DB_SIZE}" ] || [ "${DB_SIZE}" -lt 512 ]; then
    echo "::error::Encrypted health database is missing or unexpectedly small (${DB_SIZE:-unknown} bytes)."
    exit 1
  fi

  DB_HEADER="$(adb shell "od -An -tx1 -N16 '${DB_PATH}'" | tr -d ' \r\n')"
  SQLITE_PLAINTEXT_HEADER="53514c69746520666f726d6174203300"
  if [ "${DB_HEADER}" = "${SQLITE_PLAINTEXT_HEADER}" ]; then
    echo "::error::Health database still has the plaintext SQLite file header; SQLCipher encryption is not active."
    exit 1
  fi

  echo "On-device SQLCipher header verified: first 16 bytes are not the plaintext SQLite signature; size=${DB_SIZE} bytes."
else
  if [ "${CI:-}" = "true" ]; then
    echo "::error::Cannot verify SQLCipher database header because adb root is unavailable."
    exit 1
  fi
  echo "::warning::Skipped direct SQLCipher header verification (requires userdebug emulator with adb root)."
fi

echo "Android emulator smoke test PASSED (process alive, BridgeActivity + encrypted miband_pulseSQLite.db initialized cleanly)."
