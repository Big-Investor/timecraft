package de.timecraft.material.service;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.material.model.Kostenuebersicht;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * PDF-Rechnung eines Projekts (FA-M4-K1). Erstellen duerfen alle, die die Kosten sehen
 * (verantwortliche Projektleitung, Geschaeftsfuehrung, Admin).
 *
 * @author Tharsan Arumuganathar
 */
@Service
public class RechnungService {

    private final KostenService kostenService;
    private final ProjektZugriff projektZugriff;
    private final Clock clock;

    /**
     * @param kostenService Gesamtauftragskosten (prueft die Rechte)
     * @param projektZugriff Projektname
     * @param clock Uhr (Europe/Berlin) fuer das Rechnungsdatum
     */
    public RechnungService(KostenService kostenService, ProjektZugriff projektZugriff, Clock clock) {
        this.kostenService = kostenService;
        this.projektZugriff = projektZugriff;
        this.clock = clock;
    }

    /**
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId Projekt
     * @return Rechnungsbetraege
     */
    @Transactional(readOnly = true)
    public Rechnung rechnung(long mitarbeiterId, Rolle rolle, long projektId) {
        Kostenuebersicht kosten = kostenService.kosten(mitarbeiterId, rolle, projektId); // prueft zuerst die Rechte
        return Rechnung.aus(projektZugriff.projektname(projektId), LocalDate.now(clock), kosten);
    }

    /**
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person, null heisst nicht angemeldet
     * @param projektId Projekt
     * @return Rechnung als PDF-Datei
     */
    @Transactional(readOnly = true)
    public byte[] pdf(long mitarbeiterId, Rolle rolle, long projektId) {
        return RechnungPdf.erzeuge(rechnung(mitarbeiterId, rolle, projektId));
    }
}
