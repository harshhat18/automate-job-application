(prefix) => {
    const visible = (e) => { const r = e.getBoundingClientRect(), s = getComputedStyle(e); return r.width > 0 && r.height > 0 && s.visibility !== 'hidden' && s.display !== 'none'; };
    const text = (e) => (e?.innerText ?? '').replace(/\s+/g, ' ').trim();
    const labelOf = (e) => e.getAttribute('aria-label') || (e.id && text(document.querySelector(`label[for="${CSS.escape(e.id)}"]`)))
      || text(e.closest('label')) || (e.getAttribute('aria-labelledby') ?? '').split(' ').map((id) => text(document.getElementById(id))).join(' ').trim() || e.placeholder || e.name || '';
    // fields a person can't see (off screen, hidden from screen readers) are traps for bots: leave them empty
    const trap = (e) => e.type !== 'file' && (e.closest('[aria-hidden="true"]') || e.getBoundingClientRect().right <= 0 || e.getBoundingClientRect().bottom + scrollY <= 0);
    const all = [...document.querySelectorAll('input, select, textarea')].filter((e) => !trap(e));
    if (all.some((e) => e.type === 'password' && visible(e))) return { login: true, fields: [] }; // sign-in / create-account page: yours to do
    const fields = [];
    for (const e of all) {
      const type = (e.type || '').toLowerCase();
      if (e.dataset.jaq || e.disabled || e.readOnly || ['hidden', 'submit', 'button', 'image', 'reset', 'search', 'radio', 'checkbox'].includes(type)) continue;
      if (type !== 'file' && (!visible(e) || e.value)) continue; // leave anything already filled alone
      const id = `${prefix}${fields.length}`;
      e.dataset.jaq = id;
      const label = labelOf(e).replace(/[✱*]/g, '').trim();
      fields.push({ id, label, file: type === 'file', textarea: e.tagName === 'TEXTAREA', select: e.tagName === 'SELECT',
        required: e.required || e.getAttribute('aria-required') === 'true' || /\*/.test(labelOf(e)),
        options: e.tagName === 'SELECT' ? [...e.options].map((o) => o.text.trim()).filter((t) => t && !/^(select|choose|please)/i.test(t)) : [] });
    }
    // radio groups become a dropdown question; required tick boxes a Yes/No one
    const clean = (s) => s.replace(/[✱*]|\(required\)/gi, '').replace(/\s+/g, ' ').trim().slice(0, 300);
    for (const e of all) {
      if (e.dataset.jaq || e.disabled || !['radio', 'checkbox'].includes(e.type) || !visible(e.closest('label') ?? document.querySelector(`label[for="${CSS.escape(e.id)}"]`) ?? e)) continue;
      const radio = e.type === 'radio', group = radio && e.name ? all.filter((x) => x.type === 'radio' && x.name === e.name && x.form === e.form) : [e];
      const required = group.some((x) => x.required || x.getAttribute('aria-required') === 'true');
      if (group.some((x) => x.checked) || (!radio && !required)) continue;
      const id = `${prefix}${fields.length}`, box = e.closest('fieldset, [role=radiogroup]');
      group.forEach((x, i) => { x.dataset.jaq = id; x.dataset.jaqopt = i; });
      const title = radio ? text(box?.querySelector('legend')) || box?.getAttribute('aria-label') || text(document.getElementById(box?.getAttribute('aria-labelledby') ?? '')) || e.name : labelOf(e);
      fields.push({ id, label: clean(title), select: true, choice: e.type, required, options: radio ? group.map((x) => clean(labelOf(x))) : ['Yes', 'No'] });
    }
    return { login: false, fields };
  }
