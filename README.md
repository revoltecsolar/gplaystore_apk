# APK Source Browser

Unaffizielle Android-App zur Suche öffentlicher Google-Play-Metadaten und zum Herunterladen von APK-Dateien aus einer ausdrücklich vom Nutzer konfigurierten, autorisierten Quelle.

## Funktionsgrenzen

- Keine privaten oder undokumentierten Google-Play-APIs.
- Keine Google-Zugangsdaten, Tokens oder Umgehung von Zugriffskontrollen.
- Kein direkter APK-Download aus Google Play.
- Downloads ausschließlich über eine HTTPS-URL-Vorlage, die der Nutzer selbst konfiguriert und vor jedem Download bestätigt.
- Keine automatische Installation der heruntergeladenen Dateien.

## Projektstand

Das Repository enthält derzeit das minimale Kotlin- und Jetpack-Compose-Projektgerüst.

## Build

Voraussetzungen: JDK 17 und Android SDK 34.

```bash
./gradlew testDebugUnitTest assembleDebug
```
