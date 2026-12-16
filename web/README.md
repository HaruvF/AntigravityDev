# RPE 11 for iPhone

Open [RPE 11](https://haruvf.github.io/AntigravityDev/) in Safari. Tap Share, Add to Home Screen, enable Open as Web App if offered, then tap Add. Launch from the icon while online and check Settings for **Ready offline**. Use the installed app for all logging. Safari and Home Screen installations can have separate storage.

## Data and device features

- Workouts, routines, schedules, measurements and preferences live in IndexedDB. No account or automatic sync. Export JSON regularly from Settings and before deleting the app or clearing website data.
- Restore accepts web JSON and compatible Android database JSON exports. Back up first. Restore replaces local data after confirmation. Native-only settings and achievements can differ. The Android app cannot restore a web JSON file.
- In Apple Health, use your profile picture and Export All Health Data. Pick the ZIP or export.xml under Body. A local worker reads daily weight and steps. For overlapping sources the highest single-source daily step total is used, which can differ from Health. This is a manual one-way import. No HealthKit access or uploads.
- Rest timers store a deadline. The running app can play sound and request system alerts where supported. There is no push server. iOS can suspend execution when locked or backgrounded, so keep the app visible for timely alerts.
- This edition covers core training flows. Native background services, Android database files and some advanced native analytics and animation settings are outside this build.

## Android layout and Forge

Use the menu at the top left to switch between the eight Android sections. The web edition reuses the native artwork, audio, exercise library, presets and trophy thresholds. Choose Settings → Appearance → Forge for steel panels and copper edges. The local coach builds sessions from routines and training history using a smaller ruleset than Android. Calorie calculations use approximate exercise intensity. Android CSV files can be merged in History.

## Development

From this directory use Node 24 and npm ci. Run npm run dev for development. Run npm run build to generate the catalog, presets, anatomy paths and exercise media from the Android tree, bundle local fonts and generate the offline cache manifest. The cue snapshot in src/cues.json comes from Android v2.5.4. Refresh it when Android coaching text changes.

Run npm test and, after building, npx playwright install webkit chromium followed by npm run smoke. The browser test uses isolated browser profiles. Set PUBLIC_URL to the deployed URL with trailing slash to run it against Pages.

Publish only the contents of dist, including .nojekyll, to the root of gh-pages. The app uses relative paths and needs HTTPS or localhost. Existing installations pick up the new worker after all older app windows close and the app reopens.
