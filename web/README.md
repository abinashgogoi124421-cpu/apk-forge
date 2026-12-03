# web/

This folder is the app's actual content.

Everything here is copied into the APK's `assets/` directory at build time and
loaded by `MainActivity` as `file:///android_asset/index.html`.

- Put your `index.html` here (replace the demo page).
- Relative paths work: `./app.js`, `./style.css`, `./img/logo.png`.
- No build step is required — plain HTML/CSS/JS is fine.
- Avoid absolute paths like `/style.css`; they don't resolve from the asset root.

To use a different entry file, change `START_URL` in
`android/app/src/main/java/.../MainActivity.java`.
