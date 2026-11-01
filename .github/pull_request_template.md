## Summary

<!-- What does this change do, and why? One or two sentences. -->

## Changes

<!-- Bullet list of the notable changes, grouped by area (data, ui, tile, widget, CI, docs). -->

-

## Test plan

<!-- What you ran and what it showed. Then, explicitly, what you could NOT run and why
     (e.g. "no emulator in the agent container: widget and tile not checked on a device"). -->

- [ ] `./gradlew ktlintCheck :app:lintDebug`
- [ ] `./gradlew :app:testDebugUnitTest :app:verifyRoborazziDebug`
- [ ] `./gradlew assembleDebug`
- [ ] Release-affecting changes: `./gradlew assembleRelease && ./scripts/verify-obfuscation.sh`
- [ ] UI changes: screenshots re-recorded (`./gradlew :app:recordRoborazziDebug`), checked in light **and** dark theme
- [ ] No secrets or keys committed

**Not run, and why:**

## Risk

<!-- What could break (settings writes, permission, widget, tile)? How would we notice and roll back? -->
