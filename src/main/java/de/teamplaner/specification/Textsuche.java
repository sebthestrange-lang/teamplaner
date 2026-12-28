package de.teamplaner.specification;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.Arrays;

/** Suchbedingung über mehrere Textfelder: Jedes Wort muss in mindestens einem davon vorkommen. */
public final class Textsuche {

    private static final char MASKIERUNG = '\\';

    private Textsuche() {}

    public static <T> Specification<T> inFeldern(String suche, String... felder) {
        if (!StringUtils.hasText(suche)) return Specification.unrestricted();
        String[] woerter = suche.strip().toLowerCase().split("\\s+");
        return (root, query, cb) -> cb.and(Arrays.stream(woerter)
                .map(wort -> cb.or(Arrays.stream(felder)
                        .map(feld -> cb.like(cb.lower(root.get(feld)), "%" + maskiert(wort) + "%", MASKIERUNG))
                        .toArray(Predicate[]::new)))
                .toArray(Predicate[]::new));
    }

    /** % und _ sind in LIKE Platzhalter; wer danach sucht, meint aber das Zeichen selbst. */
    private static String maskiert(String wort) {
        return wort.replaceAll("[\\\\%_]", "\\\\$0");
    }
}
