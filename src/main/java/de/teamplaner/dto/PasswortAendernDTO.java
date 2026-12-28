package de.teamplaner.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PasswortAendernDTO {

    @NotEmpty(message = "Bitte das aktuelle Passwort eingeben.")
    private String aktuellesPasswort;

    private String neuesPasswort;
    private String passwortBestaetigung;
}
