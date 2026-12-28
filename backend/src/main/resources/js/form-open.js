() => {
  const seen = [...document.querySelectorAll('input, select, textarea')].filter((e) => !e.disabled && (e.type === 'file' || (e.checkVisibility({ visibilityProperty: true }) && e.getBoundingClientRect().width > 0))
    && !['hidden', 'submit', 'button', 'image', 'reset', 'search'].includes(e.type));
  return seen.length >= 3 || seen.some((e) => ['file', 'password', 'textarea'].includes(e.type) || e.required || e.getAttribute('aria-required') === 'true');
}
