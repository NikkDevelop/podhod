const url = process.env.URL;
const fs = require("fs");

(async () => {
  const res = await fetch("http://127.0.0.1:9222/json/new?" + encodeURIComponent(url), { method: "PUT" });
  const t = await res.json();
  const ws = new WebSocket(t.webSocketDebuggerUrl);
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j; });
  let id = 0; const pending = new Map();
  ws.onmessage = (ev) => {
    const m = JSON.parse(ev.data);
    if (m.id && pending.has(m.id)) {
      const p = pending.get(m.id); pending.delete(m.id);
      m.error ? p.j(new Error(JSON.stringify(m.error))) : p.r(m.result);
    }
  };
  const send = (method, params = {}) => {
    const i = ++id;
    ws.send(JSON.stringify({ id: i, method, params }));
    return new Promise((r, j) => pending.set(i, { r, j }));
  };
  const sleep = (ms) => new Promise(r => setTimeout(r, ms));
  const evaluate = async (expr) => {
    const out = await send("Runtime.evaluate", { expression: expr, returnByValue: true });
    if (out.exceptionDetails) throw new Error(out.exceptionDetails.text);
    return out.result.value;
  };

  await send("Runtime.enable");
  await send("Page.enable");
  await sleep(600);

  // сеем данные
  await evaluate(`(() => {
    localStorage.clear();
    db = seedDB();
    const find = (n) => db.exercises.find(e => e.name.startsWith(n));
    const mk = (date, entries) => {
      const s = {id: uid(), date, start: date + "T17:30:00.000Z", end: date + "T19:00:00.000Z", note: "", template: "Низ тела", items: []};
      entries.forEach(([name, sets]) => {
        const ex = find(name);
        s.items.push({exId: ex.id, name: ex.name, group: ex.group,
          sets: sets.map(([w, r]) => ({w: String(w), r: String(r), done: true})),
          feedback: {failure: "almost", soreness: 4, pain: "no", note: ""}});
      });
      db.sessions.push(s);
    };
    mk("2026-11-11", [["Приседания со штангой", [[80,8],[85,6]]], ["Жим ногами", [[120,10],[130,10]]]]);
    mk("2026-12-02", [["Приседания со штангой", [[95,8],[100,6]]], ["Жим ногами", [[150,10],[160,8]]]]);
    db.schedule[0].on = true;
    saveDB(); render();
    return 1;
  })()`);

  const results = [];
  for (const [w, h] of [[360, 780], [390, 844], [430, 932]]) {
    await send("Emulation.setDeviceMetricsOverride", { width: w, height: h, deviceScaleFactor: 2, mobile: true });
    for (const tab of ["home", "history", "exercises", "progress", "body", "settings"]) {
      await evaluate(`(() => { ui.tab = "${tab}"; if (typeof activeSession === "function" && activeSession()) ui.tab = "${tab}"; render(); return 1; })()`);
      await sleep(140);
      const r = await evaluate(`({
        scrollW: document.documentElement.scrollWidth,
        innerW: window.innerWidth,
        navW: document.querySelector('.tab-bar').getBoundingClientRect().width,
        pages: document.querySelectorAll('.app .screen-body').length
      })`);
      results.push({ w, tab, ok: r.scrollW <= r.innerW + 1 && r.pages === 1, ...r });
    }
  }
  for (const r of results) {
    console.log((r.ok ? "PASS " : "FAIL ") + r.w + "px " + r.tab + " :: scrollW=" + r.scrollW + " innerW=" + r.innerW);
  }
  process.exit(0);
})().catch(e => { console.error("ERROR", e); process.exit(1); });
