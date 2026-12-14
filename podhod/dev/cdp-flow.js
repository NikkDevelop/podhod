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
    const out = await send("Runtime.evaluate", { expression: expr, returnByValue: true, awaitPromise: true });
    if (out.exceptionDetails) throw new Error(out.exceptionDetails.text + " " + (out.exceptionDetails.exception || {}).description);
    return out.result.value;
  };

  await send("Runtime.enable");
  await send("Page.enable");
  await sleep(700);

  // чистый старт
      await evaluate(`(async () => {
    await wipeStorage();
    try { localStorage.clear(); } catch (e){}
    location.reload();
    return "reloaded";
  })()`);
  await sleep(1200);

  const before = await evaluate("({tab: ui.tab, ex: db.exercises.length, sessions: db.sessions.length})");

  await evaluate(`(() => {
    document.querySelector('[data-act="start-empty"]').click();
    document.querySelector('[data-act="open-add"]').click();
    const inp = document.getElementById('ex-search');
    inp.value = 'жим';
    inp.dispatchEvent(new Event('input', {bubbles: true}));
    document.querySelector("#ex-list .result-row").click();
    const it = activeSession().items[0];
    it.sets[0].w = '80'; it.sets[0].r = '5'; it.sets[0].done = true;
    saveDB(); render();
    return 'записал';
  })()`);
  await sleep(300);

  const saved = await evaluate("({keys: Object.keys(localStorage), len: (localStorage.getItem('podhod.v1')||'').length, item: activeSession().items[0].name, err: storageError})");

  // перезагрузка страницы и проверка, что тренировка восстановилась
  await send("Page.reload");
  await sleep(1500);
  const after = await evaluate(`({
    tab: ui.tab,
    active: !!activeSession(),
    items: activeSession() ? activeSession().items.length : 0,
    name: activeSession() ? activeSession().items[0].name : null,
    w: activeSession() ? activeSession().items[0].sets[0].w : null,
    done: activeSession() ? activeSession().items[0].sets[0].done : null,
    total: db.sessions.length
  })`);

  const results = [
    ["index открылся", before.ex > 50, JSON.stringify(before)],
    ["данные пишутся в localStorage", saved.keys.includes("podhod.v1") && saved.len > 1000, JSON.stringify(saved)],
    ["после перезагрузки тренировка на месте", after.active && after.items === 1 && after.name === saved.item, JSON.stringify(after)],
    ["вес и галочка сохранились", after.w === "80" && after.done === true, JSON.stringify({w: after.w, done: after.done})],
  ];
  for (const [name, cond, extra] of results) console.log((cond ? "PASS " : "FAIL ") + name + " :: " + extra);
  process.exit(0);
})().catch(e => { console.error("SCRIPT ERROR", e); process.exit(1); });
