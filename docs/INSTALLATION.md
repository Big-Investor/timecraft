# TimeCraft installieren und starten

Diese Anleitung ist für einen Rechner, auf dem noch nichts installiert ist. Sie führt Schritt für Schritt von einem leeren Rechner bis zur Anmeldung in TimeCraft. TimeCraft läuft nur lokal auf dem eigenen Rechner und enthält nur erfundene Testdaten.

Zeitbedarf: etwa 30–45 Minuten, davon viel Wartezeit für Downloads. Eine Internetverbindung ist nötig.

## Überblick

TimeCraft braucht vier Programme:

| Programm | Wofür |
|---|---|
| **Git** | lädt den Code von GitHub herunter |
| **Java 21 (JDK)** | führt die Anwendung aus |
| **Maven** | baut und startet die Anwendung |
| **Docker Desktop** | startet die Datenbank (PostgreSQL) |

Dazu kommen die Zugangsdaten für das E-Mail-Postfach des Projekts (Schritt 4).

Node.js muss nicht installiert werden. Vaadin lädt es beim ersten Start selbst herunter.

Die Befehle in dieser Anleitung werden in ein Terminal eingegeben:
- **Windows:** Startmenü → „PowerShell“ öffnen
- **macOS:** Programme → Dienstprogramme → „Terminal“

---

## Schritt 1: Programme installieren

### Windows

1. **Git:** https://git-scm.com/download/win herunterladen und mit den vorgeschlagenen Einstellungen installieren.
2. **Java 21:** https://adoptium.net/de/temurin/releases/?version=21 öffnen, „JDK“ für Windows x64 als `.msi` herunterladen und installieren. Im Installationsdialog bei **„Set JAVA_HOME variable“** und **„Add to PATH“** jeweils „Will be installed on local hard drive“ wählen.
3. **Maven:**
   - Auf https://maven.apache.org/download.cgi das „Binary zip archive“ herunterladen.
   - Die Zip-Datei nach `C:\Program Files\Maven` entpacken. Danach gibt es einen Ordner wie `C:\Program Files\Maven\apache-maven-3.9.x\bin`.
   - Startmenü → „Umgebungsvariablen für dieses Konto bearbeiten“ → Variable **Path** auswählen → „Bearbeiten“ → „Neu“ → den Pfad zum `bin`-Ordner eintragen → mit „OK“ bestätigen.
4. **Docker Desktop:** https://www.docker.com/products/docker-desktop/ herunterladen und installieren. Wenn der Installer nach **WSL 2** fragt, zustimmen. Danach den Rechner neu starten und Docker Desktop einmal öffnen, bis unten links „Engine running“ steht.

### macOS

1. **Homebrew** (ein Installationsprogramm für macOS) einrichten. Den Befehl von https://brew.sh ins Terminal kopieren und ausführen. Am Ende zeigt Homebrew zwei Befehle unter „Next steps“ an, die man ebenfalls ausführen muss.
2. **Git, Java 21 und Maven:**
   ```
   brew install git maven
   brew install --cask temurin@21
   ```
3. **Docker Desktop:** https://www.docker.com/products/docker-desktop/ herunterladen (für Apple-Chip oder Intel-Chip, je nach Mac), installieren und einmal öffnen, bis „Engine running“ angezeigt wird.

### Prüfen, ob alles da ist

**Das Terminal neu öffnen**, damit es die neuen Programme findet. Dann eingeben:

```
git --version
java -version
mvn -v
docker --version
```

Jeder Befehl muss eine Versionsnummer ausgeben. Wichtig: `java -version` und die Zeile „Java version“ bei `mvn -v` müssen **21** zeigen.

Zeigt `mvn -v` auf dem Mac eine andere Java-Version, diesen Befehl einmal ausführen. Er stellt Java 21 für dieses Terminalfenster ein.
```
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
```

---

## Schritt 2: Projekt herunterladen

Im Terminal in einen Ordner wechseln, in dem das Projekt liegen soll, zum Beispiel „Dokumente“, und den Code holen:

```
cd ~/Documents
git clone https://github.com/Big-Investor/timecraft.git
cd timecraft
```

Alle weiteren Befehle werden in diesem Ordner `timecraft` ausgeführt.

---

## Schritt 3: Datenbank starten

Docker Desktop muss laufen. Dann:

```
docker compose up -d db
```

Beim ersten Mal lädt Docker die Datenbank herunter, das dauert einen Moment. Danach läuft die Datenbank im Hintergrund weiter. Sie startet nach einem Neustart des Rechners nicht von selbst. Dann den Befehl einfach noch einmal ausführen.

---

## Schritt 4: E-Mail-Versand einrichten

TimeCraft schickt neuen Mitarbeitern ein **Einmalpasswort per E-Mail**. Auch wenn der Admin ein Passwort zurücksetzt, kommt ein Einmalpasswort per E-Mail. Verschickt wird über ein GMX-Postfach, das nur für das Projekt angelegt wurde. Dafür braucht TimeCraft die Zugangsdaten dieses Postfachs:

| Angabe | Wert |
|---|---|
| Postausgangsserver | `mail.gmx.net` |
| Port | `587` (verschlüsselt mit STARTTLS) |
| E-Mail-Adresse (Benutzer und Absender) | `<Projektadresse>` |
| App-Passwort | `<App-Passwort>` |

> Im Repository stehen hier nur Platzhalter. Die echten Werte stehen in der abgegebenen Fassung dieser Anleitung.

Das App-Passwort ist **nicht** das Passwort für die GMX-Webseite. Es ist ein eigenes Passwort, das GMX nur für Programme wie TimeCraft ausgibt.

Die Zugangsdaten kommen in eine kleine Textdatei, die **außerhalb des Projektordners** liegt. So landen sie nie im Code. TimeCraft liest die Datei beim Start selbst ein.

### Datei anlegen unter Windows

In PowerShell eingeben:
```
New-Item -ItemType Directory -Force "$HOME\.timecraft"
notepad "$HOME\.timecraft\mail.properties"
```
Der Editor fragt, ob die Datei neu angelegt werden soll. Mit „Ja“ bestätigen.

### Datei anlegen unter macOS

Im Terminal eingeben:
```
mkdir -p ~/.timecraft
touch ~/.timecraft/mail.properties
open -e ~/.timecraft/mail.properties
```
Die leere Datei öffnet sich in TextEdit.

### Inhalt der Datei

Genau diese fünf Zeilen in die Datei kopieren, ohne Leerzeichen und ohne Anführungszeichen, und speichern:
```
MAIL_HOST=mail.gmx.net
MAIL_PORT=587
MAIL_USER=<Projektadresse>
MAIL_PASSWORD=<App-Passwort>
MAIL_ABSENDER=<Projektadresse>
```

Die Datei liegt danach hier:
- Windows: `C:\Users\<Benutzername>\.timecraft\mail.properties`
- macOS: `/Users/<Benutzername>/.timecraft/mail.properties`

Der Dateiname muss genau `mail.properties` lauten und darf nicht auf `.txt` enden.

---

## Schritt 5: TimeCraft starten

Im Projektordner `timecraft` eingeben:
```
mvn spring-boot:run
```

Der **erste Start dauert 5–10 Minuten**, weil Maven die benötigten Bibliotheken und Vaadin die Oberfläche herunterlädt. Jeder weitere Start ist deutlich schneller. Die Anwendung ist bereit, wenn im Terminal eine Zeile mit `Started TimeCraftApplication` erscheint.

Das Terminalfenster muss offen bleiben, solange TimeCraft benutzt wird.

**Ohne E-Mail-Versand starten:** Wer Schritt 4 überspringen will, startet TimeCraft im Testmodus `fake`. Dann verschickt TimeCraft keine echte E-Mail, sondern schreibt sie samt Einmalpasswort ins Terminalfenster.
- macOS: `mvn spring-boot:run -Dspring-boot.run.profiles=fake`
- Windows (mit Anführungszeichen): `mvn spring-boot:run "-Dspring-boot.run.profiles=fake"`

---

## Schritt 6: Im Browser anmelden

Im Browser (Chrome, Firefox oder Edge) die Adresse **http://localhost:8080** öffnen. Beim ersten Aufruf kann es einige Sekunden dauern, bis die Seite erscheint.

Beim ersten Start legt TimeCraft erfundene Demo-Daten an. Anmelden kann man sich mit:

| Benutzername | Rolle |
|---|---|
| `mitarbeiter` | Mitarbeiter |
| `projektleitung` | Projektleitung |
| `admin` | Admin |
| `geschaeftsfuehrung` | Geschäftsführung |

Das Passwort ist für alle **`timecraft1`**.

Je nach Rolle zeigt das Menü andere Punkte. Neue Mitarbeiter anlegen kann zum Beispiel nur der Admin.

---

## Schritt 7: E-Mail-Versand ausprobieren

So lässt sich prüfen, ob das Einmalpasswort wirklich ankommt:

1. Als `admin` anmelden.
2. Im Menü **„Mitarbeiter“** öffnen und **„+ Neuer Mitarbeiter“** wählen.
3. Das Formular ausfüllen. Pflichtfelder sind mit `*` markiert. Wichtig:
   - Bei **E-Mail** eine eigene, echte Adresse eintragen, an die das Einmalpasswort gehen soll.
   - **Rolle:** Mitarbeiter
   - **Vorgesetzte/r:** Lena Schröder (eine Projektleitung)
   - Mindestens einen Arbeitstag ankreuzen und einen Urlaubsanspruch von mindestens 20 Tagen eintragen.
   - Einen neuen **Benutzernamen** vergeben, zum Beispiel `test.person`.
4. **„Speichern & Einmalpasswort senden“** klicken. TimeCraft meldet „Das Einmalpasswort wurde per E-Mail an … gesendet.“
5. Im eigenen Postfach nach der E-Mail von TimeCraft sehen. Falls sie nicht im Posteingang ist, auch im Spam-Ordner nachsehen.
6. Oben rechts abmelden und mit dem neuen Benutzernamen und dem **Einmalpasswort aus der E-Mail** anmelden.
7. TimeCraft verlangt jetzt ein eigenes Passwort: mindestens 8 Zeichen und mindestens eine Ziffer. Danach ist die neue Person angemeldet.

Das Einmalpasswort gilt 24 Stunden und nur für eine Anmeldung. Ein neues verschickt der Admin im Mitarbeiterformular unter „Benutzerkonto“ mit **„Einmalpasswort senden“**.

---

## Beenden

- **TimeCraft beenden:** im Terminalfenster `Strg + C` drücken.
- **Datenbank beenden:** `docker compose down`. Die Daten bleiben erhalten.
- **Alles zurücksetzen** (alle Daten löschen, beim nächsten Start gibt es wieder die Demo-Daten): `docker compose down -v`

---

## Wenn etwas nicht klappt

| Problem | Lösung |
|---|---|
| `git`, `java`, `mvn` oder `docker` wird „nicht gefunden“ | Terminal schließen und neu öffnen. Unter Windows bei Maven den `Path`-Eintrag aus Schritt 1 prüfen. |
| `docker compose` meldet „Cannot connect to the Docker daemon“ | Docker Desktop öffnen und warten, bis „Engine running“ angezeigt wird. |
| Beim Start: „Connection to localhost:5432 refused“ | Die Datenbank läuft nicht. Schritt 3 ausführen. |
| „Port 5432 is already allocated“ oder „Port 8080 already in use“ | Ein anderes Programm belegt den Port. Siehe „Andere Ports“ unten. |
| Anmeldung mit `timecraft1` klappt nicht | Die Datenbank ist alt oder enthält andere Daten. `docker compose down -v` ausführen, dann Schritt 3 und 5 wiederholen. |
| Fehler beim Speichern einer Geschäftsführung oder Projektleitung | Die Datenbank stammt aus einer älteren Version. Wie oben mit `docker compose down -v` zurücksetzen. |
| `mvn` bricht mit „release version 21 not supported“ ab | Maven benutzt eine falsche Java-Version. `mvn -v` prüfen, siehe Schritt 1. |
| Meldung „Die E-Mail mit dem Einmalpasswort konnte nicht versendet werden“ | Den Mitarbeiter hat TimeCraft trotzdem gespeichert. Die Datei aus Schritt 4 prüfen: Ort, Dateiname (nicht `.txt`), Tippfehler und Leerzeichen. Danach TimeCraft neu starten und im Mitarbeiterformular „Einmalpasswort senden“ klicken. |
| E-Mail kommt nicht an | Spam-Ordner prüfen. Prüfen, ob die E-Mail-Adresse im Mitarbeiterformular stimmt. |

### Andere Ports

Sind die Standardports 5432 (Datenbank) oder 8080 (Anwendung) schon belegt, kann man auf andere ausweichen:

**macOS:**
```
DB_PORT=5433 docker compose up -d db
DB_PORT=5433 SERVER_PORT=8081 mvn spring-boot:run
```

**Windows (PowerShell):**
```
$env:DB_PORT=5433; docker compose up -d db
$env:DB_PORT=5433; $env:SERVER_PORT=8081; mvn spring-boot:run
```

Dann im Browser **http://localhost:8081** öffnen.

---

## Tests

`mvn test` führt die automatischen Tests aus. Dafür sind weder Docker noch die Datenbank noch die E-Mail-Zugangsdaten nötig.
