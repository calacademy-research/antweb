// A stand-in for the page of View images / Compare images (web/search/compareImages-body.jsp), for
// tests/unit/test_compare_images_feedback.py: a small DOM, the page's own script run in it, a few clicks played.
// usage: node compare_images_harness.js <repo root> <scenarios.json>   -> JSON: one list of snapshots per scenario
// A scenario: { data: {...the page's data...}, hash: "#...", steps: [["click", selector, n], ["box", selector, n,
// x0, y0, x1, y1], ["drag", selector, n, dx, dy, shift, pointerType], ["slider", value]] }. A snapshot is taken at the start and after every step.
'use strict';
const fs = require('fs');
const path = require('path');
const vm = require('vm');

function makeDom(hash, search) {
  const byId = {};
  class Node {
    constructor(tag) {
      this.tagName = (tag || '').toUpperCase(); this.children = []; this.parentNode = null; this._text = '';
      this.attrs = {}; this.dataset = {}; this.listeners = {}; this.className = ''; this.hidden = false;
      this.clientWidth = 240; this.clientHeight = 180; this.naturalWidth = 1200; this.naturalHeight = 900;
      const style = { setProperty(k, v) { style[k] = v; } };
      this.style = style;
      const self = this;
      this.classList = {
        add(c) { if (!self.classList.contains(c)) self.className = (self.className + ' ' + c).trim(); },
        remove(c) { self.className = self.className.split(/\s+/).filter(function (x) { return x && x !== c; }).join(' '); },
        contains(c) { return self.className.split(/\s+/).indexOf(c) >= 0; },
        toggle(c, on) { if (on === undefined) on = !self.classList.contains(c); if (on) self.classList.add(c); else self.classList.remove(c); }
      };
    }
    set id(v) { this._id = v; byId[v] = this; }
    get id() { return this._id || ''; }
    setAttribute(k, v) { this.attrs[k] = String(v); if (k.indexOf('data-') === 0) this.dataset[k.slice(5)] = String(v); }
    getAttribute(k) { return k in this.attrs ? this.attrs[k] : (k.indexOf('data-') === 0 && k.slice(5) in this.dataset ? this.dataset[k.slice(5)] : null); }
    removeAttribute(k) { delete this.attrs[k]; }
    appendChild(c) { if (c.parentNode) c.parentNode.removeChild(c); c.parentNode = this; this.children.push(c); return c; }
    insertBefore(c, ref) {
      if (c.parentNode) c.parentNode.removeChild(c);
      const i = ref ? this.children.indexOf(ref) : -1;
      c.parentNode = this;
      if (i < 0) this.children.push(c); else this.children.splice(i, 0, c);
      return c;
    }
    removeChild(c) { const i = this.children.indexOf(c); if (i >= 0) this.children.splice(i, 1); c.parentNode = null; return c; }
    replaceChild(neu, old) { const i = this.children.indexOf(old); if (neu.parentNode) neu.parentNode.removeChild(neu); this.children[i] = neu; neu.parentNode = this; old.parentNode = null; return old; }
    remove() { if (this.parentNode) this.parentNode.removeChild(this); }
    get firstChild() { return this.children[0] || null; }
    get nextSibling() { const s = this.parentNode ? this.parentNode.children : []; return s[s.indexOf(this) + 1] || null; }
    get textContent() { return this.tagName === '#TEXT' ? this._text : this.children.map(function (c) { return c.textContent; }).join(''); }
    set textContent(v) {
      if (this.tagName === '#TEXT') { this._text = String(v); return; }
      this.children.forEach(function (c) { c.parentNode = null; });
      this.children = [];
      if (v !== '' && v != null) { const t = new Node('#text'); t._text = String(v); this.appendChild(t); }
    }
    cloneNode(deep) {
      const n = new Node(this.tagName); n.className = this.className; n._text = this._text;
      Object.assign(n.attrs, this.attrs); Object.assign(n.dataset, this.dataset);
      ['type', 'href', 'src', 'title', 'alt'].forEach((k) => { if (this[k] !== undefined) n[k] = this[k]; });
      if (deep) this.children.forEach(function (c) { n.appendChild(c.cloneNode(true)); });
      return n;
    }
    addEventListener(type, fn) { (this.listeners[type] = this.listeners[type] || []).push(fn); }
    removeEventListener(type, fn) { const l = this.listeners[type] || []; const i = l.indexOf(fn); if (i >= 0) l.splice(i, 1); }
    dispatch(type, extra) {   // bubbles to the document
      const e = Object.assign({ type: type, target: this, preventDefault() { }, stopPropagation() { } }, extra || {});
      for (let n = this; n; n = n.parentNode) (n.listeners[type] || []).slice().forEach(function (fn) { fn.call(n, e); });
      return e;
    }
    getBoundingClientRect() { return { left: 0, top: 0, right: 200, bottom: 150, width: 200, height: 150 }; }
    setPointerCapture() { }
    matchesOne(sel) {   // a compound selector: tag, #id, .class, [attr], [attr="v"]
      const checked = /:checked$/.test(sel);   // the chooser of Compare images: input:checked
      if (checked) sel = sel.replace(/:checked$/, '');
      const m = /^([a-zA-Z]+)?((?:[#.][\w-]+|\[[\w-]+(?:=["']?[^\]"']*["']?)?\])*)$/.exec(sel);
      if (!m) throw new Error('selector not supported by the harness: ' + sel);
      if (this.tagName === '#TEXT') return false;
      if (checked && !this.checked) return false;
      if (m[1] && m[1].toUpperCase() !== this.tagName) return false;
      const parts = m[2].match(/[#.][\w-]+|\[[^\]]+\]/g) || [];
      return parts.every((p) => {
        if (p[0] === '#') return this.id === p.slice(1);
        if (p[0] === '.') return this.classList.contains(p.slice(1));
        const a = /^\[([\w-]+)(?:=["']?([^\]"']*)["']?)?\]$/.exec(p);
        let v = this.getAttribute(a[1]);
        if (v === null && a[1] === 'type' && this.type !== undefined) v = String(this.type);
        return a[2] === undefined ? v !== null : v === a[2];
      });
    }
    matches(sel) {   // descendant combinators only
      const steps = sel.trim().split(/\s+/);
      if (!this.matchesOne(steps[steps.length - 1])) return false;
      let n = this.parentNode;
      for (let i = steps.length - 2; i >= 0; i--) {
        while (n && !(n.matchesOne && n.tagName !== '#DOCUMENT' && n.matchesOne(steps[i]))) n = n.parentNode;
        if (!n) return false;
        n = n.parentNode;
      }
      return true;
    }
    closest(sel) { for (let n = this; n && n.tagName !== '#DOCUMENT'; n = n.parentNode) if (n.matches(sel)) return n; return null; }
    querySelectorAll(sel) {
      const out = [];
      const alts = sel.split(',');
      (function walk(n) { n.children.forEach(function (c) { if (c.tagName !== '#TEXT' && alts.some(function (s) { return c.matches(s); })) out.push(c); walk(c); }); })(this);
      return out;
    }
    querySelector(sel) { return this.querySelectorAll(sel)[0] || null; }
  }
  const document = new Node('#document');
  document.getElementById = function (id) { const n = byId[id]; return n && inDoc(n) ? n : null; };
  document.createElement = function (tag) { return new Node(tag); };
  document.createTextNode = function (t) { const n = new Node('#text'); n._text = String(t); return n; };
  function inDoc(n) { for (; n; n = n.parentNode) if (n === document) return true; return false; }
  function add(parent, tag, id, cls) { const n = new Node(tag); if (id) n.id = id; if (cls) n.className = cls; parent.appendChild(n); return n; }
  const html = add(document, 'html');
  document.documentElement = html;
  html.clientWidth = 1400;
  const body = add(html, 'body');
  document.body = body;
  // the page as compareImages-body.jsp writes it (ids and classes the script reads)
  const page = add(body, 'div', 'compare_images_page');
  const top = add(page, 'div', 'ci_top_rows');
  const countRow = add(top, 'div', null, 'result_count_row');
  add(countRow, 'p', 'result_count', 'result_count ci_search');
  add(countRow, 'div', 'ci_count_end', 'result_count_end');
  add(top, 'p', 'ci_truncated').hidden = true;
  const controls = add(top, 'div', 'ci_controls', 'result_controls');
  const show = add(controls, 'div', 'ci_show', 'ci_group'); show.style.display = 'none';
  add(show, 'button', 'ci_show_one').setAttribute('data-show', 'one');
  add(show, 'button', 'ci_show_all').setAttribute('data-show', 'all');
  add(controls, 'div', 'ci_views', 'ci_group');
  add(controls, 'div', 'ci_castes', 'ci_group');
  const fromGroup = add(controls, 'div', 'ci_from', 'ci_group'); fromGroup.style.display = 'none';
  add(fromGroup, 'button', 'ci_from_search').setAttribute('data-from', 'search');
  add(fromGroup, 'button', 'ci_from_all').setAttribute('data-from', 'all');
  const zg = add(controls, 'div', 'ci_zoom_group', 'ci_group');
  add(zg, 'button', 'ci_zoom').textContent = 'Zoom all to one part';
  // the row that zoom adds under the controls: Move: All together | One image, Reset, Whole images
  const zb = add(controls, 'div', 'ci_zoom_bar', 'ci_group'); zb.hidden = true;
  add(zb, 'button', 'ci_move_all').setAttribute('data-move', 'all');
  add(zb, 'button', 'ci_move_one').setAttribute('data-move', 'one');
  add(zb, 'button', 'ci_reset');
  add(zb, 'button', 'ci_unzoom');
  const sg = add(controls, 'div', 'ci_size_group', 'ci_group');
  add(sg, 'input', 'ci_size');
  add(controls, 'span', 'ci_sorted');
  const tips = add(top, 'details', 'ci_tips', 'result_tips');
  add(tips, 'p', null, 'ci_help');
  add(tips, 'p', 'ci_from_line', 'ci_help').hidden = true;
  const box = add(page, 'div', 'compare_images');
  box.clientWidth = 1380;
  add(box, 'div', null, 'ci_grid');
  add(add(page, 'div', 'ci_hscroll'), 'div');
  const overlay = add(page, 'div', 'ci_enlarged'); overlay.hidden = true;
  add(overlay, 'button', 'ci_close');
  add(overlay, 'img');
  add(overlay, 'div', null, 'ci_caption');
  add(overlay, 'div', null, 'ci_keys');
  const location = { pathname: '/advancedSearch.do', search: search || '?output=compareImages', hash: hash || '', href: '' };   // href: where the script went
  const history = { replaceState(a, b, url) { const i = url.indexOf('#'); location.hash = i < 0 ? '' : url.slice(i); } };
  const winListeners = {};
  const window = { addEventListener(t, fn) { (winListeners[t] = winListeners[t] || []).push(fn); }, location: location, history: history };
  function Image() { this.complete = true; }
  return { document: document, window: window, location: location, history: history, Image: Image, byId: byId };
}

function script(root) {
  let s = fs.readFileSync(path.join(root, 'web', 'search', 'compareImages-body.jsp'), 'utf8');
  s = s.slice(s.indexOf('<script id="compare_images_data"'));
  const m = /<script>\s*([\s\S]*?)<\/script>/.exec(s);
  return m[1];
}

function run(root, sc) {
  const dom = makeDom(sc.hash, sc.search);
  const data = dom.document.createElement('script');
  data.id = 'compare_images_data';
  data.textContent = JSON.stringify(sc.data);
  dom.document.body.appendChild(data);
  const sandbox = { document: dom.document, window: dom.window, location: dom.location, history: dom.history, Image: dom.Image,
    URLSearchParams: URLSearchParams, console: console, AntwebSmallMap: { draw() { } } };
  vm.createContext(sandbox);
  vm.runInContext(script(root), sandbox, { filename: 'compareImages-body.jsp.js' });
  const box = dom.byId.compare_images;
  const rowSel = sc.data.bySpecimen ? '.ci_srow' : '.ci_column';
  const first = box.querySelectorAll(rowSel);
  function shown(n) { const g = n.closest('.ci_group') || n; return n.style.display !== 'none' && g.style.display !== 'none' && !n.hidden && !g.hidden; }
  function snap() {
    const rows = box.querySelectorAll(rowSel);
    const zoom = dom.byId.ci_zoom, unzoom = dom.byId.ci_unzoom;
    return {
      rowsKept: rows.length === first.length && rows.every(function (r, i) { return r === first[i]; }),
      rows: rows.length,
      zoomShown: shown(zoom), zoomDisabled: !!zoom.disabled, zoomPressed: zoom.getAttribute('aria-pressed'), zoomText: zoom.textContent,
      unzoomShown: shown(unzoom), unzoomPressed: unzoom.getAttribute('aria-pressed'), picking: box.classList.contains('ci_picking'),
      hash: dom.location.hash,
      // the row that zoom adds: shown, which of Move is pressed, whether Reset has something to put back
      moveShown: !dom.byId.ci_zoom_bar.hidden && dom.byId.ci_zoom_bar.style.display !== 'none',
      movePressed: dom.byId.ci_zoom_bar.querySelectorAll('button').filter(function (b) { return b.getAttribute('aria-pressed') === 'true'; }).map(function (b) { return b.getAttribute('data-move'); }).join(','),
      resetDisabled: !!dom.byId.ci_reset.disabled,
      ownZoomButtons: box.querySelectorAll('.ci_zoom .ci_zin, .ci_zoom .ci_zout').filter(function (b) { return !b.hidden; }).length,
      help: (dom.document.querySelector('#compare_images_page .ci_help') || { textContent: '' }).textContent,
      // Compare images: the line under each column's name; the chooser's button to View images; the count line
      counts: box.querySelectorAll('.ci_count').map(function (n) { return n.textContent; }),
      viewAll: (function (b) { return b ? { text: b.textContent, href: b.href || '', title: b.title || '' } : null; })(dom.byId.ci_view_all && dom.document.getElementById('ci_view_all')),
      viewAllHint: (function (n) { return n ? n.textContent : null; })(dom.document.getElementById('ci_view_all_hint')),
      // Compare images: the image of another view (ventral, field) shown in a column without head, profile or dorsal
      otherViews: box.querySelectorAll('.ci_other_view').map(function (n) {
        return { column: box.querySelectorAll('.ci_column').indexOf(n.closest('.ci_column')), text: n.textContent,
          imgs: n.querySelectorAll('img').map(function (i) { return i.src; }), views: n.querySelectorAll('img').map(function (i) { return i.dataset.view || null; }) };
      }),
      // Show: One per species | All specimens; the names and codes at the left of each row
      showShown: dom.byId.ci_show.style.display !== 'none',
      showPressed: dom.byId.ci_show.querySelectorAll('button').filter(function (b) { return b.getAttribute('aria-pressed') === 'true'; }).map(function (b) { return b.getAttribute('data-show'); }).join(','),
      showTitles: dom.byId.ci_show.querySelectorAll('button').map(function (b) { return b.title || ''; }),
      names: box.querySelectorAll('.ci_sname').map(function (n) { return n.textContent; }),
      marks: box.querySelectorAll('.ci_picked, .ci_suggested').map(function (n) { return n.textContent; }),
      sorted: dom.byId.ci_sorted.textContent, sortedTitle: dom.byId.ci_sorted.title || '',
      countLine: dom.byId.result_count.textContent,
      wentTo: dom.location.href,
      changeSpecies: (function (a) { return a ? a.href : null; })(dom.document.getElementById('ci_change_species')),
      casteTitles: dom.byId.ci_castes.querySelectorAll('button').map(function (b) { return b.title || ''; }),
      chooserIntro: (function (c) { const p = c && c.querySelector('p'); return p ? p.textContent : null; })(dom.document.getElementById('ci_chooser')),
      imgs: box.querySelectorAll('img').map(function (i) { return { view: i.dataset.view || null, src: i.src, zoomed: !!i.closest('.ci_zoom'), title: i.title || '', left: i.style.left || '', top: i.style.top || '', width: i.style.width || '' }; }),
      pressed: box.querySelectorAll('.ci_snav').map(function (n) {
        return n.querySelectorAll('button').filter(function (b) { return b.getAttribute('aria-pressed') === 'true'; }).map(function (b) { return b.textContent; }).join(',');
      })
    };
  }
  // the browser reads the photo of a zoomed image, once: the page lays it out then
  function loadZoomed() { box.querySelectorAll('.ci_zoom img').forEach(function (i) { if (!i._read) { i._read = true; i.dispatch('load'); } }); }
  loadZoomed();
  const out = [snap()];
  (sc.steps || []).forEach(function (st) {
    if (st[0] === 'click') {
      dom.document.querySelectorAll(st[1])[st[2] || 0].dispatch('click');
    } else if (st[0] === 'box') {   // press on an image, drag, release (the release is heard on the document)
      const img = dom.document.querySelectorAll(st[1])[st[2] || 0];
      img.dispatch('pointerdown', { clientX: st[3], clientY: st[4], pointerId: 1 });
      dom.document.dispatch('pointermove', { clientX: st[5], clientY: st[6], pointerId: 1 });
      dom.document.dispatch('pointerup', { clientX: st[5], clientY: st[6], pointerId: 1 });
    } else if (st[0] === 'drag') {   // press on a zoomed image's frame, move, release: ["drag", selector, n, dx, dy, shift]
      const fr = dom.document.querySelectorAll(st[1])[st[2] || 0];
      const key = { shiftKey: !!st[5], pointerId: 1, pointerType: st[6] || 'mouse' };
      fr.dispatch('pointerdown', Object.assign({ clientX: 100, clientY: 100 }, key));
      fr.dispatch('pointermove', Object.assign({ clientX: 100 + st[3], clientY: 100 + st[4] }, key));
      fr.dispatch('pointerup', Object.assign({ clientX: 100 + st[3], clientY: 100 + st[4] }, key));
    } else if (st[0] === 'tick') {   // a checkbox: ticked, and its change heard
      const cb = dom.document.querySelectorAll(st[1])[st[2] || 0];
      cb.checked = true;
      cb.dispatch('change');
    } else if (st[0] === 'slider') {
      dom.byId.ci_size.value = String(st[1]);
      dom.byId.ci_size.dispatch('input');
    } else throw new Error('step not known: ' + st[0]);
    loadZoomed();
    out.push(snap());
  });
  return out;
}

const root = process.argv[2];
const scenarios = JSON.parse(fs.readFileSync(process.argv[3], 'utf8'));
process.stdout.write(JSON.stringify(scenarios.map(function (sc) { return run(root, sc); })));
