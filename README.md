# Achiggi Reality — Quest 3 / 3S
## APK herunterladen
**[Releases](https://github.com/Achiggi/Achiggi-VR-Reality/releases)** — die Datei `Achiggi-Reality.apk` erscheint nach dem erfolgreich abgeschlossenen GitHub-Build. Installation per SideQuest. Kein Unity-Konto nötig.

Version 0.3: Die neue, lizenzfreie Godot/OpenXR-App liegt in `godot/`. Das ursprüngliche Unity-Projekt bleibt unter `Assets/` erhalten. Der GitHub-Workflow kompiliert eine APK, prüft Signatur und Paketkennung und veröffentlicht sie.
 
### Quest-Steuerung
- Y: Meta Space Setup (neue Raumaufnahme).
- Umschauen: Rasterfelder bekannter Boden-, Decken- und Wandflächen verschwinden. Der Prozentwert bezeichnet überprüfte Rasterfelder und ist kein garantierter vollständiger Sensorscan.
- A: Designmodus aktivieren oder zurück zum Raster. Auch bei unzugänglichen oder verdeckten Feldern möglich.
- Rechter Trigger: auf eine erkannte Fläche zeigen und Sand, Holz, Ocean, Marmor, Wald oder Original wählen.
- X: alle erkannten Flächen gemeinsam ändern.
- B: virtuelle Überlagerungen ausblenden bzw. Raster wieder zeigen.
- Designs werden lokal pro Szenenanker-ID gespeichert; bei neuem Scan können IDs wechseln.

### Erwartete Grenzen
Die Materialien sind stilisierte prozedurale, teiltransparente Vorschauen, kein fotorealistischer Echtzeit-Neubau des Raums. Möbel werden nur auf Basis bekannter geometrischer Umrisse eingefärbt; vollständiger Möbeltausch und Hand-only-Steuerung sind noch offen. Keine Garantie auf fehlerfreies Tracking; physische Hindernisse sichtbar lassen, Boundary aktiv lassen, erste Tests im Stand in einem freien Bereich. Die APK benötigt den Meta-OpenXR-Runtime und die Raumdatenberechtigung. Auf anderen Android-Geräten wird keine MR versprochen. Lokale Designs werden nicht hochgeladen.

Build nutzt Godot 4.6.1 und das MIT-lizenzierte [Godot OpenXR Vendors Plugin 5.1.0](https://github.com/GodotVR/godot_openxr_vendors/releases/tag/5.1.0-stable). Der Code muss auf einer echten Quest getestet werden.
