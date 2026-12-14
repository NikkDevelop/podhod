const url = process.env.URL;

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
    if (out.exceptionDetails) throw new Error(out.exceptionDetails.text + " " + (out.exceptionDetails.exception || {}).description);
    return out.result.value;
  };

  await send("Runtime.enable");
  await send("Page.enable");
  await sleep(700);

  await evaluate(`(() => {
    localStorage.clear();
    db = seedDB();
    db.settings.name = "Ник";
    db.settings.coachToken = "test-token";
    const ex = db.exercises.find(e => e.name.startsWith("Жим штанги"));
    const ex2 = db.exercises.find(e => e.name.startsWith("Приседания"));
    const today = todayISO();
    db.sessions.push({
      id: uid(), date: today, start: new Date(Date.now() - 3600000).toISOString(), end: new Date().toISOString(),
      note: "", template: "", durationMs: 3600000, timerAccum: 3600000, timerSince: null,
      items: [
        {exId: ex.id, name: ex.name, group: ex.group, done: true, feedback: {failure: "almost", soreness: 4, pain: "no", note: ""},
         sets: [{w: "60", r: "8", done: true}, {w: "62,5", r: "6", done: true}]},
        {exId: ex2.id, name: ex2.name, group: ex2.group, done: true, feedback: {failure: "yes", soreness: 5, pain: "no", note: ""},
         sets: [{w: "100", r: "5", done: true}]}
      ]
    });
    saveDB();
    ui.tab = "progress";
    render();
    return !!document.querySelector('[data-act="coach-run"]');
  })()`);
  await sleep(300);

  const health = await evaluate("fetch('/api/health').then(r => r.json())");
  console.log("health:", JSON.stringify(health));

  await evaluate("document.querySelector('[data-act=\"coach-run\"]').click()");
  await sleep(1800);

  const state = await evaluate(`({
    meta: (document.querySelector('.coach-meta') || {}).textContent || null,
    badge: (document.querySelector('.coach-badge') || {}).textContent || null,
    text: (document.querySelector('.coach-text') || {}).textContent || null,
    cache: db.coachRuns && db.coachRuns.week ? db.coachRuns.week.source : null,
    error: ui.coach.error
  })`);

  console.log("state:", JSON.stringify(state, null, 2));
  console.log((state.meta && state.meta.includes("ответ ИИ") ? "PASS " : "FAIL ") + "ответ помечен как ИИ");
  console.log(((state.text && state.text.startsWith("Итог")) ? "PASS " : "FAIL ") + "текст от модели показан");
  console.log(state.cache === "ai" ? "PASS кэш сохранён с источником ai" : "FAIL кэш " + state.cache);
  console.log(state.error === null ? "PASS ошибки нет" : "FAIL ошибка: " + state.error);

  process.exit(0);
})().catch(e => { console.error("ERROR", e); process.exit(1); });
