# TeamPlaner – Handbuch

Mit TeamPlaner plant ein Team seine Projekte, Aufgaben und kleinen Erledigungen.
Dieses Handbuch richtet sich an alle, die damit arbeiten. Kapitel 12 ist nur für Administratoren.
Wie man die Anwendung installiert und startet, steht in der [README](README.md).

## Inhalt

1. [Erste Schritte](#1-erste-schritte)
2. [Was gehört wohin?](#2-was-gehört-wohin)
3. [Mein Tag](#3-mein-tag)
4. [Aufgaben](#4-aufgaben)
5. [Schnelleingabe](#5-schnelleingabe)
6. [Board](#6-board)
7. [Zeitplan](#7-zeitplan)
8. [Todos](#8-todos)
9. [Dashboard und Kalender](#9-dashboard-und-kalender)
10. [Projekte, Teams, Mitarbeiter und Tags](#10-projekte-teams-mitarbeiter-und-tags)
11. [Suchen, Tastatur und Darstellung](#11-suchen-tastatur-und-darstellung)
12. [Für Administratoren](#12-für-administratoren)
13. [Häufige Fragen](#13-häufige-fragen)

---

## 1. Erste Schritte

1. **Anmelden:** Öffne die Adresse, die du vom Administrator bekommen hast, und melde dich mit Benutzername und Passwort an.
2. **Passwort ändern:** Klicke unten links auf deinen Namen. Im Profil legst du ein eigenes Passwort mit mindestens 8 Zeichen fest. Andere Geräte werden dabei abgemeldet.
3. **Sagen, wer du bist:** Öffne *Mein Tag* und wähle deinen Eintrag in der Mitarbeiterliste. Danach zeigt die Seite deine Aufgaben. Ändern lässt sich das jederzeit im Profil.

Auf dem Smartphone ist das Menü eingeklappt und öffnet sich über das Menüsymbol oben.

### Was darf ich?

Das hängt von deiner Rolle ab. Sie steht in deinem Profil.

| Rolle | Rechte |
|-------|--------|
| **Leser** | alles in der eigenen Organisation ansehen, das eigene Profil und Dashboard anpassen |
| **Manager** | zusätzlich alles anlegen, ändern und löschen |
| **Admin** | zusätzlich Benutzer, Organisationen, Audit-Log und Sicherung |

Als Leser siehst du die Knöpfe zum Anlegen und Ändern nicht, die in diesem Handbuch vorkommen.

---

## 2. Was gehört wohin?

| Begriff | Wofür |
|---------|-------|
| **Projekt** | Ein Vorhaben mit mehreren Aufgaben, zum Beispiel „Umzug in die Cloud“ |
| **Aufgabe** | Arbeit, für die eine Person zuständig ist. Sie kann zu einem Projekt gehören, muss aber nicht. |
| **Checkliste** | Die Teilschritte einer Aufgabe |
| **Todo** | Eine kleine Erledigung für das ganze Team, ohne zuständige Person. Todos können sich wiederholen. |
| **Team** | Eine Gruppe von Mitarbeitern |
| **Tag** | Ein farbiges Schlagwort, mit dem du Aufgaben über Projekte hinweg ordnest |

**Mitarbeiter oder Benutzer?** Ein *Mitarbeiter* ist jemand, dem man Aufgaben zuweist. Ein *Benutzer* ist ein Zugang zur Anmeldung. Beides wird getrennt angelegt und unter *Mein Tag* oder im Profil verbunden.

---

## 3. Mein Tag

![Mein Tag mit den Aufgaben für heute und den nächsten Tagen](docs/handbuch/mein-tag.png)

Hier stehen deine offenen Aufgaben nach Dringlichkeit: *Überfällig*, *Heute*, *In den nächsten 7 Tagen*, *Später* und *Ohne Termin*.
Der Ring oben rechts zeigt, wie viel du für heute schon geschafft hast.

- **Erledigen:** Klicke auf den Kreis vor der Aufgabe. Unter *Heute erledigt* kannst du sie wieder öffnen.
- **Anfangen oder verschieben:** Das Menü **…** setzt die Aufgabe auf „In Bearbeitung“ oder gibt ihr ein neues Datum.
- **Neue Aufgabe:** Was du oben eintippst, wird dir zugewiesen und ist heute fällig, wenn du nichts anderes angibst.
- **Abhängigkeiten:** Du siehst, worauf du wartest und wer auf dich wartet.

Rechts stehen die fälligen Todos des Teams.

---

## 4. Aufgaben

### Anlegen und ändern

*Neue Aufgabe* öffnet das Formular. Pflicht sind Titel, Priorität und Status. Schneller geht es mit der [Schnelleingabe](#5-schnelleingabe).

- **Status:** Offen, In Bearbeitung, Abgeschlossen. Er lässt sich direkt in der Liste, auf der Aufgabenseite und auf dem Board ändern.
- **Priorität:** Niedrig, Mittel, Hoch, Kritisch.
- **Beginn und Fällig am:** Ohne Fälligkeit fehlt die Aufgabe im Kalender und wird im Zeitplan nur unter *Noch nicht eingeplant* geführt.

### Die Liste

Dringendes steht oben, überfällige Aufgaben sind rot hinterlegt. Ein Klick auf eine Spaltenüberschrift sortiert um.
Alle Filter lassen sich kombinieren. Die Adresse im Browser enthält die Filter, du kannst sie also als Lesezeichen speichern oder weitergeben.

Was seit über acht Wochen erledigt ist, wird ausgeblendet. *Auch zeigen* am Ende der Liste holt es zurück.

**CSV** lädt die Aufgaben als Tabelle herunter. Deine Filter gelten auch dafür, lange Erledigtes ist immer dabei. Den Knopf gibt es auch bei Projekten, Mitarbeitern und Todos.

### Die Aufgabenseite

![Eine Aufgabe mit Checkliste, Abhängigkeiten und Kommentaren](docs/handbuch/aufgabe.png)

**Checkliste**
- Tippe einen Punkt ein und drücke Enter. Du kannst auch eine ganze Liste einfügen, dann wird jede Zeile ein Punkt.
- Klicke auf einen Text, um ihn zu ändern. Enter speichert, Escape verwirft.
- Zum Umordnen ziehst du einen Punkt am Griff links oder wählst den Griff aus und nimmst die Pfeiltasten ↑ und ↓.
- Nach dem Löschen erscheint kurz *Rückgängig*.
- Sind alle Punkte abgehakt, bleibt die Aufgabe trotzdem offen. Den Status änderst du selbst.

**Abhängigkeiten:** Unter *Blocker auswählen* legst du fest, welche Aufgabe vorher fertig sein muss. Das ist ein Hinweis und keine Sperre: Du kannst die Aufgabe trotzdem abschließen. Zwei Aufgaben können nicht gegenseitig aufeinander warten.

**Kommentare** stehen mit Namen und Zeitpunkt unter der Aufgabe. Internetadressen werden anklickbar.

---

## 5. Schnelleingabe

![Schnelleingabe mit erkannten Angaben unter dem Feld](docs/handbuch/schnelleingabe.png)

Schreibe alles in eine Zeile, zum Beispiel:

> Angebot schreiben bis Freitag !hoch @Anna #Kunde +Relaunch

Unter dem Feld siehst du sofort, was erkannt wurde. **Enter** legt die Aufgabe an, **Tab** übernimmt einen Vorschlag.

| Zeichen | Bedeutung | Beispiel |
|---------|-----------|----------|
| `!` | Priorität | `!hoch` |
| `@` | Mitarbeiter, mit `@ich` du selbst | `@Anna` |
| `#` | Tag, auch mehrere | `#Kunde #Text` |
| `+` | Projekt | `+Relaunch` |

Der Anfang eines Namens genügt, solange er eindeutig ist. Personen, Tags und Projekte müssen schon angelegt sein. Sonst bleibt die Angabe im Titel stehen, und du bekommst einen Hinweis.

**Termine** erkennt das Feld am Anfang, am Ende oder nach „bis“:

| Eingabe | Fällig |
|---------|--------|
| `heute`, `morgen`, `übermorgen` | an diesem Tag |
| `Freitag` | am nächsten Freitag; ist heute Freitag, in einer Woche |
| `nächste Woche`, `nächste Woche Mittwoch` | Montag oder Mittwoch der nächsten Woche |
| `in 3 Tagen`, `in 2 Wochen`, `in einem Monat` | entsprechend später |
| `15.1.`, `15. Januar`, `15.1.2027` | an diesem Datum |
| `Monatsende`, `nächsten Monat` | am letzten Tag dieses oder am ersten Tag des nächsten Monats |

„Plan für morgen“ bleibt ein Titel. Uhrzeiten kennt TeamPlaner nicht, auch sie bleiben im Titel stehen.

Bei [Todos](#8-todos) gibt es dasselbe Feld. Dort funktionieren Priorität und Termin, dazu Wiederholungen: `täglich`, `jede Woche`, `jeden Montag`, `monatlich`.

---

## 6. Board

![Board mit den Spalten Offen, In Bearbeitung und Abgeschlossen](docs/handbuch/board.png)

Das Board zeigt Aufgaben als Karten in drei Spalten. Ziehe eine Karte in eine andere Spalte, um ihren Status zu ändern.
Auf dem Touchscreen hältst du die Karte erst kurz gedrückt. Rot umrandete Karten sind überfällig.

---

## 7. Zeitplan

![Zeitplan mit Balken, Abhängigkeiten und der Linie für heute](docs/handbuch/zeitplan.png)

Jede Aufgabe mit Fälligkeit ist ein Balken, geordnet nach Projekten. Pfeile zeigen Abhängigkeiten. Ein roter Pfeil heißt, dass die Termine nicht zusammenpassen.
Die Fahne markiert, wann das Projekt fällig ist.

| Ziel | Maus | Tastatur (Balken ausgewählt) |
|------|------|------------------------------|
| Aufgabe verschieben | Balken ziehen | ← → |
| Fälligkeit ändern | rechtes Ende ziehen | Umschalt + ← → |
| Beginn ändern | linkes Ende ziehen | – |
| Abbrechen | Escape | Escape |
| Aufgabe öffnen | Balken anklicken | Enter |

Nach dem Ändern kannst du *Rückgängig* wählen. Auf dem Touchscreen wischst du nur durch den Plan, Termine änderst du dort im Formular.

- Läuft ein Balken links blass aus, ist kein Beginn eingetragen. Er startet dann am Tag, an dem die Aufgabe angelegt wurde.
- Unter *Noch nicht eingeplant* stehen Aufgaben ohne Fälligkeit. Ein Datum und *Einplanen* genügen.
- *Tage*, *Wochen* und *Monate* ändern den Maßstab, *Heute* springt zurück.

---

## 8. Todos

Todos sind kleine Erledigungen, die alle im Team sehen.

- **Priorität** ist eine Zahl: 1 ist am wichtigsten. In der Schnelleingabe geht auch `!hoch` (2) oder `!niedrig` (4).
- **Wiederholung** ist täglich, wöchentlich oder monatlich. Sobald du ein solches Todo erledigst, entsteht das nächste. Verpasste Termine werden übersprungen.
- Mit den Knöpfen oben zeigst du nur offene, erledigte, überfällige oder heute fällige Todos.

---

## 9. Dashboard und Kalender

![Dashboard mit Kennzahlen, heute fälligen Aufgaben und Auslastung](docs/handbuch/dashboard.png)

Das **Dashboard** fasst alles zusammen: Kennzahlen, heute fällige Aufgaben, Todos, zuletzt angelegte Aufgaben und die Auslastung von Mitarbeitern und Teams.
Mit *Anpassen* verschiebst du die Kacheln und änderst ihre Größe, danach *Speichern*. Die Anordnung gilt nur für dich.

Der **Kalender** zeigt je Monat, wann Projekte, Aufgaben und Todos fällig sind. Überfälliges ist rot, Erledigtes durchgestrichen. Ein Klick öffnet den Eintrag.

**Zahlen im Menü:** Bei *Mein Tag* stehen deine Aufgaben für heute samt überfälligen, bei *Aufgaben* alle überfälligen und bei *Todos* alle offenen.

---

## 10. Projekte, Teams, Mitarbeiter und Tags

- **Projekte** haben Status, Team, Fälligkeit und Farbe. Die Projektseite zeigt Fortschritt, Beteiligte und Aufgaben. Im Feld *Projektmanagement-Link* kannst du auf ein anderes Werkzeug wie Jira verweisen.
- **Teams** zeigen Mitglieder, Projekte und Auslastung. Auf der Teamseite weist du Mitarbeiter zu, die noch in keinem Team sind.
- **Mitarbeiter** haben Kontaktdaten, Rolle und Team. Die Rolle ist hier nur eine Beschreibung wie „Designerin“ und ändert keine Rechte.
- **Tags** legst du mit Name und Farbe an und vergibst sie im Aufgabenformular.

Auf Team- und Mitarbeiterseiten gibt es **Notizen**. Alle in der Organisation können sie lesen.

**E-Mail-Erinnerungen:** Um 8 Uhr bekommt jeder Mitarbeiter eine E-Mail zu seinen offenen Aufgaben, die heute oder gestern fällig waren. Dazu muss seine Adresse eingetragen, das Häkchen für Erinnerungen gesetzt und der E-Mail-Versand eingerichtet sein.

### Was passiert beim Löschen?

Löschen lässt sich nicht rückgängig machen.

| Gelöscht wird | Folge |
|---------------|-------|
| **Projekt** | **Alle Aufgaben des Projekts werden mitgelöscht.** Soll nur Schluss sein, setze den Status auf „Abgeschlossen“. |
| Aufgabe | Checkliste und Kommentare sind ebenfalls weg |
| Team | Mitarbeiter und Projekte bleiben, haben aber kein Team mehr; Notizen sind weg |
| Mitarbeiter | Seine Aufgaben bleiben, sind aber niemandem zugewiesen; Notizen sind weg |
| Tag | Verschwindet von allen Aufgaben, die Aufgaben bleiben |

---

## 11. Suchen, Tastatur und Darstellung

![Schnellsuche mit Treffern und der Möglichkeit, etwas anzulegen](docs/handbuch/schnellsuche.png)

**Strg + K** öffnet von jeder Seite aus die Schnellsuche. Damit findest du Einträge, springst zu einer Seite („kal“ für Kalender) oder legst den getippten Text als Aufgabe oder Todo an. Dabei gelten die Regeln der [Schnelleingabe](#5-schnelleingabe).

| Taste | Wirkung |
|-------|---------|
| Strg + K oder `/` | Schnellsuche öffnen |
| ↑ ↓ | Treffer wählen |
| Enter | Treffer öffnen |
| Strg + Enter | Treffer in neuem Tab öffnen |
| Esc | Schließen |

Unten in der Seitenleiste wählst du **helles Design**, **dunkles Design** oder die Einstellung deines Systems.

---

## 12. Für Administratoren

### Einrichten

1. **Passwort von `admin` ändern.** Das ist wichtig, denn das Startpasswort ist bekannt, wenn beim ersten Start keines vorgegeben wurde.
2. **Beispieldaten entfernen.** Eine neue Installation enthält Beispiele: Teams, Mitarbeiter, Projekte, Aufgaben und Todos.
3. **Teams und Mitarbeiter anlegen.**
4. **Benutzer anlegen** und die Zugangsdaten weitergeben.

### Benutzer

- Jeder Benutzer gehört zu genau einer Organisation. Organisation und Benutzername lassen sich später nicht ändern.
- Die Rollen heißen im Formular `ADMIN`, `MANAGER` und `LESER`.
- Verlässt jemand das Team, **deaktiviere** den Benutzer. Wer Kommentare geschrieben hat, kann nicht gelöscht werden.
- Bei einem vergessenen Passwort setzt du in der Benutzerliste ein neues.
- Änderungen an Rolle, Passwort oder Sperre beenden laufende Sitzungen sofort.
- Den eigenen Zugang kannst du weder deaktivieren noch löschen noch herabstufen.

### Organisationen

Organisationen sind vollständig voneinander getrennt, niemand sieht Projekte oder Aufgaben einer anderen. Benutzer, Organisationen, Audit-Log und Sicherung gelten für Admins dagegen über alle Organisationen hinweg. Vergib diese Rolle deshalb sparsam.
Löschen lässt sich eine Organisation nur, wenn sie leer ist.

### Audit-Log

Zeigt die letzten 500 protokollierten Änderungen über alle Organisationen hinweg: wer wann was angelegt, geändert oder gelöscht hat.

### Sicherung

*Backup erstellen und herunterladen* speichert den gesamten Datenbestand in einer Datei. Mach das regelmäßig und vor jeder Aktualisierung.
Die Datei enthält alle Organisationen und Benutzerkonten, bewahre sie geschützt auf.

**Das Hochladen einer Sicherung ändert noch keine Daten.** Eingespielt wird sie von Hand bei gestoppter Anwendung. Die Schritte erscheinen nach dem Hochladen und stehen auch in der [README](README.md#sichern-und-wiederherstellen).

---

## 13. Häufige Fragen

**Ich kann mich nicht anmelden.**
Nach 10 falschen Versuchen ist die Anmeldung für 5 Minuten gesperrt. Hilft Warten nicht, kann ein Administrator ein neues Passwort setzen.

**Ich wurde plötzlich abgemeldet.**
Dein Passwort, deine Rolle oder dein Zugang wurde geändert, oder du warst länger nicht aktiv. Melde dich neu an.

**Mir fehlen Knöpfe zum Anlegen oder Bearbeiten.**
Du hast die Rolle Leser. Ein Administrator kann das ändern.

***Mein Tag* zeigt nicht meine Aufgaben.**
Prüfe im Profil, ob dein Konto mit dem richtigen Mitarbeiter verbunden ist.

**Eine Aufgabe ist verschwunden.**
Prüfe zuerst die Filter. Ist sie seit über acht Wochen erledigt, hilft *Auch zeigen*. Sonst wurde sie gelöscht, vielleicht zusammen mit ihrem Projekt.

**Eine Aufgabe fehlt im Kalender oder Zeitplan.**
Sie hat keine Fälligkeit.

**Es kommen keine Erinnerungen.**
Siehe *E-Mail-Erinnerungen* in [Kapitel 10](#10-projekte-teams-mitarbeiter-und-tags).
