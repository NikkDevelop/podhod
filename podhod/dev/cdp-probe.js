const url = process.env.URL;
(async () => {
  const res = await fetch("http://127.0.0.1:9222/json/new?" + encodeURIComponent(url), { method: "PUT" });
  const t = await res.json();
  const ws = new WebSocket(t.webSocketDebuggerUrl);
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j; });
  let id = 0; const pending = new Map();
  ws.onmessage = (ev) => { const m = JSON.parse(ev.data); if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); m.error ? p.j(new Error(JSON.stringify(m.error))) : p.r(m.result); } };
  const send = (method, params = {}) => { const i = ++id; ws.send(JSON.stringify({ id: i, method, params })); return new Promise((r, j) => pending.set(i, { r, j })); };
  await send("Runtime.enable");
  await new Promise(r => setTimeout(r, 800));
  const out = await send("Runtime.evaluate", { expression: process.env.EXPR, returnByValue: true, awaitPromise: true });
  console.log(JSON.stringify(out.result.value, null, 2));
  process.exit(0);
})().catch(e => { console.error(e); process.exit(1); });
