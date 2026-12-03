# APK Forge

Turn a static website into an installable Android APK — built automatically by GitHub Actions, downloadable straight from the Releases page.

- `web/` — your site. Drop in `index.html`, CSS, JS, images. This is the only folder you normally touch.
- `android/` — a minimal Gradle project with one `WebView` activity that loads `web/index.html` from the APK's assets.
- `.github/workflows/build.yml` — builds the APK on every push and attaches it to a release when you push a `v*` tag.

No Android Studio or Android SDK needed for the CI route; GitHub's runners have everything.

---

## 1. Build it

### Automatically (GitHub Actions)

Push to `main`, then open the **Actions** tab → the newest **Build APK** run → download the `apk-*` artifact. Or install the [GitHub CLI](https://cli.github.com) and run:

```bash
gh run list --limit 1
gh run watch
gh run download --name "apk-<version>-<run number>"
```

Every build is a **debug APK** and installs with zero setup.

### Locally (optional)

```bash
cd android
./gradlew assembleDebug
# -> app/build/outputs/apk/debug/app-debug.apk
```

Requires JDK 17 and the Android SDK (`ANDROID_HOME`). Gradle downloads itself through the wrapper.

---

## 2. Install on the phone

1. Copy the `.apk` to the phone (or download it from the release page directly on the phone).
2. Tap it. Android will ask to allow installs from that app — accept.
3. If it says **"App not installed"**, an older build signed with a different key is already installed. Uninstall it first, or set up proper signing (below) so upgrades keep working.

---

## 3. Make it yours

**App name** — `android/app/src/main/res/values/strings.xml` (`app_name`).

**Package id** — appears in three places; keep them identical:

| File | Line |
|---|---|
| `android/app/build.gradle.kts` | `namespace` and `applicationId` |
| `android/app/src/main/java/<package path>/MainActivity.java` | `package ...;` |
| folder path | `android/app/src/main/java/<package path>/` |

Pick something reverse-domain shaped, e.g. `com.yourname.yourapp`. Package segments may contain letters, digits and underscores, but **not hyphens**.

**Colours / icon** — `values/colors.xml`, `drawable/ic_launcher_*.xml`. The icon is pure vector, so there are no PNGs to hunt down.

**Start page** — `MainActivity.START_URL`. Defaults to `file:///android_asset/index.html`, i.e. the bundled site. Point it at an `https://` URL if you'd rather wrap a live site.

---

## 4. Signed releases (recommended)

Debug APKs are signed with a throwaway key that changes on every CI run. That means each new build is a *different app* to Android and can't upgrade the previous one. Fix it once with your own key.

```bash
keytool -genkeypair -v \
  -keystore release.jks -alias release \
  -keyalg RSA -keysize 2048 -validity 10000
```

Then add four repository secrets (**Settings → Secrets and variables → Actions**):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 release.jks` (on Termux: `base64 -w0 release.jks`) |
| `KEYSTORE_PASSWORD` | the keystore password |
| `KEY_ALIAS` | `release` |
| `KEY_PASSWORD` | the key password |

Back up `release.jks` somewhere safe. If you lose it, you can never update an app that was published with it.

Once the secrets exist, the workflow also builds a signed release APK and ships both. Locally, copy `key.properties.example` to `android/key.properties` and fill it in.

---

## 5. Versioning

| Trigger | versionName | versionCode |
|---|---|---|
| Push to `main` | `1.0.<run number>` | run number |
| Tag `v2.1.0` | `2.1.0` | run number |

Tag a release:

```bash
git tag v1.0.0
git push origin v1.0.0
```

That triggers a run which uploads the APK to a GitHub Release automatically.

---

## 6. How the WebView behaves

- JavaScript, DOM storage and `file://` access are enabled, so single-page apps work offline.
- Links to other sites open in the phone's real browser; in-app navigation stays in the app.
- Hardware back button walks the web history first.
- HTTP (cleartext) traffic is blocked. Add a network security config if you need it.
- No AndroidX dependency, so the app stays small and the build stays fast.

### Limitations of a WebView wrapper

- Service workers do **not** work from `file://` assets, so a PWA that relies on one won't be offline-capable — bundle the assets instead.
- No native APIs (camera, Bluetooth, filesystem) unless you add Java code or switch to Capacitor.
- The app is not Play-Store ready as-is: you'd need a `.aab` and Play's signing setup.

---

## 7. Repo layout

```
.github/workflows/build.yml   CI: build + upload + release
web/                          the site that gets bundled
android/
  settings.gradle.kts
  build.gradle.kts
  gradle.properties
  gradlew, gradlew.bat, gradle/wrapper/
  app/build.gradle.kts        version, package, signing, asset copy
  app/src/main/
    AndroidManifest.xml
    java/.../MainActivity.java
    res/                      strings, colours, theme, icons
key.properties.example        template for local signing
```

`web/` is copied into `android/app/src/main/assets/` on every build (and stale files are removed), so never edit the assets folder directly.

---

MIT licensed. See `LICENSE`.
