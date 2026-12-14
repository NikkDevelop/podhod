const url = process.env.URL;
const fs = require("fs");
const dir = process.env.SHOTS;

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
    const out = await send("Runtime.evaluate", { expression: expr, returnByValue: true, awaitPromise: true });
    if (out.exceptionDetails) throw new Error(out.exceptionDetails.text + " " + ((out.exceptionDetails.exception || {}).description || ""));
    return out.result.value;
  };
  const shot = async (name) => {
    const out = await send("Page.captureScreenshot", { format: "png" });
    fs.writeFileSync(dir + "/" + name + ".png", Buffer.from(out.data, "base64"));
  };

  await send("Runtime.enable");
  await send("Page.enable");
  await send("Emulation.setDeviceMetricsOverride", { width: 390, height: 844, deviceScaleFactor: 2, mobile: true });
  await sleep(600);

  await evaluate(`(() => {
    localStorage.clear();
    db = seedDB();
    db.settings.name = "Ник";
    const dow = ((new Date().getDay() + 6) % 7) + 1;
    const todayPlan = db.schedule.find(x => x.dow === dow);
    todayPlan.on = true; todayPlan.from = "18:00"; todayPlan.to = "19:30"; todayPlan.title = "Верх тела";
    const find = (n) => db.exercises.find(e => e.name.startsWith(n));
    const mk = (date, entries, note) => {
      const s = {id: uid(), date, start: date + "T17:30:00.000Z", end: date + "T19:00:00.000Z", note: note || "", template: "Низ тела", items: []};
      entries.forEach(([name, sets]) => {
        const ex = find(name);
        s.items.push({exId: ex.id, name: ex.name, group: ex.group,
          sets: sets.map(([w, r]) => ({w: String(w), r: String(r), done: true})),
          feedback: {failure: "almost", soreness: 4, pain: "no", note: ""}});
      });
      db.sessions.push(s);
    };
    mk("2026-11-11", [["Приседания со штангой", [[80,8],[85,6],[90,5]]], ["Жим ногами", [[120,10],[130,10]]], ["Разгибание ног", [[45,12],[50,10]]]], "первая неделя");
    mk("2026-11-18", [["Приседания со штангой", [[85,8],[90,6],[95,5]]], ["Жим ногами", [[130,10],[140,10]]], ["Разгибание ног", [[50,12],[55,10]]]]);
    mk("2026-11-25", [["Приседания со штангой", [[90,8],[95,6],[100,4]]], ["Жим ногами", [[140,10],[150,8]]], ["Разгибание ног", [[55,12],[60,10]]]]);
    mk(todayISO(), [["Жим штанги лёжа", [[60,8],["62,5",6],[65,5]]], ["Тяга верхнего блока", [[55,10],[60,8]]], ["Махи гантелями в стороны", [[10,12],[12,10]]]], "работа по технике");

    mk("2026-12-02", [["Приседания со штангой", [[95,8],[100,6],[105,4]]], ["Жим ногами", [[150,10],[160,8]]], ["Разгибание ног", [[60,12],[65,10]]]], "поясница в порядке");
    saveDB(); render();
    return db.sessions.length;
  })()`);
  await sleep(300);
  await shot("01-home");

  await evaluate(`(() => {
    startSession(null);
    addItemNow(db.exercises.find(e => e.name.startsWith("Жим штанги лёжа")).id);
    addItemNow(db.exercises.find(e => e.name.startsWith("Тяга верхнего")).id);
    const s = activeSession();
    s.items[0].sets[0].w = "60"; s.items[0].sets[0].r = "8"; s.items[0].sets[0].done = true;
    s.items[0].sets[1].w = "60"; s.items[0].sets[1].r = "8";
    s.items[1].sets[0].w = "55"; s.items[1].sets[0].r = "10";
    saveDB(); render();
    window.scrollTo(0, 0);
    return "ok";
  })()`);
  await sleep(250);
  await shot("02-workout");

  await evaluate("document.querySelector('[data-act=\"open-add\"]').click()");
  await sleep(300);
  await evaluate(`(() => { const i = document.getElementById("ex-search"); i.value = "жим"; i.dispatchEvent(new Event("input", {bubbles: true})); return 1; })()`);
  await sleep(250);
  await shot("03-add-sheet");

  await evaluate(`(() => {
    document.querySelector('[data-act="close-sheet"]').click();
    const s = activeSession();
    s.items.forEach(it => { it.done = true; it.feedback = {failure: "yes", soreness: 5, pain: "no", note: "тяжело"}; });
    saveDB(); render();
    return 1;
  })()`);
  await sleep(200);

  await evaluate(`(() => {
    ui.tab = "history"; ui.sessionView = null; render(); window.scrollTo(0,0); return 1;
  })()`);
  await sleep(250);
  await shot("04-history");

  await evaluate(`(() => {
    ui.tab = "progress";
    ui.progressEx = db.exercises.find(e => e.name.startsWith("Приседания со штангой")).id;
    render(); window.scrollTo(0,0); return 1;
  })()`);
  await sleep(250);
  await shot("05-progress");

  await evaluate("window.scrollTo(0, 0); const b = document.querySelector('[data-act=\"coach-run\"]'); if (b) b.click(); 1");
  await sleep(1500);
  await evaluate("const el = document.querySelector('.coach-card'); if (el) el.scrollIntoView({block: 'center'}); 1");
  await sleep(300);
  await shot("08-coach");

  await evaluate(`(() => { ui.tab = "settings"; render(); window.scrollTo(0,0); return 1; })()`);
  await sleep(250);
  await shot("06-settings");

  await evaluate("(() => { const row = document.querySelector('.upd-row'); if (row) row.scrollIntoView({block: 'center'}); return 1; })()");
  await sleep(300);
  await shot("06b-settings-bottom");

  await evaluate(`(() => {
    const day = (d) => { const t = new Date(Date.now() - d * 86400000); return t.getFullYear() + "-" + String(t.getMonth()+1).padStart(2,"0") + "-" + String(t.getDate()).padStart(2,"0"); };
    db.weights = [
      {id: "w1", date: day(28), kg: 81.2},
      {id: "w2", date: day(21), kg: 80.6},
      {id: "w3", date: day(14), kg: 80.9},
      {id: "w4", date: day(7), kg: 80.1},
      {id: "w5", date: day(1), kg: 79.8}
    ];
    db.activities = [
      {id: "a1", date: day(0), kind: "Ходьба", minutes: 45, steps: 5200, km: 3.6},
      {id: "a2", date: day(1), kind: "Бег", minutes: 28, steps: 4100, km: 4.8},
      {id: "a3", date: day(2), kind: "Ходьба", minutes: 60, steps: 7400, km: 5.1}
    ];
    saveDB();
    ui.tab = "body"; render(); window.scrollTo(0,0);
    return 1;
  })()`);
  await sleep(300);
  await shot("09-body");

  await evaluate("(() => { const el = document.querySelector('.stat-grid'); if (el) el.scrollIntoView({block: 'start'}); return 1; })()");
  await sleep(300);
  await shot("09b-body-activity");

  console.log("screenshots ready");
  process.exit(0);
})().catch(e => { console.error("SCRIPT ERROR", e); process.exit(1); });
