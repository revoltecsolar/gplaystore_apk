# APK Source Browser

Unaffizielle Android-App zur Suche öffentlicher Google-Play-Metadaten und zum Herunterladen von APK-Dateien aus einer ausdrücklich vom Nutzer konfigurierten, autorisierten Quelle.

## Funktionen

- Suche über öffentlich abrufbare Google-Play-Suchseiten.
- Anzeige von App-Name, Paketname, Entwickler und Icon, sofern diese in den Metadaten vorhanden sind.
- Direktlink zur offiziellen Play-Store-Seite.
- Konfigurierbare HTTPS-URL-Vorlage für einen eigenen oder anderweitig autorisierten APK-Server.
- Anzeige und ausdrückliche Bestätigung jeder Download-URL.
- Download über den Android `DownloadManager` in das öffentliche Download-Verzeichnis.

## Funktionsgrenzen

- Keine privaten oder undokumentierten Google-Play-APIs.
- Keine Google-Zugangsdaten, Tokens oder Umgehung von Zugriffskontrollen.
- Kein direkter APK-Download aus Google Play.
- Keine automatische Installation der heruntergeladenen Dateien.
- Die HTML-Auswertung kann sich ändern, wenn Google das Markup der öffentlichen Seiten ändert.

## Download-Quelle konfigurieren

In der App **Quelle** öffnen und eine Vorlage wie diese speichern:

```text
https://downloads.example.org/apks/{package_id}.apk
```

Unterstützte Platzhalter:

- `{package_id}`: Paketname der App, etwa `com.example.app`.
- `{app_name}`: URL-kodierter App-Name.

Die Vorlage muss HTTPS verwenden, `{package_id}` enthalten und nach dem Einsetzen auf einen `.apk`-Pfad zeigen. Zugangsdaten in URLs, variable Hosts und URL-Fragmente werden abgelehnt. Der Nutzer muss vor jeder Übertragung die vollständige Ziel-URL bestätigen. Er muss sicherstellen, dass er zur Nutzung der konfigurierten Quelle und der heruntergeladenen Dateien berechtigt ist.

## Build und Tests

Voraussetzungen: JDK 17 und Android SDK 34.

```bash
./gradlew testDebugUnitTest assembleDebug
```

Die App unterstützt Android 10 (API 29) und neuer.
