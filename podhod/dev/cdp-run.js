const url = process.env.TEST_URL;

async function getWs() {
  const res = await fetch("http://127.0.0.1:9222/json/new?" + encodeURIComponent(url), { method: "PUT" });
  const t = await res.json();
  return t.webSocketDebuggerUrl;
}

class CDP {
  constructor(ws) { this.ws = ws; this.id = 0; this.pending = new Map(); this.logs = []; }
  static async connect(wsUrl) {
    const ws = new WebSocket(wsUrl);
    await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej; });
    const c = new CDP(ws);
    ws.onmessage = (ev) => {
      const msg = JSON.parse(ev.data);
      if (msg.id && c.pending.has(msg.id)) {
        const { res, rej } = c.pending.get(msg.id);
        c.pending.delete(msg.id);
        msg.error ? rej(new Error(JSON.stringify(msg.error))) : res(msg.result);
      } else if (msg.method === "Runtime.consoleAPICalled") {
        c.logs.push("console." + msg.params.type + ": " + msg.params.args.map(a => a.value ?? a.description ?? "").join(" "));
      } else if (msg.method === "Runtime.exceptionThrown") {
        c.logs.push("EXCEPTION: " + (msg.params.exceptionDetails.exception?.description || msg.params.exceptionDetails.text));
      }
    };
    return c;
  }
  send(method, params = {}) {
    const id = ++this.id;
    this.ws.send(JSON.stringify({ id, method, params }));
    return new Promise((res, rej) => this.pending.set(id, { res, rej }));
  }
}

(async () => {
  const wsUrl = await getWs();
  const c = await CDP.connect(wsUrl);
  await c.send("Runtime.enable");
  await c.send("Page.enable");
  await new Promise(r => setTimeout(r, 6000));
  const r = await c.send("Runtime.evaluate", {
    expression: "document.getElementById('out') ? document.getElementById('out').textContent : 'NO OUT: ' + document.body.innerText.slice(0,300)",
    returnByValue: true,
  });
  console.log("=== RESULT ===\n" + r.result.value);
  if (c.logs.length) console.log("=== LOGS ===\n" + c.logs.join("\n"));
  process.exit(0);
})().catch(e => { console.error("SCRIPT ERROR", e); process.exit(1); });
