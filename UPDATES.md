# One-time setup for automatic updates

1. Create a PUBLIC GitHub repository and upload this whole folder (keep the .github folder).
2. Open app/src/main/java/com/bhuvan/vtuhelper/Updater.java and set
   (already set to Bhuvan-A-R/vtu-internyet-helper)
3. Create a signing key once (keep the file safe, never upload it):
   keytool -genkeypair -v -keystore release.jks -alias vtu -keyalg RSA -keysize 2048 -validity 10000
   (Android Studio users: Build > Generate Signed App Bundle or APK > APK > Create new... does the same.)
4. Turn the key into text:
   Windows PowerShell:  [Convert]::ToBase64String([IO.File]::ReadAllBytes("release.jks")) | Set-Clipboard
   Mac / Linux:         base64 -w0 release.jks
5. GitHub repo > Settings > Secrets and variables > Actions > New repository secret. Add four:
   KEYSTORE_B64       (the text from step 4)
   KEYSTORE_PASSWORD  (keystore password)
   KEY_ALIAS          (vtu)
   KEY_PASSWORD       (key password)

# Every release
GitHub repo > Actions > Release APK > Run workflow > type the new version (1.6.0) and a short note.
After about 5 minutes the release appears with vtu-internyet-helper.apk and version.json.
Phones that already have the app show "Update available" when it is opened.

# First install on the phone
Download vtu-internyet-helper.apk from the repo's Releases page and install it.
If you have a build installed from Android Studio, uninstall it first (different signing key).
