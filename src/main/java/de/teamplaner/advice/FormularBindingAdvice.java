package de.teamplaner.advice;

import jakarta.persistence.Entity;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.core.ResolvableType;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

/**
 * Gemeinsame Regeln für Formulare, die direkt auf eine Entität gebunden werden:
 * Leere Eingaben werden zu {@code null}, und Felder, die nur der Server setzen darf, lassen sich
 * nicht über zusätzliche Request-Parameter einschleusen (z. B. {@code id} oder {@code organisation.id}).
 */
@ControllerAdvice
public class FormularBindingAdvice {

    private static final String[] NUR_SERVERSEITIG = {
            "id", "organisation", "tags", "blockiertVon", "checkliste", "erledigt",
            "erstelltAm", "erledigtAm", "abgeschlossenAm",
            "*.*", "*[*" // keine verschachtelten Pfade wie projekt.name oder tags[0]
    };

    @InitBinder
    public void entitaetsFormulareAbsichern(WebDataBinder binder) {
        if (!bindetEntitaet(binder)) return;
        binder.setDisallowedFields(NUR_SERVERSEITIG);
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    private boolean bindetEntitaet(WebDataBinder binder) {
        Object ziel = binder.getTarget();
        ResolvableType zieltyp = binder.getTargetType();
        Class<?> klasse = ziel != null ? ziel.getClass() : zieltyp != null ? zieltyp.resolve() : null;
        return klasse != null && klasse.isAnnotationPresent(Entity.class);
    }
}
