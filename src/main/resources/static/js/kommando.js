// Schnellsuche (Strg+K oder /): springen, suchen und anlegen, ohne die Hand von der Tastatur zu nehmen.
(() => {
    const dialog = document.getElementById('kommando');
    const feld = dialog.querySelector('input');
    const liste = dialog.querySelector('[role="listbox"]');
    const treffer = dialog.querySelector('[data-treffer]');
    const leer = dialog.querySelector('.kommando-leer');
    const befehle = [...dialog.querySelectorAll('[data-befehl]')];
    const sichtbare = () => [...liste.querySelectorAll('[role="option"]:not([hidden])')];
    let aktiv = null;
    let zaehler = 0;
    let suche = Promise.resolve();

    // ---- Zuletzt geöffnete Einträge, je Benutzer getrennt ----
    const verlaufsliste = dialog.querySelector('[data-verlauf]');
    const schluessel = 'verlauf:' + dialog.dataset.benutzer;
    const verlauf = () => JSON.parse(localStorage.getItem(schluessel) || '[]');
    const icons = {aufgaben: 'check2-square', projekte: 'folder2-open', teams: 'people-fill', mitarbeiter: 'person-badge-fill'};
    const detailseite = location.pathname.match(/\/(aufgaben|projekte|teams|mitarbeiter)\/\d+$/);
    if (detailseite) {
        const titel = document.querySelector('h1.page-title')?.textContent; // fehlt auf der Fehlerseite gelöschter Einträge
        const uebrige = verlauf().filter(eintrag => eintrag.adresse !== location.pathname);
        const neu = titel ? [{adresse: location.pathname, titel, icon: icons[detailseite[1]]}] : [];
        localStorage.setItem(schluessel, JSON.stringify([...neu, ...uebrige].slice(0, 6)));
    }
    document.querySelectorAll('form[action$="/logout"]').forEach(formular =>
        formular.addEventListener('submit', () => localStorage.removeItem(schluessel)));

    function verlaufZeigen() {
        verlaufsliste.querySelectorAll('a').forEach(alt => alt.remove());
        verlauf().filter(eintrag => eintrag.adresse !== location.pathname).slice(0, 4).forEach(eintrag => {
            const link = verlaufsliste.appendChild(document.createElement('a'));
            link.className = 'kommando-eintrag';
            link.setAttribute('role', 'option');
            link.href = eintrag.adresse;
            link.appendChild(document.createElement('i')).className = 'bi bi-' + eintrag.icon;
            const text = link.appendChild(document.createElement('span'));
            text.className = 'kommando-text';
            text.textContent = eintrag.titel;
        });
    }

    // ---- Auswahl ----
    function markieren(eintrag, hinscrollen = true) {
        aktiv?.removeAttribute('aria-selected');
        aktiv = eintrag ?? null;
        leer.hidden = aktiv !== null;
        if (!aktiv) return feld.removeAttribute('aria-activedescendant');
        aktiv.id ||= 'kommando-' + ++zaehler;
        aktiv.setAttribute('aria-selected', 'true');
        feld.setAttribute('aria-activedescendant', aktiv.id);
        if (hinscrollen) aktiv.scrollIntoView({block: 'nearest'});
    }

    function bewegen(schritt) {
        const alle = sichtbare();
        if (alle.length) markieren(alle[(alle.indexOf(aktiv) + schritt + alle.length) % alle.length]);
    }

    /** Blendet sofort aus, was nicht mehr passt; Befehle nach Wortanfängen, alles andere nach Textstellen. */
    function filtern() {
        const woerter = feld.value.toLowerCase().split(/\s+/).filter(Boolean);
        befehle.forEach(befehl => {
            const begriffe = (befehl.textContent + ' ' + befehl.dataset.worte).toLowerCase().split(/[\s-]+/);
            befehl.hidden = !woerter.every(wort => begriffe.some(begriff => begriff.startsWith(wort)));
        });
        [...verlaufsliste.querySelectorAll('a'), ...treffer.querySelectorAll('a')].forEach(link =>
            link.hidden = !woerter.every(wort => link.textContent.toLowerCase().includes(wort)));
        markieren(sichtbare()[0]);
        leer.hidden = true; // Die Antwort des Servers steht noch aus
        liste.scrollTop = 0;
    }

    async function nachschlagen() {
        const text = feld.value.trim();
        await new Promise(fertig => setTimeout(fertig, 120));
        if (text !== feld.value.trim()) return suche; // Inzwischen wurde weitergetippt
        if (text.length < 2) {
            treffer.replaceChildren();
            return markieren(sichtbare()[0]);
        }
        const antwort = await fetch(dialog.dataset.suche + '?q=' + encodeURIComponent(text));
        if (antwort.redirected) return location.assign(antwort.url); // Sitzung abgelaufen
        const inhalt = await antwort.text();
        if (!antwort.ok || text !== feld.value.trim()) return;
        const unveraendert = !aktiv || aktiv === sichtbare()[0];
        treffer.innerHTML = inhalt;
        if (unveraendert || !aktiv.isConnected) markieren(sichtbare()[0]);
    }

    async function anlegen(adresse) {
        try {
            const antwort = await senden(adresse, {titel: feld.value});
            const titel = await antwort.text();
            dialog.close();
            nachAenderung(`„${titel}“ wurde angelegt.`, antwort.headers.get('Location'));
        } catch {
            dialog.close();
            meldung('Das konnte nicht angelegt werden. Bitte die Seite neu laden.', {art: 'danger'});
        }
    }

    // ---- Öffnen und Bedienen ----
    function oeffnen() {
        if (document.querySelector('.modal.show')) return;
        bootstrap.Offcanvas.getInstance(document.getElementById('mainSidebar'))?.hide();
        feld.value = '';
        treffer.replaceChildren();
        verlaufZeigen();
        filtern();
        dialog.showModal();
    }

    document.querySelectorAll('[data-kommando-oeffnen]').forEach(knopf => knopf.addEventListener('click', ereignis => {
        ereignis.preventDefault();
        oeffnen();
    }));

    document.addEventListener('keydown', ereignis => {
        const strgK = (ereignis.ctrlKey || ereignis.metaKey) && ereignis.key.toLowerCase() === 'k';
        const schraegstrich = ereignis.key === '/' && !ereignis.target.closest?.('input, textarea, select, [contenteditable]');
        if (!strgK && !schraegstrich) return;
        ereignis.preventDefault();
        if (dialog.open) dialog.close();
        else oeffnen();
    });

    feld.addEventListener('input', () => {
        filtern();
        suche = nachschlagen();
    });

    feld.addEventListener('keydown', async ereignis => {
        if (ereignis.key === 'ArrowDown' || ereignis.key === 'ArrowUp') {
            ereignis.preventDefault();
            bewegen(ereignis.key === 'ArrowDown' ? 1 : -1);
        } else if (ereignis.key === 'Enter') {
            ereignis.preventDefault();
            const neuerTab = ereignis.ctrlKey || ereignis.metaKey;
            await suche; // Wer schnell tippt und Enter drückt, meint das Ergebnis zum ganzen Text
            if (neuerTab && aktiv?.href) open(aktiv.href);
            else aktiv?.click();
        }
    });

    liste.addEventListener('pointermove', ereignis => {
        const eintrag = ereignis.target.closest('[role="option"]');
        if (eintrag && eintrag !== aktiv) markieren(eintrag, false);
    });

    dialog.addEventListener('click', ereignis => {
        const eintrag = ereignis.target.closest('[role="option"]');
        if (eintrag?.dataset.anlegen) anlegen(eintrag.dataset.anlegen);
        else if (eintrag || ereignis.target === dialog || ereignis.target.closest('.kommando-schliessen')) dialog.close();
    });
})();
