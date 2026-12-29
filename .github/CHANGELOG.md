# Changelog

## 3.1.0

<!-- Release notes generated using configuration in .github/release.yml at beef397d20382715bff3643e14e8a0c829b5e1a8 -->

### What's Changed
* fix: answer clipboard and SD card requests that hang or fail by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/232
* chore: compile with Android 17 (API 37) by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/229
* feat: send the phone state again when the network type changes by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/231
* fix: don't cover devices without a USB connection with the identity screen by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/230
* feat: report the network type of the SIM used for data by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/233


**Full Changelog**: https://github.com/DeviceFarmer/STFService.apk/compare/v3.0.1...v3.1.0

## 3.0.1

<!-- Release notes generated using configuration in .github/release.yml at 27e5b20faa44788d62667dcb554c8caf9f8100b0 -->

### What's Changed
* fix: report phone state changes by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/224
* fix: end the connection when writing to it fails by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/225
* fix: stop the service without waiting 10 seconds by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/226
* fix: answer or end requests that hang by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/227
* Bump com.google.protobuf:protobuf-javalite from 4.37.0 to 4.37.1 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/220


**Full Changelog**: https://github.com/DeviceFarmer/STFService.apk/compare/v3.0.0...v3.0.1

## 3.0.0

<!-- Release notes generated using configuration in .github/release.yml at f05b9c4618709dc1727aa5db4a3738e0f1c518fd -->

### Breaking change

The app now targets Android 15, and Android 13 and later do not let such an app turn Bluetooth on or off. STF 3.11.0 and older do that through this app, so they need version 2 of this package. Later versions of STF use the shell instead.

### What's Changed
* Ship the full Apache-2.0 text in LICENSE and move notices to NOTICE by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/207
* Bump gradle-wrapper from 9.9.1 to 9.9.2 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/208
* Bump gradle-wrapper from 9.9.2 to 9.9.3 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/209
* Report Bluetooth toggle failures and fix broadcast races by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/210
* Remove unused copy.sh, empty proguard rules and unstripped layoutlib.jar by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/211
* feat: target Android 15 (API 35) by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/212
* Bump gradle-wrapper from 9.9.3 to 9.9.4 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/215
* Bump com.google.protobuf:protobuf-javalite from 4.36.2 to 4.37.0 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/214
* Bump com.google.protobuf:protoc from 4.36.2 to 4.37.0 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/213
* Answer a ringer mode change that is not allowed instead of dropping the connection by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/216
* chore: add GitHub Sponsors funding info by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/217
* Bump com.google.protobuf:protoc from 4.37.0 to 4.37.1 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/219
* fix: report every finger of a touch gesture to Android by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/221


**Full Changelog**: https://github.com/DeviceFarmer/STFService.apk/compare/v2.6.0...v3.0.0

## 2.6.0

<!-- Release notes generated using configuration in .github/release.yml at 86b70e5c3dbed08fc08498f0d57a77809c3c12b0 -->

### What's Changed
* Bump com.google.protobuf:protobuf-gradle-plugin from 0.10.0 to 0.10.1 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/201
* Bump gradle-wrapper from 9.8.2 to 9.9.0 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/202
* Bump gradle-wrapper from 9.9.0 to 9.9.1 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/203
* Read the clipboard through the agent on Android 10 and later by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/204
* Let the service start before the device is unlocked by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/205


**Full Changelog**: https://github.com/DeviceFarmer/STFService.apk/compare/v2.5.9...v2.6.0

## 2.5.9

<!-- Release notes generated using configuration in .github/release.yml at 35f39e3a9c4a65e81cc998d1a190f24bd98c6e9c -->

### What's Changed
* Update the build toolchain and migrate to protobuf-javalite by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/194
* Bump gradle-wrapper from 9.7.1 to 9.8.0 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/195
* Bump gradle-wrapper from 9.8.0 to 9.8.1 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/197
* Bump gradle-wrapper from 9.8.1 to 9.8.2 by @dependabot[bot] in https://github.com/DeviceFarmer/STFService.apk/pull/198
* Keep the minitouch agent alive when a command is out of range by @koral-- in https://github.com/DeviceFarmer/STFService.apk/pull/199


**Full Changelog**: https://github.com/DeviceFarmer/STFService.apk/compare/v2.5.8...v2.5.9

## 2.5.8

<!-- Release notes generated using configuration in .github/release.yml at 821c53491796a50090f10fb7bd45d0fd56b42ecf -->

### What's Changed
* Fix local archive path in npm publishing by @matanbaruch in https://github.com/DeviceFarmer/STFService.apk/pull/190


**Full Changelog**: https://github.com/DeviceFarmer/STFService.apk/compare/v2.5.7...v2.5.8

## 2.5.7

<!-- Release notes generated using configuration in .github/release.yml at 17400f6a1928938774c548b330c81868d6835d19 -->

### What's Changed
* Read subscriber identifiers with the shell uid so IMEI, IMSI and ICCID stop coming back empty by @matanbaruch in https://github.com/DeviceFarmer/STFService.apk/pull/185
* Use the natural display size in MinitouchAgent so touches land where they are aimed by @matanbaruch in https://github.com/DeviceFarmer/STFService.apk/pull/184
* Migrate CI and releases from Semaphore to GitHub Actions by @matanbaruch in https://github.com/DeviceFarmer/STFService.apk/pull/186


**Full Changelog**: https://github.com/DeviceFarmer/STFService.apk/compare/v2.5.6...v2.5.7

