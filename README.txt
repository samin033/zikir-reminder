ZIKIR REMINDER FOR ANDROID - BUILD THE APK WITH GITHUB (no Android Studio needed)

1. Create a free account at github.com and make a NEW repository (any name, private is fine).
2. On the repository page click "Add file" > "Upload files" and drag in EVERYTHING in this folder
   EXCEPT the hidden ".github" folder (app, build.gradle.kts, settings.gradle.kts, gradle.properties).
3. Click "Add file" > "Create new file". In the name box type:   .github/workflows/build.yml
   Open the file .github/workflows/build.yml from this ZIP, copy all its text, paste it in, click "Commit changes".
4. Open the "Actions" tab. Wait 3-5 minutes for "Build APK" to show a green tick.
   (If it does not start: Actions > Build APK > "Run workflow".)
5. Click the finished run. At the bottom, under "Artifacts", download "ZikirReminder-apk" and unzip it.
6. Copy app-debug.apk to your phone, tap it, allow "Install unknown apps", install.

If the build shows a red cross: open the run, copy the error text and send it to me.

FIRST RUN ON THE PHONE
 - Open the app. Allow notifications.
 - Tap "Allow popup on unlock" and switch on "Display over other apps".
 - Phone Settings > Apps > Zikir Reminder > Battery > Unrestricted.
 - Everything else (popup time, repeat gap, zikir list, items, Friday count, parts) is edited inside the app.
