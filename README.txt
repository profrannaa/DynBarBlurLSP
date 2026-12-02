Dynamic Bar Blur (LSPosed) - XOS 17

CARA BUILD
A) GitHub: upload folder ini ke repo baru, buka tab Actions > build > Run workflow,
   unduh artifact DynBarBlur-apk.
B) Android Studio: Open folder ini, Build > Build APK.

PASANG
1. Install APK, aktifkan di LSPosed, scope: System UI (com.android.systemui).
2. Restart SystemUI / reboot.
3. Picu pill (stopwatch/timer/musik), lalu lihat log LSPosed (filter: DynBarBlur).
   Kirim log "attach:" ke Claude kalau blur belum muncul.
