package de.teamplaner.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "mitarbeiter")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Mitarbeiter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @NotBlank(message = "Vorname darf nicht leer sein")
    @Size(max = 255, message = "Vorname darf höchstens 255 Zeichen haben")
    @Column(name = "vorname", nullable = false)
    private String vorname;

    @NotBlank(message = "Nachname darf nicht leer sein")
    @Size(max = 255, message = "Nachname darf höchstens 255 Zeichen haben")
    @Column(name = "nachname", nullable = false)
    private String nachname;

    @Size(max = 255, message = "Rolle darf höchstens 255 Zeichen haben")
    @Column(name = "rolle")
    private String rolle;

    @Email(message = "Bitte eine gültige E-Mail-Adresse angeben")
    @Size(max = 255, message = "E-Mail darf höchstens 255 Zeichen haben")
    @Column(name = "email")
    private String email;

    @Size(max = 50, message = "Telefon darf höchstens 50 Zeichen haben")
    @Column(name = "telefon")
    private String telefon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @Builder.Default
    @Column(name = "benachrichtigungen_aktiv", nullable = false)
    private boolean benachrichtigungenAktiv = true;

    @CreationTimestamp
    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private LocalDateTime erstelltAm;

    public String getVollstaendigerName() {
        return vorname + " " + nachname;
    }

    public String getInitialen() {
        return String.valueOf(vorname.charAt(0)).toUpperCase()
             + String.valueOf(nachname.charAt(0)).toUpperCase();
    }

    /** Farbe des Avatars: die des Teams, ohne Team die Standardfarbe. */
    public String getFarbe() {
        return team == null ? Farben.STANDARD : team.getFarbe();
    }
}
