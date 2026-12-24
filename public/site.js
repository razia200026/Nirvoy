// Shows the page in English or Bangla. Without this script, both are shown.
(() => {
    const button = document.getElementById('language');
    let language = (navigator.language || '').startsWith('bn') ? 'bn' : 'en';
    const show = () => {
        document.documentElement.lang = language;
        document.querySelectorAll('main [lang], footer [lang]').forEach(e => { e.hidden = e.lang !== language; });
        button.textContent = language === 'en' ? 'বাংলা' : 'English';
        button.lang = language === 'en' ? 'bn' : 'en';
    };
    button.addEventListener('click', () => { language = language === 'en' ? 'bn' : 'en'; show(); });
    button.hidden = false;
    show();
})();
