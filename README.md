# Build
1. Put floor plan images in app/src/main/assets/plans/ (the file name is the caption, e.g. "2 rooms - 58 m2.png").
2. Upload this folder's contents (including .github) to a private GitHub repo. Actions > Build APK > download "apk".
# Central sheet
1. New Google Sheet > Extensions > Apps Script > paste Code.gs, change KEY.
2. Deploy > Web app: execute as Me, access Anyone.
3. In the app (Export screen) enter the /exec URL and KEY.
Note: each GitHub build is signed with a new debug key. Set up a permanent signing key before rollout:
uninstalling to update erases unsynced records.
