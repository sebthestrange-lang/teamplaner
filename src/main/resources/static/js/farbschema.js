// Läuft im <head> vor dem ersten Zeichnen, damit eine dunkle Seite nicht hell aufblitzt.
const farbschema = (() => {
    const systemDunkel = matchMedia('(prefers-color-scheme: dark)');
    const auswahl = () => localStorage.getItem('farbschema') || 'auto';

    function anwenden() {
        const dunkel = auswahl() === 'dunkel' || (auswahl() === 'auto' && systemDunkel.matches);
        document.documentElement.dataset.bsTheme = dunkel ? 'dark' : 'light';
        document.dispatchEvent(new CustomEvent('farbschema'));
    }

    systemDunkel.addEventListener('change', anwenden);
    addEventListener('storage', ereignis => ereignis.key === 'farbschema' && anwenden()); // andere Tabs ziehen mit
    anwenden();

    return {
        auswahl,
        setzen(wert) {
            localStorage.setItem('farbschema', wert);
            anwenden();
        }
    };
})();
