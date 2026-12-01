# Releasing to Google Play

1. Create the upload key once (you type the password; keep the file and the password safe and out of git):

   keytool -genkeypair -v -keystore upload-key.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000

   Run it in `android/`. Then create `android/keystore.properties`:

   storeFile=upload-key.jks
   storePassword=…
   keyAlias=upload
   keyPassword=…

   Both files are ignored by git. Back them up: losing the upload key means asking Google to reset it.

2. Build the signed bundle (JAVA_HOME from Android Studio):

   export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
   ./gradlew bundleRelease

   Output: `app/build/outputs/bundle/release/app-release.aab`. Raise `versionCode` for every upload.

3. In Play Console, opt in to Play App Signing (default) and upload the `.aab`.
