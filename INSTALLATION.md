# TimeCraft installieren und starten

TimeCraft läuft vollständig in Docker. Java, Maven, Node.js oder eine Datenbank müssen **nicht** installiert werden. Die Anwendung ist nur auf dem eigenen Rechner erreichbar und enthält nur erfundene Testdaten.

## 1. Voraussetzungen

| Was                   | Anforderung                                                                           |
|-----------------------|---------------------------------------------------------------------------------------|
| Betriebssystem        | Windows 10/11, macOS oder Linux (64 Bit)                                              |
| Arbeitsspeicher       | empfohlen 8 GB                                                                        |
| Freier Speicherplatz  | etwa 5 GB                                                                             |
| Internet              | für die Installation (beim ersten Start wird alles Nötige heruntergeladen)            |
| Docker                | Windows und macOS: **Docker Desktop**. Linux: **Docker Engine** mit Compose-Plugin    |
| Browser               | aktuelle Version von Chrome, Firefox oder Edge                                        |

## 2. Docker installieren (einmalig)

**Windows**

1. Docker Desktop von <https://www.docker.com/products/docker-desktop/> herunterladen und installieren. Die Voreinstellung „Use WSL 2“ beibehalten.
2. Rechner neu starten, wenn das Installationsprogramm darum bittet.
3. Docker Desktop starten und warten, bis unten links **„Engine running“** steht. Eine Anmeldung bei Docker ist nicht nötig.

**macOS**

1. Docker Desktop von derselben Seite herunterladen. Passend zum Prozessor wählen: *Apple Silicon* (M1 und neuer) oder *Intel*.
2. Installieren, starten und auf **„Engine running“** warten.

**Linux**

Docker Engine und das Compose-Plugin nach <https://docs.docker.com/engine/install/> installieren. Entweder jedem `docker`-Befehl `sudo` voranstellen oder den eigenen Benutzer in die Gruppe `docker` aufnehmen.

**Prüfen:** Ein Terminal öffnen (Windows: PowerShell, macOS/Linux: Terminal) und eingeben:

```
docker compose version
```

Erscheint eine Versionsnummer, ist alles bereit.

## 3. TimeCraft herunterladen

1. <https://github.com/Big-Investor/timecraft> öffnen, auf **Code** und dann **Download ZIP** klicken.
2. Die ZIP-Datei entpacken (Windows: Rechtsklick, „Alle extrahieren“).

Wer Git hat, kann stattdessen `git clone https://github.com/Big-Investor/timecraft.git` verwenden.

## 4. Terminal im Projektordner öffnen

Gemeint ist der Ordner, in dem die Datei `docker-compose.yml` direkt liegt (nach dem Entpacken meist `timecraft-main`, unter Windows manchmal `timecraft-main\timecraft-main`).

- **Windows:** Den Ordner im Explorer öffnen, in die Adresszeile `powershell` schreiben und Enter drücken.
- **macOS/Linux:** Im Terminal `cd ` eingeben (mit Leerzeichen), den Ordner in das Fenster ziehen und Enter drücken.

Alle folgenden Befehle werden in diesem Terminal ausgeführt.

## 5. Starten

Docker muss laufen. Dann:

```
docker compose up -d --build
```

Beim **ersten Mal** dauert das je nach Internetverbindung etwa 5 bis 15 Minuten. Danach noch etwa 30 Sekunden warten und im Browser öffnen:

**<http://localhost:8080>**

### Vollständige Demo-Daten laden (einmalig, empfohlen)

Frisch gestartet enthält TimeCraft nur die Personen: keine Projekte, und die Zeitkonten stehen weit im Minus. Diese zwei Befehle füllen den ganzen Betrieb: Buchungen von Anfang 2026 bis zum Ladetag, Projekte mit Angebotspreis, Urlaub, Anträge und Material.

```
docker compose cp demo/demodaten.sql db:/tmp/demodaten.sql
docker compose exec db psql -U timecraft -d timecraft -q -f /tmp/demodaten.sql
```

Am Ende steht „Demo-Daten geladen“. Dazu kommt die zweite Projektleitung `m.weber` (Markus Weber). Wer die Daten tagsüber zwischen 7:15 und 16:30 Uhr lädt, sieht auch eingestempelte Personen.

## 6. Anmelden

Das Passwort aller Demo-Benutzer ist `timecraft1`.

| Benutzername          | Rolle             | Person                |
|-----------------------|-------------------|-----------------------|
| `mitarbeiter`         | Mitarbeiter       | Jonas Becker          |
| `projektleitung`      | Projektleitung    | Lena Schröder         |
| `admin`               | Admin             | Paul Hartmann         |
| `geschaeftsfuehrung`  | Geschäftsführung  | Katharina Hartmann    |

Beim ersten Start legt TimeCraft die Demo-Personen an. Projekte, Zeiten und Material kommen mit den Befehlen aus Abschnitt 5. Nach 30 Minuten ohne Aktivität ist eine neue Anmeldung nötig.

## 7. Beenden, erneut starten, entfernen

| Ziel                                      | Befehl                                                        |
|-------------------------------------------|---------------------------------------------------------------|
| Beenden (Daten bleiben)                   | `docker compose down`                                         |
| Erneut starten                            | `docker compose up -d`                                        |
| Nach einer neuen Programmversion          | `docker compose up -d --build`                                |
| Alle Daten löschen und frisch beginnen    | `docker compose down -v`, dann `docker compose up -d`         |
| TimeCraft entfernen                       | `docker compose down -v --rmi local`, dann den Ordner löschen |

## 8. Optional: Einstellungen

Einstellungen stehen in einer Datei mit dem Namen `.env` im Projektordner. Sie wird für den normalen Start **nicht** gebraucht. Anlegen mit `notepad .env` (Windows) oder `nano .env` (macOS/Linux). Nach jeder Änderung `docker compose up -d` ausführen.

### Anderer Port

Wenn Port 8080 (Anwendung) oder 5432 (Datenbank) schon belegt ist:

```
SERVER_PORT=8081
DB_PORT=5433
```

Die Anwendung ist dann unter <http://localhost:8081> erreichbar.

### E-Mail für Einmalpasswörter

Beim Anlegen eines Mitarbeiters und bei „Einmalpasswort senden“ verschickt TimeCraft eine E-Mail. Ohne Einrichtung erscheint dabei eine Fehlermeldung, alles andere funktioniert.

**Ohne Postfach (zum Ausprobieren in die .env):** Die E-Mail wird nicht verschickt, sondern samt Einmalpasswort ins Protokoll geschrieben (`docker compose logs app`).

```
SPRING_PROFILES_ACTIVE=fake
```

**Mit echtem Versand:** Zugangsdaten des Projektpostfachs beim Team erfragen.

```
MAIL_HOST=mail.gmx.net
MAIL_PORT=587
MAIL_USER=<Projektadresse>@gmx.de
MAIL_PASSWORD='<App-Passwort>'
MAIL_ABSENDER=<Projektadresse>@gmx.de
```

Die Datei `.env` enthält dann ein Passwort: nicht weitergeben und nicht ins Repository legen.

## 9. Wenn etwas nicht klappt

| Meldung oder Problem                                                              | Lösung                                                                                                                            |
|-----------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------|
| `docker` wird nicht erkannt                                                       | Docker installieren (Abschnitt 2) und das Terminal neu öffnen.                                                                    |
| `failed to connect to the docker API` oder `Cannot connect to the Docker daemon`  | Docker Desktop starten und auf „Engine running“ warten.                                                                           |
| Docker Desktop startet unter Windows nicht (WSL oder Virtualisierung)             | In PowerShell `wsl --update` ausführen und neu starten. Gegebenenfalls Virtualisierung im BIOS aktivieren.                        |
| `no configuration file provided`                                                  | Das Terminal ist im falschen Ordner (Abschnitt 4).                                                                                |
| `port is already allocated` oder `ports are not available`                        | Anderen Port einstellen (Abschnitt 8).                                                                                            |
| Fehler beim Herunterladen während des ersten Starts                               | Internetverbindung prüfen (Firmennetz oder VPN können stören) und den Befehl wiederholen.                                         |
| Browser zeigt nichts an                                                           | 30 Sekunden warten und neu laden. Dann `docker compose ps` (beide Dienste müssen laufen) und `docker compose logs app` ansehen.   |
| Anmeldung mit den Demo-Benutzern schlägt fehl                                     | Es gibt eine alte Datenbank: `docker compose down -v`, dann `docker compose up -d`. Das löscht alle Daten.                        |

Für die Entwicklung am Quellcode (Java, Maven, Tests) siehe [README.md](README.md).