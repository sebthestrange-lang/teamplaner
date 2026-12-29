// Checkliste auf der Detailseite einer Aufgabe. Abhaken läuft wie überall über data-aendern in app.js.
(() => {
    const karte = document.querySelector('.checkliste');
    const formular = karte?.querySelector('.check-neu');
    if (!formular) return; // Nur lesen

    const liste = () => karte.querySelector('ul');
    const textVon = zeile => zeile.querySelector('.check-text').textContent;
    const stelleVon = zeile => [...liste().children].indexOf(zeile);

    // ---- Auffrischen wartet, solange ein Punkt bearbeitet oder gezogen wird ----
    let zieht = false;
    let aufgeschoben = false;
    document.addEventListener('auffrischen', ereignis => {
        if (!zieht && !document.activeElement.matches('.check-text')) return;
        ereignis.preventDefault();
        aufgeschoben = true;
    });
    function nachholen() {
        if (aufgeschoben) auffrischen();
        aufgeschoben = false;
    }

    // ---- Text direkt in der Zeile ändern ----
    let vorher = '';
    function textSpeichern(feld) {
        const inhalt = feld.textContent.trim();
        const geaendert = inhalt && inhalt !== vorher;
        if (!geaendert) feld.textContent = vorher;
        vorher = feld.textContent;
        if (geaendert) aendern({adresse: feld.closest('li').dataset.adresse, daten: {inhalt}});
        return geaendert;
    }
    karte.addEventListener('focusin', ({target}) => {
        if (target.matches('.check-text')) vorher = target.textContent;
    });
    karte.addEventListener('focusout', ({target}) => {
        if (target.matches('.check-text') && !textSpeichern(target)) nachholen();
    });
    addEventListener('pagehide', () => {
        if (document.activeElement.matches('.check-text')) textSpeichern(document.activeElement);
    });

    // ---- Verschieben ----
    async function verschieben(zeile) {
        if (!await aendern({adresse: zeile.dataset.adresse, daten: {stelle: stelleVon(zeile)}})) auffrischen();
    }
    let sortierbar = null;
    function ziehenEinrichten() {
        sortierbar?.destroy();
        sortierbar = liste() && new Sortable(liste(), {
            handle: '.check-griff',
            animation: 150,
            ghostClass: 'kanban-ghost',
            forceFallback: true, // Firefox zieht sonst nicht an einem Knopf
            onStart: () => zieht = true,
            onEnd: ({item, oldIndex, newIndex}) => {
                zieht = false;
                if (oldIndex === newIndex) nachholen();
                else verschieben(item);
            }
        });
    }
    document.addEventListener('aufgefrischt', ziehenEinrichten);
    ziehenEinrichten();

    karte.addEventListener('keydown', ereignis => {
        const {key, target} = ereignis;
        const zeile = target.closest('li');
        if (target.matches('.check-text') && !ereignis.isComposing && (key === 'Enter' || key === 'Escape')) {
            ereignis.preventDefault();
            if (key === 'Escape') target.textContent = vorher;
            zeile.querySelector('.tag-haken').focus(); // Das Verlassen speichert
        } else if (target.matches('.check-griff') && (key === 'ArrowUp' || key === 'ArrowDown')) {
            ereignis.preventDefault();
            const nachbar = key === 'ArrowUp' ? zeile.previousElementSibling : zeile.nextElementSibling;
            if (!nachbar) return;
            nachbar[key === 'ArrowUp' ? 'before' : 'after'](zeile);
            target.focus();
            verschieben(zeile);
        }
    });

    // ---- Löschen; „Rückgängig“ legt den Punkt an derselben Stelle neu an ----
    karte.addEventListener('click', async ({target}) => {
        const knopf = target.closest('.check-loeschen');
        if (!knopf || knopf.disabled) return;
        const zeile = knopf.closest('li');
        const text = textVon(zeile);
        const kreuz = zeile.classList.contains('tag-erledigt') ? 'x' : ' ';
        knopf.disabled = true;
        const geloescht = await aendern({
            adresse: zeile.dataset.adresse + '/loeschen',
            zurueckAdresse: liste().dataset.adresse,
            zurueck: {punkte: `[${kreuz}] ${text}`, stelle: stelleVon(zeile)},
            text: `„${text}“ wurde gelöscht.`
        });
        if (!geloescht) knopf.disabled = false;
    });

    // ---- Neue Punkte: jede Zeile wird einer ----
    const feld = formular.elements.punkte;
    const knopf = formular.querySelector('button');
    function anpassen() {
        const anzahl = feld.value.split('\n').filter(zeile => zeile.trim()).length;
        knopf.textContent = anzahl > 1 ? `${anzahl} Punkte hinzufügen` : 'Hinzufügen';
        feld.style.height = 'auto';
        feld.style.height = feld.scrollHeight + feld.offsetHeight - feld.clientHeight + 'px';
    }
    feld.addEventListener('input', anpassen);
    feld.addEventListener('keydown', ereignis => {
        if (ereignis.key !== 'Enter' || ereignis.shiftKey || ereignis.isComposing) return;
        ereignis.preventDefault();
        formular.requestSubmit();
    });
    formular.addEventListener('submit', async ereignis => {
        ereignis.preventDefault();
        const punkte = feld.value;
        feld.focus();
        if (!punkte.trim()) return;
        feld.value = ''; // Sofort frei für den nächsten Punkt
        anpassen();
        if (await aendern({adresse: formular.action, daten: {punkte}})) return;
        feld.value = punkte + (feld.value && '\n' + feld.value);
        anpassen();
    });
})();
