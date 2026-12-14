-- Erfundener Betriebsalltag der Tischlerei Hartmann von Anfang 2026 bis heute. Aufruf siehe INSTALLATION.md.
-- Voraussetzung: TimeCraft wurde einmal mit leerer Datenbank gestartet und es gibt noch keine Buchung.
\set ON_ERROR_STOP on
SET client_encoding = 'UTF8';
SET TIME ZONE 'Europe/Berlin';
BEGIN;

DO $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM mitarbeiter WHERE personalnummer = '1002') OR NOT EXISTS (SELECT 1 FROM feiertag) THEN
    RAISE EXCEPTION 'TimeCraft ist noch nicht fertig gestartet. Bitte kurz warten und den Befehl wiederholen.';
  END IF;
  IF EXISTS (SELECT 1 FROM zeiteintrag) OR EXISTS (SELECT 1 FROM abwesenheit) THEN
    RAISE EXCEPTION 'Es gibt schon Buchungen. Fuer frische Demo-Daten zuerst: docker compose down -v';
  END IF;
END $$;

-- Deterministischer Zufall: gleiche Eingabe, gleiches Ergebnis zwischen 0 und n-1
CREATE FUNCTION pg_temp.zufall(schluessel text, n int) RETURNS int LANGUAGE sql IMMUTABLE AS
  $$ SELECT ('x' || substr(md5(schluessel), 1, 7))::bit(28)::int % n $$;
CREATE FUNCTION pg_temp.person(nummer text) RETURNS bigint LANGUAGE sql STABLE AS
  $$ SELECT mitarbeiter_id FROM mitarbeiter WHERE personalnummer = nummer $$;

-- 1. Zweite Projektleitung (Kopie von Lena, gleiches Passwort), damit auch die Leitung auf Projekte bucht
INSERT INTO benutzer (benutzername, passwort_hash, rolle, fehlversuche, gesperrt, passwort_aenderung_noetig)
  SELECT 'm.weber', passwort_hash, rolle, 0, false, false FROM benutzer WHERE benutzername = 'projektleitung';
INSERT INTO mitarbeiter (benutzer_id, personalnummer, vorname, nachname, email, telefon, qualifikation, stundensatz,
    geburtsdatum, eintrittsdatum, aktiv, vorgesetzter_id)
  SELECT currval(pg_get_serial_sequence('benutzer', 'benutzer_id')), '1006', 'Markus', 'Weber',
    'markus.weber@tischlerei-hartmann.example', '0521 4711-1006', qualifikation, stundensatz,
    DATE '1981-06-19', DATE '2014-10-01', true, vorgesetzter_id
  FROM mitarbeiter WHERE personalnummer = '1004';
INSERT INTO arbeitszeitmodell (mitarbeiter_id, wochenstunden)
  SELECT pg_temp.person('1006'), wochenstunden FROM arbeitszeitmodell WHERE mitarbeiter_id = pg_temp.person('1004');
INSERT INTO arbeitstag (arbeitszeitmodell_id, wochentag)
  SELECT neu.arbeitszeitmodell_id, t.wochentag
  FROM arbeitszeitmodell neu, arbeitstag t JOIN arbeitszeitmodell alt USING (arbeitszeitmodell_id)
  WHERE neu.mitarbeiter_id = pg_temp.person('1006') AND alt.mitarbeiter_id = pg_temp.person('1004');
INSERT INTO zeitkonto (mitarbeiter_id, startdatum, anfangssaldo_min)
  SELECT pg_temp.person('1006'), startdatum, 0 FROM zeitkonto WHERE mitarbeiter_id = pg_temp.person('1004');
INSERT INTO urlaubskonto (mitarbeiter_id, jahr, anspruch_tage, uebertrag_tage)
  SELECT pg_temp.person('1006'), jahr, anspruch_tage, 0 FROM urlaubskonto WHERE mitarbeiter_id = pg_temp.person('1004');

-- TimeCraft legt Zeitkonto, Urlaubskonto und Feiertage nur ab dem Jahr des ersten Starts an.
-- Die Demo-Daten beginnen fest 2026 (Sophies Austritt ist auch fest), also hier nachtragen.
UPDATE zeitkonto SET startdatum = DATE '2026-01-01';
INSERT INTO urlaubskonto (mitarbeiter_id, jahr, anspruch_tage, uebertrag_tage)
  SELECT k.mitarbeiter_id, j.jahr, max(k.anspruch_tage), 0
  FROM urlaubskonto k CROSS JOIN (VALUES (2026), (2027)) AS j(jahr)
  WHERE NOT EXISTS (SELECT 1 FROM urlaubskonto x WHERE x.mitarbeiter_id = k.mitarbeiter_id AND x.jahr = j.jahr)
  GROUP BY k.mitarbeiter_id, j.jahr;
-- Feiertage NRW 2026, nur wenn fuer das Jahr noch keiner da ist
INSERT INTO feiertag (datum, name)
  SELECT v.datum::date, v.name FROM (VALUES
    ('2026-01-01','Neujahr'), ('2026-04-03','Karfreitag'), ('2026-04-06','Ostermontag'),
    ('2026-05-01','Tag der Arbeit'), ('2026-05-14','Christi Himmelfahrt'), ('2026-05-25','Pfingstmontag'),
    ('2026-06-04','Fronleichnam'), ('2026-10-03','Tag der Deutschen Einheit'), ('2026-11-01','Allerheiligen'),
    ('2026-12-25','1. Weihnachtstag'), ('2026-12-26','2. Weihnachtstag')) AS v(datum, name)
  WHERE NOT EXISTS (SELECT 1 FROM feiertag WHERE datum BETWEEN '2026-01-01' AND '2026-12-31');

-- 2. Projekte: Zeitraum in Tagen relativ zu heute, Team als Personalnummern, Material als Artikelnummer:Menge
CREATE TEMP TABLE plan (name text, leitung text, von int, bis int, status text, beschreibung text, team text,
    material text) ON COMMIT DROP;
INSERT INTO plan VALUES
 ('Einbauküche Familie Wagner','1004',-64,10,'AKTIV','Küche aus Eiche mit Kochinsel.','1012 1015 1018 1021',
  'ART-1102:12 ART-1215:18.5 ART-2040:4.2 ART-3301:36 ART-3410:8'),
 ('Treppe Altbau Lindenstraße','1004',-57,17,'AKTIV','Wangentreppe, Buche geölt.','1012 1018',
  'ART-1140:9.5 ART-4100:6 ART-5200:240'),
 ('Ladenbau Bäckerei Krause','1004',-50,45,'AKTIV','Verkaufstheke und Regale.','1021 1006',
  'ART-1102:14 ART-1215:22 ART-3410:12 ART-4100:8'),
 ('Fenstertausch Grundschule Brake','1004',-36,25,'AKTIV','Zwölf Holzfenster im Altbauflügel ersetzen.','1015 1018',
  'ART-1160:38 ART-6100:26 ART-4100:10 ART-5200:600'),
 ('Dachausbau Familie Neumann','1006',-20,60,'AKTIV','Dachschrägen verkleiden, Einbauten unter der Schräge.',
  '1012 1015 1004','ART-1215:34 ART-3301:24 ART-5200:800'),
 ('Angebote und Arbeitsvorbereitung','1004',-400,365,'AKTIV','Aufmaß, Angebote, Zeichnungen und Zuschnittpläne.',
  '1006','ART-1215:6'),
 ('Werkstatt und Betrieb','1006',-400,365,'AKTIV','Wartung der Maschinen, Lager, Aufräumen und Verwaltung.',
  '1002 1004 1012 1015 1018 1021','ART-5200:1500 ART-4100:15 ART-1215:12'),
 ('Empfangstresen Kanzlei Berg','1004',-360,-270,'ARCHIVIERT','Tresen in Nussbaum mit indirekter Beleuchtung.',
  '1015 1021 1006','ART-1215:11 ART-1330:5.5 ART-3410:6 ART-4100:4'),
 ('Wintergarten Familie Schulte','1006',-340,-200,'ARCHIVIERT','Tragwerk und Verglasung aus Lärche.',
  '1018 1012 1004','ART-1160:64 ART-6100:31 ART-5200:900'),
 ('Holzterrasse Hotel Seeblick','1004',-270,-190,'ARCHIVIERT','80 m² Lärchendielen mit Unterkonstruktion.',
  '1012 1015 1021 1006','ART-1180:92 ART-5200:1400 ART-4100:12'),
 ('Innentüren Mehrfamilienhaus Ostweg','1004',-200,-100,'ARCHIVIERT','24 Innentüren mit Zargen einbauen.',
  '1018 1021 1015 1006','ART-6200:24 ART-3301:72 ART-5200:480'),
 ('Einbauschrank Praxis Dr. Ohm','1004',-190,-130,'ARCHIVIERT','Wandschrank im Behandlungsflur, weiß lackiert.',
  '1012 1018 1006','ART-1215:18 ART-3301:20 ART-3410:4 ART-4100:6'),
 ('Messestand Möbelhaus Peters','1006',-140,-70,'ARCHIVIERT','Zerlegbarer Messestand mit Podest.','1004 1021',
  'ART-1215:40 ART-1330:18 ART-5200:350'),
 ('Regalwände Stadtbibliothek','1004',-130,-65,'ARCHIVIERT','Raumhohe Regale aus Birke-Multiplex.',
  '1012 1015 1021 1018 1006','ART-1215:120 ART-5200:1100 ART-4100:20');

UPDATE projekt p SET startdatum = current_date + plan.von, zieldatum = current_date + plan.bis,
    status = plan.status, beschreibung = plan.beschreibung
  FROM plan WHERE p.name = plan.name;
INSERT INTO projekt (name, projektleitung_id, startdatum, zieldatum, status, beschreibung)
  SELECT name, pg_temp.person(leitung), current_date + von, current_date + bis, status, beschreibung
  FROM plan WHERE name NOT IN (SELECT name FROM projekt);
-- Daueraufgaben decken immer den ganzen Zeitraum ab, egal wie spaet geladen wird
UPDATE projekt SET startdatum = least(startdatum, DATE '2026-01-01') WHERE zieldatum - startdatum > 365;
INSERT INTO projektzuordnung (mitarbeiter_id, projekt_id, zugeordnet_am)
  SELECT pg_temp.person(nummer), p.projekt_id, p.startdatum + TIME '07:00'
  FROM plan JOIN projekt p USING (name), regexp_split_to_table(plan.team, ' ') AS nummer
  ON CONFLICT DO NOTHING;

-- 3. Urlaub und Krankheit: ab dem ersten Montag ab dem Datum, Anzahl Arbeitstage
DO $$
DECLARE
  z record; v date; b date; a bigint; chef bigint; eingereicht timestamptz;
BEGIN
  FOR z IN SELECT * FROM (VALUES
      ('1012','URLAUB','2026-03-02',5),('1012','URLAUB','2026-07-06',15),('1012','URLAUB','2026-10-12',5),('1012','URLAUB','2026-12-21',4),
      ('1015','URLAUB','2026-04-07',4),('1015','URLAUB','2026-07-27',15),('1015','URLAUB','2026-09-28',5),
      ('1018','URLAUB','2026-02-09',5),('1018','URLAUB','2026-08-10',15),('1018','URLAUB','2026-10-19',5),
      ('1021','URLAUB','2026-03-30',4),('1021','URLAUB','2026-06-29',15),('1021','URLAUB','2026-10-12',5),
      ('1004','URLAUB','2026-04-13',5),('1004','URLAUB','2026-08-03',10),('1004','URLAUB','2026-10-19',5),
      ('1006','URLAUB','2026-03-16',5),('1006','URLAUB','2026-07-13',15),
      ('1002','URLAUB','2026-06-08',10),('1002','URLAUB','2026-09-07',5),
      ('1009','URLAUB','2026-02-16',5),('1009','URLAUB','2026-05-18',4),
      ('1012','KRANKHEIT','2026-01-19',3),('1015','KRANKHEIT','2026-11-09',2),('1018','KRANKHEIT','2026-05-04',4),
      ('1021','KRANKHEIT','2026-09-14',1),('1004','KRANKHEIT','2026-02-23',2),
      ('1018','URLAUB','2027-01-04',5),('1015','URLAUB','2027-01-25',5),('1012','URLAUB','2027-02-15',5),
      ('1021','KRANKHEIT','2027-01-11',2)) AS t(nummer, art, ab, tage)
  LOOP
    v := z.ab::date;
    v := v + ((8 - extract(isodow FROM v)::int) % 7);
    b := v + ((z.tage - 1) / 5) * 7 + (z.tage - 1) % 5;
    CONTINUE WHEN z.art = 'KRANKHEIT' AND v > current_date;
    SELECT vorgesetzter_id INTO chef FROM mitarbeiter WHERE personalnummer = z.nummer;
    a := NULL;
    -- Ohne Vorgesetzte (Geschaeftsfuehrung) gibt es keinen Antrag
    IF chef IS NOT NULL THEN
      eingereicht := (least(CASE z.art WHEN 'KRANKHEIT' THEN v ELSE v - 30 END, current_date - 3) + TIME '07:30');
      INSERT INTO antrag (typ, antragsteller_id, status, eingereicht_am, begruendung, entscheider_id, entschieden_am)
        VALUES ('ABWESENHEIT', pg_temp.person(z.nummer), 'GENEHMIGT', eingereicht,
          CASE z.art WHEN 'KRANKHEIT' THEN 'Krankmeldung mit Attest' ELSE 'Erholung' END,
          chef, eingereicht + INTERVAL '1 day')
        RETURNING antrag_id INTO a;
      INSERT INTO abwesenheitsantrag (antrag_id, art, urlaubsart, von, bis)
        VALUES (a, z.art, CASE z.art WHEN 'URLAUB' THEN 'ERHOLUNGSURLAUB' END, v, b);
    END IF;
    INSERT INTO abwesenheit (mitarbeiter_id, antrag_id, art, von, bis) VALUES (pg_temp.person(z.nummer), a, z.art, v, b);
  END LOOP;
END $$;

-- Offene und abgelehnte Urlaubsantraege fuer die Pruefliste
DO $$
DECLARE
  z record; v date; a bigint; zwischen date; montag date;
BEGIN
  zwischen := DATE '2026-12-28';
  montag := current_date + 21 + ((8 - extract(isodow FROM current_date + 21)::int) % 7);
  FOR z IN SELECT * FROM (VALUES
      ('1018', 'OFFEN', 4, 'Familienbesuch', NULL),
      ('1021', 'OFFEN', 3, 'Prüfungsvorbereitung', NULL),
      ('1015', 'ABGELEHNT', 3, 'Kurzurlaub', 'In dieser Woche stehen zu viele Montagen an.'))
      AS t(nummer, status, tage, grund, hinweis)
  LOOP
    v := CASE WHEN z.status = 'ABGELEHNT' THEN montag - 7 WHEN zwischen > current_date THEN zwischen ELSE montag END;
    INSERT INTO antrag (typ, antragsteller_id, status, eingereicht_am, begruendung, entscheider_id, entschieden_am,
        entscheidungshinweis)
      SELECT 'ABWESENHEIT', mitarbeiter_id, z.status, now() - INTERVAL '10 days', z.grund,
        CASE WHEN z.status <> 'OFFEN' THEN vorgesetzter_id END,
        CASE WHEN z.status <> 'OFFEN' THEN now() - INTERVAL '9 days' END, z.hinweis
      FROM mitarbeiter WHERE personalnummer = z.nummer
      RETURNING antrag_id INTO a;
    INSERT INTO abwesenheitsantrag (antrag_id, art, urlaubsart, von, bis)
      VALUES (a, 'URLAUB', 'ERHOLUNGSURLAUB', v, v + z.tage - 1);
  END LOOP;
END $$;

-- 4. Buchungen an jedem Arbeitstag. Minderjaehrige: 60 Minuten Pause und 8 Stunden.
CREATE TEMP TABLE tage ON COMMIT DROP AS
  SELECT m.mitarbeiter_id, m.personalnummer, b.rolle, t::date AS tag,
    m.geburtsdatum + INTERVAL '18 years' > t AS minderjaehrig,
    m.mitarbeiter_id || '/' || t::date AS s
  FROM mitarbeiter m
  JOIN benutzer b USING (benutzer_id)
  JOIN zeitkonto k USING (mitarbeiter_id),
  -- Ausgeschiedene (Sophie) buchen bis zu ihrem Austritt
  generate_series(k.startdatum::timestamp,
    least(current_date, m.austrittsdatum),
    INTERVAL '1 day') AS t
  WHERE b.rolle <> 'ADMIN' AND extract(isodow FROM t) <= 5
    AND NOT EXISTS (SELECT 1 FROM feiertag f WHERE f.datum = t::date)
    AND NOT EXISTS (SELECT 1 FROM abwesenheit a WHERE a.mitarbeiter_id = m.mitarbeiter_id
        AND t::date BETWEEN a.von AND a.bis)
    -- heute: erst ab 07:15, und Markus ist noch nicht da
    AND (t::date < current_date OR (localtime >= TIME '07:15' AND m.personalnummer <> '1006'));

INSERT INTO zeiteintrag (mitarbeiter_id, projekt_id, beginn, ende, standort)
  SELECT mitarbeiter_id, projekt_id, beginn,
    CASE WHEN tag < current_date OR localtime > TIME '16:30' THEN beginn + make_interval(mins => netto + pause) END,
    CASE WHEN w < 6 THEN 'BUERO' WHEN rolle = 'MITARBEITER' THEN CASE WHEN w < 7 THEN 'BUERO' ELSE 'UNTERWEGS' END
         WHEN w < 8 THEN 'HOMEOFFICE' ELSE 'UNTERWEGS' END
  FROM (
    SELECT d.*,
      (d.tag + TIME '06:50' + make_interval(mins => pg_temp.zufall(d.s || 'b', 25)))::timestamptz AS beginn,
      CASE WHEN d.minderjaehrig THEN 480 ELSE 460 + pg_temp.zufall(d.s || 'n', 43) END AS netto,
      CASE WHEN d.minderjaehrig THEN 60 ELSE 45 END AS pause,
      pg_temp.zufall(d.s || 'o', 10) AS w,
      -- Meist ein laufender Auftrag, sonst eine interne Daueraufgabe (laenger als ein Jahr)
      coalesce(
        (SELECT p.projekt_id FROM projekt p
          WHERE p.zieldatum - p.startdatum <= 365 AND d.tag BETWEEN p.startdatum AND p.zieldatum
            AND pg_temp.zufall(d.s || 'i', 6) > 0
            AND (d.personalnummer = '1009' OR EXISTS (SELECT 1 FROM projektzuordnung z
                WHERE z.projekt_id = p.projekt_id AND z.mitarbeiter_id = d.mitarbeiter_id))
          ORDER BY md5(d.s || p.projekt_id) LIMIT 1),
        (SELECT p.projekt_id FROM projekt p
          WHERE p.zieldatum - p.startdatum > 365
            AND (d.personalnummer = '1009' OR EXISTS (SELECT 1 FROM projektzuordnung z
                WHERE z.projekt_id = p.projekt_id AND z.mitarbeiter_id = d.mitarbeiter_id))
          ORDER BY p.name DESC LIMIT 1)) AS projekt_id
    FROM tage d
  ) x
  ORDER BY beginn;

INSERT INTO pause (zeiteintrag_id, beginn, ende)
  SELECT z.zeiteintrag_id, z.beginn::date + TIME '12:00',
    z.beginn::date + TIME '12:00' + make_interval(mins => CASE WHEN t.minderjaehrig THEN 60 ELSE 45 END)
  FROM zeiteintrag z JOIN tage t ON t.mitarbeiter_id = z.mitarbeiter_id AND t.tag = z.beginn::date
  WHERE z.ende IS NOT NULL;

-- 5. Zeitkorrekturen (30 Minuten spaeteres Ende): offen, genehmigt, abgelehnt
DO $$
DECLARE
  z record; e zeiteintrag%ROWTYPE; a bigint; chef bigint; eingereicht timestamptz; entschieden timestamptz;
  grund text := 'Zu früh ausgestempelt, Material noch verladen.';
BEGIN
  FOR z IN SELECT * FROM (VALUES
      ('1018', 0, 'OFFEN', NULL),
      ('1012', 7, 'GENEHMIGT', NULL),
      ('1015', 14, 'ABGELEHNT', 'Laut Montagebericht war um diese Zeit Feierabend.'))
      AS t(nummer, zurueck, status, hinweis)
  LOOP
    SELECT * INTO e FROM zeiteintrag
      WHERE mitarbeiter_id = pg_temp.person(z.nummer) AND ende < current_date
      ORDER BY beginn DESC OFFSET z.zurueck LIMIT 1;
    CONTINUE WHEN NOT FOUND;
    SELECT vorgesetzter_id INTO chef FROM mitarbeiter WHERE mitarbeiter_id = e.mitarbeiter_id;
    eingereicht := least(e.ende + INTERVAL '15 hours', now());
    entschieden := CASE WHEN z.status <> 'OFFEN' THEN eingereicht + INTERVAL '1 day' END;
    INSERT INTO antrag (typ, antragsteller_id, status, eingereicht_am, begruendung, entscheider_id, entschieden_am,
        entscheidungshinweis)
      VALUES ('ZEITKORREKTUR', e.mitarbeiter_id, z.status, eingereicht, grund,
        CASE WHEN z.status <> 'OFFEN' THEN chef END, entschieden, z.hinweis)
      RETURNING antrag_id INTO a;
    INSERT INTO zeitkorrekturantrag (antrag_id, zeiteintrag_id, alter_beginn, altes_ende, alter_standort,
        neuer_beginn, neues_ende, neuer_standort, neues_projekt_id)
      VALUES (a, e.zeiteintrag_id, e.beginn, e.ende, e.standort,
        e.beginn, e.ende + INTERVAL '30 minutes', e.standort, e.projekt_id);
    IF z.status = 'GENEHMIGT' THEN
      UPDATE zeiteintrag SET ende = e.ende + INTERVAL '30 minutes', geaendert = true
        WHERE zeiteintrag_id = e.zeiteintrag_id;
      INSERT INTO aenderungsprotokoll (zeiteintrag_id, geaendert_von_id, zeitpunkt, art, feld, alter_wert, neuer_wert,
          begruendung)
        VALUES (e.zeiteintrag_id, chef, entschieden, 'KORREKTUR', 'Ende', to_char(e.ende, 'DD.MM.YYYY HH24:MI'),
          to_char(e.ende + INTERVAL '30 minutes', 'DD.MM.YYYY HH24:MI'), grund);
    END IF;
  END LOOP;
END $$;

-- 6. Materialstamm, Planung und Verbrauch
INSERT INTO material (artikelnummer, bezeichnung, kategorie, einheit, einkaufspreis, verkaufspreis, aktiv)
  SELECT v.*, true FROM (VALUES
    ('ART-1102','Eiche Massivholzplatte 26 mm','Holz','m²',89.50,129.00),
    ('ART-1215','Multiplex Birke 18 mm','Holz','m²',42.00,61.00),
    ('ART-1330','Sockelblende Alu','Profile','lfm',12.40,19.90),
    ('ART-2040','Arbeitsplatte Schichtstoff 38 mm','Platten','lfm',68.00,98.00),
    ('ART-3301','Topfband-Scharnier 110°','Beschläge','Stk.',3.20,5.90),
    ('ART-3410','Vollauszug-Schubkastenführung','Beschläge','Stk.',24.50,39.00),
    ('ART-1140','Buche Massivholz 40 mm','Holz','m²',96.00,139.00),
    ('ART-1160','Lärche Kantholz 80 × 80 mm','Holz','lfm',11.80,17.90),
    ('ART-1180','Lärche Terrassendiele 28 mm','Holz','m²',38.00,57.00),
    ('ART-4100','Hartwachsöl farblos','Oberfläche','l',21.00,34.00),
    ('ART-5200','Spanplattenschraube 4 × 40 mm','Kleinteile','Stk.',0.04,0.09),
    ('ART-6100','Isolierglasscheibe 2-fach','Glas','m²',74.00,112.00),
    ('ART-6200','Innentürblatt mit Zarge','Türen','Stk.',189.00,279.00)) AS v(nr, bez, kat, einheit, ek, vk)
  WHERE v.nr NOT IN (SELECT artikelnummer FROM material);

INSERT INTO materialposition (projekt_id, material_id, soll_menge)
  SELECT p.projekt_id, m.material_id, split_part(posten, ':', 2)::numeric
  FROM plan JOIN projekt p USING (name), regexp_split_to_table(plan.material, ' ') AS posten
  JOIN material m ON m.artikelnummer = split_part(posten, ':', 1)
  WHERE NOT EXISTS (SELECT 1 FROM materialposition x WHERE x.projekt_id = p.projekt_id);
INSERT INTO materialprotokoll (materialposition_id, geaendert_von_id, zeitpunkt, aktion, neuer_wert)
  SELECT mp.materialposition_id, p.projektleitung_id, p.startdatum + TIME '08:00', 'GEBUCHT', mp.soll_menge
  FROM materialposition mp JOIN projekt p USING (projekt_id)
  WHERE NOT EXISTS (SELECT 1 FROM materialprotokoll x WHERE x.materialposition_id = mp.materialposition_id);

-- Anteil der verstrichenen Projektlaufzeit, 0 bis 1
CREATE TEMP VIEW fortschritt AS
  SELECT projekt_id,
    least(1.0, greatest(0.0, (current_date - startdatum)::numeric / greatest(1, zieldatum - startdatum))) AS anteil
  FROM projekt;

-- Verbrauch nach Baufortschritt, je zur Haelfte auf die erste und die mittlere Buchung des Projekts
INSERT INTO materialrueckmeldung (materialposition_id, zeiteintrag_id, mitarbeiter_id, menge, zeitpunkt)
  SELECT mp.materialposition_id, b.zeiteintrag_id, b.mitarbeiter_id, h.haelfte, b.ende::timestamp
  FROM materialposition mp
  JOIN projekt p USING (projekt_id)
  JOIN fortschritt f USING (projekt_id)
  JOIN material m USING (material_id)
  CROSS JOIN LATERAL (SELECT round(mp.soll_menge * CASE WHEN p.status = 'AKTIV' THEN 0.9 * f.anteil ELSE 1 END / 2,
      CASE WHEN m.einheit = 'Stk.' THEN 0 ELSE 2 END) AS haelfte) h
  JOIN (SELECT *, row_number() OVER w AS nr, count(*) OVER (PARTITION BY projekt_id) AS anzahl
        FROM zeiteintrag WHERE ende IS NOT NULL
        WINDOW w AS (PARTITION BY projekt_id ORDER BY beginn)) b
    ON b.projekt_id = mp.projekt_id AND b.nr IN (1, b.anzahl / 2 + 1)
  WHERE h.haelfte > 0;

-- Ein offener Mehrbedarf fuer die Kueche, falls TimeCraft noch keinen angelegt hat
WITH neu AS (
  INSERT INTO antrag (typ, antragsteller_id, status, eingereicht_am, begruendung)
    SELECT 'MATERIALANPASSUNG', pg_temp.person('1012'), 'OFFEN', now() - INTERVAL '1 day',
      'Verschnitt: Astlöcher in zwei Platten, Seitenteile neu zugeschnitten.'
    WHERE NOT EXISTS (SELECT 1 FROM materialanpassungsantrag)
    RETURNING antrag_id)
INSERT INTO materialanpassungsantrag (antrag_id, materialposition_id, zusatzmenge)
  SELECT neu.antrag_id, mp.materialposition_id, 1.5
  FROM neu, materialposition mp JOIN projekt p USING (projekt_id) JOIN material m USING (material_id)
  WHERE p.name = 'Einbauküche Familie Wagner' AND m.artikelnummer = 'ART-1102';

-- Ein abgelehnter Mehrbedarf
WITH neu AS (
  INSERT INTO antrag (typ, antragsteller_id, status, eingereicht_am, begruendung, entscheider_id, entschieden_am,
      entscheidungshinweis)
    SELECT 'MATERIALANPASSUNG', pg_temp.person('1012'), 'ABGELEHNT', now() - INTERVAL '6 days',
      'Reserve für die Podeststufe.', projektleitung_id, now() - INTERVAL '5 days',
      'Der Verschnitt aus dem Lager reicht dafür aus.'
    FROM projekt WHERE name = 'Treppe Altbau Lindenstraße'
    RETURNING antrag_id)
INSERT INTO materialanpassungsantrag (antrag_id, materialposition_id, zusatzmenge)
  SELECT neu.antrag_id, min(mp.materialposition_id), 3.0
  FROM neu, materialposition mp JOIN projekt p USING (projekt_id)
  WHERE p.name = 'Treppe Altbau Lindenstraße'
  GROUP BY neu.antrag_id;

-- 7. Angebotspreis = hochgerechnete Lohn- und Materialkosten mal Marge, auf 100 Euro gerundet
UPDATE projekt p SET angebotspreis = greatest(500, round(
    (coalesce((SELECT sum(8 * m.stundensatz) FROM zeiteintrag z JOIN mitarbeiter m USING (mitarbeiter_id)
              WHERE z.projekt_id = p.projekt_id), 0)
       / CASE WHEN p.status = 'AKTIV' THEN greatest(0.25, f.anteil) ELSE 1 END
     + coalesce((SELECT sum(mp.soll_menge * m.verkaufspreis) FROM materialposition mp JOIN material m USING (material_id)
                WHERE mp.projekt_id = p.projekt_id), 0))
    * (ARRAY[1.18, 1.12, 1.22, 0.95, 1.15, 1.08, 1.25])[p.projekt_id % 7 + 1], -2))
  FROM fortschritt f WHERE f.projekt_id = p.projekt_id;

COMMIT;
\echo Demo-Daten geladen. Bitte TimeCraft im Browser neu laden.
