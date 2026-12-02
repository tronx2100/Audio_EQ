# Plan: Hörtest pro Ohr & Adaptiv-Modus

*Stand: 02.12.2026 · Idee: tronx2100 · Ausarbeitung: gemeinsam mit Claude · Codename: **Projekt Claudi & tronx2100***

> **Ziel:** Ein Hörtest, der anders ist als die üblichen – ohne Zeitdruck, ohne Mogeln, pro Ohr –
> und ein EQ-Modus, der das Ergebnis **mit dem eigenen Klangprofil verschmilzt**, statt die
> „Taubheitskurve“ stur glattzubügeln.

---

## Übersicht

| Etappe | Was | Ergebnis |
|---|---|---|
| **1** | Hörtest | Hörschwelle je Frequenz und Ohr |
| **2** | Ergebnis-Anzeige | Hörkurve (Audiogramm), Klartext, Zuverlässigkeit |
| **3** | Adaptiv-Modus | Teilausgleich, verschmolzen mit dem Klangprofil |

Jede Etappe wird einzeln gebaut, auf dem Handy getestet und erst dann die nächste begonnen.

**Rahmenbedingungen**
- **Keine Mikrofon-Berechtigung** (`RECORD_AUDIO`), keine neue Berechtigung – der Test spielt nur Töne ab.
- **Kein medizinischer Test.** Ohne geeichten Kopfhörer sind die Werte *relativ* (Vergleich der
  Frequenzen und Ohren untereinander), nicht absolut wie beim Hörakustiker. Für den EQ ist genau das nützlich.

---

## Etappe 1 – Der Hörtest

### Grundprinzip (Idee tronx2100)
- **Matrix** aus Frequenz × Pegel in **5-dB-Stufen**
- **Zufällige Reihenfolge** – niemand weiß, was als Nächstes kommt → kein Mogeln
- **Nur Ja / Nein** – kein „schnell drücken, wenn man was hört“, also keine Reaktionszeit, keine Nervosität
- **Beliebig viel Zeit** pro Frage
- **Genau eine Frequenz mit einem Pegel** pro Frage

### Frequenzen (gründliche Variante)
**250 · 500 · 1 000 · 2 000 · 3 000 · 4 000 · 6 000 · 8 000 Hz** – jeweils **links und rechts** getrennt.

### Ton-/Stille-Wechsel (Idee tronx2100)
Solange die Ja/Nein-Frage angezeigt wird, läuft in Schleife:
- ca. **1 s Ton**, ca. **1 s Stille** – der Kontrast macht leise Töne viel besser erkennbar,
  und das Gehör „gewöhnt“ sich nicht an einen Dauerton
- **leichte Zufallsschwankung** im Takt (0,8–1,3 s), damit man nahe der Schwelle keinen
  „erwarteten“ Ton hört, der gar nicht da ist
- **weiches Ein-/Ausblenden** (kein Knacken)
- **keine Animation im Takt des Tons** auf dem Bildschirm – sonst schaut man hin statt hinzuhören

### Schlaue Eingrenzung statt voller Matrix
Die volle Matrix wären 8 Frequenzen × 2 Ohren × ~14 Pegel = **224 Fragen**.
Stattdessen wird pro Frequenz und Ohr gezielt die Schwelle gesucht (Prinzip wie beim Hörakustiker,
„Hughson-Westlake“): gehört → leiser, nicht gehört → lauter, bis die Schwelle feststeht.
Frequenzen und Ohren werden dabei **zufällig gemischt**.
→ etwa **80–100 Fragen**, rund **8–10 Minuten**.

### Blindproben gegen Mogeln
Ab und zu kommt **gar kein Ton** (Stille wechselt mit Stille). Wer dort „Ja“ sagt, hat sich etwas
eingebildet – das fließt in eine **Zuverlässigkeitsangabe** ein, z. B.
*„2 von 12 Blindproben falsch – Ergebnis eingeschränkt verlässlich“*.

### Ablauf & Sicherheit
1. Kopfhörer aufsetzen, ruhige Umgebung
2. Medienlautstärke auf festen Wert – **ändert sie sich während des Tests, warnt die App**
3. Test startet **leise**; feste **Obergrenze**, es kommt nie ein unangenehm lauter Ton
4. Unterbrechen und später fortsetzen soll möglich sein

---

## Etappe 2 – Ergebnis anzeigen

*„Man soll sehen, was man nicht mehr hört.“*

- **Hörkurve (Audiogramm)** pro Ohr, wie beim Hörakustiker:
  **links = blau ✕**, **rechts = rot ○**; oben „gut hörbar“, nach unten „schlechter“
- **Klartext**, z. B.
  *„Ab 6 kHz hörst du links etwa 15 dB weniger als in deinem besten Bereich. Rechts ist es ausgeglichen.“*
- **Zuverlässigkeit** aus den Blindproben
- Ergebnis wird gespeichert (pro Kopfhörer sinnvoll) und ist im **Backup** enthalten
- Knopf **„Als Hörkorrektur verwenden“** → Etappe 3

---

## Etappe 3 – Adaptiv-Modus: Messung × Klangprofil

### Warum nicht einfach die Kurve umkehren?
Hört man bei 8 kHz 20 dB schlechter und der EQ hebt stur +20 dB an:
- klingt es **schrill** – ein geschwächtes Ohr ist bei lauten Tönen oft trotzdem empfindlich („Recruitment“)
- frisst es **Headroom** – alles andere muss leiser werden
- hilft es bei sehr großen Verlusten **gar nicht mehr**

Hörgeräte gleichen deshalb **nur teilweise** aus (Half-Gain-Regel, NAL-Verfahren).

### Wie die Hörkorrektur berechnet wird
1. **Bezug ist der eigene beste Frequenzbereich** – ausgeglichen wird nur, wo man *schlechter* hört
2. **Unterschiede unter 5 dB ignorieren** (Messgenauigkeit, kein Hörverlust)
3. **Teilausgleich:** standardmäßig **50 %** des Verlusts, **höchstens +8 dB** je Frequenz
4. **Sanft zurücknehmen** bei sehr großen Verlusten statt weiter hochzudrehen
5. **Glätten** über die Frequenzen – keine spitzen Zacken
6. **Pro Ohr getrennt**; ist ein Ohr insgesamt schwächer, wird die **Balance behutsam** angepasst

### Verschmelzen mit dem Klangprofil
- Die Hörkorrektur ist eine **eigene Schicht unter den 10 Reglern und Presets** (z. B. „SpaceOne“).
  Das Klangprofil bleibt, wie es ist – es wird nur *durch die eigenen Ohren hindurch* richtig hörbar.
- Die App hat dafür schon den Platz: die „Persönliche Hörkurve (pro Ohr)“ – bisher nur mit
  manuellen Reglern. Der Test füllt sie künftig intelligent (8 Messpunkte → 31 Bänder).
- **Regler „Stärke der Hörkorrektur“**: 0–100 %, Standard 50 %
- **Ein/Aus-Schalter** zum direkten Vergleich (hier mit echtem Sinn)
- Headroom-Management und Limiter wie bisher → kein Übersteuern

### Eingewöhnung (Idee aus der Hörgeräte-Praxis)
Man gewöhnt sich an den eigenen (oft dumpfen) Klang und weiß gar nicht, wie es klingen könnte.
Eine plötzliche volle Korrektur wirkt deshalb anfangs oft „zu hell“ oder „zu scharf“, obwohl sie
stimmt – das Gehirn braucht Zeit.
- **Start mit ca. 30 %** Korrekturstärke nach einer neuen Messung.
- **Optionale „Eingewöhnung“** (Schalter, Standard an): Stärke steigt über **1–2 Wochen** automatisch
  in kleinen Schritten bis zum Zielwert (Standard 50 %). Kleine Anzeige: *„Eingewöhnung: Tag 4 von 14“*.
- **Jederzeit von Hand übersteuerbar** – wer den Regler bewegt, beendet die Automatik.
- Der **Ein/Aus-Vergleich** im Ergebnis zeigt, „wie es klingen könnte“ – dort hat er eine echte Aufgabe.
- Fortschritt wird pro Hörprofil gespeichert und ist im Backup enthalten.

### Wie „pro Ohr“ technisch funktioniert
Die Engine ist **schon zweikanalig** – wir müssen nichts erfinden, nur Messwerte einspeisen:
- `DynamicsProcessing` läuft mit **2 Kanälen** (0 = links, 1 = rechts).
- Unterscheiden sich linke und rechte Kurve, setzt die Engine jedes Band **pro Kanal**
  (`setPreEqBandByChannelIndex(0|1, …)`), sonst gemeinsam.
- Die vorhandene `PersonalHearingCurve` hat bereits `leftEarBoostDb` / `rightEarBoostDb`; daraus werden
  getrennte 31-Band-Korrekturen (`hearingL31`, `hearingR31`) – linker Kanal = linkes Ohr.

**Nötiger Umbau:** Hörkurve von 6 auf **8 Punkte** erweitern (3 kHz und 6 kHz ergänzen; Datenmodell +
Datenbank + Backup). Die Interpolation auf 31 Bänder kann das bereits.

**Grenzen (im Ergebnis ehrlich anzeigen):**
- Nur mit **Kopfhörern** sinnvoll – beim Handy-Lautsprecher hören beide Ohren beide Kanäle
  → dort den **Mittelwert** beider Ohren verwenden.
- **Kopfhörer richtig herum:** Test beginnt mit kurzer Seitenprüfung („Hörst du das links?“).
- **3D-Surround / Crossfeed** mischen L und R teilweise – Korrektur wirkt dann etwas weicher (Hinweis).
- In der Notlösung **„Native 5-Band-FX“** (ohne DynamicsProcessing) keine Kanaltrennung → Mittelwert.

### Speichern pro Kopfhörer & Export (Hinweis tronx2100)
Heute ist die Hörkurve **global** (Tabelle `hearing_curve`, genau eine Zeile `id = 1`). Das reicht nicht.
- **Neue Tabelle `hearing_profiles` pro Ausgabegerät** (gleicher `device_key` wie die EQ-Profile):
  Kopfhörer wechseln → passendes Hörprofil kommt automatisch mit.
- **Rohmessung mitspeichern**, nicht nur die Korrektur: Schwelle je Frequenz und Ohr, Datum,
  Kopfhörername, Zuverlässigkeit (Blindproben). So kann die Korrektur später mit verbesserter Formel
  **neu berechnet** werden, ohne neu zu messen.
- **Backup:** Tabelle in die Whitelist von `SettingsBackup` aufnehmen → Export/Import inklusive;
  alte Backups ohne Hörprofile funktionieren weiter.
- **Migration:** vorhandene manuelle Hörkurve einmalig als Startwert übernehmen.
- **Lautsprecher / ohne Messung:** Mittelwert beider Ohren bzw. Korrektur aus.

### Optional, später
- **Mehrere Personen** (Familie 😄): Hörprofil = **Person × Kopfhörer**. Kleine Auswahl
  „Wer hört gerade?“ (Name/Emoji), Standard „Ich“ – Einzelnutzer merken nichts davon.
  Datenmodell von Anfang an so anlegen, dass eine `person_id` später leicht dazukommt.
- Korrektur bei **leiser Lautstärke etwas kräftiger**, bei lauter schwächer (passt zum
  Recruitment-Effekt und zur vorhandenen Lautstärke-Kontur)

---

## Weitere offene Punkte (unabhängig vom Hörtest)
- **Gehörschutz (als Erstes in der nächsten Sitzung):** Lautstärke-Warnung im Shizuku-Modus nur mit
  Zustimmung abschalten – einmaliger Dialog (Standard: „Warnung behalten“), Schalter in den Einstellungen,
  beim Zurückschalten Android-Wert wiederherstellen; Hersteller-Audio-Apps nur nach Zustimmung beenden
- **Preset löschen** mit Rückfrage
- **Leveler** als zweiter PR an Lucksom, nach Antwort auf PR #1
- **Aufräumen:** ungenutzte `DspV4Engine`
