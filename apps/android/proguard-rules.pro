# App-level R8 rules for the release build (minify + obfuscate + shrink resources).
# Libraries (Room, WorkManager, kotlinx-serialization, Ktor, OkHttp, Coil, Firebase, Metro, ...) ship their
# own consumer rules; this file only holds what the app itself needs. Every rule says why it exists.

# Crash reports: keep line numbers, and hide the original file names behind "SourceFile". The Crashlytics
# Gradle plugin uploads mapping.txt, so traces are de-obfuscated server-side.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Exception class names are matched by simpleName in ImageLoadErrorStringId (e.g. ktor's
# ConnectTimeoutException / HttpRequestTimeoutException), and Crashlytics groups crashes by them.
# Names only: unused exceptions may still be shrunk.
-keepnames class * extends java.lang.Exception

# ViewModel simple names are sent to analytics as the `source` of SageEvent.NavigateBack, and used in
# log lines (VglsViewModel, VglsListViewModel, PartsListViewModel). Keep their values stable across releases.
-keepnames class * extends androidx.lifecycle.ViewModel

# Voyager derives Screen.key (state / per-screen ViewModelStore key) from the class name; obfuscated names
# would change that key from release to release.
-keepnames class * extends cafe.adriel.voyager.core.screen.Screen

# HomeModule subclasses report their class name (javaClass.name / simpleName) as the failed operation
# name and error text of the home screen's error rows, which reach analytics via logError.
-keepnames class * extends com.vgleadsheets.remaster.home.HomeModule

# VglsWorkerFactory matches OfflineDownloadWorker::class.java.name against the class name persisted in
# WorkManager's database by earlier (un-obfuscated) releases, so it must keep its exact name.
# (WorkManager's own consumer rule already keeps ListenableWorker subclasses; this is the explicit guarantee.)
-keepnames class com.vgleadsheets.offline.OfflineDownloadWorker

