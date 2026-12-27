# Zamer

[![APK herunterladen](https://img.shields.io/github/v/release/yelloduxx/zamer?style=for-the-badge&logo=android&logoColor=3DDC84&label=APK%20herunterladen&labelColor=172B2A&color=14765A)](https://github.com/yelloduxx/zamer/releases/latest/download/zamer.apk) · [Versionshinweise](https://github.com/yelloduxx/zamer/releases/latest)

<table>
  <tr>
    <td><a href="README.md">English</a></td>
    <td><a href="README.ru.md">Русский</a></td>
    <td><a href="README.es.md">Español</a></td>
    <td><strong>Deutsch</strong></td>
    <td><a href="README.zh-CN.md">简体中文</a></td>
  </tr>
</table>

Zamer ist eine quelloffene Android-App für Laserentfernungsmesser von HOTO und Xiaomi. Sie empfängt Messwerte per Bluetooth, berechnet Flächen, Volumen und Höhen und hilft beim Zeichnen von Grundrissen. Sie funktioniert offline, ohne Mi Home und ohne Xiaomi-Konto.

## Installation

Lade die `.apk`-Datei unter **Assets** in der [neuesten Version](https://github.com/yelloduxx/zamer/releases/latest) herunter und öffne sie auf dem Smartphone. Installiere Updates über die bisherige offizielle Version, damit deine Messwerte und Skizzen erhalten bleiben.

## Funktionen

- Wechsle mit den Schaltflächen oder durch Wischen nach links oder rechts zwischen Länge, Fläche, Volumen und Höhe.
- Jeder Messwert wird der nächsten Seite zugewiesen. Tippe auf eine Seite, um sie erneut zu messen.
- Jeder Modus behält seine Seitenlängen auch nach einem Neustart der App.
- Fertige Ergebnisse landen im Verlauf. Gib einem Ergebnis einen Namen wie „Küchenboden“, um es später über die Suche wiederzufinden.
- Das Messprotokoll enthält alle Einzelmessungen. Tippe auf einen der letzten Messwerte, um ihn für eine Seite zu übernehmen.
- Wähle Meter, Zentimeter oder Fuß. In Zentimetern zeigt die App eine Nachkommastelle an, damit die Millimeter erhalten bleiben. Du kannst ein helles, dunkles oder vom System vorgegebenes Design und die Farben von Material You wählen.

## Wandhöhe messen

Wähle **Höhe**, um die Animation anzusehen. Wenn du **Nicht mehr anzeigen** gewählt hast, kannst du die Anleitung über **ⓘ** oben rechts in der Messkarte erneut öffnen.

1. Wähle die Hinterkante als Messbezug. Lege den Entfernungsmesser auf den Boden, ziele am Boden entlang auf den Fuß der Wand und drücke die Messtaste.
2. Halte die hintere Ecke am selben Punkt. Neige das Gerät nach oben, ziele auf die Oberkante der Wand senkrecht über dem ersten Messpunkt und drücke erneut die Messtaste.

Die Höhe ist ein Näherungswert. Je nach Gehäuseform kann sich der Auflagepunkt beim Neigen verschieben.

## Skizzen und Export

- Zeichne einen Grundriss auf dem Punktraster oder ergänze ein Foto um Maße und Notizen. Wenn du eine Skizze versehentlich leerst, kannst du sie mit **Rückgängig** wiederherstellen. Auch frühere Schritte lassen sich weiterhin rückgängig machen.
- Tippe auf eine Linie, um ihr die nächste Messung zuzuweisen. Ziehe die markierte Linie, um sie zu verschieben. Beim Ziehen an einem der beiden Kreise hilft eine Lupe, den Endpunkt genau zu platzieren. Ein Doppeltipp öffnet die Längeneingabe. Tippe auf eine freie Stelle, um die Auswahl aufzuheben.
- Tippe auf ein Rechteck. Ziehe an einer Ecke, um es um seinen Mittelpunkt zu drehen, oder im Inneren, um es zu verschieben.
- Ein grüner Ring zeigt an, dass sich die Endpunkte beim Loslassen verbinden. Beim Ändern einer Länge bleibt die Verbindung erhalten. Um eine neue Linie an einem markierten Ende zu beginnen, tippe zuerst auf eine freie Stelle.
- Über das Zahnrad wählst du die Einheit (Meter, Zentimeter oder Fuß) und steuerst Ausrichtung, Verbinden der Enden, Lupe und Maßstab getrennt. Bei aktivem Maßstab ändern neue Messungen die Größe der Formen. Bei Plänen ist der Maßstab standardmäßig aktiv, bei Fotos ist er optional. Auf Fotos bestimmt die erste Messung den Maßstab. Die Perspektive kann die Proportionen beeinflussen.
- Speichere die Skizze in der Galerie oder teile sie als PNG-Bild.
- Wähle **Exportieren → Als DXF teilen (CAD)**, um einen Grundriss in FreeCAD oder einem anderen CAD-Programm zu öffnen. Die DXF-R12-Datei verwendet Millimeter im Maßstab 1:1. Maße und Notizen liegen auf getrennten Ebenen.
- Auf der Ebene `UNMEASURED` findest du Linien ohne Messwert. Auf `MISMATCH` liegen Linien, deren gezeichnete Länge um mehr als 2 mm vom Messwert abweicht. Für Fotoskizzen ist kein DXF-Export möglich, da Fotos keinen festen Maßstab haben.

## Voraussetzungen

- Android 12 oder neuer mit Bluetooth LE.
- Ein HOTO QWCJY001 oder Xiaomi MJJGCJYD001QW. Andere Modelle dieser Hersteller wurden bisher nicht getestet.

**Xiaomi MJJGCJYD001QW** — stelle die Bezugskante direkt am Messgerät ein. Die Wahl der Einheit in Zamer ändert die Anzeige am Gerät nicht.

## Kopplung

1. Schalte das Messgerät ein.
2. Öffne Zamer und erlaube den Bluetooth-Zugriff. Die App benötigt keinen Standortzugriff.
3. Wähle das Messgerät aus der Liste aus.

Das Messgerät kann jeweils nur mit einer App gekoppelt sein. Nach der Kopplung mit einer anderen App zeigt Zamer „Erneut koppeln“ an. Tippe auf **Koppeln**, um das Gerät wieder mit Zamer zu verbinden. Der Verlauf bleibt erhalten.

## App erstellen

Du benötigst JDK 17 und das Android SDK (compile SDK 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Projektstruktur

| Pfad | Inhalt |
|---|---|
| `app/src/main/java/dev/bezh/zamer/ble/` | Gerätesuche, GATT-Verbindung, Xiaomi-Authentifizierung und AES-CCM |
| `app/src/main/java/dev/bezh/zamer/domain/` | Messmodi, Berechnungen und Zahlenformatierung |
| `app/src/main/java/dev/bezh/zamer/data/` | Einstellungen, Kopplung und Verlauf in DataStore |
| `app/src/main/java/dev/bezh/zamer/ui/` | Compose-Oberfläche mit Material 3 Expressive |
| [`docs/PROTOCOL.md`](docs/PROTOCOL.md) | Bluetooth-Protokoll des Messgeräts |

Die Unit-Tests prüfen die kryptografischen Funktionen anhand von Referenzvektoren und spielen eine aufgezeichnete Anmeldung sowie echte Messungen nach. Das Kopplungstoken aus den Tests ist auf keinem Gerät mehr gültig.

## Danksagung

Vielen Dank an [@aManuel2500](https://github.com/aManuel2500) für die Unterstützung des Xiaomi-Messgeräts, die Möglichkeit, geleerte Skizzen wiederherzustellen, den DXF-Export, die Tests und die Dokumentation.

## Rechtlicher Hinweis

Zamer ist ein unabhängiges Projekt. HOTO und Xiaomi sind weder an der Entwicklung beteiligt noch empfehlen sie die App oder leisten Support dafür. „HOTO“, „Xiaomi“ und „Mi“ sind Marken ihrer jeweiligen Inhaber.

## Lizenz

Zamer steht unter der [Apache-Lizenz 2.0](LICENSE).
