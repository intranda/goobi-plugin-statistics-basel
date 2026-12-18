---
title: Gescannte Seiten pro Monat
identifier: intranda_statistics_scanned_pages
description: Statistik-Plugin zur projektübergreifenden Auswertung von Digitalisierungsleistungen nach frei konfigurierbaren Kategorien
published: true
keywords:
    - Goobi workflow
    - Plugin
    - Statistics Plugin
---

## Einführung
Dieses Statistik-Plugin ermöglicht die Auswertung von Digitalisierungsleistungen über mehrere Goobi-Projekte hinweg. Es zählt dabei nicht abgeschlossene Arbeitsschritte, sondern die Veränderung der Anzahl der Master-Bilder pro Monat, die aus der Bilderzahl-Historie der Vorgänge ermittelt wird. Die Ergebnisse werden gruppiert nach frei konfigurierbaren Kategorien, die aus benannten Projektgruppen bestehen, als Tabelle dargestellt, die für jeden Monat die Anzahl der digitalisierten Seiten und den prozentualen Anteil ausweist. Die Ergebnisse können zusätzlich als Excel-Datei heruntergeladen werden.


## Installation
Um das Plugin nutzen zu können, müssen folgende Dateien installiert werden:

```bash
/opt/digiverso/goobi/plugins/statistics/plugin-statistics-scanned-pages-base.jar
/opt/digiverso/goobi/plugins/GUI/plugin-statistics-scanned-pages-gui.jar
/opt/digiverso/goobi/config/plugin_intranda_statistics_scanned_pages.xml
```


## Berechtigungen
Das Plugin ist zugriffsbeschränkt. Fehlt einem Nutzer die erforderliche Rolle, so ist die Seite zwar erreichbar, zeigt aber statt der Auswertung einen entsprechenden Hinweis an:

![Hinweis bei fehlender Berechtigung](screen1_de.png)

Damit ein Nutzer das Plugin verwenden kann, muss seine Nutzergruppe über die folgenden Rollen verfügen:

| Berechtigung | Beschreibung |
|---|---|
| `Plugin_statistics_scanned_pages` | Ermöglicht den Zugriff auf das Plugin `Gescannte Seiten pro Monat` und die Auswertung projektübergreifender Digitalisierungsleistungen. |
| `Statistics_Menu` | Blendet das Menü `Statistik` ein. Ohne diese Rolle ist das Plugin nicht erreichbar. |
| `Statistics_Plugins` | Blendet innerhalb des Menüs `Statistik` die Statistik-Plugins ein. |

Um die Rollen einer Nutzergruppe zuzuweisen, öffnen Sie die Goobi-Verwaltungsoberfläche und navigieren Sie zu `Administration` > `Benutzergruppen`. Wählen Sie die gewünschte Gruppe aus oder legen Sie eine neue an. Die beiden Rollen `Statistikmenü` und `Statistikplugins` lassen sich direkt aus der Liste der verfügbaren Rechte übernehmen. Die plugin-eigene Rolle `Plugin_statistics_scanned_pages` tragen Sie in das Feld `Individuelles Recht hinzufügen` ein und bestätigen die Eingabe:

![Zuweisung der benötigten Rollen an eine Benutzergruppe](screen2_de.png)

Nach dem Speichern erscheint die Rolle in der Liste der zugewiesenen Rechte. Da für individuell vergebene Rechte keine Übersetzung hinterlegt ist, wird sie dort als `rights_Plugin_statistics_scanned_pages` angezeigt.

Bitte beachten Sie, dass Nutzer mit Superadmin-Status sämtliche Rechteprüfungen umgehen. Für sie ist das Plugin auch dann sichtbar, wenn die Rolle nicht zugewiesen wurde.


## Überblick und Funktionsweise
Wenn das Plugin korrekt installiert und konfiguriert wurde, ist es innerhalb des Menüpunkts `Statistik` zu finden.

Im Bereich `Auswahl` legen Sie fest, was ausgewertet werden soll:

| Feld | Erläuterung |
|---|---|
| `Zeitraum von` | Optional. Begrenzt die Auswertung auf Änderungen, die ab diesem Datum erfasst wurden. |
| `Zeitraum bis` | Optional. Begrenzt die Auswertung auf Änderungen, die bis zu diesem Datum erfasst wurden. Der gesamte Tag wird mit einbezogen. |
| `Typ` | Pflichtfeld. Bestimmt, nach welcher der konfigurierten Kategorien gruppiert wird. Jede Kategorie ist eine Auswahlmöglichkeit, in der Reihenfolge der Konfiguration. Die erste ist vorausgewählt. |

Ist die Konsistenzprüfung in der Konfiguration aktiviert, enthält der Bereich `Auswahl` zusätzlich das Kontrollkästchen `Vollständige Konsistenzprüfung (zählt die Dateien aller Vorgänge)`. Es wird im Abschnitt [Konsistenzprüfung](#konsistenzprüfung) beschrieben.

Beide Datumsfelder sind unabhängig voneinander verwendbar, und beide Datumsangaben sind inklusiv. Bleiben sie leer, so wird der gesamte vorhandene Zeitraum ausgewertet.

Die Monatsspalten zeigen, wie viele Master-Bilder in dem jeweiligen Monat hinzugekommen sind. Die Auswertung hängt nicht von Arbeitsschritten ab: Es spielt keine Rolle, welcher Schritt abgeschlossen wurde oder wie oft Schritte erneut durchlaufen wurden.

### Auswertung nach Kategorie
Die unter `Typ` gewählte Kategorie bestimmt, wie die Projekte gruppiert werden. Jede Gruppe erscheint als fett gedruckte Zeile mit den summierten Werten, darunter stehen die einzelnen Projekte der Gruppe. Für jeden Monat werden die Seitenzahl und der prozentuale Anteil am Gesamtvolumen des jeweiligen Monats ausgewiesen. Die Spalte `Gesamt` am rechten Rand summiert über den gewählten Zeitraum.

![Auswertung nach Kategorie](screen3_de.png)

Da ein Projekt in jeder Kategorie unterschiedlichen Gruppen zugeordnet sein kann, lässt sich derselbe Datenbestand durch den Wechsel des `Typs` aus mehreren Blickwinkeln betrachten — etwa einmal nach Materialart und einmal nach organisatorischer Zuordnung.

![Auswertung mit einer anderen Kategorie](screen4_de.png)

Unterhalb der Tabelle steht die gesamte Auswertung über die Schaltfläche `Excel herunterladen` als Excel-Datei zur Verfügung. Die Excel-Datei enthält dieselben Zahlen wie die Seite, als Werte ohne Formeln.

### Sprache der Ausgabe
Die Monatsnamen, die Bezeichnung der Summe, die Überschrift der Projektspalte und die Zahlenformate richten sich nach der Sprache der Goobi-Oberfläche. Das gilt für die Seite genauso wie für die Excel-Datei. `Deutsch (CH)` formatiert Zahlen wie `Deutsch`. Die Bezeichnung der Summe und die Überschrift der Projektspalte stammen aus den Sprachdateien von Goobi. Die Namen von Kategorien, Gruppen und Projekten werden genau so angezeigt, wie sie in der Konfiguration stehen, und nie übersetzt.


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

Die Warnungen erscheinen in einem eigenen roten Kasten `Konsistenzwarnungen` unterhalb der Ergebnisse. Der Kasten erscheint nur, wenn die Prüfung etwas findet. Er enthält eine Tabelle mit der Vorgangs-ID, dem Titel, dem Projekt, der erfassten Summe, der tatsächlichen Anzahl und der Differenz. Zwei weitere Hinweise können im Kasten erscheinen:

- die Anzahl der Vorgänge, die ausgelagert sind und deshalb nicht geprüft wurden,
- die Vorgänge, die wegen eines Fehlers nicht geprüft werden konnten. Die Ursache wird in das Goobi-Log geschrieben.

Die Warnungen gehören zu keinem Monat und verändern die Zahlen in der Tabelle nicht. In der Excel-Datei werden sie auf einem eigenen Blatt `warnings` ausgegeben, das nur vorhanden ist, wenn die Prüfung ausgeführt wurde.

Bitte beachten Sie, dass bei einer vollständigen Prüfung die Dateien jedes Vorgangs der Auswertung gezählt werden und dies während des Seitenaufbaus geschieht. Bei großen Auswertungen, etwa über ein ganzes Jahr, kann das einige Zeit dauern.

Die Prüfung verändert keine Daten und schreibt nicht in die Historie. Wie der nächtliche Job kann sie jedoch den Ordner `images` eines Vorgangs und dessen Master-Ordner (ohne `useMasterDirectory` den Media-Ordner) anlegen, falls diese noch nicht existieren.


## Konfiguration
Die Konfiguration des Plugins erfolgt in der Datei `plugin_intranda_statistics_scanned_pages.xml` wie hier aufgezeigt:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<config_plugin>
    <!-- optional, both values default to false: enabled switches on the consistency check (counts files, may create image folders),
         fullCheckDefault pre-selects the full check that counts the files of every process -->
    <consistencyCheck enabled="false" fullCheckDefault="false" />
    <category name="Collections">
        <group name="Manuscripts">
            <project>Manuscripts A</project>
            <project>Manuscripts B</project>
        </group>
        <group name="Prints">
            <project>Prints A</project>
            <project>Prints B</project>
            <project>Prints C</project>
        </group>
        <group name="Photographs">
            <project>Photographs A</project>
            <project>Photographs B</project>
        </group>
    </category>
    <category name="Departments">
        <group name="Special collections">
            <project>Manuscripts A</project>
            <project>Manuscripts B</project>
            <project>Photographs A</project>
            <project>Photographs B</project>
        </group>
        <group name="Library">
            <project>Prints A</project>
            <project>Prints B</project>
            <project>Prints C</project>
        </group>
    </category>
</config_plugin>
```

Es können beliebig viele Einträge `category` konfiguriert werden. Jeder wird unter `Typ` zu einer Auswahlmöglichkeit, in der Reihenfolge der Konfiguration, und die erste ist vorausgewählt. Kategorien, Gruppen und Projekte werden so angezeigt, wie sie konfiguriert sind. Mehrfach vorkommende Gruppennamen innerhalb einer Kategorie werden zusammengeführt: Die Projekte werden in der Reihenfolge der Konfiguration ergänzt, und jedes Projekt wird nur einmal gezählt. Mehrfach vorkommende Kategorienamen werden auf die gleiche Weise zusammengeführt. Eine Kategorie ohne `name` wird übersprungen. Ist gar keine Kategorie konfiguriert, zeigt das Plugin eine Fehlermeldung an.

Die folgende Tabelle enthält eine Zusammenstellung der Parameter und ihrer Beschreibungen:

Parameter               | Erläuterung
------------------------|------------------------------------
`consistencyCheck`       | Optional. Konfiguriert die Konsistenzprüfung. Fehlt das Element, ist die Prüfung deaktiviert.
`enabled`               | Attribut von `consistencyCheck`. Aktiviert die Konsistenzprüfung, wenn der Wert `true` lautet. Standard ist `false`.
`fullCheckDefault`      | Attribut von `consistencyCheck`. Legt fest, ob das Kontrollkästchen `Vollständige Konsistenzprüfung` beim Öffnen oder Zurücksetzen der Seite angehakt ist. Standard ist `false`.
`category`              | Definiert eine Kategorie, die unter `Typ` zur Auswahl angeboten wird. Der Wert des Attributs `name` ist die Bezeichnung der Auswahlmöglichkeit. Es sind beliebig viele Kategorien möglich.
`group`                 | Fasst mehrere Projekte zu einer benannten Gruppe zusammen. Der Wert des Attributs `name` wird in der Tabelle als Gruppenbezeichnung angezeigt. Gruppen mit gleichem Namen innerhalb einer Kategorie werden zusammengeführt.
`project`               | Gibt den genauen Namen eines Goobi-Projekts an, das zur übergeordneten Gruppe gehört. Der Name muss exakt mit dem Projektnamen in Goobi übereinstimmen.

Die Projektnamen sind die häufigste Fehlerquelle: Stimmt ein Eintrag `<project>` nicht mit dem Namen eines Projekts in Goobi überein (Groß- und Kleinschreibung spielen keine Rolle), wird das Projekt ohne Fehlermeldung in jedem Monat mit 0 Seiten angezeigt. Hat kein konfiguriertes Projekt im gewählten Zeitraum Daten, zeigt das Plugin die Fehlermeldung `Keine Daten gefunden`. Prüfen Sie in beiden Fällen die Schreibweise der Projektnamen unter `Administration` > `Projekte`.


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
- **Gruppennamen:** Kommt ein Gruppenname innerhalb einer Kategorie mehrfach vor, werden diese Gruppen zusammengeführt. Das Gleiche gilt für mehrfach vorkommende Kategorienamen.
- **Vergleich zur Vorgängerversion:** Die alte Auswertung verwendete das genaue Abschlussdatum des gewählten Schritts und hatte daher kein Mitternachtsproblem. Dieses Datum wurde jedoch durch Zurücksetzen und Korrekturen überschrieben, und als Seitenzahl galt die aktuelle Bilderzahl des Vorgangs statt der Zahl zum damaligen Zeitpunkt. Die Zahlen für vergangene Zeiträume weichen daher von Berichten ab, die mit der alten Version erstellt wurden.


## Umstieg vom Basel-Statistik-Plugin
Dieses Plugin ist das frühere Basel-Statistik-Plugin unter neuem Namen. Die alten Namen werden nicht mehr unterstützt, daher sind folgende Schritte nötig:

1. Entfernen Sie die alten Dateien `plugin-statistics-basel-base.jar` und `plugin-statistics-basel-gui.jar` und installieren Sie die neuen Dateien `plugin-statistics-scanned-pages-base.jar` und `plugin-statistics-scanned-pages-gui.jar` (siehe [Installation](#installation)).
2. Benennen Sie die Konfigurationsdatei `plugin_intranda_statistics_basel.xml` in `plugin_intranda_statistics_scanned_pages.xml` um.
3. Weisen Sie den Nutzergruppen das neue Recht `Plugin_statistics_scanned_pages` zu. Das alte Recht `Plugin_statistics_basel` wird nicht mehr ausgewertet.

Eine bestehende Konfiguration funktioniert unverändert. Die Reihenfolge der Auswahlmöglichkeiten und die Vorauswahl richten sich jetzt nach der Reihenfolge der Kategorien in der Konfigurationsdatei (bisher stand `Sammlungen` immer zuerst und war vorausgewählt), und jede `<category>` der Datei wird zur Auswahl angeboten. Ein Unterschied: Gruppennamen, die innerhalb einer Kategorie mehrfach vorkommen, werden jetzt zusammengeführt. Bisher blieb nur eine dieser Gruppen erhalten. Die Zahlen für solche Gruppen können daher höher ausfallen als bisher.
