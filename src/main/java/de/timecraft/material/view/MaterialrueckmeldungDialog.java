package de.timecraft.material.view;

import de.timecraft.benutzer.api.Rolle;
import de.timecraft.geruest.common.Meldungen;
import de.timecraft.material.api.MaterialInfo;
import de.timecraft.material.service.MaterialrueckmeldungService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.textfield.BigDecimalField;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dialog nach dem Ausstempeln aus einem Projekt (FA-M4-K2): verbrauchte Mengen der eingeplanten
 * Materialien angeben oder ueberspringen. M2 oeffnet ihn ueber {@link #oeffnen}.
 *
 * @author Tharsan Arumuganathar
 */
public class MaterialrueckmeldungDialog extends Dialog {

    private final Map<Long, BigDecimalField> felder = new LinkedHashMap<>();

    /**
     * Oeffnet den Dialog nur, wenn zur Buchung Material eingeplant ist; sonst passiert nichts.
     *
     * @param service Rueckmeldungen
     * @param mitarbeiterId angemeldete Person
     * @param rolle Rolle der angemeldeten Person
     * @param zeiteintragId gerade beendete Buchung
     */
    public static void oeffnen(MaterialrueckmeldungService service, long mitarbeiterId, Rolle rolle,
            long zeiteintragId) {
        try {
            List<MaterialInfo> materialien = service.materialienZurBuchung(mitarbeiterId, rolle, zeiteintragId);
            if (!materialien.isEmpty()) {
                new MaterialrueckmeldungDialog(service, mitarbeiterId, rolle, zeiteintragId, materialien).open();
            }
        } catch (RuntimeException fehler) {
            Meldungen.fehler(fehler);
        }
    }

    private MaterialrueckmeldungDialog(MaterialrueckmeldungService service, long mitarbeiterId, Rolle rolle,
            long zeiteintragId, List<MaterialInfo> materialien) {
        setHeaderTitle("Material zurückmelden");
        setWidth("28rem");
        setMaxWidth("100%");
        add(new Paragraph("Wie viel Material haben Sie verbraucht? Leere Felder werden nicht gespeichert."));
        for (MaterialInfo material : materialien) {
            BigDecimalField feld = new BigDecimalField(material.bezeichnung() + " (" + material.einheit() + ")");
            feld.setWidthFull();
            felder.put(material.materialId(), feld);
            add(feld);
        }
        Button speichern = new Button("Speichern", ereignis -> {
            try {
                service.melden(mitarbeiterId, rolle, zeiteintragId, mengen());
                Meldungen.erfolg("Materialverbrauch gespeichert.");
                close();
            } catch (RuntimeException fehler) {
                Meldungen.fehler(fehler);
            }
        });
        speichern.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        getFooter().add(new Button("Überspringen", ereignis -> close()), speichern);
    }

    private Map<Long, BigDecimal> mengen() {
        Map<Long, BigDecimal> mengen = new LinkedHashMap<>();
        felder.forEach((materialId, feld) -> mengen.put(materialId, feld.getValue()));
        return mengen;
    }
}
