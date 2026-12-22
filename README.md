# KomJiw Companion

[ดาวน์โหลดและอ่านคู่มือ](https://jaroenta1616.github.io/batteryicon/) • Android 8.0+ • Java

Release builds use Java 17, Gradle 8.9, Android SDK 35 and the existing GitHub Actions signing configuration. Verify each APK against the previous certificate and check that the package remains `com.jaroen.batteryicon` with a higher versionCode before publishing.

Local SAF snapshots are stored in Documents/KomJiw Notes. Android cloud backup is disabled. Noto Sans Thai is bundled under the SIL Open Font License.

## v1.00 shortcuts

Open Setup → Manage wheel & folders. Add up to eight visible top-level entries and nest folders, HTTP(S) links, installed apps, tools and individual notes. Long press the lantern to return to Setup. Full local backups include the shortcut tree. Settings-only exports exclude it.

Run the standalone checks from the repository root using a JDK and org.json 20240303 on the class path.

```sh
src=android/app/src/main/java/com/jaroen/batteryicon
javac -cp json-20240303.jar -d build/checks "$src/MenuTree.java" "$src/WheelLayout.java" android/checks/MenuChecks.java
java -ea -cp build/checks:json-20240303.jar com.jaroen.batteryicon.MenuChecks
```

## v1.01 ring layout

Ring and Full use a 300° battery arc with a percentage in the lower opening. The clock follows the ring unless detached. Full includes the temperature on the clock. The night scale applies once to the ring and mascot together.

```sh
javac -d build/checks android/app/src/main/java/com/jaroen/batteryicon/RingLayout.java android/checks/RingChecks.java
java -ea -cp build/checks com.jaroen.batteryicon.RingChecks
```
