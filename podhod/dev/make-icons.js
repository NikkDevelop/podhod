const fs = require("fs");
const path = require("path");

const outDir = path.join(__dirname, "..", "icons");
const sizes = [192, 512];

(async () => {
  const res = await fetch("http://127.0.0.1:9222/json/new?about:blank", { method: "PUT" });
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
  const evaluate = async (expr) => {
    const out = await send("Runtime.evaluate", { expression: expr, returnByValue: true, awaitPromise: true });
    if (out.exceptionDetails) throw new Error(out.exceptionDetails.text);
    return out.result.value;
  };

  fs.mkdirSync(outDir, { recursive: true });

  for (const size of sizes){
    const dataUrl = await evaluate(`(() => {
      const size = ${size};
      const c = document.createElement("canvas");
      c.width = size; c.height = size;
      const x = c.getContext("2d");

      x.fillStyle = "#0B0B0D";
      x.fillRect(0, 0, size, size);

      const s = size / 24;
      x.strokeStyle = "rgba(255,255,255,0.10)";
      x.lineWidth = Math.max(1, s * 0.12);
      x.strokeRect(s * 1.2, s * 1.2, size - s * 2.4, size - s * 2.4);

      x.fillStyle = "#FF4D2E";
      x.fillRect(s * 4.0, s * 11.2, s * 16, s * 1.6);

      const plate = (px, w, h) => x.fillRect(s * px, s * (12 - h / 2), s * w, s * h);
      plate(4.0, 1.5, 7.2);
      plate(18.5, 1.5, 7.2);
      plate(6.6, 1.1, 5.2);
      plate(16.3, 1.1, 5.2);
      plate(8.6, 0.8, 3.2);
      plate(14.6, 0.8, 3.2);

      x.fillStyle = "#F3F4F6";
      x.font = "600 " + (s * 2.6) + "px sans-serif";
      x.textAlign = "center";
      x.textBaseline = "middle";
      x.fillText("П", size / 2, s * 17.6);

      return c.toDataURL("image/png");
    })()`);

    const buf = Buffer.from(String(dataUrl).split(",")[1], "base64");
    fs.writeFileSync(path.join(outDir, "icon-" + size + ".png"), buf);
    console.log("icon-" + size + ".png", buf.length, "байт");
  }

  ws.close();
  process.exit(0);
})().catch((e) => { console.error("ERR", e.message); process.exit(1); });
