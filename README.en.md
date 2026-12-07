# XingJi

Based on [ZCShou/GoGoGo](https://github.com/ZCShou/GoGoGo). [简体中文](README.md)

XingJi is a root-free Android tool for testing location-dependent features. Select a point on Baidu Maps to simulate a fixed location, move it with a floating joystick, or run a route made up of waypoints.

| Item | Details |
| --- | --- |
| Current release | 1.2.2, version code 1202 |
| Application ID | `com.silas.xingji` |
| Release APK | `XingJi_1.2.2_release.apk` |
| Platform | Android 8.1 (API 27) or later, ARM64 (`arm64-v8a`) |
| Map provider | Baidu Maps for Android. Supply your own Android SDK access key (AK). |

## Screenshots

The welcome screen is from 1.2.2. The map, joystick, history and route screenshots are from the 1.2.1 tests on an Android 12 phone. The examples use public locations near East Lake in Wuhan.

| Welcome screen | Manual map selection | Floating joystick |
| --- | --- | --- |
| <img src="docs/images/xingji-1.2.2/welcome.png" alt="XingJi welcome screen with the app icon and Powered By Silas" width="220"> | <img src="docs/images/xingji-1.2.1/public-map.png" alt="Map point and fixed-location controls" width="220"> | <img src="docs/images/xingji-1.2.1/fixed-joystick-clean.png" alt="Floating joystick during a fixed-location simulation" width="220"> |

| Route editor | Closed loop in progress | Endpoint after a single run |
| --- | --- | --- |
| <img src="docs/images/xingji-1.2.1/route-preview.png" alt="Three waypoints, distance, speed and route modes" width="220"> | <img src="docs/images/xingji-1.2.1/route-running.png" alt="A closed route running at cycling speed" width="220"> | <img src="docs/images/xingji-1.2.1/route-complete.png" alt="A single run has completed and the simulated position is held at the endpoint" width="220"> |

[Location history](docs/images/xingji-1.2.1/location-history.png) · [Saved route presets](docs/images/xingji-1.2.1/route-presets.png) · [Baidu Maps consent screen](docs/images/xingji-1.2.1/privacy-consent.png)

## Features

| Feature | How to use it |
| --- | --- |
| Fixed-location simulation | Tap the map or select a search result, then tap **Start fixed-location simulation (开始定点模拟)**. While it runs, stop it or select a different point. |
| Floating joystick | Use the overlay to control direction. Settings let you choose the joystick type and change walking, running, cycling and altitude values. |
| Place search and location history | Search from the map toolbar. Open **History (历史记录)** from the navigation menu to search or revisit recorded locations. Long-press an entry to delete it. Use Settings to change the history retention period. |
| Coordinate entry | Tap **Enter coordinates (输坐标)** and select **BD09** for Baidu Maps coordinates or **GPS** for WGS84. Signed values are supported. Longitude runs from −180 to 180, and latitude from −90 to 90. |
| Waypoint routes | Add points on the map, then run the route once, in a closed loop, or back and forth. Choose walking, running or cycling speed. |
| Route presets | The current waypoints, speed and mode are saved automatically. Use **Presets (方案)** to save a named route, load it later or delete it. |
| Default point | Enable the default virtual location in Settings and enter BD-09 longitude and latitude. The map marks that point when it opens. Tap **Start fixed-location simulation** to begin sending it. |
| Map controls | Switch between standard and satellite maps. The side toolbar has coordinate entry, current location and zoom controls. |

## Install and set up

1. Install `XingJi_1.2.2_release.apk`. Android can update an installed copy when the application ID and signing certificate match. Uninstalling a copy signed with a different certificate clears its local routes, history and settings. A package installed under the upstream application ID is treated as a separate app.
2. Open XingJi and tap **Set up map (配置地图)**. Read the Baidu Maps notice and tap **Agree and continue (同意并继续)**.
3. Create an **Android SDK** app in the Baidu Maps console. Use the buttons in XingJi to copy the installed package name and signing certificate's SHA-1. Copy the resulting AK into XingJi and tap **Verify and open map (验证并进入地图)**. If your signing certificate changes, update the fingerprint in the console. [Baidu Maps console](https://lbsyun.baidu.com/apiconsole/key#/home)
4. Enable Android **Developer options**, open **Select mock location app** or the equivalent setting, and select **行迹**.
5. Allow the floating overlay when first starting a simulation. XingJi requests the device's location permission when you use **Current location (当前位置)**. Manual points and route editing can be used without that permission.

## Fixed locations, coordinate input and history

- Tap an open area on the map, choose a point of interest or select a search result. Tap **Start fixed-location simulation**. Return to XingJi to move the target or stop the simulation.
- In coordinate entry, use **BD09** for Baidu longitude and latitude or **GPS** for WGS84. The same numeric pair can point to different places when interpreted in different coordinate systems.
- While simulating a fixed point, use the floating joystick to move. Stop the simulation in XingJi when you finish.
- To revisit a point, open the navigation menu and tap **History**. Tap a record to show it on the map or long-press to delete it. When a place name is available, the record can keep it.

## Run a route

1. Tap **Route (路线)** on the right side of the map to open the route panel.
2. Add at least two distinct points, starting at the first waypoint. You can tap on the map or add exact points through **Enter coordinates**.
3. Choose the mode and speed, check the distance and tap **Start route (开始路线)**. The route follows straight segments between adjacent waypoints. Add more points to follow curves or go around obstacles.
4. Tap **Stop route (停止路线)** to end the simulation. **Undo (撤销)** removes the last waypoint. **Clear (清空)** asks for confirmation before clearing the current route. Named presets remain available in **Presets**.

| Mode | At the final waypoint |
| --- | --- |
| Run once (单次执行) | XingJi holds the location at the endpoint and shows that simulation is still active. Tap **Stop route** to end it. |
| Closed loop (一直循环) | XingJi travels from the final point back to the start along the closing segment, then repeats. |
| Back and forth (往返循环) | XingJi reverses at each end and follows the same waypoints in the opposite direction. |

Use **Presets** to name and save routes you run often. Open route mode again to continue editing the current draft. Stop a running route before changing its waypoints.

## Troubleshooting

### Baidu Maps will not open, or the AK is rejected

Select **Android SDK** as the app type in the Baidu console. In **Application management → My applications**, copy the value in the **Access key (AK)** column. Error **200** means Baidu could not find an app for that AK. Error **230** means the package and signing fingerprint do not match the console's security code. Recheck both against the installed build. To try again with a saved key, open **Settings → Baidu Maps AK**. [Baidu Maps Android SDK error codes](https://lbsyun.baidu.com/docs/android?title=androidsdk%2Fguide%2Faddition-func%2Ferrorcode)

### Why does the phone say “is creating a fake location” without an app name?

On the Huawei handset tested here, the Huawei Location Service (`com.huawei.lbs`) generated that warning. The phone determines its wording. XingJi also shows its own foreground-service notification with the name **行迹**.

### The location does not change, or it returns to the actual location

Check that **行迹** is selected as the mock-location app in Android Developer options and that XingJi shows an active simulation. Test apps can use different location sources or handle simulated locations differently. Inspect Android's location callbacks in your own test app when verifying integration.

### Will the route continue if I open another app?

XingJi runs routes in a foreground service. A route can continue while XingJi is in the background. Force-stopping the app or ending the service stops simulation. In single-run mode, tap **Stop route** to release the held endpoint.

### Can I install this APK on any phone or HarmonyOS version?

This release requires ARM64 and Android 8.1 or later. On Huawei devices, availability depends on whether the OS can run Android APKs and exposes simulated locations, overlays and foreground services.

### Gradle reports the wrong Java version

Set both Android Studio's Gradle JDK and the terminal's `JAVA_HOME` to JDK 17. Reopen the terminal and run `gradlew.bat --version` to check the JVM Gradle uses.

## Device verification

On an Android 12 (API 31) CLS-AL30 phone, the 1.2.1 release was used to verify Baidu Maps authentication, WGS84 entry, fixed-location start and stop, three-waypoint routes, saved presets, closed-loop foreground service operation in the background, endpoint hold and location history. The 1.2.2 update was installed on the same phone. The new welcome screen and AK setup button were checked, and a cold launch reached the map using the saved key.

## Build from source

Use JDK 17, Android SDK Platform 32, Build Tools 34.0.0 and NDK 26.2.11394342. The repository includes Gradle Wrapper.

Before building, download the Baidu Maps Android SDK with map, search and location support. Place `BaiduLBS_Android.jar` in `app/libs/` and its ARM64 native libraries (`.so`) in `app/libs/arm64-v8a/`. The current APK uses map SDK 7.6.1. Obtain the SDK files from Baidu. [Baidu Maps Android SDK downloads](https://lbsyun.baidu.com/docs/android?title=androidsdk%2Fsdkandev-download)

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

The unsigned release output is in `app/build/outputs/apk/release/`. Sign it with the intended release key and check the result with `apksigner verify`. The signing certificate affects both in-place updates and Baidu Maps authentication.

## Feedback and contributions

Include your phone model, Android version, XingJi version, reproduction steps and the result you saw. Remove access keys, device identifiers and private coordinates from screenshots or logs before sharing them. Use issues to discuss improvements and pull requests to contribute changes.
