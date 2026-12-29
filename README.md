# MultiBlox 2

**Status: see "Testing". The Android app has not been built or run.**

## Redfinger
No official API or link for a third-party app to open a chosen device was found. MultiBlox opens the Redfinger app (`com.redfinger.global`) and tells you which device to pick. It cannot verify status, expiry, or which account is signed in.

Setup: install MultiBlox and Redfinger on your own phone. For each cloud device, add an instance using the name Redfinger shows. Inside the device, install Roblox and sign in yourself.

## Features
Instances with name, device, username, picture, group, notes, favorite, last opened; search, sorting, duplicate checks, delete confirmation, JSON import/export. No passwords, cookies or tokens are stored.

## Build
- No PC: push this folder to a GitHub repository; the "build" action runs the tests and attaches a debug APK.
- Android Studio: open, sync, Build > Build APK(s).
- Release APK needs your own signing key.

## Testing
Unit tests cover usernames, duplicates and ordering. Not tested: compilation, UI, storage, import/export, network, launching, Android 10 to 14+, Redfinger, memory and CPU.

## Fixed or changed from version 1
Profile "slots" replaced by Redfinger instances; picture decoding moved off the main thread; rate-limit message; pictures are not downloaded twice. Version 1 data is read.

## Fixed in 1.1
Possible crash from repeated IDs in a data file; dialogs closing on rotation; unreadable status bar icons in light mode; import/export on the main thread; half-downloaded pictures being kept; a possible crash while backing up damaged data. Added light theme, empty states, lookup progress and an icon.

## Limitations and risks
The auto clicker (1.2) is untested. No separate section tabs, custom folders beyond groups, or custom profile images. Redfinger or Roblox may change package names (MainActivity.kt) or endpoints (Data.kt). Export files are not encrypted.
