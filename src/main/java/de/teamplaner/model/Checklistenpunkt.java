package de.teamplaner.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;

/** Ein Teilschritt einer Aufgabe. Gespeichert wird nur, was sich geändert hat: Zwei Personen können gleichzeitig abhaken und umformulieren. */
@Entity
@DynamicUpdate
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
