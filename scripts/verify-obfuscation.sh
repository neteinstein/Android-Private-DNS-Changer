#!/usr/bin/env bash
#
# Asserts that the `release` build really is obfuscated, and that what must survive R8 did.
# Run after `./gradlew assembleRelease`; used by the "Minified Release" job in
# .github/workflows/pr.yml and by .github/workflows/release.yml.
#
# Why: isMinifyEnabled/isShrinkResources (app/build.gradle.kts) and the rules in
# app/proguard-rules.pro can regress silently (a stray blanket -keep, minification switched off)
# and the build still succeeds. Only the mapping file shows what R8 actually did.
set -euo pipefail

readonly APP_PACKAGE_PREFIX="org.neteinstein.privatednschanger."

# Classes the system instantiates by the name written in the manifest. AGP keeps them; if one is
# renamed the app crashes on launch, when the tile is bound or when the widget updates.
readonly KEPT_CLASSES=(
    "org.neteinstein.privatednschanger.PrivateDnsApp"
    "org.neteinstein.privatednschanger.MainActivity"
    "org.neteinstein.privatednschanger.tile.PrivateDnsTileService"
    "org.neteinstein.privatednschanger.widget.PrivateDnsWidgetReceiver"
    "org.neteinstein.privatednschanger.shortcuts.ShortcutActivity"
    "org.neteinstein.privatednschanger.automation.AutomationReceiver"
    "org.neteinstein.privatednschanger.rules.NetworkRulesReceiver"
    "org.neteinstein.privatednschanger.data.NotificationActionReceiver"
)

# Classes whose no-arg constructor is called reflectively:
# - ToggleDnsAction, UseHostAction: Glance stores the ActionCallback's class name in the widget's PendingIntent
#   and instantiates it by name when the widget is tapped. Without it, tapping does nothing.
# - WorkDatabase_Impl: WorkManager (pulled in by Glance) opens its Room database at startup through
#   its constructor; without it every launch crashes. app/proguard-rules.pro keeps it.
readonly REFLECTIVE_CONSTRUCTORS=(
    "org.neteinstein.privatednschanger.widget.ToggleDnsAction"
    "org.neteinstein.privatednschanger.widget.UseHostAction"
    "androidx.work.impl.WorkDatabase_Impl"
)

failures=0

fail() {
    echo "::error::$1"
    failures=$((failures + 1))
}

# A class line in mapping.txt is unindented: "<original> -> <obfuscated>:". Members are indented,
# so anchoring on the package prefix at the start of the line matches classes only.
count_renamed_classes() {
    awk -F' -> ' -v prefix="$1" '
        index($0, prefix) == 1 && NF == 2 {
            obfuscated = $2
            sub(/:$/, "", obfuscated)
            if (obfuscated != $1) renamed++
        }
        END { print renamed + 0 }
    ' "$2"
}

verify_mapping() {
    local mapping="$1"
    local variant
    variant="$(basename "$(dirname "$mapping")")"

    local renamed
    renamed="$(count_renamed_classes "$APP_PACKAGE_PREFIX" "$mapping")"
    if [ "$renamed" -eq 0 ]; then
        fail "$variant: no ${APP_PACKAGE_PREFIX}* class was renamed - the release build is not obfuscated. Check isMinifyEnabled in app/build.gradle.kts and for an over-broad -keep in app/proguard-rules.pro."
    else
        echo "  $variant: $renamed obfuscated app classes"
    fi

    local kept
    for kept in "${KEPT_CLASSES[@]}"; do
        if grep -qxF "$kept -> $kept:" "$mapping"; then
            echo "  $variant: kept $kept"
        else
            fail "$variant: $kept was renamed or removed - the system cannot instantiate it from the manifest."
        fi
    done

    # The class must keep its name and, within its block of indented member lines, its "<init>()".
    local reflective
    for reflective in "${REFLECTIVE_CONSTRUCTORS[@]}"; do
        if awk -v cls="$reflective -> $reflective:" '
            $0 == cls { inside = 1; next }
            inside && /^[^ #]/ { exit }
            inside && /[ :]void <init>\(\)[: ]/ { found = 1; exit }
            END { exit !found }
        ' "$mapping"; then
            echo "  $variant: kept $reflective.<init>()"
        else
            fail "$variant: $reflective or its no-arg constructor was renamed or removed - it is instantiated by name at runtime. Check app/proguard-rules.pro."
        fi
    done
}

mappings=()
while IFS= read -r line; do
    mappings+=("$line")
done < <(find app/build/outputs/mapping -mindepth 2 -maxdepth 2 -name mapping.txt -path '*elease/*' | sort)

if [ ${#mappings[@]} -eq 0 ]; then
    echo "::error::No release mapping.txt found under app/build/outputs/mapping/. Run './gradlew assembleRelease' first; if it did run, R8 produced no mapping, which means the build is not being minified."
    exit 1
fi

for mapping in "${mappings[@]}"; do
    verify_mapping "$mapping"
done

if [ "$failures" -ne 0 ]; then
    echo "::error::Obfuscation verification failed with $failures problem(s)."
    exit 1
fi

echo "Obfuscation verified across ${#mappings[@]} release variant(s)."
