---
title: Basel Statistiken
identifier: intranda_statistics_basel
description: Statistik-Plugin zur projektübergreifenden Auswertung von Digitalisierungsleistungen nach Sammlungen oder thematischen Säulen
published: true
keywords:
    - Goobi workflow
    - Plugin
    - Statistics Plugin
---

## Einführung
Dieses Statistik-Plugin ermöglicht die Auswertung von Digitalisierungsleistungen über mehrere Goobi-Projekte hinweg. Es zählt dabei nicht abgeschlossene Arbeitsschritte, sondern die Veränderung der Anzahl der Master-Bilder pro Monat, die aus der Bilderzahl-Historie der Vorgänge ermittelt wird. Die Ergebnisse werden gruppiert nach konfigurierbaren Sammlungen oder thematischen Säulen als Tabelle dargestellt, die für jeden Monat die Anzahl der digitalisierten Seiten und den prozentualen Anteil ausweist. Die Ergebnisse können zusätzlich als Excel-Datei heruntergeladen werden.


## Installation
Um das Plugin nutzen zu können, müssen folgende Dateien installiert werden:

```bash
/opt/digiverso/goobi/plugins/statistics/plugin-statistics-basel-base.jar
/opt/digiverso/goobi/plugins/GUI/plugin-statistics-basel-gui.jar
/opt/digiverso/goobi/config/plugin_intranda_statistics_basel.xml
```


## Berechtigungen
Das Plugin ist zugriffsbeschränkt. Fehlt einem Nutzer die erforderliche Rolle, so ist die Seite zwar erreichbar, zeigt aber statt der Auswertung einen entsprechenden Hinweis an:

![Hinweis bei fehlender Berechtigung](screen1_de.png)

Damit ein Nutzer das Plugin verwenden kann, muss seine Nutzergruppe über die folgenden Rollen verfügen:

| Berechtigung | Beschreibung |
|---|---|
| `Plugin_statistics_basel` | Ermöglicht den Zugriff auf das Basel-Statistik-Plugin und die Auswertung projektübergreifender Digitalisierungsleistungen. |
| `Statistics_Menu` | Blendet das Menü `Statistik` ein. Ohne diese Rolle ist das Plugin nicht erreichbar. |
| `Statistics_Plugins` | Blendet innerhalb des Menüs `Statistik` die Statistik-Plugins ein. |

Um die Rollen einer Nutzergruppe zuzuweisen, öffnen Sie die Goobi-Verwaltungsoberfläche und navigieren Sie zu `Administration` > `Benutzergruppen`. Wählen Sie die gewünschte Gruppe aus oder legen Sie eine neue an. Die beiden Rollen `Statistikmenü` und `Statistikplugins` lassen sich direkt aus der Liste der verfügbaren Rechte übernehmen. Die plugin-eigene Rolle `Plugin_statistics_basel` tragen Sie in das Feld `Individuelles Recht hinzufügen` ein und bestätigen die Eingabe:

![Zuweisung der benötigten Rollen an eine Benutzergruppe](screen2_de.png)

Nach dem Speichern erscheint die Rolle in der Liste der zugewiesenen Rechte. Da für individuell vergebene Rechte keine Übersetzung hinterlegt ist, wird sie dort als `rights_Plugin_statistics_basel` angezeigt.

Bitte beachten Sie, dass Nutzer mit Superadmin-Status sämtliche Rechteprüfungen umgehen. Für sie ist das Plugin auch dann sichtbar, wenn die Rolle nicht zugewiesen wurde.


## Überblick und Funktionsweise
Wenn das Plugin korrekt installiert und konfiguriert wurde, ist es innerhalb des Menüpunkts `Statistik` zu finden.

Im Bereich `Auswahl` legen Sie fest, was ausgewertet werden soll:

| Feld | Erläuterung |
|---|---|
| `Zeitraum von` | Optional. Begrenzt die Auswertung auf Änderungen, die ab diesem Datum erfasst wurden. |
| `Zeitraum bis` | Optional. Begrenzt die Auswertung auf Änderungen, die bis zu diesem Datum erfasst wurden. Der gesamte Tag wird mit einbezogen. |
| `Typ` | Pflichtfeld. Bestimmt, nach welcher der beiden konfigurierten Kategorien gruppiert wird: `Sammlungen` oder `Säulen`. |

Ist die Konsistenzprüfung in der Konfiguration aktiviert, enthält der Bereich `Auswahl` zusätzlich das Kontrollkästchen `Vollständige Konsistenzprüfung (zählt die Dateien aller Vorgänge)`. Es wird im Abschnitt [Konsistenzprüfung](#konsistenzprüfung) beschrieben.

Beide Datumsfelder sind unabhängig voneinander verwendbar, und beide Datumsangaben sind inklusiv. Bleiben sie leer, so wird der gesamte vorhandene Zeitraum ausgewertet.

Die Monatsspalten zeigen, wie viele Master-Bilder in dem jeweiligen Monat hinzugekommen sind. Die Auswertung hängt nicht von Arbeitsschritten ab: Es spielt keine Rolle, welcher Schritt abgeschlossen wurde oder wie oft Schritte erneut durchlaufen wurden.

### Auswertung nach Sammlungen
Bei der Auswahl `Sammlungen` werden die Projekte gemäß der Kategorie `Sammlungen` aus der Konfigurationsdatei gruppiert. Jede Gruppe erscheint als fett gedruckte Zeile mit den summierten Werten, darunter stehen die einzelnen Projekte der Gruppe. Für jeden Monat werden die Seitenzahl und der prozentuale Anteil am Gesamtvolumen des jeweiligen Monats ausgewiesen. Die Spalte `Gesamt` am rechten Rand summiert über den gewählten Zeitraum.

![Auswertung nach Sammlungen](screen3_de.png)

### Auswertung nach Säulen
Die Auswahl `Säulen` wertet dieselben Daten aus, gruppiert sie jedoch nach der Kategorie `Säulen`. Da ein Projekt in beiden Kategorien unterschiedlichen Gruppen zugeordnet sein kann, lässt sich derselbe Datenbestand auf diesem Weg aus zwei Blickwinkeln betrachten — etwa einmal nach Materialart und einmal nach strategischer Zuordnung.

![Auswertung nach Säulen](screen4_de.png)

Unterhalb der Tabelle steht die gesamte Auswertung über die Schaltfläche `Excel herunterladen` als Excel-Datei zur Verfügung.

### Wie Seiten gezählt werden
Das Plugin verwendet die Bilderzahl-Historie, die Goobi für jeden Vorgang führt. Jedes Mal, wenn Goobi eine Änderung der Anzahl der Master-Bilder eines Vorgangs erfasst, wird die Differenz zum zuvor erfassten Stand zusammen mit dem Datum gespeichert. Das Plugin summiert diese Differenzen pro Projekt und Monat. Ein Monat zeigt daher die Nettoveränderung der Anzahl der Master-Bilder:

- Werden Bilder ersetzt und bleibt die Anzahl gleich, beträgt die Veränderung 0.
- Werden Bilder gelöscht, ist die Veränderung negativ und der Monat verringert sich entsprechend.
- Wird ein Schritt zurückgesetzt oder eine Korrekturschleife durchlaufen, wird nichts doppelt gezählt, denn nur eine geänderte Bilderzahl erzeugt einen neuen Eintrag.

Goobi erfasst die Bilderzahl in den folgenden Situationen:

| Auslöser | Bedingung |
|---|---|
| Abschließen eines Schritts (in der Oberfläche, automatisch, über die REST-API oder als Folgeschritt) | Der Schritt hat die Einstellung `Metadatenindex beim Abschließen aktualisieren`. |
| Abschließen von Schritten als Batch | Der Schritt hat die Einstellung `Bilder schreiben`. |
| Anlegen eines Vorgangs (in der Oberfläche, per Import oder durch Kopieren) | Immer. |
| GoobiScript `updateDatabaseCache` | Bei jedem Ausführen des Skripts. |
| Nächtlicher Job (`dailyHistoryAnalyser` in der `goobi_config.properties`, standardmäßig jede Nacht um Mitternacht) | Immer, außer bei ausgelagerten Vorgängen. |

Das Abschließen eines einzelnen Schritts mit der Einstellung `Bilder schreiben` (außerhalb eines Batches) aktualisiert die Historie nicht. Änderungen, die nur durch den nächtlichen Job erfasst werden, erhalten den Zeitpunkt des Joblaufs als Datum. Bitte beachten Sie dazu den Abschnitt [Bekannte Einschränkungen](#bekannte-einschränkungen).

### Konsistenzprüfung
Die Historie zeigt die Bilderzahl zum Zeitpunkt der letzten Erfassung. Werden Bilder im Dateisystem verändert, ohne dass Goobi dies bemerkt, weicht die Historie von der tatsächlichen Anzahl der Master-Bilder ab, bis der nächtliche Job erneut gelaufen ist. Die optionale Konsistenzprüfung macht solche Abweichungen sichtbar. Sie ist standardmäßig deaktiviert und wird in der Konfiguration aktiviert (siehe [Konfiguration](#konfiguration)). Ist sie deaktiviert, greift das Plugin überhaupt nicht auf das Dateisystem zu.

Bei aktivierter Prüfung vergleicht das Plugin für die Vorgänge der Auswertung die Summe aller erfassten Änderungen mit der Anzahl der Master-Bilder, die tatsächlich im Dateisystem liegen. Vorgänge der Auswertung sind die Vorgänge der ausgewählten Projekte, zu denen im gewählten Zeitraum mindestens eine erfasste Änderung vorliegt. Die Dateien werden so gezählt, wie es der nächtliche Job tut, einschließlich der Dateiendung, die über `historyImageSuffix` in der `goobi_config.properties` festgelegt ist. Eine Warnung entsteht nur, wenn die beiden Zahlen voneinander abweichen. Sie bedeutet, dass der nächste Lauf des nächtlichen Jobs für diesen Vorgang eine Änderung in dieser Höhe erfassen würde.

Die Prüfung arbeitet in zwei Modi:

- **Standardprüfung:** Es werden nur Vorgänge gezählt, bei denen die erfasste Summe von der im Vorgang hinterlegten Bilderzahl abweicht. Das ist schnell, findet aber keine Abweichungen, wenn beide Werte zufällig übereinstimmen.
- **Vollständige Prüfung:** Es werden alle Vorgänge der Auswertung gezählt. Der Modus wird über das Kontrollkästchen `Vollständige Konsistenzprüfung (zählt die Dateien aller Vorgänge)` gewählt. Der Startwert des Kontrollkästchens wird über den Parameter `fullCheckDefault` festgelegt.

Die Warnungen erscheinen unterhalb der Ergebnistabelle im Abschnitt `Konsistenzwarnungen`. Die Tabelle enthält die Vorgangs-ID, den Titel, das Projekt, die erfasste Summe, die tatsächliche Anzahl und die Differenz. Wird nichts gefunden, erscheint ein entsprechender Hinweis. Zwei weitere Hinweise können erscheinen:

- die Anzahl der Vorgänge, die ausgelagert sind und deshalb nicht geprüft wurden,
- die Vorgänge, die wegen eines Fehlers nicht geprüft werden konnten. Die Ursache wird in das Goobi-Log geschrieben.

Die Warnungen gehören zu keinem Monat und verändern die Zahlen in der Tabelle nicht. In der Excel-Datei werden sie auf einem eigenen Blatt `warnings` ausgegeben, das nur vorhanden ist, wenn die Prüfung ausgeführt wurde.

Bitte beachten Sie, dass bei einer vollständigen Prüfung die Dateien jedes Vorgangs der Auswertung gezählt werden und dies während des Seitenaufbaus geschieht. Bei großen Auswertungen, etwa über ein ganzes Jahr, kann das einige Zeit dauern.

Die Prüfung verändert keine Daten und schreibt nicht in die Historie. Wie der nächtliche Job kann sie jedoch den Ordner `images` eines Vorgangs und dessen Master-Ordner (ohne `useMasterDirectory` den Media-Ordner) anlegen, falls diese noch nicht existieren.


## Konfiguration
Die Konfiguration des Plugins erfolgt in der Datei `plugin_intranda_statistics_basel.xml` wie hier aufgezeigt:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<config_plugin>
    <!-- optional, beide Werte sind standardmäßig false -->
    <consistencyCheck enabled="false" fullCheckDefault="false" />
    <category name="Sammlungen">
        <group name="Gruppe 1">
            <project>Projekt A</project>
            <project>Projekt B</project>
            <project>Projekt C</project>
        </group>
        <group name="Gruppe 2">
            <project>Projekt D</project>
            <project>Projekt E</project>
            <project>Projekt F</project>
        </group>
        <group name="Gruppe 3">
            <project>Projekt G</project>
            <project>Projekt H</project>
        </group>
    </category>
    <category name="Säulen">
        <group name="Säule 1">
            <project>Projekt A</project>
            <project>Projekt B</project>
            <project>Projekt C</project>
            <project>Projekt D</project>
            <project>Projekt E</project>
        </group>
        <group name="Säule 2">
            <project>Projekt F</project>
            <project>Projekt G</project>
        </group>
        <group name="Säule 3">
            <project>Projekt H</project>
        </group>
    </category>
</config_plugin>
```

Die folgende Tabelle enthält eine Zusammenstellung der Parameter und ihrer Beschreibungen:

Parameter               | Erläuterung
------------------------|------------------------------------
`consistencyCheck`       | Optional. Konfiguriert die Konsistenzprüfung. Fehlt das Element, ist die Prüfung deaktiviert.
`enabled`               | Attribut von `consistencyCheck`. Aktiviert die Konsistenzprüfung, wenn der Wert `true` lautet. Standard ist `false`.
`fullCheckDefault`      | Attribut von `consistencyCheck`. Legt fest, ob das Kontrollkästchen `Vollständige Konsistenzprüfung` beim Öffnen oder Zurücksetzen der Seite angehakt ist. Standard ist `false`.
`category`              | Definiert eine Anzeigevariante. Der Wert des Attributs `name` muss entweder `Sammlungen` oder `Säulen` lauten, da diese fest im Plugin verankert sind.
`group`                 | Fasst mehrere Projekte zu einer benannten Gruppe zusammen. Der Wert des Attributs `name` wird in der Tabelle als Gruppenbezeichnung angezeigt.
`project`               | Gibt den genauen Namen eines Goobi-Projekts an, das zur übergeordneten Gruppe gehört. Der Name muss exakt mit dem Projektnamen in Goobi übereinstimmen.

Die Projektnamen sind die häufigste Fehlerquelle: Stimmt ein Eintrag `<project>` nicht exakt mit einem in Goobi vorhandenen Projekt überein, so wird er bei der Auswertung stillschweigend übergangen. Sind alle Einträge einer Gruppe betroffen, bleibt die Tabelle ohne Fehlermeldung leer. Prüfen Sie in diesem Fall die Schreibweise der Projektnamen unter `Administration` > `Projekte`.


## Bekannte Einschränkungen
Da das Plugin die Bilderzahl-Historie auswertet, gelten die folgenden Punkte:

- **Datierung durch den nächtlichen Job:** Änderungen, die nur vom nächtlichen Job erfasst werden, erhalten den Zeitpunkt seines Laufs als Datum. Da der Job standardmäßig um Mitternacht läuft, werden Änderungen des letzten Tages eines Monats dem 1. des Folgemonats zugeordnet. Dies lässt sich auf zwei Wegen vermeiden. Bevorzugt aktivieren Sie die Einstellung `Metadatenindex beim Abschließen aktualisieren` an dem Schritt, der die Bildbearbeitung abschließt, sodass die Anzahl beim Abschließen des Schritts erfasst wird. Alternativ legen Sie den Job in der `goobi_config.properties` auf den Abend, zum Beispiel mit `dailyHistoryAnalyser=0 0 22 * * ?`.
- **Keine Daten ohne den nächtlichen Job:** Ist `dailyHistoryAnalyser` leer, ist der Job deaktiviert und es werden auf diesem Weg keine Daten erfasst. War er eine Zeit lang deaktiviert, erhalten alle Änderungen dieser Zeit das Datum des nächsten Laufs.
- **Monate vor der ersten Erfassung:** Beim ersten Lauf des Jobs für einen Vorgang werden alle vorhandenen Bilder auf einmal erfasst. Monate, bevor der Job aktiv war oder bevor er einen Vorgang zum ersten Mal gesehen hat, lassen sich nicht rekonstruieren.
- **Ordner:** Ist `useMasterDirectory` ausgeschaltet, zählt Goobi den Media-Ordner als Master-Ordner. Die Historie hält nicht fest, welcher Ordner gezählt wurde, etwa wenn ein Ersatzordner verwendet wurde.
- **Gelöschte Vorgänge:** Wird ein Vorgang gelöscht, bleiben seine Historieneinträge erhalten, der Vorgang selbst wird aber nicht mehr gefunden. Er verschwindet daher aus vergangenen Monaten.
- **Verschobene Vorgänge:** Wird ein Vorgang in ein anderes Projekt verschoben, wandern alle seine vergangenen Monate mit.
- **Doppelte Einträge:** Der nächtliche Job entfernt identische doppelte Historieneinträge (gleiches Datum und gleicher Wert) und erfasst die Differenz beim nächsten Lauf erneut, mit einem neuen Datum.
- **Prozentwerte:** Monate mit negativer Veränderung können zu Prozentwerten unter 0 % oder über 100 % führen.
- **Gruppennamen:** Kommt ein Gruppenname innerhalb einer Kategorie mehrfach vor, werden diese Gruppen zusammengeführt.
- **Vergleich zur Vorgängerversion:** Die alte Auswertung verwendete das genaue Abschlussdatum des gewählten Schritts und hatte daher kein Mitternachtsproblem. Dieses Datum wurde jedoch durch Zurücksetzen und Korrekturen überschrieben, und als Seitenzahl galt die aktuelle Bilderzahl des Vorgangs statt der Zahl zum damaligen Zeitpunkt. Die Zahlen für vergangene Zeiträume weichen daher von Berichten ab, die mit der alten Version erstellt wurden.
