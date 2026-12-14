const http = require("http");
const https = require("https");
const crypto = require("crypto");
const fs = require("fs");
const os = require("os");
const path = require("path");

const root = __dirname;
const port = Number(process.env.PORT || 8765);
const types = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".png": "image/png",
  ".jpg": "image/jpeg",
  ".svg": "image/svg+xml",
  ".json": "application/json; charset=utf-8",
  ".apk": "application/vnd.android.package-archive"
};

/* ---------- .env ---------- */

function loadEnv(){
  const file = path.join(root, ".env");
  if (!fs.existsSync(file)) return;
  let raw = "";
  try { raw = fs.readFileSync(file, "utf8"); } catch (e) { return; }
  for (const line of raw.split(/\r?\n/)){
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith("#")) continue;
    const eq = trimmed.indexOf("=");
    if (eq < 0) continue;
    const key = trimmed.slice(0, eq).trim();
    let value = trimmed.slice(eq + 1).trim();
    if ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith("'") && value.endsWith("'"))) {
      value = value.slice(1, -1);
    }
    if (!(key in process.env)) process.env[key] = value;
  }
}
loadEnv();

function readCoachToken(){
  if (process.env.COACH_TOKEN) return process.env.COACH_TOKEN;
  const file = path.join(root, ".coach-token");
  try {
    const saved = fs.readFileSync(file, "utf8").trim();
    if (saved) return saved;
  } catch (e){}
  const token = crypto.randomBytes(18).toString("hex");
  try { fs.writeFileSync(file, token, {mode: 0o600}); } catch (e){}
  return token;
}

const COACH_TOKEN = readCoachToken();

/* ---------- токены устройств ---------- */

const DEVICE_FILE = process.env.DEVICE_TOKENS_FILE || path.join(root, ".device-tokens.json");

function loadDevices(){
  try {
    const parsed = JSON.parse(fs.readFileSync(DEVICE_FILE, "utf8"));
    if (Array.isArray(parsed.devices)) return parsed.devices;
  } catch (e){}
  return [];
}

let devices = loadDevices();
let devicesMtime = 0;

function saveDevices(){
  const temp = DEVICE_FILE + ".tmp";
  try {
    fs.writeFileSync(temp, JSON.stringify({devices}, null, 2), {mode: 0o600});
    fs.renameSync(temp, DEVICE_FILE);
    try { devicesMtime = fs.statSync(DEVICE_FILE).mtimeMs; } catch (e) {}
  } catch (e){
    console.error("не удалось сохранить .device-tokens.json: " + (e && e.message || e));
  }
}

/** Отзыв токена через CLI должен работать сразу, без перезапуска службы. */
function reloadDevicesIfChanged(){
  try {
    const stat = fs.statSync(DEVICE_FILE);
    if (stat.mtimeMs === devicesMtime) return;
    devices = loadDevices();
    devicesMtime = stat.mtimeMs;
  } catch (e){
    if (devicesMtime !== 0){
      devices = [];
      devicesMtime = 0;
    }
  }
}

function hashToken(token){
  return crypto.createHash("sha256").update(String(token)).digest();
}

function activeDevice(given){
  const actual = hashToken(given);
  for (const device of devices){
    if (device.revokedAt) continue;
    const stored = Buffer.from(String(device.hash || ""), "hex");
    if (stored.length !== actual.length) continue;
    if (crypto.timingSafeEqual(stored, actual)) return device;
  }
  return null;
}

function legacyTokenOk(given){
  if (!COACH_TOKEN || !given) return false;
  const a = Buffer.from(given);
  const b = Buffer.from(COACH_TOKEN);
  return a.length === b.length && crypto.timingSafeEqual(a, b);
}

/**
 * Кто пришёл: устройство из реестра или старый общий токен.
 * Возвращает {id, legacy} либо null. Отзыв работает только для устройств.
 */
function authenticate(req){
  reloadDevicesIfChanged();
  const header = String(req.headers.authorization || "");
  const given = header.replace(/^Bearer\s+/i, "").trim();
  if (!given) return null;
  const device = activeDevice(given);
  if (device){
    const now = Date.now();
    if (!device.lastUsedAt || now - device.lastUsedAt > 5 * 60 * 1000){
      device.lastUsedAt = now;
      saveDevices();
    }
    return {id: String(device.id || "device"), legacy: false};
  }
  if (legacyTokenOk(given)) return {id: "legacy", legacy: true};
  return null;
}
const RATE_LIMIT = { windowMs: 5 * 60 * 1000, max: 12 };
const rateHits = new Map();
const CRASH_LIMIT = { windowMs: 60 * 60 * 1000, max: 60 };
const crashHits = new Map();

const AI = {
  key: process.env.MISTRAL_API_KEY || "",
  base: (process.env.MISTRAL_BASE || "https://api.mistral.ai/v1").replace(/\/+$/, ""),
  model: process.env.MISTRAL_MODEL || "deepseek-v4-1-flash-1017",
  reasoning: process.env.MISTRAL_REASONING || "high",
  timeoutMs: Number(process.env.MISTRAL_TIMEOUT_MS || 60000)
};

const SYSTEM_PROMPT = [
  "Ты тренер по силовым тренировкам. Тебе дают сводку цифр из дневника тренировок за период.",
  "Пиши по-русски, обращайся на «ты», спокойно и по делу, без восторженных вступлений.",
  "Опирайся только на присланные числа. Не выдумывай упражнения, веса, даты и факты, которых нет в сводке.",
  "Если в сводке есть блок body, учитывай рост, возраст, пол, текущий вес, цель и изменение веса. Сопоставляй темп изменения веса с силовыми показателями, но не ставь диагнозов и не назначай диет.",
  "Не ставь медицинских диагнозов. Если в сводке есть боль или дискомфорт, скажи об этом и посоветуй врача.",
  "Структура ответа: четыре блока с заголовками «Итог», «Что работает», «Что подтянуть», «Следующая тренировка».",
  "В каждом блоке один или два абзаца связного текста. В последнем блоке дай конкретную тренировку: упражнения, подходы, повторы, рабочие веса от уже имеющихся.",
  "Не используй таблицы и markdown-заголовки со звёздочками. Пиши обычным текстом, заголовок блока отдельной строкой с двоеточием.",
  "Объём: 220-380 слов. Без воды и общих фраз вроде «продолжай в том же духе»."
].join("\n");

/* ---------- helpers ---------- */

function json(res, code, data){
  const body = JSON.stringify(data);
  res.writeHead(code, {
    "Content-Type": "application/json; charset=utf-8",
    "Content-Length": Buffer.byteLength(body),
    "Cache-Control": "no-store"
  });
  res.end(body);
}

function readJson(req, limit){
  return new Promise((resolve) => {
    let size = 0;
    const chunks = [];
    req.on("data", (chunk) => {
      size += chunk.length;
      if (size > limit){ resolve(null); req.destroy(); return; }
      chunks.push(chunk);
    });
    req.on("end", () => {
      try { resolve(JSON.parse(Buffer.concat(chunks).toString("utf8"))); }
      catch (e) { resolve(null); }
    });
    req.on("error", () => resolve(null));
  });
}

async function callMistral(payload){
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), AI.timeoutMs);
  try {
    const res = await fetch(AI.base + "/chat/completions", {
      method: "POST",
      headers: {
        "Authorization": "Bearer " + AI.key,
        "Content-Type": "application/json"
      },
      body: JSON.stringify(payload),
      signal: controller.signal
    });
    const text = await res.text();
    let data = null;
    try { data = JSON.parse(text); } catch (e) {}
    return { ok: res.ok, status: res.status, data, text };
  } finally {
    clearTimeout(timer);
  }
}

function extractText(data){
  const choice = data && data.choices && data.choices[0];
  if (!choice) return "";
  const message = choice.message || {};
  if (typeof message.content === "string") return message.content;
  if (Array.isArray(message.content)){
    return message.content.map(part => (typeof part === "string" ? part : (part.text || ""))).join("");
  }
  return "";
}

/* ---------- API ---------- */

function clientIp(req){
  return String(req.socket.remoteAddress || "unknown");
}

function rateLimited(ip){
  const now = Date.now();
  const list = (rateHits.get(ip) || []).filter((t) => now - t < RATE_LIMIT.windowMs);
  if (list.length >= RATE_LIMIT.max){
    rateHits.set(ip, list);
    return Math.ceil((RATE_LIMIT.windowMs - (now - list[0])) / 1000);
  }
  list.push(now);
  rateHits.set(ip, list);
  if (rateHits.size > 200){
    for (const [key, times] of rateHits){
      if (!times.some((t) => now - t < RATE_LIMIT.windowMs)) rateHits.delete(key);
    }
  }
  return 0;
}

function crashLimited(ip){
  const now = Date.now();
  const list = (crashHits.get(ip) || []).filter((t) => now - t < CRASH_LIMIT.windowMs);
  if (list.length >= CRASH_LIMIT.max){
    crashHits.set(ip, list);
    return Math.ceil((CRASH_LIMIT.windowMs - (now - list[0])) / 1000);
  }
  list.push(now);
  crashHits.set(ip, list);
  if (crashHits.size > 500){
    for (const [key, times] of crashHits){
      if (!times.some((t) => now - t < CRASH_LIMIT.windowMs)) crashHits.delete(key);
    }
  }
  return 0;
}

function sameOrigin(req){
  const origin = req.headers.origin;
  if (!origin) return true;
  try {
    const parsed = new URL(origin);
    return parsed.host === req.headers.host;
  } catch (e){
    return false;
  }
}

async function handleCoach(req, res){
  if (!sameOrigin(req)){
    return json(res, 403, {error: "forbidden", message: "Запрос с чужого сайта запрещён"});
  }
  const auth = authenticate(req);
  if (!auth){
    return json(res, 401, {error: "unauthorized", message: "Нужен токен устройства из настроек"});
  }
  const wait = rateLimited(auth.id + "|" + clientIp(req));
  if (wait){
    res.setHeader("Retry-After", String(wait));
    return json(res, 429, {error: "rate_limited", message: "Слишком много запросов, подожди " + wait + " с"});
  }
  const body = await readJson(req, 200000);
  if (!body || typeof body.summary !== "object" || !body.summary){
    return json(res, 400, {error: "bad_request", message: "Нужна сводка в поле summary"});
  }
  if (!AI.key){
    return json(res, 503, {error: "no_key", message: "MISTRAL_API_KEY не задан, работает локальный разбор"});
  }

  const period = String(body.period || "week").slice(0, 20);
  const payload = {
    model: AI.model,
    temperature: 0.3,
    max_tokens: 1400,
    messages: [
      {role: "system", content: SYSTEM_PROMPT},
      {role: "user", content: "Период: " + period + "\nСводка:\n" + JSON.stringify(body.summary, null, 2)}
    ]
  };
  if (AI.reasoning) payload.reasoning_effort = AI.reasoning;

  let result = await callMistral(payload);
  if (!result.ok && (result.status === 400 || result.status === 422) && payload.reasoning_effort){
    delete payload.reasoning_effort;
    result = await callMistral(payload);
  }

  if (!result.ok){
    const detail = (result.data && (result.data.message || (result.data.error && result.data.error.message))) || result.text.slice(0, 300);
    return json(res, 502, {error: "api_error", status: result.status, message: detail || "Ошибка API"});
  }

  const text = extractText(result.data).trim();
  if (!text) return json(res, 502, {error: "empty", message: "Модель вернула пустой ответ"});
  return json(res, 200, {text, model: AI.model, usage: (result.data && result.data.usage) || null});
}

/* ---------- версия для обновления с сервера ---------- */

function readVersion(){
  const file = path.join(root, "version.json");
  try {
    const data = JSON.parse(fs.readFileSync(file, "utf8"));
    return {
      version: String(data.version || ""),
      date: String(data.date || ""),
      notes: String(data.notes || "")
    };
  } catch (e){
    return {version: "", date: "", notes: ""};
  }
}

function readAndroidVersion(){
  const file = path.join(root, "android-version.json");
  try {
    const data = JSON.parse(fs.readFileSync(file, "utf8"));
    return {
      versionCode: Number(data.versionCode || 0),
      versionName: String(data.versionName || ""),
      apk: String(data.apk || "/android/podhod.apk"),
      sha256: String(data.sha256 || ""),
      size: Number(data.size || 0),
      date: String(data.date || ""),
      notes: String(data.notes || ""),
      minSdk: Number(data.minSdk || 26),
      // Подпись манифеста: клиент проверяет её офлайн-ключом, без неё обновление не примется.
      signature: String(data.signature || "")
    };
  } catch (e){
    return null;
  }
}

function handleAndroidVersion(req, res){
  const info = readAndroidVersion();
  if (!info || !info.versionCode || !info.sha256){
    return json(res, 503, {error: "no_android_version", message: "android-version.json не найден или сломан"});
  }
  return json(res, 200, info);
}

async function handleCrash(req, res){
  if (!sameOrigin(req)){
    return json(res, 403, {error: "forbidden", message: "Запрос с чужого сайта запрещён"});
  }
  const auth = authenticate(req);
  if (!auth){
    return json(res, 401, {error: "unauthorized", message: "Нужен токен"});
  }
  const wait = crashLimited(auth.id + "|" + clientIp(req));
  if (wait){
    res.setHeader("Retry-After", String(wait));
    return json(res, 429, {error: "rate_limited", message: "Слишком много журналов, подожди " + wait + " с"});
  }
  const body = await readJson(req, 64 * 1024);
  if (!body || typeof body !== "object"){
    return json(res, 400, {error: "bad_request", message: "Нужен JSON"});
  }
  const dir = path.join(root, "crashes");
  try { fs.mkdirSync(dir, {recursive: true}); } catch (e){}
  const day = new Date().toISOString().slice(0, 10);
  const file = path.join(dir, "crashes-" + day + ".jsonl");
  const record = {
    at: new Date().toISOString(),
    ip: clientIp(req),
    app: String(body.app || "").slice(0, 40),
    version: String(body.version || "").slice(0, 40),
    android: String(body.android || "").slice(0, 60),
    device: String(body.device || "").slice(0, 80),
    where: String(body.where || "").slice(0, 80),
    message: String(body.message || "").slice(0, 1000),
    stack: String(body.stack || "").slice(0, 8000),
    extra: String(body.extra || "").slice(0, 800)
  };
  try {
    fs.appendFileSync(file, JSON.stringify(record) + "\n", {mode: 0o600});
  } catch (e){
    return json(res, 500, {error: "write_failed", message: String(e.message || e)});
  }
  return json(res, 200, {ok: true});
}

function handleVersion(req, res){
  const info = readVersion();
  const url = new URL(req.url, "http://localhost");
  const client = (url.searchParams.get("client") || "").trim();
  if (!info.version){
    return json(res, 503, {error: "no_version", message: "version.json не найден или сломан"});
  }
  return json(res, 200, {
    version: info.version,
    date: info.date,
    notes: info.notes,
    client: client || null,
    upToDate: client ? client === info.version : null
  });
}

/* ---------- static ---------- */

function notFound(res){
  res.writeHead(404, {"Content-Type": "text/plain; charset=utf-8"});
  res.end("not found");
}

function serveStatic(req, res){
  let urlPath;
  try {
    urlPath = decodeURIComponent((req.url || "/").split("?")[0]);
  } catch (e){
    // Битая percent-кодировка не должна ронять процесс.
    res.writeHead(400, {"Content-Type": "text/plain; charset=utf-8"});
    res.end("bad request");
    return;
  }
  // На Windows обратный слэш становится разделителем уже после проверки сегментов,
  // поэтому такие URL не обслуживаем вовсе.
  if (urlPath.includes("\\") || urlPath.includes("\0")) return notFound(res);
  const parts = urlPath.split("/").filter(Boolean);
  if (parts.some(p => p.startsWith(".") ) || parts[0] === "crashes" || parts[0] === "vps" || parts[0] === "tls"){
    return notFound(res);
  }
  const file = path.resolve(root, "." + (parts.length ? urlPath : "/index.html"));
  if (file !== root && !file.startsWith(root + path.sep)) return notFound(res);
  let stat;
  try {
    stat = fs.statSync(file);
  } catch (e){
    return notFound(res);
  }
  if (!stat.isFile()) return notFound(res);
  const headers = {
    "Content-Type": types[path.extname(file)] || "text/plain; charset=utf-8",
    "Content-Length": String(stat.size),
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
    "Referrer-Policy": "no-referrer",
    "X-Frame-Options": "SAMEORIGIN"
  };
  const localhost = /^(127\.0\.0\.1|localhost)(:\d+)?$/.test(String(req.headers.host || ""));
  // Страницам приложения ставим CSP, тестовым утилитам в dev он мешает
  if (!parts[0] || parts[0] !== "dev"){
    headers["Content-Security-Policy"] = [
      "default-src 'self'",
      "script-src 'self'" + (localhost ? " 'unsafe-eval'" : ""),
      "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com",
      "font-src https://fonts.gstatic.com",
      "img-src 'self' data:",
      "connect-src 'self'",
      "manifest-src 'self'",
      "worker-src 'self'",
      "base-uri 'self'",
      "form-action 'self'"
    ].join("; ");
  }
  res.writeHead(200, headers);
  const stream = fs.createReadStream(file);
  stream.on("error", () => {
    try { res.destroy(); } catch (e){}
  });
  stream.pipe(res);
}

function requestHandler(req, res){
  if (useTls) res.setHeader("Strict-Transport-Security", "max-age=15552000");
  if (req.url === "/api/health" && req.method === "GET"){
    return json(res, 200, {ai: !!AI.key, model: AI.model, reasoning: AI.reasoning || null, tokenRequired: true, devices: devices.filter((d) => !d.revokedAt).length});
  }
  if (req.url.split("?")[0] === "/api/version" && req.method === "GET"){
    return handleVersion(req, res);
  }
  if (req.url.split("?")[0] === "/api/android/version" && req.method === "GET"){
    return handleAndroidVersion(req, res);
  }
  if (req.url.split("?")[0] === "/api/crash" && req.method === "POST"){
    return handleCrash(req, res).catch((e) => json(res, 500, {error: "server_error", message: String(e && e.message || e)}));
  }
  if (req.url === "/api/coach" && req.method === "POST"){
    return handleCoach(req, res).catch((e) => json(res, 500, {error: "server_error", message: String(e && e.message || e)}));
  }
  serveStatic(req, res);
}

const tlsKey = process.env.HTTPS_KEY || "";
const tlsCert = process.env.HTTPS_CERT || "";
const useTls = tlsKey && tlsCert && fs.existsSync(tlsKey) && fs.existsSync(tlsCert);

const server = useTls
  ? https.createServer({key: fs.readFileSync(tlsKey), cert: fs.readFileSync(tlsCert)}, requestHandler)
  : http.createServer(requestHandler);

// Последняя линия обороны: неожиданная ошибка не должна оставлять телефон без обновлений.
process.on("uncaughtException", (error) => {
  try { console.error("необработанная ошибка: " + (error && error.stack || error)); } catch (e){}
});
process.on("unhandledRejection", (error) => {
  try { console.error("необработанный отказ: " + (error && error.stack || error)); } catch (e){}
});

server.listen(port, "0.0.0.0", () => {
  const nets = os.networkInterfaces();
  const lan = [];
  for (const name of Object.keys(nets)) {
    for (const net of nets[name] || []) {
      if (net.family === "IPv4" && !net.internal) lan.push(net.address);
    }
  }
  const scheme = useTls ? "https" : "http";
  console.log("на компьютере:  " + scheme + "://127.0.0.1:" + port);
  for (const ip of lan) console.log("на телефоне:    " + scheme + "://" + ip + ":" + port);
  console.log("тренер: " + (AI.key ? "ИИ " + AI.model + " (reasoning: " + (AI.reasoning || "нет") + ")" : "локальный разбор, ключ не задан"));
  const activeDevices = devices.filter((d) => !d.revokedAt).length;
  console.log("токен тренера:  " + (activeDevices ? "устройств " + activeDevices : "запасной общий токен"));
  console.log("версия: " + (readVersion().version || "version.json не найден"));
  if (!useTls) console.log("https: выключен, для него нужны HTTPS_KEY и HTTPS_CERT в .env");
});
