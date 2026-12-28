package de.teamplaner.dto;

import de.teamplaner.model.enums.Rolle;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class BenutzerFormDTO {
    private Long id;

    @NotBlank(message = "Benutzername darf nicht leer sein")
    @Size(max = 100, message = "Benutzername darf höchstens 100 Zeichen haben")
    private String benutzername;

    @NotBlank(message = "Anzeigename darf nicht leer sein")
    @Size(max = 200, message = "Anzeigename darf höchstens 200 Zeichen haben")
    private String anzeigename;

    @NotNull(message = "Bitte eine Rolle auswählen")
    private Rolle rolle;

    private String passwort;
    private String passwortBestaetigung;
    private boolean aktiv = true;
    private Long organisationId;
}
