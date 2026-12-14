const fs = require("fs");
const path = require("path");
const url = process.env.URL;
const root = path.join(__dirname, "..");
const downloads = path.join(__dirname, "downloads");
const versionFile = path.join(root, "version.json");

// Проверка кнопки обновления и экспорта тренировок в настройках.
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

  const original = fs.readFileSync(versionFile, "utf8");
  const writeVersion = (v) => fs.writeFileSync(versionFile, JSON.stringify({
    version: v, date: "08.12.2026", notes: "Тестовая версия для проверки кнопки."
  }, null, 2) + "\n");
  const settingsButton = () => evaluate("(document.querySelector('[data-act=\"check-update\"], [data-act=\"apply-update\"]')||{}).textContent");

  try {
    await send("Runtime.enable");
    await send("Page.enable");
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
    await sleep(1400);

    // пара тренировок, чтобы экспорт было на что смотреть
    await evaluate(`(() => {
      db.sessions = [
        { id: 's1', date: '2026-11-30', start: '2026-11-30T10:00:00.000Z', end: '2026-11-30T11:05:00.000Z', durationMs: 3900000,
          note: 'верх тела', template: 'Верх тела', items: [
            { exId: db.exercises[0].id, name: db.exercises[0].name, group: db.exercises[0].group, custom: false,
              sets: [{w: '60', r: '8', done: true}, {w: '65', r: '6', done: true}],
              feedback: {failure: 'almost', soreness: 4, pain: 'no', note: 'плечо норм'}, done: true }
          ] },
        { id: 's2', date: '2026-12-02', start: '2026-12-02T17:30:00.000Z', end: '2026-12-02T18:20:00.000Z', durationMs: 3000000,
          note: 'низ', template: null, items: [
            { exId: db.exercises[1].id, name: db.exercises[1].name, group: db.exercises[1].group, custom: false,
              sets: [{w: '80', r: '5', done: true}, {w: '80', r: '5', done: true}, {w: '', r: '', done: false}],
              feedback: null, done: false }
          ] }
      ];
      saveDB(); render();
      return 'данные есть';
    })()`);
    await sleep(200);

    await evaluate(`document.querySelector('[data-act="go-settings"]').click(); 'ok'`);
    await sleep(300);

    check("секция обновления есть", await evaluate("!!document.querySelector('[data-act=\"check-update\"]')"));
    const appVer = await evaluate("APP_VERSION");
    const nextVer = appVer === "0.5" ? "0.6" : "0.5";
    check("версия в настройках", await evaluate("(document.querySelector('.upd-card .upd-version')||{}).textContent") === "Версия " + appVer, await evaluate("(document.querySelector('.upd-card .upd-version')||{}).textContent"));
    check("бейдж не проверялась", await evaluate("(document.querySelector('.upd-card .tag')||{}).textContent") === "не проверялась", await evaluate("(document.querySelector('.upd-card .tag')||{}).textContent"));
    check("кнопка проверки на месте", String(await settingsButton()).indexOf("Проверить обновления") === 0, await settingsButton());
    check("кнопка экспорта есть", await evaluate("!!document.querySelector('[data-act=\"export-workouts\"]')"));

    // сервер отдаёт ту же версию
    await evaluate(`document.querySelector('[data-act="check-update"]').click(); 'ok'`);
    await sleep(900);
    check("после проверки версия последняя", await evaluate("(document.querySelector('.upd-card .tag')||{}).textContent") === "последняя", await evaluate("(document.querySelector('.upd-card .tag')||{}).textContent"));
    check("кнопка предлагает проверить снова", String(await settingsButton()).indexOf("Проверить снова") === 0, await settingsButton());

    // сервер отдаёт новую версию
    writeVersion(nextVer);
    await evaluate(`document.querySelector('[data-act="check-update"]').click(); 'ok'`);
    await sleep(900);
    const badgeNew = await evaluate("(document.querySelector('.upd-card .tag')||{}).textContent");
    check("новая версия замечена", badgeNew === "есть " + nextVer, String(badgeNew));
    check("кнопка стала обновлением", String(await settingsButton()).indexOf("Обновить до " + nextVer) === 0, await settingsButton());
    check("кнопка обновления акцентная", await evaluate("!!document.querySelector('[data-act=\"apply-update\"].btn-primary')"));
    check("подпись с датой и заметкой", String(await evaluate("document.querySelector('.upd-card').textContent")).indexOf("Тестовая версия") > 0);

    // экспорт тренировок файлом
    fs.rmSync(downloads, {recursive: true, force: true});
    fs.mkdirSync(downloads, {recursive: true});
    let dl = "ok";
    try { await send("Browser.setDownloadBehavior", {behavior: "allow", downloadPath: downloads, eventsEnabled: true}); }
    catch (e){ dl = "page"; await send("Page.setDownloadBehavior", {behavior: "allow", downloadPath: downloads}); }
    check("режим загрузки включён", true, dl);
    await evaluate(`document.querySelector('[data-act="export-workouts"]').click(); 'ok'`);
    await sleep(1200);
    const files = fs.existsSync(downloads) ? fs.readdirSync(downloads).filter(f => f.endsWith(".json")) : [];
    check("файл экспорта скачался", files.length === 1, JSON.stringify(files));

    if (files.length){
      let data = null;
      try { data = JSON.parse(fs.readFileSync(path.join(downloads, files[0]), "utf8")); } catch (e) {}
      check("имя файла про тренировки", /^podhod-workouts-\d{4}-\d{2}-\d{2}\.json$/.test(files[0]), files[0]);
      check("это валидный JSON", !!data);
      if (data){
        check("schema и units на месте", data.schema === 1 && data.units.weight === "kg", JSON.stringify(data.units));
        check("обе тренировки в экспорте", data.count === 2 && data.sessions.length === 2, String(data.count));
        check("сортировка по дате", data.sessions[0].date < data.sessions[1].date, data.sessions.map(s => s.date).join(" "));
        const s = data.sessions[0];
        check("поля тренировки", s.id === "s1" && typeof s.durationMs === "number" && typeof s.tonnageKg === "number", JSON.stringify({id:s.id,d:s.durationMs,t:s.tonnageKg}));
        check("тоннаж первой тренировки", s.tonnageKg === 870, String(s.tonnageKg));
        check("подходы и повторы посчитаны", s.sets === 2 && s.reps === 14, JSON.stringify({sets:s.sets,reps:s.reps}));
        const it = s.items[0];
        check("упражнение с идентификатором", !!it.exerciseId && it.name && it.group, JSON.stringify({id:it.exerciseId,name:it.name}));
        check("вес числом", it.sets[0].weightKg === 60 && it.sets[0].reps === 8 && it.sets[0].done === true, JSON.stringify(it.sets[0]));
        check("оценка в экспорте", it.feedback && it.feedback.soreness === 4 && it.feedback.toFailure === "almost" && it.feedback.pain === false, JSON.stringify(it.feedback));
        check("вторая тренировка без оценки", data.sessions[1].items[0].feedback === null);
        check("пустой подход остался с нулями", data.sessions[1].items[0].sets[2].weightKg === 0 && data.sessions[1].items[0].sets[2].done === false, JSON.stringify(data.sessions[1].items[0].sets[2]));
      }
    }

    // нажатие "обновить" перезагружает страницу с меткой версии
    await evaluate(`document.querySelector('[data-act="apply-update"]').click(); 'ok'`);
    await sleep(1600);
    const afterReload = await evaluate("({search: location.search, hasSettings: !!document.querySelector('[data-act=\"go-settings\"]'), title: document.title})");
    check("страница перезагрузилась с меткой версии", afterReload.search === "?v=" + nextVer, String(afterReload.search));
    check("после перезагрузки приложение работает", afterReload.hasSettings === true, JSON.stringify(afterReload));
  } finally {
    fs.writeFileSync(versionFile, original);
    try { fs.rmSync(downloads, {recursive: true, force: true}); } catch (e) {}
  }

  console.log(fails ? ("ПРОВАЛОВ: " + fails + " из " + total) : ("DONE, проверок " + total + ", провалов нет"));
  ws.close();
  process.exit(fails ? 1 : 0);
})().catch(e => { console.error("ERR", e.message); process.exit(2); });
