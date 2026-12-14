const fs = require("fs");
const path = require("path");
const url = process.env.URL;
const downloads = path.join(__dirname, "downloads");

// Проверка вкладки "Тело": вес, график, активности и журнал ошибок.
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

  let fails = 0, total = 0;
  const check = (name, ok, extra) => {
    total++;
    if (!ok) fails++;
    console.log((ok ? "PASS " : "FAIL ") + name + (extra === undefined ? "" : " :: " + extra));
  };
  const day = (offset) => {
    const d = new Date(Date.now() - offset * 86400000);
    return d.getFullYear() + "-" + String(d.getMonth() + 1).padStart(2, "0") + "-" + String(d.getDate()).padStart(2, "0");
  };
  const setValue = (sel, value) => evaluate(`(() => { const el = document.getElementById('${sel}'); el.value = ${JSON.stringify(value)}; el.dispatchEvent(new Event('input', {bubbles: true})); return el.value; })()`);
  const click = (sel) => evaluate(`document.querySelector(${JSON.stringify(sel)}).click(); 'ok'`);
  const text = (sel) => evaluate(`(document.querySelector(${JSON.stringify(sel)}) || {}).textContent || ''`);

  await send("Runtime.enable");
  await send("Page.enable");
  await sleep(700);

  try {
        await evaluate(`(async () => {
    await wipeStorage();
    try { localStorage.clear(); } catch (e){}
    location.reload();
    return "reloaded";
  })()`);
    await sleep(1400);

    check("в меню пять вкладок", await evaluate("document.querySelectorAll('.tab-item').length") === 5, await evaluate("document.querySelectorAll('.tab-item').length"));

    await click('[data-act="tab"][data-arg="body"]');
    await sleep(300);
    check("экран тела открылся", await evaluate("!!document.getElementById('weight-kg')"));
    check("пустое состояние веса", (await text(".section")).indexOf("Пока нет измерений") >= 0, await text(".section"));
    check("пустое состояние активностей", (await evaluate("document.body.textContent")).indexOf("Пока нет активностей") >= 0);

    // неверный вес
    await setValue("weight-kg", "5");
    await click('[data-act="save-weight"]');
    await sleep(250);
    check("вес вне диапазона не записан", await evaluate("db.weights.length") === 0, await evaluate("db.weights.length"));
    check("показана ошибка веса", (await evaluate("(document.getElementById('weight-error')||{}).hidden")) === false);

    // два измерения
    await setValue("weight-kg", "80,5");
    await click('[data-act="save-weight"]');
    await sleep(250);
    check("первое измерение записано", await evaluate("db.weights.length") === 1 && await evaluate("db.weights[0].kg") === 80.5, await evaluate("JSON.stringify(db.weights)"));
    check("вес показан крупно", (await text(".weight-val")).replace(/\s/g, " ") === "80,5 кг", await text(".weight-val"));
    check("для графика мало данных", (await evaluate("document.body.textContent")).indexOf("Нужно минимум два измерения") >= 0);

    await setValue("weight-kg", "79,9");
    await setValue("weight-date", day(20));
    await click('[data-act="save-weight"]');
    await sleep(300);
    const chart = await evaluate("({points: document.querySelectorAll('.chart-svg circle').length, svg: !!document.querySelector('.chart-svg')})");
    check("измерений стало два", await evaluate("db.weights.length") === 2, await evaluate("db.weights.length"));
    check("график построен", chart.svg === true && chart.points === 2, JSON.stringify(chart));
    check("изменение за 30 дней посчитано", (await text(".weight-head .tag")).indexOf("+0,6 кг") === 0, await text(".weight-head .tag"));

    // повторный вес за сегодня заменяет запись
    await setValue("weight-kg", "80,1");
    await click('[data-act="save-weight"]');
    await sleep(300);
    const todayValue = await evaluate("(db.weights.find(w => w.date === todayISO()) || {}).kg");
    check("вес за тот же день заменён", todayValue === 80.1 && await evaluate("db.weights.length") === 2, JSON.stringify({todayValue, count: await evaluate("db.weights.length")}));

    // активность
    await click('[data-act="open-activity"]');
    await sleep(300);
    check("шторка активности открылась", await evaluate("!!document.getElementById('act-kind')"));
    await click('[data-act="save-activity"]');
    await sleep(200);
    check("пустая активность не сохраняется", await evaluate("db.activities.length") === 0 && await evaluate("!!document.getElementById('act-kind')"));
    check("показана ошибка активности", await evaluate("(document.getElementById('act-error')||{}).hidden") === false);

    await setValue("act-minutes", "40");
    await setValue("act-steps", "4200");
    await setValue("act-km", "3,2");
    await setValue("act-note", "до парка");
    await click('[data-act="save-activity"]');
    await sleep(350);
    const act = await evaluate("db.activities[0] || null");
    check("активность сохранилась", !!act && act.kind === "Ходьба" && act.minutes === 40 && act.steps === 4200, JSON.stringify(act));
    check("дробные километры сохранены", act && act.km === 3.2, act && String(act.km));
    check("заметка сохранена", act && act.note === "до парка", act && act.note);
    check("шаги сегодня в плитке", (await text(".stat-val")).indexOf("4 200") === 0, await text(".stat-val"));
    check("активность в списке", (await evaluate("document.body.textContent")).indexOf("до парка") > 0);

    // вторая активность и сумма
    await click('[data-act="open-activity"]');
    await sleep(250);
    await setValue("act-kind", "Бег");
    await setValue("act-minutes", "20");
    await setValue("act-steps", "3000");
    await click('[data-act="save-activity"]');
    await sleep(350);
    check("две активности", await evaluate("db.activities.length") === 2, await evaluate("db.activities.length"));
    check("шаги суммируются за день", (await text(".stat-val")).indexOf("7 200") === 0, await text(".stat-val"));

    // перезагрузка
    await send("Page.reload");
    await sleep(1500);
    await click('[data-act="tab"][data-arg="body"]');
    await sleep(300);
    check("вес живёт после перезагрузки", await evaluate("db.weights.length") === 2, await evaluate("db.weights.length"));
    check("активности живут после перезагрузки", await evaluate("db.activities.length") === 2, await evaluate("db.activities.length"));

    // удаление
    await click('[data-act="remove-activity"]');
    await sleep(250);
    check("активность удалена", await evaluate("db.activities.length") === 1, await evaluate("db.activities.length"));
    await click('[data-act="remove-weight"]');
    await sleep(250);
    check("измерение удалено", await evaluate("db.weights.length") === 1, await evaluate("db.weights.length"));

    // Enter в поле веса сохраняет измерение
    await setValue("weight-kg", "78,5");
    await evaluate("document.getElementById('weight-kg').dispatchEvent(new KeyboardEvent('keydown', {key: 'Enter', bubbles: true})); 'ok'");
    await sleep(300);
    const enterSaved = await evaluate("(db.weights.find(w => w.date === todayISO()) || {}).kg");
    check("Enter сохраняет вес", enterSaved === 78.5 && await evaluate("db.weights.length") === 2, JSON.stringify({enterSaved, count: await evaluate("db.weights.length")}));

    // журнал ошибок
    await evaluate("localStorage.removeItem('podhod.logs.v1'); 'ok'");
    await evaluate("document.querySelector('[data-act=\"go-settings\"]').click(); 'ok'");
    await sleep(300);
    check("журнал есть в настройках", (await evaluate("document.body.textContent")).indexOf("Журнал ошибок") > 0);
    check("журнал пустой", (await evaluate("document.body.textContent")).indexOf("Записей: 0") > 0);

    await evaluate("setTimeout(() => { throw new Error('проверка журнала'); }, 0); 'ok'");
    await sleep(500);
    await evaluate("Promise.reject(new Error('проверка промиса')); 'ok'");
    await sleep(500);
    const logged = await evaluate("readLogs().map(e => e.message)");
    check("ошибка скрипта в журнале", logged.indexOf("проверка журнала") >= 0, JSON.stringify(logged));
    check("отказ промиса в журнале", logged.indexOf("проверка промиса") >= 0, JSON.stringify(logged));
    await click('[data-act="tab"][data-arg="home"]');
    await sleep(200);
    await click('[data-act="go-settings"]');
    await sleep(300);
    check("счётчик журнала обновился", (await evaluate("document.body.textContent")).indexOf("Записей: 2") > 0);
    check("запись видна в списке", (await evaluate("document.body.textContent")).indexOf("проверка журнала") > 0);

    // скачивание журнала
    fs.rmSync(downloads, {recursive: true, force: true});
    fs.mkdirSync(downloads, {recursive: true});
    try { await send("Browser.setDownloadBehavior", {behavior: "allow", downloadPath: downloads, eventsEnabled: true}); }
    catch (e) { await send("Page.setDownloadBehavior", {behavior: "allow", downloadPath: downloads}); }
    await click('[data-act="download-logs"]');
    await sleep(1000);
    const files = fs.existsSync(downloads) ? fs.readdirSync(downloads).filter(f => f.endsWith(".json")) : [];
    check("журнал скачался", files.length === 1, JSON.stringify(files));
    if (files.length){
      let data = null;
      try { data = JSON.parse(fs.readFileSync(path.join(downloads, files[0]), "utf8")); } catch (e) {}
      check("в файле есть записи и браузер", !!data && data.count === 2 && data.entries.length === 2 && !!data.userAgent, data && JSON.stringify({count: data.count, ua: !!data.userAgent}));
      check("в записи есть стек", !!data && typeof data.entries[0].stack === "string" && data.entries[0].stack.length > 0);
    }

    // очистка
    await click('[data-act="clear-logs"]');
    await sleep(300);
    check("журнал очищен", await evaluate("readLogs().length") === 0 && (await evaluate("document.body.textContent")).indexOf("Записей: 0") > 0);
  } finally {
    try { fs.rmSync(downloads, {recursive: true, force: true}); } catch (e) {}
  }

  console.log(fails ? ("ПРОВАЛОВ: " + fails + " из " + total) : ("DONE, проверок " + total + ", провалов нет"));
  ws.close();
  process.exit(fails ? 1 : 0);
})().catch(e => { console.error("ERR", e.message); process.exit(2); });
