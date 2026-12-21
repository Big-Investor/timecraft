package de.timecraft.zeiterfassung.view;

import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.notification.NotificationVariant;

/**
 * Zeigt einen Hinweis oben auf der Seite, z. B. zu fehlender Pause oder einem Feiertag. Er bleibt mit 8 Sekunden
 * länger stehen als die Meldungen des Gerüsts (5 Sekunden).
 *
 * @author Noah Cipa
 */
public final class Hinweis {

    private static final int DAUER_MS = 8000;

    private Hinweis() {
        // Nur statische Methoden
    }

    /** Ein leerer Text heißt: Es gibt keinen Hinweis. Dann erscheint nichts. */
    public static void zeigen(String text) {
        if (text.isEmpty()) {
            return;
        }
        Notification.show(text, DAUER_MS, Notification.Position.TOP_CENTER)
                .addThemeVariants(NotificationVariant.LUMO_CONTRAST);
    }
}
