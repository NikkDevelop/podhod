const url = process.env.URL;
const out = process.env.OUT;
const width = Number(process.env.W || 390);
const fs = require("fs");
(async () => {
  const res = await fetch("http://127.0.0.1:9222/json/new?" + encodeURIComponent(url), { method: "PUT" });
  const t = await res.json();
  const ws = new WebSocket(t.webSocketDebuggerUrl);
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j; });
  let id = 0; const pending = new Map();
  ws.onmessage = (ev) => { const m = JSON.parse(ev.data); if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); m.error ? p.j(new Error(JSON.stringify(m.error))) : p.r(m.result); } };
  const send = (method, params = {}) => { const i = ++id; ws.send(JSON.stringify({ id: i, method, params })); return new Promise((r, j) => pending.set(i, { r, j })); };
  const sleep = (ms) => new Promise(r => setTimeout(r, ms));
  const evaluate = async (expr) => {
    const r = await send("Runtime.evaluate", { expression: expr, returnByValue: true });
    if (r.exceptionDetails) throw new Error(r.exceptionDetails.text);
    return r.result.value;
  };
  await send("Runtime.enable"); await send("Page.enable");
  await send("Emulation.setDeviceMetricsOverride", { width, height: 844, deviceScaleFactor: 2, mobile: true });
  await sleep(600);
  await evaluate(`(() => {
    db = seedDB(); db.sessions = [];
    const ex = db.exercises.find(e => e.name.startsWith("Жим штанги"));
    db.sessions.push({id: uid(), date: "2026-12-02", start: "2026-12-02T17:00:00.000Z", end: "2026-12-02T18:00:00.000Z",
      items: [{exId: ex.id, name: ex.name, group: ex.group, sets: [{w:"105", r:"4", done:true}], feedback:null}], note: ""});
    db.exercises.push({id: uid(), name: "Тяга в наклоне обратным хватом с длинным названием", group: "Спина", alt: "", custom: true});
    saveDB();
    ui.tab = "exercises"; render(); window.scrollTo(0,0); return 1;
  })()`);
  await sleep(300);
  const shot = await send("Page.captureScreenshot", { format: "png" });
  fs.writeFileSync(out, Buffer.from(shot.data, "base64"));
  const metrics = await evaluate(`(() => {
    const rows = [...document.querySelectorAll(".ex-row")].slice(0, 4).map(r => {
      const name = r.querySelector(".result-name");
      const box = r.getBoundingClientRect();
      return { text: name.textContent.slice(0, 28), w: Math.round(box.width), scrollW: r.scrollWidth, h: Math.round(box.height) };
    });
    return rows;
  })()`);
  console.log(JSON.stringify(metrics, null, 2));
  process.exit(0);
})().catch(e => { console.error(e); process.exit(1); });
