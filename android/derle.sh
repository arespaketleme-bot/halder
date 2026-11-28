#!/bin/bash
# APK derleme (Debian/Ubuntu paketleri: aapt dalvik-exchange zipalign apksigner android-sdk-platform-23)
set -e; cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar; O=build
rm -rf $O; mkdir -p $O/gen $O/cls $O/assets
cp ../public/cerceve.html ../public/logo-hal.js $O/assets/
aapt package -f -m -J $O/gen -M AndroidManifest.xml -S res -A $O/assets -I $JAR -F $O/ham.apk
javac --release 8 -nowarn -cp $JAR -d $O/cls $(find src $O/gen -name '*.java') 2>&1 | grep -v "^warning\|^Note" || true
dalvik-exchange --dex --output=$O/classes.dex $O/cls
(cd $O && aapt add ham.apk classes.dex >/dev/null)
zipalign -f 4 $O/ham.apk $O/hizali.apk
[ -f anahtar.jks ] || keytool -genkeypair -keystore anahtar.jks -storepass halkompleksi -keypass halkompleksi -alias hal \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Hal Kompleksi 33" >/dev/null 2>&1
apksigner sign --ks anahtar.jks --ks-pass pass:halkompleksi --out HalKompleksiPaylasim.apk $O/hizali.apk
apksigner verify -v HalKompleksiPaylasim.apk | head -4
ls -la HalKompleksiPaylasim.apk
