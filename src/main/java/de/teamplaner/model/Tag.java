package de.teamplaner.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.*;

@Entity
@Table(name = "tags")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(of = "id")
public class Tag {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Name darf nicht leer sein")
    @Size(max = 100, message = "Name darf höchstens 100 Zeichen haben")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "Farbe darf nicht leer sein")
    @Pattern(regexp = Farben.HEX_MUSTER, message = Farben.MELDUNG)
    @Builder.Default
    @Column(nullable = false)
    private String farbe = Farben.STANDARD;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;
}
