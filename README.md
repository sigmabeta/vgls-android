# VGLeadSheets for Android

The mobile and desktop companion to [vgleadsheets.com](https://www.vgleadsheets.com): sheet music
for video game songs, laid out for reading at a jam session.

- **Find songs** by game, composer, tag or difficulty, or search the whole catalog. Home suggests
  songs based on what you have read before; that history stays on your device.
- **Pick your part.** Sheets come in C, Bb, Eb, F, G, Alto, Bass and Vocals parts, and the app
  remembers your choice.
- **Read comfortably.** Sheets render as sharp PDFs that stay crisp when you zoom, pages turn with
  on-screen buttons or a page-turn pedal, and the screen can stay on while you play.
- **Play offline.** Mark a song, game or composer as available offline and the app downloads every
  sheet for it, then checks for new revisions once a week while charging on Wi-Fi.
- **Make it yours** with favorites, light or dark mode and three visual themes for sheets.
- Works on phones, tablets, foldables and as a desktop app.

<img src="demo-screenshot.png" height="704" alt="Demo Screenshot">    ![Demo Video](https://github.com/user-attachments/assets/5baa9e1a-db63-49c7-ae79-61ec07120029)

## Building

You need JDK 17 or newer and the Android SDK, with `sdk.dir` set in `local.properties`.

```sh
git clone --recurse-submodules https://github.com/sigmabeta/vgls-android.git
cd vgls-android

./gradlew :apps:android:installDebug   # install on a connected Android device
./gradlew :apps:jvm:run                # run the desktop app
```

If you cloned without `--recurse-submodules`, run `git submodule update --init --recursive` first.
Builds without a `google-services.json` leave out Firebase and work without one.

## Documentation

| Document | Covers |
|----------|--------|
| [Website](https://sigmabeta.github.io/vgls-android/) | The app's landing page, built from `docs/` with MkDocs (`mkdocs serve` to preview) |
| [Benchmarks](docs/benchmark-app.md) | Device scroll and startup benchmarks and the offline benchmark build |
| [Benchmark module](benchmark/README.md) | The on-device benchmark module and its Scenarios |
| [Decisions](docs/adr/) | Architecture decision records |
| [Glossary](GLOSSARY.md) | The terms the code and docs use |
| [Privacy policy](PRIVACY.md) | What the app collects and keeps |
