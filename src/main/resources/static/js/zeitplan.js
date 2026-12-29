// Zeitplan: Maßstab, Pfeile zwischen abhängigen Aufgaben und Verschieben der Balken mit Maus oder Tastatur.
(() => {
    const plan = document.querySelector('.zeitplan');
    const massstaebe = document.querySelectorAll('[data-massstab]');
    const inhalt = () => plan.querySelector('.zeitplan-inhalt');
    const tagesbreite = () => parseFloat(getComputedStyle(plan).getPropertyValue('--tag'));
    const namensbreite = () => plan.querySelector('.zeitplan-kopf .zeitplan-name')?.offsetWidth ?? 0;

    // ---- Datumsrechnung mit ISO-Texten; UTC, damit die Zeitumstellung keinen Tag verschluckt ----
    const TAG = 86_400_000;
    const plus = (datum, tage) => new Date(Date.parse(datum) + tage * TAG).toISOString().slice(0, 10);
    const abstand = (von, bis) => Math.round((Date.parse(bis) - Date.parse(von)) / TAG);
    const lesbar = datum => new Date(datum).toLocaleDateString('de', {weekday: 'short', day: '2-digit', month: '2-digit', timeZone: 'UTC'});

    // ---- Pfeile vom Ende des Blockers zum Anfang der wartenden Aufgabe ----
    function lage(balken) {
        const spur = balken.parentElement;
        const zeile = spur.parentElement;
        const links = spur.offsetLeft + balken.offsetLeft;
        return {
            links,
            rechts: links + balken.offsetWidth,
            y: spur.offsetTop + balken.offsetTop + balken.offsetHeight / 2,
            oben: zeile.offsetTop,
            unten: zeile.offsetTop + zeile.offsetHeight
        };
    }

    function pfad(von, nach) {
        const stich = 9;
        const start = `M${von.rechts} ${von.y}`;
        const ziel = `H${nach.links - stich} V${nach.y} H${nach.links - 1}`;
        if (nach.links - von.rechts >= 2 * stich) return `${start} ${ziel}`;
        const trennlinie = (von.y < nach.y ? nach.oben : nach.unten) - 0.5; // zurück geht es zwischen den Zeilen entlang
        return `${start} h${stich} V${trennlinie} ${ziel}`;
    }

    function pfeileZeichnen() {
        const gruppe = plan.querySelector('.zeitplan-pfeile g');
        if (!gruppe) return;
        gruppe.replaceChildren();
        plan.querySelectorAll('.zeitplan-balken[data-wartet-auf]').forEach(ziel => {
            const konflikte = ziel.dataset.konflikte?.split(',') ?? [];
            ziel.dataset.wartetAuf.split(',').forEach(id => {
                const quelle = document.getElementById('balken-' + id);
                if (!quelle) return; // vom Filter ausgeblendet oder schon lange erledigt
                const linie = gruppe.appendChild(document.createElementNS('http://www.w3.org/2000/svg', 'path'));
                const konflikt = konflikte.includes(id);
                linie.setAttribute('d', pfad(lage(quelle), lage(ziel)));
                linie.setAttribute('marker-end', `url(#pfeilspitze${konflikt ? '-konflikt' : ''})`);
                if (konflikt) linie.classList.add('konflikt');
            });
        });
    }

    // ---- Maßstab und sichtbarer Ausschnitt ----
    const sichtbareBreite = () => plan.clientWidth - namensbreite();
    const heute = () => Number(inhalt().style.getPropertyValue('--heute'));
    function zeigeTag(tag, anteil) {
        plan.scrollLeft = (tag + 0.5) * tagesbreite() - sichtbareBreite() * anteil;
    }
    const zeigeHeute = () => zeigeTag(heute(), 0.3);

    /** Der Tag, der beim Wechsel des Maßstabs an seinem Platz bleibt: heute, solange es zu sehen ist, sonst die Mitte. */
    function fixpunkt() {
        const anteil = ((heute() + 0.5) * tagesbreite() - plan.scrollLeft) / sichtbareBreite();
        if (anteil >= 0 && anteil <= 1) return [heute(), anteil];
        return [(plan.scrollLeft + sichtbareBreite() / 2) / tagesbreite() - 0.5, 0.5];
    }

    function massstabSetzen(massstab) {
        plan.dataset.zoom = massstab;
        localStorage.setItem('zeitplan-massstab', massstab);
        massstaebe.forEach(knopf => knopf.setAttribute('aria-pressed', knopf.dataset.massstab === massstab));
    }

    massstaebe.forEach(knopf => knopf.addEventListener('click', () => {
        const fest = fixpunkt();
        massstabSetzen(knopf.dataset.massstab);
        zeigeTag(...fest);
        pfeileZeichnen();
    }));
    document.querySelector('[data-zu-heute]').addEventListener('click', zeigeHeute);

    let beginn = inhalt().dataset.beginn;
    document.addEventListener('aufgefrischt', () => {
        document.querySelectorAll('.tooltip').forEach(alt => alt.remove()); // gehörten zu ausgetauschten Balken
        plan.scrollLeft += abstand(inhalt().dataset.beginn, beginn) * tagesbreite(); // Die Achse kann jetzt früher oder später anfangen
        beginn = inhalt().dataset.beginn;
        pfeileZeichnen();
    });

    massstabSetzen(localStorage.getItem('zeitplan-massstab') ?? plan.dataset.zoom);
    zeigeHeute();
    pfeileZeichnen();
    addEventListener('resize', pfeileZeichnen);

    // ---- Hinweis am Balken; beim Verschieben nennt er den neuen Zeitraum ----
    const angaben = balken => balken.querySelector('.visually-hidden').innerHTML;
    const hinweise = {trigger: 'hover', customClass: 'zeitplan-hinweis', html: true, title: angaben};
    new bootstrap.Tooltip(plan, {...hinweise, selector: '.zeitplan-balken'});

    // Nur bei Tastaturfokus: Nach dem Ziehen mit der Maus bliebe der Hinweis sonst über der Zeile darüber stehen
    const hinweisZeigen = balken => bootstrap.Tooltip.getOrCreateInstance(balken, hinweise).show();
    plan.addEventListener('focusin', ({target}) => target.matches('.zeitplan-balken:focus-visible') && hinweisZeigen(target));
    plan.addEventListener('focusout', ({target}) => bootstrap.Tooltip.getInstance(target)?.hide());

    function hinweisAktualisieren({balken, tage, von, bis}) {
        const text = document.getElementById(balken.getAttribute('aria-describedby'))?.querySelector('.tooltip-inner');
        if (!text) return;
        const dauer = abstand(von, bis) + 1;
        text.innerHTML = tage ? `${lesbar(von)} – ${lesbar(bis)} · ${dauer === 1 ? '1 Tag' : dauer + ' Tage'}` : angaben(balken);
        bootstrap.Tooltip.getInstance(balken)?.update();
    }

    // ---- Verschieben: teil ist „alles“, „beginn“ oder „ende“ ----
    function bewegen(balken, teil, tage) {
        const {von, faellig} = balken.dataset;
        const laenge = abstand(von, faellig);
        if (teil === 'beginn') tage = Math.min(tage, laenge);
        if (teil === 'ende') tage = Math.max(tage, -laenge);
        const neu = {
            balken, teil, tage,
            von: teil === 'ende' ? von : plus(von, tage),
            bis: teil === 'beginn' ? faellig : plus(faellig, tage)
        };
        const position = abstand(inhalt().dataset.beginn, neu.von);
        balken.style.setProperty('--von', Math.max(position, 0));
        balken.style.setProperty('--dauer', abstand(neu.von, neu.bis) + 1 + Math.min(position, 0));
        hinweisAktualisieren(neu);
        pfeileZeichnen();
        return neu;
    }

    async function speichern({balken, teil, tage, von, bis}) {
        if (tage === 0) return nachholen();
        const {adresse, titel, beginn = '', ...vorher} = balken.dataset;
        const neu = {beginn: teil === 'ende' ? beginn : von, von, faellig: bis};
        Object.assign(balken.dataset, neu); // Der nächste Schritt baut darauf auf, auch wenn die Antwort noch aussteht
        const zeitraum = (beginnAm, faelligAm) => new URLSearchParams({beginnAm, faelligAm}).toString();
        const gespeichert = await aendern({
            adresse,
            daten: zeitraum(neu.beginn, neu.faellig),
            zurueck: zeitraum(beginn, vorher.faellig),
            text: `„${titel}“: ${lesbar(von)} – ${lesbar(bis)}`
        });
        if (gespeichert) return;
        Object.assign(balken.dataset, {beginn, von: vorher.von, faellig: vorher.faellig});
        bewegen(balken, 'alles', 0);
    }

    // Einen Balken, der gerade verschoben wird, darf das Auffrischen nicht austauschen; es folgt danach
    let zug = null;
    let taste = null;
    let aufgeschoben = false;
    document.addEventListener('auffrischen', ereignis => {
        if (!zug && !taste) return;
        ereignis.preventDefault();
        aufgeschoben = true;
    });
    function nachholen() {
        if (aufgeschoben) auffrischen();
        aufgeschoben = false;
    }

    // Am Touchscreen wischt man durch den Plan; Termine ändert dort das Formular
    const linkeMaustaste = ereignis => ereignis.pointerType === 'mouse' && ereignis.button === 0;

    plan.addEventListener('pointerdown', ereignis => {
        const balken = ereignis.target.closest('.zeitplan-balken.beweglich');
        if (!balken || !linkeMaustaste(ereignis)) return;
        const griff = ereignis.target.closest('.griff');
        const teil = !griff ? 'alles' : griff.matches('.griff-beginn') ? 'beginn' : 'ende';
        zug = {balken, teil, tage: 0, x: ereignis.clientX, startX: ereignis.clientX + plan.scrollLeft};
        balken.setPointerCapture(ereignis.pointerId);
        requestAnimationFrame(amRandRollen);
    });
    plan.addEventListener('pointermove', ereignis => {
        if (!zug) return;
        zug.x = ereignis.clientX;
        ziehen();
    });

    function ziehen() {
        const tage = Math.round((zug.x + plan.scrollLeft - zug.startX) / tagesbreite());
        if (tage === zug.tage) return;
        zug.balken.classList.add('zieht');
        Object.assign(zug, bewegen(zug.balken, zug.teil, tage), {gezogen: true});
    }

    /** Rollt weiter, solange ein Balken an den Rand gehalten wird. */
    function amRandRollen() {
        if (!zug) return;
        const {right} = plan.getBoundingClientRect();
        const rand = 40;
        const schritt = zug.tage > 0 && zug.x > right - rand ? 6 : zug.tage < 0 && zug.x < right - sichtbareBreite() + rand ? -6 : 0;
        if (schritt) {
            plan.scrollLeft += schritt;
            ziehen();
        }
        requestAnimationFrame(amRandRollen);
    }

    function zugBeenden(uebernehmen, losgelassen = true) {
        if (!zug) return;
        const beendet = zug;
        zug = null;
        beendet.balken.classList.remove('zieht');
        if (!beendet.gezogen) return;
        // Das Loslassen löst noch einen Klick aus, der sonst die Aufgabe öffnen würde
        const schlucken = klick => klick.preventDefault();
        beendet.balken.addEventListener('click', schlucken, {once: true});
        const aufheben = () => setTimeout(() => beendet.balken.removeEventListener('click', schlucken));
        // Nach Escape ist die Maustaste noch gedrückt, der Klick folgt erst beim Loslassen
        if (losgelassen) aufheben();
        else ['pointerup', 'pointercancel'].forEach(art => document.addEventListener(art, aufheben, {once: true}));
        speichern(uebernehmen ? beendet : bewegen(beendet.balken, beendet.teil, 0));
    }
    plan.addEventListener('pointerup', () => zugBeenden(true));
    plan.addEventListener('pointercancel', () => zugBeenden(false));

    // ---- Freie Fläche ziehen verschiebt den sichtbaren Ausschnitt ----
    let griffpunkt = null;
    plan.addEventListener('pointerdown', ereignis => {
        if (!linkeMaustaste(ereignis) || !ereignis.target.matches('.zeitplan-spur, .zeitplan-achse, .zeitplan-achse *')) return;
        griffpunkt = {x: ereignis.clientX + plan.scrollLeft, y: ereignis.clientY + plan.scrollTop};
        plan.setPointerCapture(ereignis.pointerId);
        plan.classList.add('wandert');
    });
    plan.addEventListener('pointermove', ereignis => {
        if (griffpunkt) plan.scrollTo(griffpunkt.x - ereignis.clientX, griffpunkt.y - ereignis.clientY);
    });
    ['pointerup', 'pointercancel'].forEach(art => plan.addEventListener(art, () => {
        griffpunkt = null;
        plan.classList.remove('wandert');
    }));

    // ---- Tastatur: Pfeiltasten verschieben, gespeichert wird nach einer kurzen Pause ----
    function tasteAbschliessen(uebernehmen = true) {
        if (!taste) return;
        const beendet = taste;
        taste = null;
        clearTimeout(beendet.warten);
        speichern(uebernehmen ? beendet : bewegen(beendet.balken, beendet.teil, 0));
    }
    plan.addEventListener('keydown', ereignis => {
        if (ereignis.key === 'Escape') {
            zugBeenden(false, false);
            tasteAbschliessen(false);
            return;
        }
        const balken = ereignis.target.closest('.zeitplan-balken.beweglich');
        if (!balken || !['ArrowLeft', 'ArrowRight'].includes(ereignis.key)) return;
        ereignis.preventDefault();
        const teil = ereignis.shiftKey ? 'ende' : 'alles';
        if (taste?.balken !== balken || taste.teil !== teil) tasteAbschliessen();
        clearTimeout(taste?.warten);
        if (!balken.hasAttribute('aria-describedby')) hinweisZeigen(balken);
        taste = bewegen(balken, teil, (taste?.tage ?? 0) + (ereignis.key === 'ArrowLeft' ? -1 : 1));
        taste.warten = setTimeout(tasteAbschliessen, 700);
    });
    plan.addEventListener('focusout', () => tasteAbschliessen());
})();
