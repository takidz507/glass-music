# Glass Music

Free Android music player with a liquid glass design.

- Search Deezer, iTunes and YouTube Music in one merged list — full tracks, no account, no setup
- Free full tracks from Audius and Jamendo, with in-app download
- Your own music library: songs, artists, albums, folders, playlists, liked, recently played
- Downloads live in their own **Downloads** album, separate from your phone's songs
- Synced lyrics (LRCLIB), equalizer, queue, tag editor, M3U export
- In-app updates: the app checks GitHub Releases and lets you download + install new versions from Settings → Updates

## Download

Grab the latest APK from the [Releases page](../../releases/latest) — install it directly on your phone, no Play Store needed.

## Build from source

```sh
./gradlew assembleDebug
```

Requires JDK 21 and the Android SDK (compileSdk 36). The APK lands in `app/build/outputs/apk/debug/`.

## Screenshots

| Library | Now Playing | Search |
|---|---|---|
| ![Library](screenshots/library.jpg) | ![Now Playing](screenshots/now-playing.jpg) | ![Search](screenshots/search.jpg) |
| Songs, artists, albums, folders — plus the Downloads card and the mini-player with its close button | Back button, artwork, seek bar and full transport controls on one screen | Merged Deezer + iTunes + YouTube search, and free full tracks (Audius / Jamendo) with download |
