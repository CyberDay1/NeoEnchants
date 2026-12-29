// Just the Docs 0.12.0 installs search listeners after loading its index.
// Reuse its query and rendering code. Running both input and keyup for one edit
// would cancel the theme's later result batches, so reserve keyup for Escape.
(() => {
  const addEvent = jtd.addEvent;
  jtd.addEvent = (element, type, handler) => {
    if (type !== 'keyup' || element.id !== 'search-input') {
      return addEvent(element, type, handler);
    }
    jtd.addEvent = addEvent;
    const input = element;
    const results = document.getElementById('search-results');
    const root = document.documentElement;
    const status = document.createElement('span');
    status.className = 'sr-only';
    status.setAttribute('role', 'status');
    results.after(status);
    input.setAttribute('role', 'combobox');
    input.setAttribute('aria-autocomplete', 'list');
    input.setAttribute('aria-controls', results.id);
    results.setAttribute('role', 'listbox');
    results.setAttribute('aria-label', 'Search results');

    let selected;
    let announce;
    function sync() {
      const open = root.classList.contains('search-active');
      input.setAttribute('aria-expanded', String(open));
      const list = results.querySelector('.search-results-list');
      if (list) list.setAttribute('role', 'presentation');
      const empty = results.querySelector('.search-no-result');
      if (empty) {
        empty.setAttribute('role', 'option');
        empty.setAttribute('aria-disabled', 'true');
      }
      const options = results.querySelectorAll('.search-result');
      options.forEach((option, i) => {
        if (option.id) return;
        option.parentElement.setAttribute('role', 'presentation');
        option.id = 'search-option-' + i;
        option.tabIndex = -1;
        option.setAttribute('role', 'option');
        option.setAttribute('aria-selected', 'false');
        const title = option.querySelectorAll('.search-result-doc-title, .search-result-section');
        const names = Array.from(title, part => part.textContent.trim()).filter(Boolean);
        if (names.length) option.setAttribute('aria-label', names.join(', '));
      });

      const active = open && results.querySelector('.search-result.active');
      if (selected && selected !== active) selected.setAttribute('aria-selected', 'false');
      clearTimeout(announce);
      if (active) {
        active.setAttribute('aria-selected', 'true');
        input.setAttribute('aria-activedescendant', active.id);
        if (active !== selected) active.scrollIntoView({ block: 'nearest' });
      } else {
        input.removeAttribute('aria-activedescendant');
        status.textContent = '';
        if (open) {
          // Wait for the theme's 100 ms batches before announcing the total.
          announce = setTimeout(() => {
            const count = options.length;
            status.textContent = count
              ? count + (count === 1 ? ' result.' : ' results.') + ' Use the arrow keys to choose.'
              : 'No results found.';
          }, 200);
        }
      }
      selected = active;
    }
    const observer = new MutationObserver(sync);
    observer.observe(root, { attributeFilter: ['class'] });
    observer.observe(results, { childList: true, subtree: true, attributeFilter: ['class'] });
    input.addEventListener('input', handler);
    input.addEventListener('keyup', event => {
      if (event.key === 'Escape') handler(event);
    });
    sync();
    // A user may already have pasted a query while the index was downloading.
    if (input === document.activeElement && input.value) handler(new Event('input'));
  };
})();
