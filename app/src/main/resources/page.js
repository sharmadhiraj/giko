(() => {
  const state = globalThis.agent ??= start();
  state.elements.clear();
  function start() {
    const fresh = { page: Math.random().toString(36).slice(2), next: 1, ids: new WeakMap(), elements: new Map(), changed: performance.now() };
    new MutationObserver(() => { fresh.changed = performance.now(); })
      .observe(document, { subtree: true, childList: true, characterData: true });
    fresh.idAt = (across, down) => {
      const x = visualViewport.offsetLeft + across * visualViewport.width, y = visualViewport.offsetTop + down * visualViewport.height;
      let hit = document.elementFromPoint(x, y);
      while (hit?.shadowRoot) {
        const inner = hit.shadowRoot.elementFromPoint(x, y);
        if (!inner || inner === hit) break;
        hit = inner;
      }
      for (; hit; hit = hit.parentElement || hit.getRootNode().host) {
        const id = fresh.ids.get(hit);
        if (id && fresh.elements.has(id)) return id;
      }
      return 0;
    };
    return fresh;
  }
  const clean = text => (text || '').replace(/\s+/g, ' ').trim().slice(0, 160);
  const idOf = element => {
    if (!state.ids.has(element)) state.ids.set(element, state.next++);
    const id = state.ids.get(element);
    state.elements.set(id, element);
    return id;
  };
  const view = visualViewport;
  const onScreen = box => box.width > 1 && box.height > 1 && box.bottom > view.offsetTop && box.right > view.offsetLeft
    && box.top < view.offsetTop + view.height && box.left < view.offsetLeft + view.width;
  const shown = element => element.checkVisibility({ opacityProperty: true, visibilityProperty: true });
  const usable = 'a[href],button,input:not([type=hidden]),select,textarea,summary,[contenteditable=""],[contenteditable=true],[onclick],'
    + '[role=button],[role=link],[role=tab],[role=checkbox],[role=radio],[role=switch],[role=option],[role=menuitem],[role=combobox]';
  const nameOf = element => {
    const by = element.getAttribute('aria-labelledby');
    const labelled = by && by.split(' ').map(id => document.getElementById(id)?.textContent).join(' ');
    const isField = element.matches('input,select,textarea');
    return clean(element.getAttribute('aria-label') || labelled || (isField && [...(element.labels || [])].map(l => l.innerText).join(' '))
      || (isField && ['button', 'submit'].includes(element.type) && element.value) || element.placeholder
      || (!isField && element.innerText) || element.title || element.alt || element.querySelector?.('img[alt]')?.alt || element.name);
  };
  const roleOf = element => {
    const tag = element.tagName, type = element.type, role = element.getAttribute('role');
    if (tag === 'SELECT' || role === 'combobox') return 'dropdown';
    if (['checkbox', 'radio'].includes(type)) return type;
    if (['checkbox', 'radio', 'switch', 'tab'].includes(role)) return role;
    if (tag === 'BUTTON' || role === 'button' || ['button', 'submit'].includes(type)) return 'button';
    if (type === 'search' || role === 'searchbox' || (tag === 'INPUT' && element.closest('[role=search]'))) return 'search field';
    if (tag === 'INPUT' || tag === 'TEXTAREA' || element.isContentEditable) return 'field';
    if (tag === 'A' || role === 'link') return 'link';
    return 'item';
  };
  const found = [];
  const add = (element, role, label, source = element) => {
    const id = idOf(element);
    const known = found.find(part => part.id === id);
    if (known) {
      if (known.role === 'text') known.label = clean(known.label + ' ' + label);
      return;
    }
    const password = source.type === 'password';
    const value = role.endsWith('field') && !password ? clean(source.value ?? source.innerText)
      : role === 'dropdown' ? clean(source.selectedOptions?.[0]?.text) : '';
    const checked = ['checkbox', 'radio', 'switch'].includes(role) ? (source.checked ?? source.getAttribute('aria-checked') === 'true') : null;
    found.push({ id, role, label, value, password, filled: password && !!source.value, checked,
      disabled: !!source.disabled || source.getAttribute('aria-disabled') === 'true' });
  };
  const visible = element => shown(element) && onScreen(element.getBoundingClientRect());
  const addText = (node, parent) => {
    const text = clean(node.textContent);
    const element = parent.host || parent;
    if (!text || !shown(element)) return;
    const range = document.createRange();
    range.selectNode(node);
    if (onScreen(range.getBoundingClientRect())) add(element, /^H[1-6]$/.test(element.tagName) ? 'heading' : 'text', text);
  };
  const visit = (parent, insideUsable) => {
    for (const node of parent.childNodes) {
      if (found.length >= 200) return;
      if (node.nodeType === Node.TEXT_NODE && !insideUsable) addText(node, parent);
      if (node.nodeType !== Node.ELEMENT_NODE || ['SCRIPT', 'STYLE', 'NOSCRIPT', 'TEMPLATE'].includes(node.tagName)) continue;
      const labelled = node.tagName === 'LABEL' && node.control;
      const isUsable = labelled || node.matches(usable);
      if (labelled) {
        if (!visible(labelled) && visible(node)) add(node, roleOf(labelled), clean(node.innerText), labelled);
      } else if (isUsable) {
        if (visible(node)) add(node, roleOf(node), nameOf(node));
      } else if (node.tagName === 'IMG' && !insideUsable && node.alt && visible(node)) {
        add(node, 'image', clean(node.alt));
      }
      if (node.tagName !== 'SELECT') visit(node, insideUsable || isUsable);
      if (node.shadowRoot) visit(node.shadowRoot, insideUsable || isUsable);
    }
  };
  if (document.body) visit(document.body, false);
  const bottom = document.scrollingElement;
  return { page: state.page, ready: document.readyState !== 'loading', quiet: performance.now() - state.changed, loaded: Math.round(performance.timeOrigin), found,
    more: !!bottom && bottom.scrollTop + innerHeight < bottom.scrollHeight - 40 };
})()
