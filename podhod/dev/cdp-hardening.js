const fs = require("fs");
const path = require("path");
const url = process.env.URL;
const downloads = path.join(__dirname, "downloads");
const swFile = path.join(__dirname, "..", "sw.js");

// Проверка надёжности: IndexedDB, снимки, отмена, PWA, токен, повтор и цель по весу.
(async () => {
  const res = await fetch("http://127.0.0.1:9222/json/new?" + encodeURIComponent(url), { method: "PUT" });
  const t = await res.json();
  const ws = new WebSocket(t.webSocketDebuggerUrl);
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j; });
  let id = 0; const pending = new Map();

  ws.onmessage = (ev) => {
    const m = JSON.parse(ev.data);
    if (m.method === "Page.javascriptDialogOpening"){
      send("Page.handleJavaScriptDialog", {accept: true}).catch(() => null);
      return;
    }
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

  let fails = 0, total = 0;
  const check = (name, ok, extra) => {
    total++;
    if (!ok) fails++;
    console.log((ok ? "PASS " : "FAIL ") + name + (extra === undefined ? "" : " :: " + extra));
  };
  const click = (sel) => evaluate(`(() => { const el = document.querySelector(${JSON.stringify(sel)}); if (!el) throw new Error("нет элемента"); el.click(); return "ok"; })()`);
  const text = (sel) => evaluate(`(document.querySelector(${JSON.stringify(sel)}) || {}).textContent || ""`);

  const originalSw = fs.readFileSync(swFile, "utf8");

  try {
    await send("Runtime.enable");
    await send("Page.enable");
    await send("Network.enable");
    await sleep(700);

    await evaluate(`(async () => {
      await wipeStorage();
      const regs = await navigator.serviceWorker.getRegistrations();
          for (const reg of regs){
                await reg.unregister();
          }
          const keys = await caches.keys();
          await Promise.all(keys.map((key) => caches.delete(key)));
      try { localStorage.clear(); } catch (e){}
      location.reload();
      return "reloaded";
    })()`);
    await sleep(1800);

    // онбординг
    check("онбординг на пустых данных", (await text(".onb-list")).length > 0, (await text(".onb-list")).slice(0, 30));
    await click('[data-act="dismiss-onboarding"]');
    await sleep(300);
    check("онбординг скрывается", await evaluate("db.seenOnboarding") === true && (await text(".onb-list")) === "");

    // цель по весу
    await click('[data-act="tab"][data-arg="body"]');
    await sleep(300);
    await evaluate(`(() => { const el = document.getElementById("weight-kg"); el.value = "80,5"; el.dispatchEvent(new Event("input", {bubbles:true})); return 1; })()`);
    await click('[data-act="save-weight"]');
    await sleep(300);
    const earlier = await evaluate('(() => { const d = new Date(Date.now() - 20 * 86400000); return d.getFullYear() + "-" + String(d.getMonth()+1).padStart(2,"0") + "-" + String(d.getDate()).padStart(2,"0"); })()');
    await evaluate(`(() => { const el = document.getElementById("weight-kg"); el.value = "79,9"; el.dispatchEvent(new Event("input", {bubbles:true})); document.getElementById("weight-date").value = "${earlier}"; return 1; })()`);
    await click('[data-act="save-weight"]');
    await sleep(300);
    await evaluate(`(() => { const el = document.getElementById("weight-goal"); el.value = "78"; el.dispatchEvent(new Event("input", {bubbles:true})); return 1; })()`);
    await click('[data-act="save-weight-goal"]');
    await sleep(300);
    check("цель по весу сохранена", await evaluate("db.settings.weightGoal") === 78, await evaluate("db.settings.weightGoal"));
    check("цель видна на графике", await evaluate("!!document.querySelector('.chart-svg line[stroke-dasharray]')"));
    check("текст про цель и остаток", (await text(".hint-text")).indexOf("сбросить 2,5 кг") > 0, await text(".hint-text"));

    // IndexedDB
    const idbState = await evaluate(`(async () => {
      const raw = await idbGet("kv", "db");
      const data = raw ? JSON.parse(raw) : null;
      return {hasDb: !!data, weights: data ? data.weights.length : 0, goal: data ? data.settings.weightGoal : null};
    })()`);
    check("данные лежат в IndexedDB", idbState.hasDb === true && idbState.weights === 2, JSON.stringify(idbState));
    check("цель попала в IndexedDB", idbState.goal === 78, String(idbState.goal));

    // reload без localStorage: данные должны прийти из IndexedDB
    await evaluate(`(() => { localStorage.clear(); location.reload(); return 1; })()`);
    await sleep(1600);
    check("после очистки localStorage данные живы", await evaluate("db.weights.length") === 2 && await evaluate("db.settings.weightGoal") === 78,
      await evaluate("JSON.stringify({w: db.weights.length, goal: db.settings.weightGoal})"));

    // отмена удаления упражнения
    await evaluate(`(() => {
      ui.tab = "home"; render();
      document.querySelector('[data-act="start-empty"]').click();
      document.querySelector('[data-act="open-add"]').click();
      const inp = document.getElementById("ex-search");
      inp.value = "жим"; inp.dispatchEvent(new Event("input", {bubbles:true}));
      document.querySelector("#ex-list .result-row").click();
      return activeSession().items.length;
    })()`);
    await sleep(400);
    check("упражнение добавлено", await evaluate("activeSession().items.length") === 1);
    await click('[data-act="remove-item"]');
    await sleep(300);
    check("упражнение удалено", await evaluate("activeSession().items.length") === 0);
    check("полоска отмены показана", await evaluate("!!document.querySelector('.undo-bar')"));
    await click('[data-act="undo"]');
    await sleep(300);
    check("отмена вернула упражнение", await evaluate("activeSession().items.length") === 1, await evaluate("activeSession().items.length"));

    // отмена удаления веса
    await evaluate(`(() => { ui.tab = "body"; render(); return 1; })()`);
    await sleep(300);
    await click('[data-act="remove-weight"]');
    await sleep(300);
    check("вес удалён", await evaluate("db.weights.length") === 1);
    await click('[data-act="undo"]');
    await sleep(300);
    check("отмена вернула вес", await evaluate("db.weights.length") === 2, await evaluate("db.weights.length"));

    // снимки
    await evaluate(`(() => { ui.tab = "settings"; render(); return 1; })()`);
    await sleep(500);
    await click('[data-act="make-snapshot"]');
    await sleep(600);
    const snaps = await evaluate("(async () => (await listSnapshots()).map(s => ({time: s.time, label: s.label})))()");
    check("снимок создан", snaps.length >= 1, JSON.stringify(snaps));
    check("снимок виден в настройках", (await text(".section")).indexOf("снимок") > 0 || (await evaluate("document.body.textContent")).indexOf("Резервные копии") > 0);

    await evaluate(`(() => { db.weights.push({id: "tmp", date: todayISO(), kg: 99}); saveDB(); render(); return 1; })()`);
    const beforeRestore = await evaluate("db.weights.length");
    await click('[data-act="restore-snapshot"]');
    await sleep(900);
    check("восстановление из снимка работает", await evaluate("db.weights.length") < beforeRestore, JSON.stringify({before: beforeRestore, after: await evaluate("db.weights.length")}));

    // повтор тренировки
    await evaluate(`(() => {
      const s = db.sessions.find(x => !x.end) || null;
      if (s) {
        if (s.items[0] && s.items[0].sets[0]) { s.items[0].sets[0].w = "60"; s.items[0].sets[0].r = "8"; }
        s.end = new Date().toISOString(); s.durationMs = 1000;
      }
      saveDB(); ui.activeId = null; ui.tab = "home"; render();
      return s ? s.items.length : 0;
    })()`);
    await sleep(300);
    await click('[data-act="repeat-session"]');
    await sleep(400);
    const repeated = await evaluate("({items: activeSession() ? activeSession().items.length : 0, tab: ui.tab, w: activeSession() ? activeSession().items[0].sets[0].w : null})");
    check("повтор создаёт тренировку", repeated.items === 1 && repeated.tab === "workout", JSON.stringify(repeated));
    check("вес в повторе подставлен", String(repeated.w).length > 0, String(repeated.w));

    // токен и бэкап
    await evaluate(`(() => { ui.tab = "settings"; render(); db.settings.coachToken = "secret-token-123"; saveDB(); return 1; })()`);
    await sleep(400);
    check("поле токена в настройках", await evaluate("!!document.getElementById('coach-token')"));
    fs.rmSync(downloads, {recursive: true, force: true});
    fs.mkdirSync(downloads, {recursive: true});
    try { await send("Browser.setDownloadBehavior", {behavior: "allow", downloadPath: downloads, eventsEnabled: true}); }
    catch (e) { await send("Page.setDownloadBehavior", {behavior: "allow", downloadPath: downloads}); }
    await evaluate(`(() => { ui.tab = "settings"; render(); return 1; })()`);
    await sleep(300);
    await click('[data-act="export-json"]');
    await sleep(1000);
    const files = fs.readdirSync(downloads).filter(f => f.endsWith(".json"));
    check("бэкап скачался", files.length === 1, JSON.stringify(files));
    if (files.length){
      const raw = fs.readFileSync(path.join(downloads, files[0]), "utf8");
      check("в бэкапе нет токена", raw.indexOf("secret-token-123") < 0 && raw.indexOf("coachToken") < 0);
      check("в бэкапе есть данные", raw.indexOf("\"weights\"") > 0);
    }

    // service worker и офлайн-проверка версии
    const sw = await evaluate(`(async () => {
      const reg = await navigator.serviceWorker.getRegistration();
      const keys = await caches.keys();
      return {controller: !!navigator.serviceWorker.controller, scope: reg ? reg.scope : null, keys: keys};
    })()`);
    check("service worker управляет страницей", sw.controller === true && sw.scope.indexOf("8765") > 0, JSON.stringify(sw));
    check("кэш приложения создан", sw.keys.some(k => k.indexOf("podhod-") === 0), JSON.stringify(sw.keys));

    await send("Network.emulateNetworkConditions", {offline: true, latency: 0, downloadThroughput: -1, uploadThroughput: -1});
    const offlineCheck = await evaluate("(async () => { await checkUpdate(); return {checked: updateStatus.checked, error: updateStatus.error, version: updateStatus.version}; })()");
    await send("Network.emulateNetworkConditions", {offline: false, latency: 0, downloadThroughput: -1, uploadThroughput: -1});
    check("проверка версии работает без сети", offlineCheck.checked === true && !offlineCheck.error, JSON.stringify(offlineCheck));

    // обновление service worker
    const bump = originalSw.replace(/const CACHE_VERSION = "v[^"]+";/, 'const CACHE_VERSION = "v0.5.1";');
    if (bump === originalSw) throw new Error("не меняется версия кэша в sw.js");
    fs.writeFileSync(swFile, bump);
    await evaluate("(async () => { const reg = await navigator.serviceWorker.getRegistration(); await reg.update(); return 1; })()");
    await sleep(2500);
    const ready = await evaluate("({swReady: updateStatus.swReady, waiting: !!(swRegistration && swRegistration.waiting)})");
    check("новая версия service worker замечена", ready.waiting === true, JSON.stringify(ready));
  } finally {
    fs.writeFileSync(swFile, originalSw);
    try { fs.rmSync(downloads, {recursive: true, force: true}); } catch (e) {}
  }

  console.log(fails ? ("ПРОВАЛОВ: " + fails + " из " + total) : ("DONE, проверок " + total + ", провалов нет"));
  ws.close();
  process.exit(fails ? 1 : 0);
})().catch(e => { console.error("ERR", e.message); process.exit(2); });
