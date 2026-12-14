const url = process.env.URL;

// Проверка шторки опросника: клики и перетаскивание внутри неё не должны её закрывать.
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

  const mouse = (type, x, y, extra = {}) => send("Input.dispatchMouseEvent", Object.assign({ type, x, y, button: "left", clickCount: 1 }, extra));

  const dragSlider = async (from, to) => {
    const box = await evaluate(`(() => { const r = document.getElementById('fb-soreness').getBoundingClientRect();
      return {x: r.x, y: r.y, w: r.width, h: r.height}; })()`);
    const y = box.y + box.h / 2;
    const x1 = box.x + box.w * from;
    const x2 = box.x + box.w * to;
    await mouse("mousePressed", x1, y);
    await movie(x1, x2, y);
    await mouse("mouseReleased", x2, y);
  };
  const movie = async (x1, x2, y) => {
    const steps = 6;
    for (let i = 1; i <= steps; i++){
      const x = x1 + (x2 - x1) * (i / steps);
      await mouse("mouseMoved", x, y, { buttons: 1 });
      await sleep(20);
    }
  };

  await send("Runtime.enable");
  await send("Page.enable");
  await sleep(700);

      await evaluate(`(async () => {
    await wipeStorage();
    try { localStorage.clear(); } catch (e){}
    location.reload();
    return "reloaded";
  })()`);
  await sleep(1400);

  // тренировка и упражнение
  await evaluate(`(() => {
    document.querySelector('[data-act="start-empty"]').click();
    document.querySelector('[data-act="open-add"]').click();
    const inp = document.getElementById('ex-search');
    inp.value = 'жим';
    inp.dispatchEvent(new Event('input', {bubbles: true}));
    document.querySelector("#ex-list .result-row").click();
    const it = activeSession().items[0];
    it.sets[0].w = '80'; it.sets[0].r = '8'; it.sets[0].done = true;
    saveDB(); render();
    return 'записал';
  })()`);
  await sleep(300);

  // открываем опросник кнопкой "Упражнение готово"
  await evaluate(`document.querySelector('[data-act="open-feedback"]').click(); 'ok'`);
  await sleep(400);
  check("опросник открылся", await evaluate("!!document.getElementById('fb-soreness')"));
  check("подпись значения видна", await evaluate("(document.getElementById('fb-soreness-val')||{}).textContent") === "3 / 5", await evaluate("(document.getElementById('fb-soreness-val')||{}).textContent"));

  // перетаскивание ползунка мышью
  await dragSlider(0.05, 0.98);
  await sleep(300);
  const afterDrag = await evaluate(`({
    open: !!document.getElementById('fb-soreness'),
    sheet: ui.sheet ? ui.sheet.type : null,
    label: (document.getElementById('fb-soreness-val')||{}).textContent,
    value: (document.getElementById('fb-soreness')||{}).value
  })`);
  check("после движения ползунка опросник на месте", afterDrag.open === true, JSON.stringify(afterDrag));
  check("шторка всё ещё опросник", afterDrag.sheet === "feedback", String(afterDrag.sheet));
  check("значение ползунка доехало до 5", String(afterDrag.value) === "5", String(afterDrag.value));
  check("подпись обновилась на 5 / 5", afterDrag.label === "5 / 5", String(afterDrag.label));

  // клик по полю заметки и по тексту внутри шторки
  await evaluate(`(() => { const n = document.getElementById('fb-note'); n.focus(); n.click(); return 'ok'; })()`);
  await sleep(200);
  check("клик по заметке не закрывает опросник", await evaluate("!!document.getElementById('fb-soreness')"));

  await evaluate(`(() => { const h = document.querySelector('#sheet-root .t-title'); h.click(); return 'ok'; })()`);
  await sleep(200);
  check("клик по заголовку не закрывает опросник", await evaluate("!!document.getElementById('fb-soreness')"));

  // кнопки внутри шторки работают
  await evaluate(`(() => { const b = [...document.querySelectorAll('#fb-failure .seg-btn')].find(x => x.textContent === 'До отказа'); b.click(); return 'ok'; })()`);
  await sleep(200);
  const segState = await evaluate(`({
    open: !!document.getElementById('fb-soreness'),
    active: (document.querySelector('#fb-failure .is-active')||{}).textContent
  })`);
  check("кнопка внутри шторки работает", segState.active === "До отказа", String(segState.active));
  check("после кнопки опросник на месте", segState.open === true);

  // сохранение и проверка данных
  await evaluate(`document.querySelector('[data-act="save-feedback"]').click(); 'ok'`);
  await sleep(400);
  const saved = await evaluate(`(() => {
    const it = activeSession().items[0];
    return {open: !!document.getElementById('sheet-root'), done: it.done, fb: it.feedback};
  })()`);
  check("сохранение закрыло шторку", saved.open === false);
  check("упражнение отмечено готовым", saved.done === true);
  check("чувствительность сохранилась как 5", saved.fb && Number(saved.fb.soreness) === 5, JSON.stringify(saved.fb));
  check("до отказа сохранилось", saved.fb && saved.fb.failure === "yes", JSON.stringify(saved.fb));

  // клик по подложке закрывает шторку
  await evaluate(`document.querySelector('[data-act="open-feedback"]').click(); 'ok'`);
  await sleep(300);
  const vp = await evaluate("({w: innerWidth, h: innerHeight})");
  await mouse("mousePressed", Math.round(vp.w / 2), 40);
  await mouse("mouseReleased", Math.round(vp.w / 2), 40);
  await sleep(300);
  check("клик по подложке закрывает шторку", await evaluate("!document.getElementById('sheet-root')"));

  // кнопка "Изменить оценку" показывает сохранённое значение
  await evaluate(`document.querySelector('[data-act="open-feedback"]').click(); 'ok'`);
  await sleep(300);
  check("в шторке видно сохранённое значение", await evaluate("(document.getElementById('fb-soreness')||{}).value") === "5", await evaluate("(document.getElementById('fb-soreness')||{}).value"));
  await evaluate(`document.querySelector('[data-act="close-sheet"]').click(); 'ok'`);

  console.log(fails ? ("ПРОВАЛОВ: " + fails + " из " + total) : ("DONE, проверок " + total + ", провалов нет"));
  ws.close();
  process.exit(fails ? 1 : 0);
})().catch(e => { console.error("ERR", e.message); process.exit(2); });
