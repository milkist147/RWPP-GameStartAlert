# RWPP Game Start Alert 1.2.4

Target runtime: **RWML 1.0.5 + RWPP 2.3.1 or newer + Java 17**.

This release registers its settings section in **Settings → Client (`rwpp-client`)** through the public RWPP `SettingsSections` API.

## 1.2.4 fix

Fixed the custom OGG path field rejecting all typed text. The extension previously passed `0` as the `lengthLimitCount` argument to RWPP's public `AeroSettingTextField` overload. A zero-character limit rejects every non-empty input. This release passes `Integer.MAX_VALUE` instead, removing any practical path-length restriction. The explicit `enabled = true` setting and Compose-observable draft state are unchanged.

This is a one-argument fix in the extension. It does not modify or replace RWPP or RWML and uses no Mixin, ASM, ClassFilePatch, reflection, or SettingsScreen patch.

See [README.zh-CN.md](README.zh-CN.md) for the complete Chinese documentation, installation and configuration details.

## Build

Requires JDK 17 or newer. Supply the RWML 1.0.5 mapped game-lib JAR and RWPP 2.3.1 unified extension JAR as arguments to `build.bat` or `build.sh`. The output is `dist/RWPP-GameStartAlert-1.2.4.jar`. Host dependencies are compile-only and are not bundled in the extension JAR.
