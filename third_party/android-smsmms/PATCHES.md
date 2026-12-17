# android-smsmms vendored source

Source: https://github.com/klinker41/android-smsmms, upstream version 5.2.6 (Apache License 2.0; full license in `LICENSE-2.0.txt`). The library source is included locally so Peyk can use the system `SmsManager.sendMultimediaMessage` path and carry Android 12+ PendingIntent compatibility fixes.

Peyk-specific changes:

- Updated this module's Gradle configuration/namespace for AGP 8.5.2 and compileSdk 34.
- Added `FLAG_IMMUTABLE` to PendingIntents created by the library for current Android target requirements.
- Changed image JPEG encoding from quality 90 to quality 80 to reduce MMS payload size.
- Removed compile-time calls to the deleted `ConnectivityManager.startUsingNetworkFeature` / `stopUsingNetworkFeature` APIs; supported Android versions use the platform MMS transport or the library's `MmsNetworkManager` request-network path.
- Peyk calls `Settings.setUseSystemSending(true)`; its custom legacy HTTP sending fallback is not selected. The old fallback code and its dependencies remain in this module and should be reviewed or removed before production distribution.

This is an integration prototype, not a claim of carrier compatibility. Build and test on real SIM-equipped devices and supported operators before release.
