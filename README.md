# DeX Bar

Bar taskbar ala Samsung DeX yang digambar DI DALAM display DeX (via scrcpy --new-display).
Build: GitHub Actions (`bash build.sh` = javac + d8 + aapt2 + apksigner, tanpa Gradle).
Install: adb install -r out/dexbar.apk; adb shell am start-foreground-service -n com.qiiin.dexbar/.BarService
