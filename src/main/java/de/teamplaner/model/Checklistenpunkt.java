package de.teamplaner.model;

import jakarta.persistence.*;
import lombok.*;

/** Ein Teilschritt einer Aufgabe. */
@Entity
@Table(name = "checklistenpunkte")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Checklistenpunkt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "aufgabe_id", nullable = false)
    private Aufgabe aufgabe;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String inhalt;

    @Column(nullable = false)
    private boolean erledigt;

    /** Stelle in der Checkliste, von 0 an lückenlos. */
    @Column(nullable = false)
    private int position;
}
