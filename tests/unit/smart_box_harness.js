// Runs AntWeb's real search box script (web/search/smartBox.js) under Node with a small stand-in for the page, plays
// what a visitor does (type, arrow keys, mouse over a suggestion, Enter) and prints as JSON what happened.
// Used by tests/unit/test_smart_box_enter.py.
//
// Usage: node smart_box_harness.js <repo root> <scenarios.json>
//   a scenario: {"typed": "campon", "groups": [{"kind": "name", "items": [{"label": ..., "url": ...}]}],
//                "keys": ["ArrowDown"], "hover": 1, "enterBeforeSuggestions": false}
//   its result: {"went": "<address the script opened>" or null, "submitted": true when the form went to the server,
//                "suggestAsked": [the q of every suggest.do request]}
"use strict";
const fs = require("fs");
const path = require("path");
const vm = require("vm");

const [root, scenariosFile] = process.argv.slice(2);
const script = fs.readFileSync(path.join(root, "web", "search", "smartBox.js"), "utf8");

function element(tag) {
  const attrs = {}, listeners = {};
  const el = {
    tagName: (tag || "div").toUpperCase(), children: [], hidden: false, className: "", textContent: "", value: "", id: "",
    setAttribute(k, v) { attrs[k] = String(v); if (k === "role") el.role = v; },
    getAttribute(k) { return k in attrs ? attrs[k] : null; },
    removeAttribute(k) { delete attrs[k]; },
    addEventListener(type, fn) { (listeners[type] = listeners[type] || []).push(fn); },
    dispatchEvent(ev) { ev.target = ev.target || el; (listeners[ev.type] || []).forEach((fn) => fn.call(el, ev)); return !ev.defaultPrevented; },
    appendChild(c) { el.children.push(c); c.parent = el; return c; },
    querySelectorAll(sel) { return sel === "[role=option]" ? el.children.filter((c) => c.getAttribute("role") === "option") : []; },
    querySelector() { return null; },
    scrollIntoView() {}, focus() {},
  };
  Object.defineProperty(el, "innerHTML", { get() { return ""; }, set() { el.children = []; } });
  return el;
}

class Event {
  constructor(type, init) { this.type = type; this.defaultPrevented = false; Object.assign(this, init || {}); }
  preventDefault() { this.defaultPrevented = true; }
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function play(sc) {
  const input = element("input"), list = element("div"), form = element("form");
  list.hidden = true;
  form.setAttribute("data-app", "https://www.antweb.org");
  form.querySelector = (sel) => (sel === ".smart_box_input" ? input : sel === ".smart_box_list" ? list : null);
  const result = { went: null, submitted: false, suggestAsked: [] };
  form.submit = () => { result.submitted = true; };
  const window = { location: {} };
  Object.defineProperty(window.location, "href", { set(v) { result.went = v; }, get() { return result.went; } });
  const document = {
    readyState: "complete",
    querySelectorAll: (sel) => (sel === ".smart_box form" ? [form] : []),
    createElement: element,
    addEventListener() {},
  };
  const fetch = (u) => {
    const q = decodeURIComponent(u.split("?q=")[1] || "");
    result.suggestAsked.push(q);
    return sleep(sc.suggestDelayMs || 0).then(() => ({ ok: true, json: () => Promise.resolve({ q, groups: sc.groups || [] }) }));
  };
  vm.runInNewContext(script, { window, document, fetch, Event, setTimeout, clearTimeout, encodeURIComponent, console });

  input.value = sc.typed;
  input.dispatchEvent(new Event("input"));
  if (!sc.enterBeforeSuggestions) await sleep(260);          // the script waits 150 ms before it asks suggest.do
  for (const key of sc.keys || []) input.dispatchEvent(new Event("keydown", { key }));
  if (sc.hover !== undefined && sc.hover !== null) {
    const opts = list.querySelectorAll("[role=option]");
    for (const type of ["mouseenter", "mouseover", "mousemove"]) opts[sc.hover].dispatchEvent(new Event(type));
  }
  const submit = new Event("submit");
  form.dispatchEvent(submit);                                // Enter in the box
  await sleep(120);
  if (!submit.defaultPrevented) result.submitted = true;     // the browser sends the form to its action
  result.shown = list.querySelectorAll("[role=option]").map((o) => o.textContent);
  return result;
}

(async () => {
  const scenarios = JSON.parse(fs.readFileSync(scenariosFile, "utf8"));
  const out = [];
  for (const sc of scenarios) out.push(await play(sc));
  process.stdout.write(JSON.stringify(out));
})().catch((e) => { console.error(e); process.exit(1); });
