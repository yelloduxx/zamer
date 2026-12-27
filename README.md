# Zamer

[![Download APK](https://img.shields.io/github/v/release/yelloduxx/zamer?style=for-the-badge&logo=android&logoColor=3DDC84&label=Download%20APK&labelColor=172B2A&color=14765A)](https://github.com/yelloduxx/zamer/releases/latest/download/zamer.apk) · [Release notes](https://github.com/yelloduxx/zamer/releases/latest)

<table>
  <tr>
    <td><strong>English</strong></td>
    <td><a href="README.ru.md">Русский</a></td>
    <td><a href="README.es.md">Español</a></td>
    <td><a href="README.de.md">Deutsch</a></td>
    <td><a href="README.zh-CN.md">简体中文</a></td>
  </tr>
</table>

Zamer is an open-source Android app for HOTO and Xiaomi laser rangefinders. It receives measurements over Bluetooth, calculates area, volume and height, and helps you draw floor plans. It works offline without Mi Home or a Xiaomi account.

## Installation

Download the `.apk` file under **Assets** in the [latest release](https://github.com/yelloduxx/zamer/releases/latest) and open it on your phone. To keep your measurements and sketches, install updates over the previous official release.

## Features

- Distance, area, volume and height modes. Switch modes with the buttons or by swiping left and right.
- Each reading fills the next side. Tap a side to measure it again.
- Each mode keeps its own sides, even after the app restarts.
- Completed results go to the history. Give a result a name, such as "Kitchen floor", and search the history by name.
- Every raw reading goes to a log. Tap a recent reading to reuse it for a side.
- Choose metres, centimetres or feet. Centimetres show one decimal place to preserve millimetre precision. Pick a light, dark or system theme with optional Material You colours.

## Measuring wall height

Select **Height** to see the animated guide. If you choose **Don't show again**, tap **ⓘ** in the top right of the measurement card to reopen it.

1. Set the reference to the back edge. Rest the rangefinder on the floor, aim along the floor at the base of the wall and press the measure button.
2. Keep the back corner in place, tilt the rangefinder up and press again to measure to the top of the wall directly above the first point.

The height is approximate. Depending on the shape of the rangefinder, its contact point with the floor can shift as you tilt it.

## Sketches and export

- Draw a plan on the grid or annotate a photo with measurements and notes. If you clear a sketch by accident, tap **Undo** to restore it. Earlier undo steps remain available.
- Tap a line to assign the next reading. Drag the selected line to move it. Drag either round handle to adjust the angle with a magnifier. Double-tap the line to enter a length or tap an empty spot to deselect it.
- Tap a rectangle, then drag a corner to rotate it around its centre or drag inside to move it.
- A green ring means two endpoints will join when you lift your finger. Joined lines stay connected when you change a measurement. To start another line at a selected endpoint, first tap an empty spot.
- Use the gear to choose metres, centimetres or feet and control alignment, endpoint joining, the magnifier and scaling separately. Scaling is on for plans and off for photos by default. With scaling on, new measurements resize the drawing. On a photo the first measured length sets the scale, so perspective can affect the proportions.
- Save a sketch to the gallery or share it as a PNG image.
- To open a plan in FreeCAD or another CAD program, choose **Export → Share as DXF (CAD)**. The DXF R12 file uses millimetres at 1:1, with separate layers for dimensions and notes.
- Check the `UNMEASURED` layer for lines without readings and `MISMATCH` for lines whose drawn length differs from the reading by more than 2 mm. DXF export is unavailable for photo sketches because photos have no fixed scale.

## Requirements

- Android 12 or later with Bluetooth LE.
- A HOTO QWCJY001 or Xiaomi MJJGCJYD001QW rangefinder. Other HOTO and Xiaomi devices are not tested.

**Xiaomi MJJGCJYD001QW** — change the reference edge on the rangefinder. Switching units in Zamer does not change the units on the Xiaomi display.

## Pairing

1. Turn on the rangefinder.
2. Open Zamer and allow the Bluetooth permission. Zamer does not ask for location access.
3. Select the rangefinder in the list.

The rangefinder accepts one paired app at a time. If you pair it with another app, Zamer shows "Pair again". Tap **Pair** to pair it with Zamer again. Your history stays.

## Build

You need JDK 17 and the Android SDK (compile SDK 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Project layout

| Path | Contents |
|---|---|
| `app/src/main/java/dev/bezh/zamer/ble/` | Scanning, the GATT connection, Xiaomi auth and AES-CCM |
| `app/src/main/java/dev/bezh/zamer/domain/` | Modes, calculations and number formatting |
| `app/src/main/java/dev/bezh/zamer/data/` | Settings, pairing and history storage (DataStore) |
| `app/src/main/java/dev/bezh/zamer/ui/` | Compose screens (Material 3 Expressive) |
| [`docs/PROTOCOL.md`](docs/PROTOCOL.md) | The rangefinder's Bluetooth protocol |

The unit tests check the crypto against reference vectors and replay a recorded login and real measurements. The recorded pairing token in the tests is no longer valid on any device.

## Acknowledgements

Thanks to [@aManuel2500](https://github.com/aManuel2500) for Xiaomi rangefinder support, undo after clearing a sketch, DXF export, tests and documentation.

## Disclaimer

Zamer is an independent project. HOTO and Xiaomi do not make, endorse or support it. "HOTO", "Xiaomi" and "Mi" are trademarks of their owners.

## License

Zamer is licensed under the [Apache License 2.0](LICENSE).
