package de.teamplaner.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import de.teamplaner.model.enums.ProjektStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "projekte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Projekt {

    private static final String PM_LINK_MUSTER = "(?i)https?://.+";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @NotBlank(message = "Name darf nicht leer sein")
    @Size(max = 255, message = "Name darf höchstens 255 Zeichen haben")
    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String beschreibung;

    @NotNull(message = "Status muss angegeben werden")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProjektStatus status;

    @Pattern(regexp = Farben.HEX_MUSTER, message = Farben.MELDUNG)
    @Builder.Default
    @Column
    private String farbe = Farben.STANDARD;

    @Column(name = "faellig_am")
    private LocalDate faelligAm;

    @CreationTimestamp
    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private LocalDateTime erstelltAm;

    @Size(max = 500, message = "Link darf höchstens 500 Zeichen haben")
    @Pattern(regexp = PM_LINK_MUSTER, message = "Bitte eine Adresse angeben, die mit http:// oder https:// beginnt")
    @Column(name = "pm_link", length = 500)
    private String pmLink;

    /** Nur http(s)-Adressen werden als Link ausgegeben – das schützt auch vor javascript:-URLs in Altdaten. */
    public boolean hatPmLink() {
        return pmLink != null && pmLink.matches(PM_LINK_MUSTER);
    }
}
