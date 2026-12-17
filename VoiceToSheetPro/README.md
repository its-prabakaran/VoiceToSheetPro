# VoiceToSheetPro

Android project name, launcher name, package namespace, application ID, GitHub workflow, and artifact names are all updated to **VoiceToSheetPro**.

## Build without Android Studio
1. Create a private GitHub repository `VoiceToSheetPro`.
2. Extract the ZIP. Upload the contents of the `VoiceToSheetPro` folder, including hidden `.github/workflows/android.yml`.
3. Open Actions > Build VoiceToSheetPro APK > Run workflow.
4. After a successful run download `VoiceToSheetPro-debug-apk`, unzip and install `app-debug.apk`.

## Google Sheets without an OAuth client
1. Create a Google Sheet > Extensions > Apps Script.
2. Paste `google-apps-script/Code.gs`.
3. Set script property `UPLOAD_KEY` to a random 32+ character secret.
4. Deploy > New deployment > Web app > Execute as Me > Access Anyone. Authorize your script once.
5. Paste the `/exec` URL and secret in the app; use **Send pending to Google Sheets**.

## Limitations
Development project; compilation and device operation not verified here. Sync is manual and one-way. Local changes after sync are appended, not updated remotely. Apps Script's public endpoint plus shared key is not suitable for confidential records. No automatic background sync or cloud delete. Voice recognition depends on installed device services and may require internet. Do not commit secrets to GitHub.
