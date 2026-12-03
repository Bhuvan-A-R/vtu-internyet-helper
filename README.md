# VTU Internyet Helper (Android)

Phone version of the Chrome extension v1.5.1. It opens vtu.internyet.in inside the app,
runs the same content script (auto sign-in + export all stipend internships to Excel),
and saves the .xlsx to your Downloads folder.

## Get the APK (no Android Studio needed)
1. Create a free GitHub account and a new **private** repository.
2. Upload everything in this folder (keep the .github folder).
3. Open the repo > Actions > "Build APK" > Run workflow (it also runs on every push).
4. When it finishes (about 5 minutes), open the run and download the artifact `vtu-internyet-helper-apk`.
5. Unzip it, copy `app-debug.apk` to your phone and install it (allow "install unknown apps").

## Use it
- Header and footer are always visible (Back / Home / Reload / Helper in the footer, gear icon in the header for Settings).
- Settings page: saved login, auto sign-in on/off and countdown, start page, Excel file name prefix, clear login, sign out. These apply to the website.
- Open the app and sign in. Tap the orange **Helper** button for the same panel as the extension.
- Save email + password once for auto sign-in.
- "Export ALL to Excel" opens the Stipend list, scrolls to the end, and saves the file to Downloads.

Needs Android 10 or newer.
