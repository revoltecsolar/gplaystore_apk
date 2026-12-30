# APK Source Browser

Android-App zur Suche im Google Play Store und zum anonymen Herunterladen kostenloser Apps über die inoffizielle Aurora-`GPlayApi`. Die Aurora-App und ein Google-Login sind nicht erforderlich.

## Funktionen

- Suche über den accountfreien `WebPlayClient` von Aurora.
- App-Details und Delivery über den anonymen `PlayClient` mit `com.auroraoss:gplayapi:4.0.1`.
- Auswahl anhand des echten Geräteprofils: Android-Version, ABI, Bildschirmeigenschaften, Locale und installierte Play-Komponenten.
- Download der aktuellen Basis-APK und der von Play ausgewählten Split-APKs als vollständige Dateien, ohne Patch-Installation.
- Größen- und SHA-256-Prüfung, alternativ SHA-1, bevor eine Datei veröffentlicht wird.
- Ablage im öffentlichen Verzeichnis `Download/ApkSourceBrowser/<paketname>` über MediaStore.
- Fortschrittsanzeige und Bestätigung vor jedem Download.

## Grenzen und Hinweise

- Nur kostenlose Apps. Bezahlte Apps, verschlüsselte oder forward-locked Deliveries werden abgelehnt.
- Apps mit externen Bibliotheken, Asset-Packs oder zusätzlichen OBB-Dateien werden derzeit abgelehnt.
- Die App installiert nichts. Bei Apps mit Split-APKs müssen Basis- und Split-Dateien mit einem kompatiblen Installer gemeinsam installiert werden.
- Aurora verwendet inoffizielle, reverse-engineerte Google-Play-Schnittstellen. Google kann diese ändern, einschränken oder zeitweise sperren; eine permanente Verfügbarkeit aller Apps ist nicht garantiert.
- Für die gerätepassende Auswahl werden Geräte- und Locale-Daten an Google übertragen. Die anonyme Sitzung wird nur im Speicher gehalten und von dieser App nicht persistent gespeichert.
- Es werden keine Google-Zugangsdaten eingebettet oder abgefragt und keine Bezahl-, DRM- oder sonstigen Zugriffsschranken umgangen.

## Lizenz und Aurora-Nachweise

Das Projekt steht unter **GPL-3.0-or-later**. Der vollständige Lizenztext liegt in `LICENSE` und `app/src/main/assets/gpl-3.0.txt`.

Die unveränderte Maven-AAR `com.auroraoss:gplayapi:4.0.1` stammt von Aurora OSS, Copyright (C) 2026 Aurora OSS, und steht ebenfalls unter GPL-3.0-or-later. Quelle: <https://gitlab.com/AuroraOSS/gplayapi>. Weitere Hinweise stehen in `NOTICE` und `app/src/main/assets/aurora-notice.txt`.

## Build und Tests

Voraussetzungen: JDK 17 und Android SDK 34.

```bash
./gradlew --no-daemon --console=plain testDebugUnitTest assembleDebug lintDebug
```

Die App unterstützt Android 10 (API 29) und neuer.
