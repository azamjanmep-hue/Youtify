# Youtify 🎧

A Spotify-style YouTube music player for Android that **keeps playing with the screen off**.

## Features
- 🔒 **Background & screen-off playback** — runs in a foreground media service with a wake lock
- 🎛️ Notification + lock-screen controls, Bluetooth headset buttons, pauses when headphones unplug
- 🔍 Search **Songs** (YouTube Music) or **Videos**
- 📻 **Autoplay radio** — after your song, similar songs keep coming (like Spotify)
- ❤️ Liked Songs, listening history, Play / Shuffle all
- 📋 Queue: play next, add to queue, reorder by tapping, remove
- 🔗 Share any video from the YouTube app → **Youtify** to play it, or paste a link into Search
- Audio-only streams → uses much less mobile data than video
- ⬇️ **Offline downloads**: download any song (or **Download all** liked songs, or turn on auto-download for liked songs) and play it with no internet. See **Your Library → Downloads**
- 🌙 **Sleep timer**: 5 min to 2 hours, or end of current song. Music fades out, stops, and the app closes
- 🤝 **Youtify × MEP Solutions** (v2.3): collaboration intro on launch, and an **About the Creator** page (ⓘ on Home)

## Get the APK (no Android Studio needed)
1. Create a new repository on GitHub (e.g. `Youtify`).
2. Upload **all files of this folder** (keep the `.github` folder — it holds the build script).
3. Open the **Actions** tab → the *Build APK* run starts automatically (~5–8 min).
4. Open the finished run → **Artifacts** → download `Youtify-apk` → unzip → install `Youtify.apk`.

To publish a proper download page: create a tag like `v2.0` (Releases → *Draft a new release* → new tag `v2.0`).
The workflow attaches `Youtify.apk` to that release.

## First-run tips
- Allow notifications when asked (needed for the player notification).
- Xiaomi / Infinix / Tecno / Oppo / Vivo phones kill background apps. In **Your Library** tap the 🔋 icon
  and set Youtify to **Don't optimize / No restrictions**. On Xiaomi also enable **Autostart**.

## If songs stop playing one day
YouTube changes things often. The fix is usually just updating the extractor version in
`app/build.gradle.kts`:
```
implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.26.5")
```
Check the latest version at https://github.com/TeamNewPipe/NewPipeExtractor/releases, change the number,
commit — GitHub builds a new APK.

## Tech
Kotlin · Jetpack Compose (Material 3) · Media3 ExoPlayer + MediaSessionService · NewPipeExtractor · Coil · OkHttp

## Notes
- For personal use. Playing YouTube without ads/in background is against YouTube's Terms of Service, so this
  app can't be published on Google Play — install it directly (sideload).
- NewPipeExtractor is GPL-3.0, so if you share this app's code or APK publicly, it must also be GPL-3.0.
