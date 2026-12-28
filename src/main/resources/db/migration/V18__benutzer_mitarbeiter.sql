-- Verbindet ein Benutzerkonto mit dem Mitarbeiter, dem Aufgaben zugewiesen werden (Seite „Mein Tag“)
ALTER TABLE benutzer ADD COLUMN mitarbeiter_id BIGINT;
ALTER TABLE benutzer ADD CONSTRAINT fk_benutzer_mitarbeiter
    FOREIGN KEY (mitarbeiter_id) REFERENCES mitarbeiter(id) ON DELETE SET NULL;
