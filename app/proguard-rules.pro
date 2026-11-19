# R8 configuration for the minified, obfuscated `release` build (app/build.gradle.kts pairs this
# file with AGP's proguard-android-optimize.txt).
#
# Rule of thumb: only keep what is reached *by name at runtime*. Everything called through normal
# Kotlin code (managers, view models, Compose UI, Glance content) is renamed consistently at the
# definition and the call site, so keeping it only makes the APK bigger.
#
# Needs no rule here:
# - Manifest components (PrivateDnsApp, MainActivity, the tile service, the widget receiver):
#   AGP generates keep rules from the merged manifest.
# - Hilt / Dagger: generated code is referenced directly, and Hilt ships its own consumer rules.
# - DataStore, WorkManager, coroutines: their consumer rules ship with the libraries.

# ── Crash readability ────────────────────────────────────────────────────────
# Keep line numbers but hide the original file names; traces are decoded with the release's
# mapping.txt (attached to every GitHub Release by .github/workflows/release.yml).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ── Obfuscation strength / size ──────────────────────────────────────────────
-repackageclasses ''
-allowaccessmodification

# ── Room (WorkManager's database) ────────────────────────────────────────────
# Glance brings in WorkManager, whose initializer opens WorkDatabase at startup. Room finds the
# generated WorkDatabase_Impl by name and calls its no-arg constructor reflectively; in R8 full mode
# Room's own consumer rule keeps the class but not that constructor, which crashes on launch.
# scripts/verify-obfuscation.sh checks the constructor survives.
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}

# ── Glance action callbacks ──────────────────────────────────────────────────
# actionRunCallback<ToggleDnsAction>() stores the class name in the widget's PendingIntent, and Glance
# instantiates it with getDeclaredConstructor().newInstance() when the widget is tapped. Glance's
# consumer rule keeps the class name but, in R8 full mode, not the no-arg constructor, so tapping the
# widget silently did nothing in release builds. scripts/verify-obfuscation.sh checks it survives.
-keepclassmembers class * implements androidx.glance.appwidget.action.ActionCallback {
    <init>();
}

# ── Shizuku ──────────────────────────────────────────────────────────────────
# ShizukuGranter calls the private Shizuku.newProcess(String[], String[], String) reflectively to run
# `pm grant`. Keep the method (and its name) so that lookup works in release builds.
-keepclassmembers class rikka.shizuku.Shizuku {
    private static rikka.shizuku.ShizukuRemoteProcess newProcess(java.lang.String[], java.lang.String[], java.lang.String);
}
