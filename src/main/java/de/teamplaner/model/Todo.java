package de.teamplaner.model;

import de.teamplaner.model.enums.TodoWiederholung;
import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "todos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Todo {

    /** Vorbelegung für neue Todos: mittlere Dringlichkeit. */
    public static final int STANDARD_PRIORITAET = 3;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Titel darf nicht leer sein")
    @Size(max = 255, message = "Titel darf höchstens 255 Zeichen haben")
    @Column(nullable = false)
    private String titel;

    @Column(columnDefinition = "TEXT")
    private String beschreibung;

    @NotNull(message = "Priorität muss angegeben werden")
    @Min(value = 1, message = "Priorität muss mindestens 1 sein")
    @Builder.Default
    @Column(nullable = false)
    private Integer prioritaet = STANDARD_PRIORITAET;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @Builder.Default
    @Column(nullable = false)
    private boolean erledigt = false;

    @Column(name = "faellig_am")
    private LocalDate faelligAm;

    @CreationTimestamp
    @Column(name = "erstellt_am", nullable = false, updatable = false)
    private LocalDateTime erstelltAm;

    @Column(name = "erledigt_am")
    private LocalDateTime erledigtAm;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TodoWiederholung wiederholung = TodoWiederholung.KEINE;
}
