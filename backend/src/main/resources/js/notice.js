(text) => {
      let host = document.getElementById('jaq-notice');
      if (!host) {
        host = document.createElement('div'); host.id = 'jaq-notice';
        Object.assign(host.style, { position: 'fixed', top: '0', left: '0', right: '0', zIndex: '2147483647', pointerEvents: 'none' });
        const bar = document.createElement('div'); bar.setAttribute('role', 'status');
        Object.assign(bar.style, { background: '#0d0d11', color: '#b8f2e6', font: '600 16px/1.4 system-ui, sans-serif', padding: '14px 20px', textAlign: 'center', boxShadow: '0 2px 12px #0008' });
        host.attachShadow({ mode: 'open' }).append(bar);
        document.documentElement.append(host);
      }
      host.shadowRoot.firstChild.textContent = text;
    }
