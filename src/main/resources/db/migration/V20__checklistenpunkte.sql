-- Teilschritte einer Aufgabe zum Abhaken
CREATE TABLE checklistenpunkte (
    id         BIGINT AUTO_INCREMENT PRIMARY KEY,
    aufgabe_id BIGINT  NOT NULL,
    inhalt     TEXT    NOT NULL,
    erledigt   BOOLEAN NOT NULL DEFAULT FALSE,
    position   INT     NOT NULL,
    FOREIGN KEY (aufgabe_id) REFERENCES aufgaben(id) ON DELETE CASCADE
);
