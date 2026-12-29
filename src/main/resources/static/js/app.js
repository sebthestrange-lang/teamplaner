// Gemeinsames Verhalten aller Seiten.

/** Zeigt eine Meldung unten rechts, auf Wunsch mit einem Knopf wie „Rückgängig“. Sie löst die vorige ab; nur Fehler bleiben stehen. */
function meldung(text, {art = 'success', knopf, beiKlick} = {}) {
    document.querySelectorAll('.toast:not(.text-bg-danger)').forEach(vorige => vorige.remove());
    const toast = document.createElement('div');
    toast.className = `toast align-items-center text-bg-${art} border-0`;
    toast.setAttribute('role', 'alert');
    const zeile = toast.appendChild(document.createElement('div'));
    zeile.className = 'd-flex align-items-center';
    const inhalt = zeile.appendChild(document.createElement('div'));
    inhalt.className = 'toast-body flex-grow-1';
    inhalt.textContent = text;
    if (knopf) {
        const aktion = zeile.appendChild(document.createElement('button'));
        aktion.type = 'button';
        aktion.className = 'btn btn-sm btn-link link-light fw-semibold text-nowrap';
        aktion.textContent = knopf;
        aktion.addEventListener('click', () => {
            bootstrap.Toast.getInstance(toast).hide();
            beiKlick();
        });
    }
    const schliessen = zeile.appendChild(document.createElement('button'));
    schliessen.type = 'button';
    schliessen.className = 'btn-close btn-close-white me-2';
    schliessen.dataset.bsDismiss = 'toast';
    schliessen.setAttribute('aria-label', 'Schließen');
    document.querySelector('.toast-container').appendChild(toast);
    toast.addEventListener('hidden.bs.toast', () => toast.remove());
    new bootstrap.Toast(toast, {delay: knopf ? 7000 : 3500, autohide: art !== 'danger'}).show();
}

let gesendet = 0;
let vorige = Promise.resolve();

/**
 * Schickt Formulardaten im Hintergrund ab. Nur 201 und 204 heißen gespeichert:
 * Eine abgelaufene Sitzung liefert stattdessen die Login-Seite mit Status 200.
 * Änderungen gehen nacheinander hinaus, sonst könnten sich zwei schnelle am selben Eintrag überholen.
 */
function senden(adresse, daten = {}) {
    gesendet++;
    const ergebnis = vorige.then(() => abschicken(adresse, new URLSearchParams(daten)));
    vorige = ergebnis.catch(() => {});
    return ergebnis;
}

async function abschicken(adresse, daten) {
    const antwort = await fetch(adresse, {
        method: 'POST',
        headers: {
            'X-Requested-With': 'XMLHttpRequest',
            'X-CSRF-TOKEN': document.querySelector('meta[name="csrf-token"]').content
        },
        body: daten,
        keepalive: String(daten).length < 60000 // Auch beim Verlassen der Seite noch zustellen; mehr als 64 KB lehnt der Browser dann ab
    });
    if (antwort.status !== 201 && antwort.status !== 204) throw new Error('Status ' + antwort.status);
    return antwort;
}

let zeigerGedrueckt = false;
document.addEventListener('pointerdown', () => zeigerGedrueckt = true, true);
['pointerup', 'pointercancel'].forEach(art => document.addEventListener(art, () => zeigerGedrueckt = false, true));

/** Verschwände ein Knopf zwischen Drücken und Loslassen, ginge der Klick verloren. */
async function warteAufLoslassen() {
    for (let i = 0; zeigerGedrueckt && i < 40; i++) await new Promise(weiter => setTimeout(weiter, 25));
}

/**
 * Holt die Seite neu und tauscht nur die mit data-frisch markierten Bereiche aus; Eingaben und Bildlauf bleiben.
 * Elemente mit gleichem data-gleiten bewegen sich an ihren neuen Platz und bleiben dabei anklickbar.
 */
async function auffrischen() {
    const stand = gesendet;
    const antwort = await fetch(location.href);
    if (!antwort.ok || antwort.redirected) return location.reload();
    const neu = new DOMParser().parseFromString(await antwort.text(), 'text/html');
    await warteAufLoslassen();
    if (stand !== gesendet) return; // Inzwischen kam eine weitere Änderung hinzu, die selbst auffrischt
    if (!document.dispatchEvent(new Event('auffrischen', {cancelable: true}))) return; // Eine Seite kann es aufschieben
    const gleitende = () => [...document.querySelectorAll('[data-gleiten]')];
    const bedienbare = () => [...document.querySelectorAll('[data-frisch] :is(a, button, input)')];
    const vorher = new Map(gleitende().map(element => [element.dataset.gleiten, element.getBoundingClientRect()]));
    const fokus = {id: document.activeElement.id, stelle: bedienbare().indexOf(document.activeElement)};
    document.querySelectorAll('[data-frisch]').forEach(bereich =>
        bereich.replaceWith(neu.querySelector(`[data-frisch="${bereich.dataset.frisch}"]`)));
    document.dispatchEvent(new Event('aufgefrischt'));
    if (fokus.stelle >= 0) (document.getElementById(fokus.id) ?? bedienbare()[fokus.stelle] ?? bedienbare().at(-1)).focus({preventScroll: true});
    if (matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    gleitende().map(element => [element, vorher.get(element.dataset.gleiten), element.getBoundingClientRect()])
        .forEach(([element, alt, jetzt]) => element.animate(alt
            ? {transform: [`translate(${alt.x - jetzt.x}px, ${alt.y - jetzt.y}px)`, 'none']}
            : {opacity: [0, 1]}, {duration: 250, easing: 'ease'}));
}

/** Ordnet erst neu, wenn kurz nichts mehr geändert wird: Beim zügigen Abhaken sollen die Zeilen nicht unter dem Zeiger wandern. */
async function auffrischenNachRuhe() {
    const stand = gesendet;
    await new Promise(weiter => setTimeout(weiter, 800));
    if (stand === gesendet) await auffrischen();
}

/**
 * Speichert eine Änderung im Hintergrund, frischt die Seite auf und bietet „Rückgängig“ an.
 *
 * @param daten, zurueck Formulardaten wie „status=OFFEN“; beide fehlen, wenn die Adresse selbst umschaltet, etwa bei Todos
 * @param zurueckAdresse Adresse für „Rückgängig“, wenn sie von der ersten abweicht
 * @param text Meldung; ohne sie gibt es auch kein „Rückgängig“
 * @param aendern „sammeln“, wenn oft mehrere Änderungen kurz hintereinander kommen
 * @returns false, wenn nichts gespeichert wurde
 */
async function aendern({adresse, daten, zurueck, zurueckAdresse = adresse, text, aendern: art}) {
    const gescheitert = () => meldung('Das konnte nicht gespeichert werden. Bitte die Seite neu laden.', {art: 'danger'});
    try {
        await senden(adresse, daten);
    } catch {
        gescheitert();
        return false;
    }
    if (text) meldung(text, {knopf: 'Rückgängig', beiKlick: () => senden(zurueckAdresse, zurueck).then(auffrischen).catch(gescheitert)});
    await (art === 'sammeln' ? auffrischenNachRuhe() : auffrischen());
    return true;
}

const hatUngespeicherteEingaben = () =>
    [...document.querySelectorAll('form[method="post"] :is(input, textarea, select)')].some(feld => {
        if (feld.options) return feld.selectedIndex !== Math.max([...feld.options].findIndex(o => o.defaultSelected), 0);
        return feld.type === 'checkbox' ? feld.checked !== feld.defaultChecked : feld.value !== feld.defaultValue;
    });

/** Lädt die Seite nach einer Änderung neu und zeigt dann die Meldung; angefangene Formulare bleiben stehen. */
function nachAenderung(text, adresse) {
    if (hatUngespeicherteEingaben()) return meldungMitLink({text, adresse});
    sessionStorage.setItem('meldung', JSON.stringify({text, adresse}));
    location.reload();
}

const meldungMitLink = ({text, adresse}) =>
    meldung(text, adresse ? {knopf: 'Ansehen', beiKlick: () => location.assign(adresse)} : {});

/** Füllt das Lösch-Modal; zusatz nennt Daten, die mitgelöscht werden. */
function loeschenBestaetigen(actionUrl, zusatz) {
    document.getElementById('loeschenForm').action = actionUrl;
    document.getElementById('loeschenZusatz').textContent = zusatz || '';
    new bootstrap.Modal(document.getElementById('loeschenModal')).show();
}

// Meldung, die ein Neuladen überstehen sollte
if (sessionStorage.getItem('meldung')) {
    meldungMitLink(JSON.parse(sessionStorage.getItem('meldung')));
    sessionStorage.removeItem('meldung');
}

// Meldungen, die der Server mitgeschickt hat
document.querySelectorAll('.toast:not(.show, .showing)').forEach(toast =>
    new bootstrap.Toast(toast, {delay: 3500, autohide: !toast.classList.contains('text-bg-danger')}).show());

// Knöpfe und kleine Formulare, die etwas ändern, ohne die Seite zu verlassen
document.addEventListener('click', async ereignis => {
    const knopf = ereignis.target.closest('button[data-aendern]');
    if (!knopf || knopf.hasAttribute('aria-disabled')) return; // Ein Doppelklick würde ein Todo gleich wieder öffnen
    knopf.setAttribute('aria-disabled', 'true'); // Nicht disabled, sonst verlöre die Tastatur ihren Platz
    knopf.closest('.dropdown')?.querySelector('[data-bs-toggle]').focus();
    if (!await aendern(knopf.dataset)) knopf.removeAttribute('aria-disabled');
});
document.addEventListener('submit', ereignis => {
    if (!ereignis.target.matches('form[data-aendern]')) return;
    ereignis.preventDefault();
    aendern({...ereignis.target.dataset, daten: new URLSearchParams(new FormData(ereignis.target))});
});

/** Macht Adressen in Texten mit data-links anklickbar. */
function linksErkennen() {
    document.querySelectorAll('[data-links]').forEach(text => {
        // Satzzeichen am Ende gehören zum Satz, nicht zur Adresse
        const teile = text.textContent.split(/(https?:\/\/[^\s<>"“”„]*[^\s<>"“”„.,;:!?'()\]])/);
        text.removeAttribute('data-links');
        if (teile.length === 1) return;
        text.replaceChildren(...teile.map((teil, i) => {
            if (i % 2 === 0) return teil;
            const link = document.createElement('a');
            link.href = link.textContent = teil;
            link.target = '_blank';
            link.rel = 'noopener noreferrer';
            return link;
        }));
    });
}
document.addEventListener('aufgefrischt', linksErkennen);
linksErkennen();

// Export- und Ansichts-Links übernehmen die aktiven Filter aus der Adresszeile
document.querySelectorAll('a[data-mit-filter]').forEach(link => link.search = location.search);

// Auf schmalen Bildschirmen sind die Filterfelder eingeklappt
document.querySelectorAll('.filter-schalter').forEach(schalter => schalter.addEventListener('click', () =>
    schalter.setAttribute('aria-expanded', schalter.form.classList.toggle('offen'))));

// Aktive Filter als Badges, die sich einzeln entfernen lassen
document.querySelectorAll('form[data-filter]').forEach(formular => {
    const aktive = [...formular.elements].filter(feld => feld.labels?.length && feld.value);
    if (!aktive.length) return;
    const leiste = document.createElement('div');
    leiste.className = 'filter-badges';
    aktive.forEach(feld => {
        const uebrige = new URLSearchParams(location.search);
        uebrige.delete(feld.name);
        const name = feld.labels[0].textContent;
        const badge = leiste.appendChild(document.createElement('a'));
        badge.className = 'badge rounded-pill bg-primary';
        badge.href = '?' + uebrige;
        badge.textContent = feld.type === 'checkbox' ? name : `${name}: ${feld.selectedOptions?.[0].text ?? feld.value}`;
        badge.title = `Filter „${name}“ entfernen`;
        badge.appendChild(document.createElement('i')).className = 'bi bi-x-lg ms-1';
    });
    formular.append(leiste);
});

// Farbschema-Schalter
(() => {
    const schalter = document.querySelectorAll('[data-farbschema]');
    const markieren = () => schalter.forEach(knopf =>
        knopf.setAttribute('aria-pressed', knopf.dataset.farbschema === farbschema.auswahl()));
    schalter.forEach(knopf => knopf.addEventListener('click', () => farbschema.setzen(knopf.dataset.farbschema)));
    document.addEventListener('farbschema', markieren);
    markieren();
})();

// Tabellen im Browser sortieren; data-sort liefert den Sortierwert, wenn der sichtbare Text nicht taugt
(() => {
    const vergleich = new Intl.Collator('de', {numeric: true}).compare;
    const sortierwert = (zeile, spalte) => {
        const zelle = zeile.cells[spalte];
        const text = (zelle?.dataset.sort ?? zelle?.innerText ?? '').trim();
        return text === '—' ? '' : text;
    };
    document.querySelectorAll('table.table').forEach(tabelle => {
        const koepfe = tabelle.querySelectorAll('thead th');
        koepfe.forEach((kopf, spalte) => {
            if (kopf.classList.contains('no-sort')) return;
            kopf.style.cursor = 'pointer';
            kopf.style.userSelect = 'none';
            let aufsteigend = true;
            kopf.addEventListener('click', () => {
                const rumpf = tabelle.querySelector('tbody');
                const zeilen = [...rumpf.querySelectorAll('tr')].sort((a, b) => {
                    const aWert = sortierwert(a, spalte);
                    const bWert = sortierwert(b, spalte);
                    if (!aWert || !bWert) return (aWert ? 0 : 1) - (bWert ? 0 : 1); // Leeres immer ans Ende
                    return aufsteigend ? vergleich(aWert, bWert) : vergleich(bWert, aWert);
                });
                rumpf.append(...zeilen);
                koepfe.forEach(k => k.classList.remove('sort-asc', 'sort-desc'));
                kopf.classList.add(aufsteigend ? 'sort-asc' : 'sort-desc');
                aufsteigend = !aufsteigend;
            });
        });
    });
})();
