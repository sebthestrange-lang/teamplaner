package de.teamplaner.service;

import de.teamplaner.dto.BenutzerFormDTO;
import de.teamplaner.exception.EntityNotFoundException;
import de.teamplaner.model.Benutzer;
import de.teamplaner.model.Mitarbeiter;
import de.teamplaner.model.Organisation;
import de.teamplaner.model.enums.Rolle;
import de.teamplaner.repository.BenutzerRepository;
import de.teamplaner.repository.KommentarRepository;
import de.teamplaner.repository.OrganisationRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
@RequiredArgsConstructor
public class BenutzerService {

    private static final Logger log = LoggerFactory.getLogger(BenutzerService.class);

    private final BenutzerRepository benutzerRepository;
    private final OrganisationRepository organisationRepository;
    private final KommentarRepository kommentarRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;
    private final SitzungsService sitzungsService;

    public List<Benutzer> findAll() {
        return benutzerRepository.findAll();
    }

    public Benutzer findByIdOrThrow(Long id) {
        return benutzerRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Benutzer", id));
    }

    public Benutzer aktuellerBenutzer() {
        String benutzername = aktuellerName();
        return benutzerRepository.findByBenutzername(benutzername)
                .orElseThrow(() -> new IllegalStateException("Benutzer nicht gefunden: " + benutzername));
    }

    private String aktuellerName() {
        return SecurityContextHolder.getContext().getAuthentication().getName();
    }

    public boolean istBenutzernameVergeben(String benutzername) {
        return benutzerRepository.existsByBenutzername(benutzername.trim());
    }

    @Transactional
    public Benutzer speichern(BenutzerFormDTO dto, Benutzer existing) {
        if (existing != null) {
            eigenenZugangSchuetzen(dto, existing);
        }
        boolean zugangGeaendert = existing != null && aendertZugang(dto, existing);
        Benutzer benutzer = existing != null ? existing : neuerBenutzer(dto);
        benutzer.setAnzeigename(dto.getAnzeigename().trim());
        benutzer.setRolle(dto.getRolle());
        benutzer.setAktiv(dto.isAktiv());
        if (StringUtils.hasText(dto.getPasswort())) {
            benutzer.setPasswort(passwordEncoder.encode(dto.getPasswort()));
        }
        log.debug("Speichere Benutzer: {}", benutzer.getBenutzername());
        Benutzer gespeichert = benutzerRepository.save(benutzer);
        auditService.log("Benutzer", gespeichert.getId(), existing == null ? "CREATE" : "UPDATE");
        if (zugangGeaendert) {
            sitzungsService.beenden(benutzer.getBenutzername());
        }
        return gespeichert;
    }

    private void eigenenZugangSchuetzen(BenutzerFormDTO dto, Benutzer benutzer) {
        if (!benutzer.getBenutzername().equals(aktuellerName())) return;
        if (!dto.isAktiv()) {
            throw new IllegalStateException("Eigener Account kann nicht deaktiviert werden.");
        }
        if (dto.getRolle() != Rolle.ADMIN) {
            throw new IllegalStateException("Eigene Admin-Rolle kann nicht geändert werden.");
        }
    }

    private boolean aendertZugang(BenutzerFormDTO dto, Benutzer benutzer) {
        return dto.getRolle() != benutzer.getRolle()
                || dto.isAktiv() != benutzer.isAktiv()
                || StringUtils.hasText(dto.getPasswort());
    }

    private Benutzer neuerBenutzer(BenutzerFormDTO dto) {
        Organisation organisation = organisationRepository.findById(dto.getOrganisationId())
                .orElseThrow(() -> new EntityNotFoundException("Organisation", dto.getOrganisationId()));
        return Benutzer.builder()
                .benutzername(dto.getBenutzername().trim())
                .organisation(organisation)
                .build();
    }

    @Transactional
    public void loeschen(Long id) {
        Benutzer benutzer = findByIdOrThrow(id);
        if (benutzer.getBenutzername().equals(aktuellerName())) {
            throw new IllegalStateException("Eigener Account kann nicht gelöscht werden.");
        }
        if (kommentarRepository.existsByBenutzerId(id)) {
            throw new IllegalStateException("„" + benutzer.getBenutzername()
                    + "“ hat Kommentare verfasst und kann nicht gelöscht werden. Bitte stattdessen deaktivieren.");
        }
        log.debug("Lösche Benutzer: {}", benutzer.getBenutzername());
        benutzerRepository.deleteById(id);
        auditService.log("Benutzer", id, "DELETE");
        sitzungsService.beenden(benutzer.getBenutzername());
    }

    @Transactional
    public void passwortSetzen(Long id, String neuesPasswort) {
        Benutzer benutzer = findByIdOrThrow(id);
        benutzer.setPasswort(passwordEncoder.encode(neuesPasswort));
        benutzerRepository.save(benutzer);
        auditService.log("Benutzer", id, "PASSWORT_RESET");
        sitzungsService.beenden(benutzer.getBenutzername());
    }

    /**
     * Ändert das Passwort des angemeldeten Benutzers und meldet dessen übrige Geräte ab.
     *
     * @return false, wenn das bisherige Passwort nicht stimmt
     */
    @Transactional
    public boolean eigenesPasswortAendern(String bisherigesPasswort, String neuesPasswort) {
        Benutzer benutzer = aktuellerBenutzer();
        if (!passwordEncoder.matches(bisherigesPasswort, benutzer.getPasswort())) {
            return false;
        }
        benutzer.setPasswort(passwordEncoder.encode(neuesPasswort));
        benutzerRepository.save(benutzer);
        auditService.log("Benutzer", benutzer.getId(), "PASSWORT_AENDERUNG");
        sitzungsService.beenden(benutzer.getBenutzername());
        return true;
    }

    /** Verbindet das eigene Konto mit einem Mitarbeiter; null hebt die Verbindung auf. */
    @Transactional
    public void mitarbeiterZuordnen(Mitarbeiter mitarbeiter) {
        Benutzer benutzer = aktuellerBenutzer();
        benutzer.setMitarbeiter(mitarbeiter);
        benutzerRepository.save(benutzer);
    }

    public long count() {
        return benutzerRepository.count();
    }

    public String getDashboardLayout() {
        return benutzerRepository.findByBenutzername(aktuellerName())
                .map(Benutzer::getDashboardLayout)
                .orElse(null);
    }

    @Transactional
    public void dashboardLayoutSpeichern(String layoutJson) {
        Benutzer benutzer = aktuellerBenutzer();
        benutzer.setDashboardLayout(layoutJson);
        benutzerRepository.save(benutzer);
    }
}
