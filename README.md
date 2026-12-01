# VGLeadSheets for Android

The mobile companion to the website www.vgleadsheets.com. Offers a mobile-tailored experience for viewing sheet music from video games, designed specifically for jam sessions (both the app and the sheets).

## HD Remaster

VGLeadSheets has been remastered in glorious 4K! Well, not really, that's not a thing with apps. But version 2.0.0 introduces a brand new UI built with Jetpack Compose, support for large displays, a nearly-full rewrite of all features, and numerous performance improvements.

<img src="demo-screenshot.png" height="704" alt="Demo Screenshot">    ![Demo Video](https://github.com/user-attachments/assets/5baa9e1a-db63-49c7-ae79-61ec07120029)

## Building

VGLeadSheets should build and install just like any other Android app:

```./gradlew :app:installDebug```
or
```./gradlew :app:installRelease```

## Performance benchmarks

`scripts/benchmark/device-ui.sh` measures scrolling and `scripts/benchmark/device-startup.sh` measures cold and warm launch
on attached phones against the offline benchmark build.
See [docs/benchmark-app.md](docs/benchmark-app.md).
