# TeamPlaner

Team- und Aufgabenverwaltung – Spring Boot + Thymeleaf + Bootstrap 5 + H2

## Voraussetzungen

| Tool | Version |
|------|---------|
| Java JDK | 17+ |
| Maven | 3.8+ |

## Schnellstart

```bash
# Repository klonen oder entpacken, dann:
mvn spring-boot:run

# Mit Dev-Profil (H2-Konsole und SQL-Ausgabe):
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Anwendung läuft unter: **http://localhost:8080**

Beim ersten Start entsteht der Benutzer `admin`. Sein Passwort kommt aus der Umgebungsvariable
`ADMIN_INITIAL_PASSWORD`; ohne sie gilt das Vorgabepasswort aus `DataInitializer`.
Bitte danach gleich unter *Profil* ändern.

## Rollen

| Rolle | Darf |
|-------|------|
| `ADMIN` | alles, dazu Benutzer, Organisationen, Audit-Log und Sicherung |
| `MANAGER` | alle Einträge der eigenen Organisation lesen und ändern |
| `LESER` | alle Einträge der eigenen Organisation lesen |

Jeder Benutzer gehört zu einer Organisation und sieht nur deren Daten.
Wird ein Konto gesperrt, seine Rolle geändert oder sein Passwort zurückgesetzt, enden seine laufenden Sitzungen sofort.

## Funktionen

| Bereich | URL | Beschreibung |
|---------|-----|--------------|
| Dashboard | `/` | Kennzahlen, Diagramme, Aktivitätsfeed; Kacheln frei anordenbar |
| Kalender | `/kalender` | Fälligkeiten von Projekten, Aufgaben und Todos je Monat |
| Teams | `/teams` | Teams mit Mitgliedern, Auslastung und Notizen |
| Mitarbeiter | `/mitarbeiter` | Mitarbeiter mit Team-Zuordnung und Notizen |
| Projekte | `/projekte` | Projekte mit Fortschrittsanzeige und Link ins externe PM-Tool |
| Aufgaben | `/aufgaben` | Aufgaben mit Filtern, Tags, Kommentaren und Abhängigkeiten |
| Kanban-Board | `/aufgaben/board` | Status per Drag & Drop ändern |
| Todos | `/todos` | Aufgabenliste mit Prioritäten und Wiederholungen |
| Tags | `/tags` | Farbige Schlagworte für Aufgaben |
| Suche | `/suche?q=…` | Aufgaben, Projekte und Mitarbeiter durchsuchen |
| Profil | `/profil` | Eigenes Passwort ändern |
| Benutzer | `/benutzer` | Benutzerverwaltung (nur `ADMIN`) |
| Organisationen | `/organisationen` | Mandanten verwalten (nur `ADMIN`) |
| Audit-Log | `/audit` | Letzte Änderungen (nur `ADMIN`) |
| Sicherung | `/admin/backup` | Datenbank sichern und wiederherstellen (nur `ADMIN`) |

### CSV-Export

Aufgaben, Projekte, Mitarbeiter und Todos lassen sich über den Knopf *CSV* der jeweiligen Liste herunterladen.
Der Export übernimmt die aktiven Filter:

```
GET /aufgaben/export?teamId=1&status=OFFEN
```

Die Dateien (Semikolon, UTF-8 mit BOM) öffnet ein deutsches Excel ohne Import-Assistent.

### E-Mail-Erinnerungen

Täglich um 8 Uhr gehen Erinnerungen an fällige Aufgaben heraus, sobald in `application.properties`
`spring.mail.host` und die zugehörigen Zugangsdaten gesetzt sind. Je Mitarbeiter abschaltbar.

## Datenbank

Die H2-Datenbank liegt als Datei unter `./data/teamplaner.mv.db`.

**H2-Konsole** (nur mit Dev-Profil, Anmeldung als `ADMIN` nötig):
- URL: http://localhost:8080/h2-console
- JDBC URL: `jdbc:h2:file:./data/teamplaner;AUTO_SERVER=TRUE`
- Benutzer: `sa`, Passwort: *(leer)*

### Sichern und wiederherstellen

`/admin/backup` erstellt eine SQL-Datei mit allen Daten einschließlich der Benutzerkonten – bitte geschützt aufbewahren.
Zum Wiederherstellen die App stoppen, `data/teamplaner.mv.db` umbenennen und die Sicherung einspielen:

```bash
mvn package -DskipTests
java -cp target/teamplaner-1.0.0-SNAPSHOT.jar "-Dloader.main=org.h2.tools.RunScript" org.springframework.boot.loader.launch.PropertiesLauncher -url jdbc:h2:./data/teamplaner -user sa -script data/backup_JJJJMMTT_HHMMSS.sql
```

## Datenbankmigrationen (Flyway)

Migrationsskripte liegen in `src/main/resources/db/migration/`.

> **Wichtig:** Bestehende Migrationsdateien niemals nachträglich ändern.
> Erweiterungen immer als neue Datei mit der nächsten freien Nummer anlegen: `V18__beschreibung.sql`

## Tests

```bash
mvn test                          # alle Tests
mvn test -Dtest=AufgabenWebTest   # eine Klasse
```

- `service/`, `util/`, `controller/`, `advice/`: Unit-Tests mit JUnit 5 und Mockito
- `repository/`: Abfragen und Filter gegen H2
- `web/`: echte HTTP-Anfragen an die gestartete Anwendung, einschließlich Anmeldung, Rollen und Mandantentrennung

Integrationstests tragen `@Integrationstest`. Sie nutzen eine Datenbank im Arbeitsspeicher und rühren `data/` nicht an.

## Technologie-Stack

- **Spring Boot 4.0** – Web, Data JPA, Validation, Security, Mail
- **Thymeleaf** + Layout Dialect – Server-seitige Templates
- **Bootstrap 5.3** + Bootstrap Icons – UI-Framework
- **Chart.js**, **GridStack**, **SortableJS** – Diagramme, Dashboard-Kacheln, Kanban-Board
- **H2** – Dateibasierte SQL-Datenbank
- **Flyway** – Datenbankmigration
- **Lombok** – Boilerplate-Reduktion

Die Bibliotheken der Oberfläche kommen von einem CDN, der Browser braucht also Internetzugang.

## Projektstruktur

```
src/main/java/de/teamplaner/
├── advice/          Fehlerseiten, gemeinsame Template-Daten, Formularbindung
├── config/          Security, Mandantenkontext, H2-Konsole, Startdaten
├── controller/      Ein Controller je Bereich
├── dto/             Filter, Formulare und Anzeigemodelle
├── exception/       EntityNotFoundException
├── model/           Entities und Enums
├── repository/      JpaRepository + JpaSpecificationExecutor je Entity
├── service/         Business-Logik je Entity
├── specification/   JPA-Criteria-Filter je Entity
└── util/            CSV-Ausgabe
```
