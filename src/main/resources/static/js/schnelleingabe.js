// Schnelleingabe: zeigt beim Tippen, was der Server im Text erkennt, und vervollständigt Namen per Klick oder Tab.
document.querySelectorAll('[data-schnelleingabe]').forEach(feld => {
    const vorschau = feld.form.querySelector('.schnell-vorschau');
    const beispiel = [...vorschau.children];
    let warten;
    let anfrage = 0;

    async function aktualisieren() {
        const nummer = ++anfrage; // Eine ältere Antwort darf eine neuere nicht überschreiben
        if (!feld.value.trim()) return vorschau.replaceChildren(...beispiel);
        const antwort = await fetch(feld.dataset.schnelleingabe + '?titel=' + encodeURIComponent(feld.value));
        const inhalt = await antwort.text();
        if (nummer === anfrage && antwort.ok && !antwort.redirected) vorschau.innerHTML = inhalt;
    }

    function uebernehmen(vorschlag) {
        feld.value = feld.value.replace(/[!@#+][^!@#+]*$/, () => vorschlag.dataset.vorschlag + ' ');
        feld.focus();
        aktualisieren();
    }

    feld.addEventListener('input', () => {
        clearTimeout(warten);
        warten = setTimeout(aktualisieren, 150);
    });
    feld.addEventListener('keydown', ereignis => {
        const vorschlag = vorschau.querySelector('[data-vorschlag]');
        if (ereignis.key !== 'Tab' || ereignis.shiftKey || !vorschlag) return;
        ereignis.preventDefault();
        uebernehmen(vorschlag);
    });
    vorschau.addEventListener('click', ereignis => {
        const vorschlag = ereignis.target.closest('[data-vorschlag]');
        if (vorschlag) uebernehmen(vorschlag);
    });
});
