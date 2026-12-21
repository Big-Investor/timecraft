package de.timecraft.zeiterfassung.service;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Trägt beim Start der Anwendung die Feiertage ein, damit sie nicht von Hand angelegt werden müssen.
 *
 * @author Bennet Antonio Brinkmeier
 */
@Component
public class FeiertagVorbelegung {

    private final FeiertagService feiertagService;

    public FeiertagVorbelegung(FeiertagService feiertagService) {
        this.feiertagService = feiertagService;
    }

    /** Belegt die Feiertage vor, sobald die Anwendung bereit ist. */
    @EventListener(ApplicationReadyEvent.class)
    public void beimStart() {
        feiertagService.vorbelegen();
    }
}
