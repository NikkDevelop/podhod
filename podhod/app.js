"use strict";

/* ============ Константы и данные ============ */

const DB_KEY = "podhod.v1";
const APP_VERSION = "0.5";

const GROUPS = ["Грудь","Спина","Ноги","Плечи","Руки","Пресс","Кардио"];
const GROUP_DOT = {"Грудь":"dot-chest","Спина":"dot-back","Ноги":"dot-legs","Плечи":"dot-shoulders","Руки":"dot-arms","Пресс":"dot-core","Кардио":"dot-cardio"};

const SEED_EXERCISES = [
  ["Жим штанги лёжа","Грудь","жим лежа bench press"],
  ["Жим гантелей лёжа","Грудь",""],
  ["Жим в наклоне 30°","Грудь","жим головой вверх"],
  ["Жим штанги в наклоне","Грудь",""],
  ["Разводка гантелей лёжа","Грудь","разведения"],
  ["Кроссовер на блоке","Грудь","бабочка"],
  ["Отжимания на брусьях","Грудь","брусья"],
  ["Отжимания от пола","Грудь",""],
  ["Жим в тренажёре Хаммер","Грудь","хаммер"],
  ["Пуловер с гантелью","Грудь","пуловер"],
  ["Подтягивания","Спина","турник"],
  ["Тяга штанги в наклоне","Спина","тяга в наклоне"],
  ["Тяга гантели одной рукой","Спина",""],
  ["Тяга верхнего блока","Спина","вертикальная тяга"],
  ["Тяга горизонтального блока","Спина",""],
  ["Становая тяга","Спина","deadlift"],
  ["Румынская тяга","Ноги","румынка"],
  ["Тяга Т-грифа","Спина","т-гриф"],
  ["Шраги со штангой","Спина","трапеции"],
  ["Гиперэкстензия","Спина",""],
  ["Австралийские подтягивания","Спина",""],
  ["Приседания со штангой","Ноги","присед squat"],
  ["Фронтальные приседания","Ноги","фронт присед"],
  ["Жим ногами","Ноги","платформа"],
  ["Гакк-приседания","Ноги","гакк"],
  ["Болгарский выпад","Ноги","болгарский сплит"],
  ["Выпады с гантелями","Ноги",""],
  ["Сгибание ног лёжа","Ноги","бицепс бедра"],
  ["Разгибание ног в тренажёре","Ноги","квадрицепс"],
  ["Подъём на носки стоя","Ноги","икры"],
  ["Ягодичный мост","Ноги",""],
  ["Хип-траст","Ноги","hip thrust"],
  ["Зашагивания на платформу","Ноги",""],
  ["Приседания в Смите","Ноги","смит"],
  ["Жим штанги стоя","Плечи","армейский жим"],
  ["Жим гантелей сидя","Плечи",""],
  ["Махи гантелями в стороны","Плечи","средняя дельта"],
  ["Махи в наклоне на заднюю дельту","Плечи","задняя дельта"],
  ["Тяга к подбородку","Плечи","протяжка"],
  ["Жим Арнольда","Плечи",""],
  ["Face pull","Плечи","тяга к лицу"],
  ["Подъём штанги на бицепс","Руки","бицепс"],
  ["Подъём гантелей на бицепс","Руки","бицепс"],
  ["Молотки","Руки","хаммеры"],
  ["Подъём на скамье Скотта","Руки","скотт"],
  ["Концентрированный подъём","Руки",""],
  ["Французский жим","Руки","трицепс"],
  ["Разгибание на блоке","Руки","трицепс блок"],
  ["Отжимания узким хватом","Руки","трицепс отжимания"],
  ["Разгибание гантели из-за головы","Руки",""],
  ["Сгибание в блоке","Руки","бицепс блок"],
  ["Скручивания","Пресс","качать пресс"],
  ["Подъём ног в висе","Пресс",""],
  ["Планка","Пресс",""],
  ["Боковая планка","Пресс",""],
  ["Ролик для пресса","Пресс",""],
  ["Кабельные скручивания","Пресс",""],
  ["Велосипед","Пресс",""],
  ["Беговая дорожка","Кардио","бег"],
  ["Велотренажёр","Кардио","велосипед"],
  ["Эллипс","Кардио","эллиптический"],
  ["Гребной тренажёр","Кардио","гребля"],
  ["Скакалка","Кардио",""],
  ["Ходьба в горку","Кардио","дорожка ходьба"]
];

const ICONS = {
  gear: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.09a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51h.09a1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.09a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"/></svg>',
  clock: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="13" r="8"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="10" y1="2" x2="14" y2="2"/></svg>',
  chevron: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="9 18 15 12 9 6"/></svg>',
  close: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round"><line x1="6" y1="6" x2="18" y2="18"/><line x1="18" y1="6" x2="6" y2="18"/></svg>',
  check: '<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><polyline points="5 13 10 18 19 7"/></svg>',
  search: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><line x1="16.5" y1="16.5" x2="21" y2="21"/></svg>',
  home: '<svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor" stroke="none"><rect x="3" y="4" width="18" height="17" rx="2"/><rect x="7" y="9" width="4" height="4" rx="1" fill="#121215"/></svg>',
  homeIdle: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linejoin="round"><rect x="3" y="4" width="18" height="17" rx="2"/><rect x="7" y="9" width="4" height="4" rx="1"/></svg>',
  history: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9"/><polyline points="12 7 12 12 15 14"/></svg>',
  exercises: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><line x1="4" y1="12" x2="20" y2="12"/><rect x="6" y="7" width="3" height="10" rx="1"/><rect x="15" y="7" width="3" height="10" rx="1"/></svg>',
  body: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M3 12h3l2.5-5 3.5 10 2.5-5h6"/></svg>',
  progress: '<svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><polyline points="4 17 10 11 14 15 20 7"/><polyline points="15 7 20 7 20 12"/></svg>',
  play: '<svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" stroke="none"><path d="M8 5.5v13l11-6.5z"/></svg>',
  pause: '<svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" stroke="none"><rect x="7" y="5" width="3.5" height="14" rx="1"/><rect x="13.5" y="5" width="3.5" height="14" rx="1"/></svg>'
};

function brandMark(size){
  return '<svg class="brand-mark" width="' + size + '" height="' + size + '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="square" aria-hidden="true">' +
    '<line x1="5" y1="4" x2="5" y2="20"/><line x1="19" y1="4" x2="19" y2="20"/><line x1="3" y1="7" x2="21" y2="7"/>' +
    '<line x1="9" y1="5" x2="9" y2="9"/><line x1="15" y1="5" x2="15" y2="9"/></svg>';
}
const groupDot = (g) => '<span class="dot ' + (GROUP_DOT[g] || "dot-chest") + '"></span>';

/* ============ Утилиты ============ */

const uid = () => Math.random().toString(36).slice(2, 10);
const $ = (sel) => document.querySelector(sel);
const esc = (s) => String(s == null ? "" : s).replace(/[&<>"']/g, (c) => ({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]));

const MONTHS_GEN = ["января","февраля","марта","апреля","мая","июня","июля","августа","сентября","октября","ноября","декабря"];
const DAY_SHORT = ["Пн","Вт","Ср","Чт","Пт","Сб","Вс"];

function localISO(d){
  return d.getFullYear() + "-" + String(d.getMonth()+1).padStart(2,"0") + "-" + String(d.getDate()).padStart(2,"0");
}
function todayISO(){ return localISO(new Date()); }
function humanDate(iso){
  const [y,m,d] = iso.split("-").map(Number);
  const dd = new Date(y, m-1, d);
  const wd = ["Вс","Пн","Вт","Ср","Чт","Пт","Сб"][dd.getDay()];
  return wd + ", " + String(d).padStart(2,"0") + "." + String(m).padStart(2,"0");
}
function humanDateLong(iso){
  const [y,m,d] = iso.split("-").map(Number);
  const dd = new Date(y, m-1, d);
  const wd = ["Вс","Пн","Вт","Ср","Чт","Пт","Сб"][dd.getDay()];
  return wd + ", " + d + " " + MONTHS_GEN[m-1];
}
function greeting(){
  const h = new Date().getHours();
  const base = h < 5 ? "Доброй ночи" : h < 12 ? "Доброе утро" : h < 18 ? "Добрый день" : "Добрый вечер";
  const name = ((db.settings && db.settings.name) || "").trim();
  return name ? base + ", " + name : base;
}
function startOfWeek(base){
  const d = new Date(base.getFullYear(), base.getMonth(), base.getDate());
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
  return d;
}
function nextPlanned(todayDow){
  for (let step = 1; step <= 7; step++){
    const dow = ((todayDow - 1 + step) % 7) + 1;
    const p = db.schedule.find(x => x.on && x.dow === dow);
    if (p) return Object.assign({}, p, {steps: step});
  }
  return null;
}
function weekStats(){
  const start = startOfWeek(new Date());
  const prevStart = new Date(start); prevStart.setDate(prevStart.getDate() - 7);
  const byDate = {};
  let total = 0, count = 0, prevTotal = 0;
  for (const s of db.sessions){
    if (!s.end) continue;
    const v = sessionVolume(s);
    const t = new Date(s.start).getTime();
    byDate[s.date] = (byDate[s.date] || 0) + v;
    if (t >= start.getTime()){ total += v; count++; }
    else if (t >= prevStart.getTime() && t < start.getTime()) prevTotal += v;
  }
  const days = [];
  for (let i = 0; i < 7; i++){
    const d = new Date(start); d.setDate(start.getDate() + i);
    const iso = localISO(d);
    days.push({iso, label: DAY_SHORT[i], volume: byDate[iso] || 0, today: iso === todayISO()});
  }
  return {days, total, count, prevTotal, start};
}
function monthRecords(limit){
  const since = Date.now() - 30*86400000;
  const map = new Map();
  for (const s of db.sessions){
    if (!s.end || new Date(s.start).getTime() < since) continue;
    for (const it of s.items){
      for (const x of it.sets){
        if (!num(x.w)) continue;
        const one = epley(num(x.w), num(x.r));
        const cur = map.get(it.exId);
        if (!cur || one > cur.one) map.set(it.exId, {name: it.name, w: num(x.w), r: num(x.r), one, date: s.date});
      }
    }
  }
  return [...map.values()].sort((a,b) => b.one - a.one).slice(0, limit || 3);
}
function monthLabel(iso){
  const months = ["январь","февраль","март","апрель","май","июнь","июль","август","сентябрь","октябрь","ноябрь","декабрь"];
  const [y, m] = iso.split("-").map(Number);
  return months[m-1] + " " + y;
}
function hhmm(ms){
  const s = Math.max(0, Math.floor(ms/1000));
  const h = Math.floor(s/3600), mm = Math.floor((s%3600)/60), ss = s%60;
  return h > 0 ? h + ":" + String(mm).padStart(2,"0") + ":" + String(ss).padStart(2,"0")
               : String(mm).padStart(2,"0") + ":" + String(ss).padStart(2,"0");
}
function mmss(sec){
  const total = Math.max(0, Math.round(sec));
  const m = Math.floor(total/60), s = total%60;
  return String(m).padStart(2,"0") + ":" + String(s).padStart(2,"0");
}
const num = (v) => { const n = parseFloat(String(v).replace(",", ".")); return isNaN(n) ? 0 : n; };
function volumeOf(item){ return item.sets.reduce((s,x) => s + num(x.w) * num(x.r), 0); }
function bestSet(item){
  return item.sets.reduce((best,x) => {
    if (!num(x.w)) return best;
    if (!best || num(x.w) > num(best.w)) return x;
    return best;
  }, null);
}
function epley(w, r){ return r > 0 ? w * (1 + r/30) : 0; }
function sessionVolume(s){ return s.items.reduce((sum,it) => sum + volumeOf(it), 0); }
function sessionSets(s){ return s.items.reduce((n,it) => n + it.sets.filter(x => x.done).length, 0); }
function sessionElapsed(s){
  if (!s) return 0;
  if (s.end && s.durationMs != null) return s.durationMs;
  const acc = s.timerAccum || 0;
  return acc + (s.timerSince ? Date.now() - s.timerSince : 0);
}
const timerRunning = (s) => !!(s && s.timerSince);
function pauseSessionTimer(s){
  if (!s || !s.timerSince) return;
  s.timerAccum = (s.timerAccum || 0) + (Date.now() - s.timerSince);
  s.timerSince = null;
}
function resumeSessionTimer(s){
  if (!s || s.timerSince) return;
  s.timerSince = Date.now();
}
function fmtNum(n){ return String(Math.round(n * 10) / 10).replace(".", ","); }
function spaceNum(n){ return String(Math.round(n)).replace(/\B(?=(\d{3})+(?!\d))/g, " "); }
function plural(n, one, few, many){
  const a = Math.abs(n) % 100, b = a % 10;
  if (a > 10 && a < 20) return many;
  if (b > 1 && b < 5) return few;
  if (b === 1) return one;
  return many;
}
const exWord = (n) => n + " " + plural(n, "упражнение", "упражнения", "упражнений");
const setWord = (n) => n + " " + plural(n, "подход", "подхода", "подходов");

/* ============ Хранилище ============ */

function freshId(){ return uid(); }

function seedDB(){
  const exercises = SEED_EXERCISES.map(([name, group, alt]) => ({id: freshId(), name, group, alt: alt || "", custom: false}));
  const byName = (prefix) => {
    const ex = exercises.find(e => e.name.startsWith(prefix));
    return ex ? ex.id : null;
  };
  const template = (name, list) => ({
    id: freshId(),
    name,
    items: list.filter(([prefix]) => byName(prefix)).map(([prefix, sets]) => ({exId: byName(prefix), sets}))
  });
  return {
    version: APP_VERSION,
    exercises,
    sessions: [],
    templates: [
      template("Верх тела", [["Жим штанги лёжа", 4], ["Тяга верхнего блока", 4], ["Махи гантелями в стороны", 3], ["Подъём штанги на бицепс", 3]]),
      template("Низ тела", [["Приседания со штангой", 5], ["Жим ногами", 3], ["Сгибание ног лёжа", 3], ["Подъём на носки стоя", 3]])
    ],
    schedule: [1,2,3,4,5,6,7].map((dow) => ({dow, on: false, from:"18:00", to:"19:30", title:""})),
    weights: [],
    activities: [],
    settings: {rest: 120, unit: "kg", name: "", heightCm: 182, age: 18, sex: "m"},
    coachRuns: {}
  };
}

function parseDB(raw){
  if (!raw) return seedDB();
  try {
    const data = JSON.parse(raw);
    if (!data || !Array.isArray(data.exercises)) return seedDB();
    data.sessions = data.sessions || [];
    data.templates = data.templates || [];
    data.schedule = data.schedule || [];
    data.settings = Object.assign({rest:120, unit:"kg", name:"", weightGoal:null, coachToken:"", heightCm:182, age:18, sex:"m"}, data.settings || {});
    data.coachRuns = data.coachRuns || {};
    data.weights = data.weights || [];
    data.activities = data.activities || [];
    data.seenOnboarding = !!data.seenOnboarding;
    // перенос старых записей на ручной таймер
    for (const s of data.sessions){
      if (s.timerAccum == null){
        s.timerAccum = s.end ? Math.max(0, new Date(s.end) - new Date(s.start)) : 0;
        s.timerSince = null;
      }
      if (s.end && s.durationMs == null) s.durationMs = s.timerAccum;
    }
    return data;
  } catch (e) {
    logError("storage-load", e);
    return seedDB();
  }
}

/* ============ Хранилище: IndexedDB, зеркало, снимки ============ */

const IDB_NAME = "podhod-db";
const IDB_VERSION = 1;
const SNAPSHOT_LIMIT = 5;

let db = null;
let storageError = null;
let idb = null;
let idbReady = false;
let saveTimer = null;

function openIDB(){
  return new Promise((resolve, reject) => {
    if (!("indexedDB" in window)) return reject(new Error("IndexedDB недоступен"));
    const req = indexedDB.open(IDB_NAME, IDB_VERSION);
    const timer = setTimeout(() => reject(new Error("база не открылась за 4 секунды")), 4000);
    req.onupgradeneeded = () => {
      const d = req.result;
      if (!d.objectStoreNames.contains("kv")) d.createObjectStore("kv");
      if (!d.objectStoreNames.contains("snapshots")) d.createObjectStore("snapshots");
    };
    req.onsuccess = () => { clearTimeout(timer); resolve(req.result); };
    req.onerror = () => { clearTimeout(timer); reject(req.error || new Error("база не открылась")); };
  });
}

function idbRequest(req){
  return new Promise((resolve, reject) => {
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

async function idbGet(store, key){
  if (!idb) return null;
  try {
    const tx = idb.transaction(store, "readonly");
    return await idbRequest(tx.objectStore(store).get(key));
  } catch (e){ logError("idb-get", e); return null; }
}

async function idbPut(store, value, key){
  if (!idb) return false;
  try {
    const tx = idb.transaction(store, "readwrite");
    tx.objectStore(store).put(value, key);
    await new Promise((resolve, reject) => {
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => reject(tx.error);
      tx.onabort = () => reject(tx.error || new Error("транзакция отменена"));
    });
    return true;
  } catch (e){ logError("idb-put", e); return false; }
}

async function idbKeys(store){
  if (!idb) return [];
  try {
    const tx = idb.transaction(store, "readonly");
    return await idbRequest(tx.objectStore(store).getAllKeys());
  } catch (e){ logError("idb-keys", e); return []; }
}

async function wipeStorage(){
  try {
    if (idb){
      const tx = idb.transaction(["kv", "snapshots"], "readwrite");
      tx.objectStore("kv").clear();
      tx.objectStore("snapshots").clear();
      await new Promise((resolve) => { tx.oncomplete = resolve; tx.onerror = resolve; tx.onabort = resolve; });
    }
  } catch (e){ logError("storage-wipe", e); }
  try { localStorage.removeItem(DB_KEY); } catch (e){}
  try { localStorage.removeItem(LOG_KEY); } catch (e){}
}

async function idbDelete(store, key){
  if (!idb) return false;
  try {
    const tx = idb.transaction(store, "readwrite");
    tx.objectStore(store).delete(key);
    await new Promise((resolve, reject) => {
      tx.oncomplete = () => resolve(true);
      tx.onerror = () => reject(tx.error);
    });
    return true;
  } catch (e){ logError("idb-delete", e); return false; }
}

function saveDB(){
  // localStorage остаётся быстрым зеркалом: переживает сбой и успевает записаться при сворачивании
  try {
    localStorage.setItem(DB_KEY, JSON.stringify(db));
    storageError = null;
  } catch (e){
    storageError = String((e && e.message) || e);
    logError("storage-save", e);
  }
  if (!idbReady) return;
  clearTimeout(saveTimer);
  saveTimer = setTimeout(flushDB, 200);
}

function flushDB(){
  clearTimeout(saveTimer);
  if (!idbReady || !db) return;
  idbPut("kv", JSON.stringify(db), "db");
}

async function initStorage(){
  try {
    idb = await openIDB();
    idbReady = true;
  } catch (e){
    logError("idb-open", e);
    idb = null;
    idbReady = false;
  }
  let legacy = null;
  try { legacy = localStorage.getItem(DB_KEY); } catch (e){ logError("storage-read", e); }
  const stored = idbReady ? await idbGet("kv", "db") : null;
  db = parseDB(stored || legacy);
  if (idbReady && !stored && legacy) await idbPut("kv", JSON.stringify(db), "db");
  if (idbReady) await maybeDailySnapshot();
}

async function maybeDailySnapshot(){
  const keys = await idbKeys("snapshots");
  const last = keys.length ? Math.max.apply(null, keys.map(Number)) : 0;
  if (Date.now() - last < 20 * 3600 * 1000) return;
  await makeSnapshot("авто");
}

async function makeSnapshot(label){
  if (!idbReady) return null;
  const time = Date.now();
  const ok = await idbPut("snapshots", {time: time, label: label || "вручную", json: JSON.stringify(db)}, time);
  if (!ok) return null;
  await trimSnapshots();
  return time;
}

async function trimSnapshots(){
  const keys = (await idbKeys("snapshots")).map(Number).sort((a, b) => b - a);
  for (const k of keys.slice(SNAPSHOT_LIMIT)) await idbDelete("snapshots", k);
}

async function listSnapshots(){
  if (!idbReady) return [];
  const keys = (await idbKeys("snapshots")).map(Number).sort((a, b) => b - a).slice(0, SNAPSHOT_LIMIT);
  const out = [];
  for (const k of keys){
    const item = await idbGet("snapshots", k);
    if (item) out.push({time: Number(k), label: item.label || "", size: (item.json || "").length});
  }
  return out;
}

async function restoreSnapshot(time){
  const item = await idbGet("snapshots", Number(time));
  if (!item || !item.json) return false;
  await makeSnapshot("перед откатом");
  db = parseDB(item.json);
  restoreActiveSession();
  saveDB();
  render();
  return true;
}

async function syncCoachToken(){
  try {
    const res = await fetch("api/token", {cache: "no-store"});
    if (!res.ok) return;
    const data = await res.json().catch(() => null);
    if (data && data.token && db.settings.coachToken !== data.token){
      db.settings.coachToken = data.token;
      saveDB();
      if (ui.tab === "settings") render({keepScroll:true});
    }
  } catch (e){}
}

function restoreActiveSession(){
  const last = db.sessions.filter(s => !s.end);
  ui.activeId = last.length ? last[last.length - 1].id : null;
}

/* ============ Отмена удаления ============ */

let snapshotsCache = [];
let snapshotsLoaded = false;
let snapshotsLoading = false;

let undoState = null;
let undoTimer = null;

function offerUndo(text, apply){
  undoState = {text: text, apply: apply};
  clearTimeout(undoTimer);
  undoTimer = setTimeout(() => { undoState = null; render({keepScroll:true}); }, 7000);
  render({keepScroll:true});
}

function runUndo(){
  const u = undoState;
  undoState = null;
  clearTimeout(undoTimer);
  if (u && typeof u.apply === "function") u.apply();
}

function undoBarHTML(){
  if (!undoState) return "";
  return '<div class="undo-bar"><span class="undo-text">' + esc(undoState.text) + '</span>' +
    '<button class="undo-btn" data-act="undo">Отменить</button></div>';
}



/* ============ Журнал ошибок ============ */

const LOG_KEY = "podhod.logs.v1";
const LOG_LIMIT = 80;

function readLogs(){
  try {
    const raw = localStorage.getItem(LOG_KEY);
    const list = raw ? JSON.parse(raw) : [];
    return Array.isArray(list) ? list : [];
  } catch (e){
    return [];
  }
}

function saveLogs(list){
  try { localStorage.setItem(LOG_KEY, JSON.stringify(list.slice(0, LOG_LIMIT))); }
  catch (e){}
}

function logError(where, error, extra){
  try {
    const message = error && error.message ? error.message : String(error);
    const entry = {
      time: new Date().toISOString(),
      where: String(where),
      message: message.slice(0, 500),
      stack: error && error.stack ? String(error.stack).slice(0, 1200) : "",
      extra: extra || null
    };
    const list = readLogs();
    list.unshift(entry);
    saveLogs(list);
  } catch (e){}
  return null;
}

function logSummary(){
  const list = readLogs();
  return {count: list.length, last: list[0] || null};
}

window.addEventListener("error", (ev) => {
  logError("js", ev.error || ev.message, {file: ev.filename || "", line: ev.lineno || 0});
});
window.addEventListener("unhandledrejection", (ev) => {
  logError("promise", ev.reason);
});

const ui = {
  tab: "home",
  activeId: null,
  sessionView: null,
  sheet: null,
  exQuery: "",
  sheetQuery: "",
  group: "",
  progressEx: null,
  coach: {period: "week", loading: false, error: null}
};

/* ============ Сессия и рекорды ============ */

const getSession = (id) => db.sessions.find(s => s.id === id) || null;
const activeSession = () => ui.activeId ? getSession(ui.activeId) : null;
const getExercise = (id) => db.exercises.find(e => e.id === id) || null;

function lastSetsFor(exId, exceptSessionId){
  for (let i = db.sessions.length - 1; i >= 0; i--){
    const s = db.sessions[i];
    if (s.id === exceptSessionId) continue;
    for (let j = s.items.length - 1; j >= 0; j--){
      if (s.items[j].exId === exId) return s.items[j].sets.filter(x => x.done || num(x.w) || num(x.r));
    }
  }
  return [];
}

function personalRecord(exId, exceptSessionId){
  let best = null;
  for (const s of db.sessions){
    if (s.id === exceptSessionId) continue;
    for (const it of s.items){
      if (it.exId !== exId) continue;
      for (const x of it.sets){
        if (!num(x.w)) continue;
        const e = {w: num(x.w), r: num(x.r), date: s.date, one: epley(num(x.w), num(x.r))};
        if (!best || e.one > best.one) best = e;
      }
    }
  }
  return best;
}

/* ============ Действия ============ */

function repeatSession(source){
  if (!source) return;
  const s = {
    id: freshId(), date: todayISO(), start: new Date().toISOString(), end: null,
    note: "", template: source.template || "", items: [],
    timerAccum: 0, timerSince: null, durationMs: null
  };
  for (const it of source.items){
    s.items.push({
      exId: it.exId, name: it.name, group: it.group, custom: !!it.custom,
      done: false, feedback: null,
      sets: (it.sets.length ? it.sets : [{w:"", r:"", done:false}]).map(x => ({w: x.w, r: x.r, done: false}))
    });
  }
  db.sessions.push(s);
  ui.activeId = s.id;
  ui.tab = "workout";
  saveDB(); render();
}

function startSession(templateId){
  const tmpl = templateId ? db.templates.find(t => t.id === templateId) : null;
  const s = {
    id: freshId(), date: todayISO(), start: new Date().toISOString(), end: null,
    note: "", template: tmpl ? tmpl.name : "", items: [],
    timerAccum: 0, timerSince: null, durationMs: null
  };
  if (tmpl) for (const t of tmpl.items) addItemTo(s, t.exId, t.sets || 3);
  db.sessions.push(s);
  ui.activeId = s.id;
  ui.tab = "workout";
  saveDB(); render();
}

function addItemTo(session, exId, setsCount){
  const ex = getExercise(exId);
  const prev = lastSetsFor(exId, session.id);
  const sets = [];
  for (let i = 0; i < (setsCount || 3); i++){
    const p = prev[i] || {};
    sets.push({w: p.w != null ? String(p.w) : "", r: p.r != null ? String(p.r) : "", done: false});
  }
  session.items.push({
    exId, name: ex ? ex.name : "Упражнение", group: ex ? ex.group : "Грудь",
    sets, feedback: null, done: false
  });
}

function addItemNow(exId){
  const s = activeSession();
  if (!s) return;
  addItemTo(s, exId, 3);
  saveDB();
  ui.sheet = null;
  render();
}

function createCustomExercise(name, group){
  const ex = {id: freshId(), name: name.trim(), group: group || "Грудь", alt: "", custom: true};
  db.exercises.push(ex);
  saveDB();
  return ex;
}

/* ============ Таймер отдыха ============ */

const timer = {endsAt: 0, remaining: 0, total: 0, active: false, running: false};

function startRest(seconds){
  const dur = seconds || db.settings.rest || 120;
  timer.total = dur * 1000;
  timer.remaining = timer.total;
  timer.endsAt = Date.now() + timer.remaining;
  timer.active = true;
  timer.running = true;
  renderTimerBar();
  render({keepScroll:true});
}

function pauseRest(){
  if (!timer.active || !timer.running) return;
  timer.remaining = Math.max(0, timer.endsAt - Date.now());
  timer.running = false;
  renderTimerBar();
  render({keepScroll:true});
}

function resumeRest(){
  if (!timer.active || timer.running) return;
  timer.endsAt = Date.now() + timer.remaining;
  timer.running = true;
  renderTimerBar();
  render({keepScroll:true});
}

function stopRest(){
  timer.active = false;
  timer.running = false;
  timer.remaining = 0;
  renderTimerBar();
  render({keepScroll:true});
}

function addRest(sec){
  if (!timer.active) return;
  timer.endsAt += sec * 1000;
  timer.remaining += sec * 1000;
  timer.total += sec * 1000;
  renderTimerBar();
}

function restLeftMs(){
  if (!timer.active) return (db.settings.rest || 120) * 1000;
  return timer.running ? Math.max(0, timer.endsAt - Date.now()) : timer.remaining;
}

function beep(){
  try {
    const Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return;
    const ctx = new Ctx();
    const o = ctx.createOscillator();
    const g = ctx.createGain();
    o.type = "sine"; o.frequency.value = 880;
    g.gain.value = 0.001;
    o.connect(g); g.connect(ctx.destination);
    const t = ctx.currentTime;
    g.gain.exponentialRampToValueAtTime(0.25, t + 0.02);
    g.gain.exponentialRampToValueAtTime(0.001, t + 0.6);
    o.start(t); o.stop(t + 0.62);
    setTimeout(() => ctx.close(), 900);
  } catch(e){}
}

function tick(){
  if (timer.active && timer.running){
    const left = (timer.endsAt - Date.now()) / 1000;
    if (left <= 0){
      timer.active = false;
      timer.running = false;
      timer.remaining = 0;
      beep();
      if (navigator.vibrate) navigator.vibrate([180, 90, 180]);
      renderTimerBar();
      render({keepScroll:true});
    } else {
      const el = document.getElementById("rest-left");
      if (el) el.textContent = mmss(left);
      const rv = document.getElementById("rest-value");
      if (rv) rv.textContent = mmss(left);
    }
  }
  const s = activeSession();
  if (s){
    const text = hhmm(sessionElapsed(s));
    const el = document.getElementById("elapsed");
    if (el) el.textContent = text;
    const st = document.getElementById("session-time");
    if (st) st.textContent = text;
  }
}

function renderTimerBar(){
  const box = $("#timerbar");
  if (!timer.active){ box.innerHTML = ""; return; }
  const left = restLeftMs() / 1000;
  box.innerHTML = '<div class="floating-rest">' +
    '<span class="rest-time">' + ICONS.clock + '<span id="rest-left">' + mmss(left) + '</span></span>' +
    '<span class="rest-actions">' +
      '<button class="rest-btn" data-act="timer-add" data-arg="15">+15с</button>' +
      '<button class="rest-btn" data-act="rest-toggle" aria-label="' + (timer.running ? "Пауза" : "Продолжить") + '">' + (timer.running ? ICONS.pause : ICONS.play) + '</button>' +
      '<button class="rest-btn-text" data-act="timer-stop">Стоп</button>' +
    '</span></div>';
}

/* ============ Каркас ============ */

function render(opts){
  const keep = opts && opts.keepScroll ? window.scrollY : 0;
  $("#app").innerHTML = headerHTML() + '<main class="screen-body">' + mainHTML() + '</main>' + undoBarHTML() + navHTML();
  if (keep) window.scrollTo(0, keep);
  renderSheet();
  renderTimerBar();
}

function headerHTML(){
  const s = activeSession();
  let right = "";
  if (s && ui.tab !== "workout"){
    right += '<span class="header-timer" id="elapsed">' + hhmm(sessionElapsed(s)) + '</span>';
  }
  right += '<button class="btn-icon" data-act="go-settings" aria-label="Настройки">' + ICONS.gear + '</button>';
  return '<header class="app-header">' +
    '<div class="app-header-left">' + brandMark(32) +
      '<div><div class="app-name">Подход</div><div class="app-tagline">дневник силовых тренировок</div></div>' +
    '</div>' +
    '<div class="header-right">' + right + '</div>' +
  '</header>';
}

function navHTML(){
  const items = [["home","Сегодня"],["history","История"],["exercises","Упражнения"],["progress","Прогресс"],["body","Тело"]];
  return '<nav class="tab-bar" aria-label="Навигация">' + items.map(([id,label]) =>
    '<button class="tab-item' + (ui.tab === id ? ' is-active' : '') + '" data-act="tab" data-arg="' + id + '">' +
      (id === "home" ? (ui.tab === "home" ? ICONS.home : ICONS.homeIdle) : ICONS[id]) +
      '<span>' + label + '</span></button>').join("") + '</nav>';
}

function mainHTML(){
  if (ui.tab === "home") return homeHTML();
  if (ui.tab === "workout") return workoutHTML();
  if (ui.tab === "history") return ui.sessionView ? sessionDetailHTML(getSession(ui.sessionView)) : historyHTML();
  if (ui.tab === "exercises") return exercisesHTML();
  if (ui.tab === "progress") return progressHTML();
  if (ui.tab === "body") return bodyHTML();
  if (ui.tab === "settings") return settingsHTML();
  return homeHTML();
}

function footHTML(){
  return '<div class="app-foot">NikkDevelop · прототип ' + APP_VERSION + '</div>';
}

/* ============ Экран: Сегодня ============ */

function homeHTML(){
  const s = activeSession();
  const today = todayISO();
  const todayDow = ((new Date().getDay() + 6) % 7) + 1;
  const plan = db.schedule.find(x => x.on && x.dow === todayDow);
  const next = nextPlanned(todayDow);
  const lastFinished = db.sessions.filter(x => x.end).slice(-1)[0];
  const week = weekStats();

  let html = '<div class="greet"><div class="t-label">' + humanDateLong(today) + '</div>' +
    '<h1 class="t-title greet-title">' + greeting() + '</h1></div>';

  if (!db.seenOnboarding && !db.sessions.length && !(db.weights || []).length){
    html += '<section class="section" style="margin-top:0"><div class="card">' +
      '<h2 class="t-label">С чего начать</h2>' +
      '<div class="hero-title">Три шага</div>' +
      '<ol class="onb-list">' +
        '<li>Задай отдых и дни тренировок в настройках, если хочешь план на сегодня.</li>' +
        '<li>Начни тренировку и добавь упражнения из справочника, вес и повторы подставятся сами.</li>' +
        '<li>На вкладке «Тело» запиши вес и шаги, чтобы видеть динамику.</li>' +
      '</ol>' +
      '<div class="last-workout-actions"><button class="btn-primary" data-act="start-empty">Начать тренировку</button>' +
      '<button class="btn-ghost" data-act="go-settings">Настройки</button></div>' +
      '<button class="btn-text" style="margin-top:8px" data-act="dismiss-onboarding">Понятно, скрыть</button>' +
      '</div></section>';
  }

  const planName = plan && plan.title ? plan.title.trim().toLowerCase() : "";
  const planTmpl = planName ? db.templates.find(t => t.name.trim().toLowerCase() === planName) : null;
  const quickList = db.templates.filter(t => t !== planTmpl);
  const quickTemplates = quickList.length
    ? '<div class="quick-row">' + quickList.map(t =>
        '<button class="btn-quiet" data-act="start-template" data-arg="' + t.id + '">' + esc(t.name) + '</button>').join("") + '</div>'
    : '';

  if (s){
    const running = timerRunning(s);
    html += '<section class="section" style="margin-top:0"><div class="card">' +
      '<div class="last-workout-top"><h2 class="t-label">Идёт тренировка</h2>' +
        '<span class="row" style="gap:8px;align-items:center">' +
          '<span class="t-hero-num" id="elapsed">' + hhmm(sessionElapsed(s)) + '</span>' +
          '<button class="timer-btn' + (running ? ' is-on' : '') + '" data-act="session-timer" aria-label="' +
            (running ? "Пауза тренировки" : "Запустить таймер тренировки") + '">' + (running ? ICONS.pause : ICONS.play) + '</button>' +
        '</span></div>' +
      '<div class="last-workout-sub">' + exWord(s.items.length) + ' · ' + setWord(sessionSets(s)) + ' · ' + fmtNum(sessionVolume(s)) + ' кг' +
        (running ? '' : ' · на паузе') + '</div>' +
      '<div class="last-workout-actions">' +
        '<button class="btn-primary" style="max-width:170px" data-act="tab" data-arg="workout">Продолжить</button>' +
        '<button class="btn-ghost" data-act="finish-workout">Закончить</button>' +
      '</div></div></section>';
  } else if (plan){
    html += '<section class="section" style="margin-top:0"><div class="card">' +
      '<h2 class="t-label">План на сегодня</h2>' +
      '<div class="hero-title">' + (plan.title ? esc(plan.title) : "Тренировка") + '</div>' +
      '<div class="plan-time">' + plan.from + ' - ' + plan.to + '</div>' +
      (planTmpl ? '<div class="last-workout-sub">' + exWord(planTmpl.items.length) + '</div>' : '') +
      '<div class="last-workout-actions">' +
        (planTmpl
          ? '<button class="btn-primary" data-act="start-template" data-arg="' + planTmpl.id + '">Начать</button>'
          : '<button class="btn-primary" data-act="start-empty">Начать</button>') +
      '</div>' +
      quickTemplates +
      '<button class="btn-text" style="margin-top:8px" data-act="go-settings">Изменить расписание</button>' +
      '</div></section>';
  } else {
    html += '<section class="section" style="margin-top:0"><div class="card">' +
      '<h2 class="t-label">Сегодня</h2>' +
      '<div class="hero-title">Отдых</div>' +
      (next
        ? '<div class="plan-time">Следующая: ' + DAY_SHORT[next.dow-1] + ', ' + next.from + ' - ' + next.to +
          (next.title ? ' · ' + esc(next.title) : '') + '</div>'
        : '<div class="last-workout-sub">Расписание не задано, но это не повод пропускать</div>') +
      '<div class="last-workout-actions"><button class="btn-primary" data-act="start-empty">Начать всё равно</button></div>' +
      quickTemplates +
      (next ? '' : '<button class="btn-text" style="margin-top:8px" data-act="go-settings">Настроить расписание</button>') +
      '</div></section>';
  }

  const maxVol = Math.max(1, ...week.days.map(d => d.volume));
  const delta = week.prevTotal > 0 ? Math.round((week.total - week.prevTotal) / week.prevTotal * 100) : null;
  html += '<section class="section"><div class="section-head"><h2 class="t-label">Неделя</h2>' +
    '<span class="t-mono dim" style="font-size:0.75rem">' + spaceNum(week.total) + ' кг</span></div>' +
    '<div class="card"><div class="week-strip">' + week.days.map(d => {
      const h = d.volume ? Math.round(22 + 50 * (d.volume / maxVol)) : 6;
      return '<div class="week-day' + (d.today ? ' is-today' : '') + '">' +
        '<span class="week-bar' + (d.volume ? ' has' : '') + '" style="height:' + h + 'px"></span>' +
        '<span class="week-lbl">' + d.label + '</span></div>';
    }).join("") + '</div>' +
    '<div class="week-foot"><span class="t-label">' + week.count + ' ' + plural(week.count, "тренировка", "тренировки", "тренировок") + '</span>' +
    (delta != null
      ? '<span class="week-delta' + (delta >= 0 ? ' is-up' : '') + '">' + (delta >= 0 ? '+' : '-') + Math.abs(delta) + '% к прошлой</span>'
      : '<span class="week-delta">' + (week.count ? "первая неделя" : "можно начать сегодня") + '</span>') +
    '</div></div></section>';

  if (lastFinished){
    html += '<section class="section"><div class="card">' +
      '<div class="last-workout-top"><h2 class="t-label">Прошлая тренировка</h2>' +
      '<span class="t-hero-num">' + spaceNum(sessionVolume(lastFinished)) + ' кг</span></div>' +
      '<div class="last-workout-sub">' + humanDate(lastFinished.date) + ' · ' + exWord(lastFinished.items.length) + ' · ' + setWord(sessionSets(lastFinished)) + '</div>' +
      '<div class="last-workout-actions">' +
        '<button class="btn-quiet" data-act="repeat-session" data-arg="' + lastFinished.id + '">Повторить</button>' +
        '<button class="btn-ghost" data-act="open-session" data-arg="' + lastFinished.id + '">Смотреть</button></div>' +
      '</div></section>';
  }

  const records = monthRecords(3);
  if (records.length){
    html += '<section class="section"><div class="section-head"><h2 class="t-label">Рекорды за месяц</h2>' +
      '<span class="t-mono dim" style="font-size:0.75rem">1ПМ</span></div><div>' +
      records.map(r => '<div class="record-row"><div class="ex-row-main">' +
        '<div class="result-name">' + esc(r.name) + '</div>' +
        '<div class="ex-meta"><span class="t-mono">' + fmtNum(r.w) + ' кг × ' + fmtNum(r.r) + '</span></div></div>' +
        '<span class="record-val">' + Math.round(r.one) + '<span class="record-unit">кг</span></span></div>').join("") +
      '</div></section>';
  }

  return html + footHTML();
}

/* ============ Экран: тренировка ============ */

function workoutHTML(){
  const s = activeSession();
  if (!s) return '<div class="empty">Нет активной тренировки<br><br><button class="btn-primary" style="max-width:220px;margin:0 auto" data-act="start-empty">Начать</button></div>';

  let html = '<div class="workout-top"><div>' +
    '<div class="workout-date">' + humanDate(s.date) + '</div>' +
    (s.template ? '<div class="workout-sub">' + esc(s.template) + '</div>' : '') +
    '</div><button class="btn-ghost" data-act="finish-workout">Закончить</button></div>';

  const running = timerRunning(s);
  html += '<div class="timer-card">' +
    '<div class="timer-cell"><span class="t-label">Тренировка</span>' +
      '<div class="timer-line">' +
        '<span class="timer-value' + (running ? '' : ' is-idle') + '" id="session-time">' + hhmm(sessionElapsed(s)) + '</span>' +
        '<button class="timer-btn' + (running ? ' is-on' : '') + '" data-act="session-timer" aria-label="' + (running ? "Пауза тренировки" : "Запустить таймер тренировки") + '">' +
          (running ? ICONS.pause : ICONS.play) + '</button>' +
      '</div></div>' +
    '<div class="timer-sep"></div>' +
    '<div class="timer-cell"><span class="t-label">Отдых</span>' +
      '<div class="timer-line">' +
        '<span class="timer-value' + (timer.active ? (timer.running ? '' : ' is-idle') : ' is-idle') + '" id="rest-value">' + mmss(restLeftMs() / 1000) + '</span>' +
        '<button class="timer-btn' + (timer.running ? ' is-on' : '') + '" data-act="rest-toggle" aria-label="' + (timer.active ? (timer.running ? "Пауза отдыха" : "Продолжить отдых") : "Запустить отдых") + '">' +
          (timer.running ? ICONS.pause : ICONS.play) + '</button>' +
      '</div></div>' +
  '</div>';

  if (!s.items.length){
    html += '<div class="empty">Добавь первое упражнение</div>';
  } else {
    s.items.forEach((it, i) => { html += itemCardHTML(it, i, s.id); });
  }

  html += '<button class="btn-primary" data-act="open-add">+ Упражнение</button>';
  html += '<section class="section"><div class="card"><div class="field-group">' +
    '<label class="field-label" for="session-note">Заметка к тренировке</label>' +
    '<textarea class="text-input" id="session-note" data-inp="session-note" placeholder="Самочувствие, зал, настрой" style="margin-top:8px">' + esc(s.note || "") + '</textarea>' +
    '</div></div></section>';
  return html + footHTML();
}

function itemCardHTML(it, i, sessionId){
  const vol = volumeOf(it);
  const pr = personalRecord(it.exId, sessionId);
  const bestNow = bestSet(it);
  const isPR = !!(pr && bestNow && (num(bestNow.w) > pr.w || (num(bestNow.w) === pr.w && num(bestNow.r) >= pr.r)));
  const fb = it.feedback;

  let html = '<div class="ex-card"><div class="ex-head"><div>' +
    '<div class="ex-title">' + esc(it.name) + '</div>' +
    '<div class="ex-group">' + groupDot(it.group) + '<span>' + esc(it.group) + '</span></div>' +
    ((it.done || fb || isPR) ? '<div class="tags">' +
      (isPR ? '<span class="tag is-accent">рекорд</span>' : '') +
      (it.done ? '<span class="tag">готово</span>' : '') +
      (fb ? '<span class="tag">' + (fb.failure === "yes" ? "до отказа" : fb.failure === "almost" ? "почти" : "с запасом") + '</span>' : '') +
      (fb ? '<span class="tag">' + fb.soreness + '/5</span>' : '') +
      (fb && fb.pain === "yes" ? '<span class="tag is-accent">дискомфорт</span>' : '') +
    '</div>' : '') +
    '</div>' +
    '<button class="btn-icon" data-act="remove-item" data-arg="' + i + '" aria-label="Убрать упражнение">' + ICONS.close + '</button>' +
    '</div>';

  if (it.sets.length){
    html += '<div class="set-table-head"><span class="t-label">№</span><span class="t-label">ВЕС</span><span class="t-label">ПОВТ.</span><span></span></div>';
    it.sets.forEach((x, si) => {
      html += '<div class="set-row">' +
        '<span class="set-num">' + (si+1) + '</span>' +
        '<input class="set-input" type="text" inputmode="decimal" value="' + esc(x.w) + '" placeholder="-" aria-label="Вес, подход ' + (si+1) + '" data-inp="set-w" data-i="' + i + '" data-s="' + si + '">' +
        '<input class="set-input" type="text" inputmode="numeric" value="' + esc(x.r) + '" placeholder="-" aria-label="Повторения, подход ' + (si+1) + '" data-inp="set-r" data-i="' + i + '" data-s="' + si + '">' +
        '<button class="set-check' + (x.done ? ' is-done' : '') + '" data-act="set-toggle" data-i="' + i + '" data-s="' + si + '" aria-label="Подход ' + (si+1) + (x.done ? ' выполнен' : ' отметить') + '" aria-pressed="' + (x.done ? 'true' : 'false') + '">' + ICONS.check + '</button>' +
      '</div>';
    });
  }

  html += '<div class="ex-actions">' +
    '<button class="btn-quiet" data-act="add-set" data-arg="' + i + '">+ подход</button>' +
    (it.sets.length > 1 ? '<button class="btn-quiet" data-act="remove-set" data-arg="' + i + '">− подход</button>' : '') +
    '</div>' +
    '<div class="ex-footer">' +
      '<button class="btn-primary" data-act="open-feedback" data-arg="' + i + '">' + (it.done ? 'Изменить оценку' : 'Упражнение готово') + '</button>' +
      (vol ? '<span class="tonnage-badge">' + spaceNum(vol) + ' кг</span>' : '') +
    '</div></div>';
  return html;
}

/* ============ История ============ */

function historyHTML(){
  const list = db.sessions.filter(s => s.end).slice().reverse();
  if (!list.length) return '<div class="empty">Пока ни одной завершённой тренировки</div>';

  const groups = [];
  for (const s of list){
    const label = monthLabel(s.date);
    let g = groups[groups.length - 1];
    if (!g || g.label !== label){ g = {label, items: []}; groups.push(g); }
    g.items.push(s);
  }

  let html = '<div class="history-header"><h1 class="t-title">Тренировки</h1>' +
    '<span class="t-mono dim" style="font-size:0.8125rem">' + list.length + ' шт.</span></div>';

  for (const g of groups){
    html += '<div class="month-block"><span class="t-label month-label">' + g.label + '</span>';
    for (const s of g.items){
      const dur = s.durationMs != null ? s.durationMs : (new Date(s.end) - new Date(s.start));
      html += '<button class="history-row" data-act="open-session" data-arg="' + s.id + '">' +
        '<span><span class="history-title">' + humanDate(s.date) + (s.template ? ' · ' + esc(s.template) : '') + '</span>' +
        '<span class="history-sub" style="display:block">' + exWord(s.items.length) + ' · ' + setWord(sessionSets(s)) + ' · ' + hhmm(dur) + '</span></span>' +
        '<span class="history-kg">' + spaceNum(sessionVolume(s)) + '<span class="history-unit">кг</span></span></button>';
    }
    html += '</div>';
  }
  return html + footHTML();
}

function sessionDetailHTML(s){
  if (!s) return '<div class="empty">Тренировка не найдена</div>';
  const dur = s.end ? (s.durationMs != null ? s.durationMs : new Date(s.end) - new Date(s.start)) : sessionElapsed(s);
  let html = '<div class="back-row"><button class="btn-text" data-act="close-session">← к истории</button></div>' +
    '<div class="history-header"><div>' +
    '<div class="t-title">' + humanDate(s.date) + '</div>' +
    '<div class="history-sub">' + hhmm(dur) + (s.template ? ' · ' + esc(s.template) : '') + '</div></div>' +
    '<div class="history-kg">' + spaceNum(sessionVolume(s)) + '<span class="history-unit">кг</span></div></div>';

  if (s.end) html += '<div class="inline-actions" style="margin-top:0;margin-bottom:12px">' +
    '<button class="btn-quiet" data-act="repeat-session" data-arg="' + s.id + '">Повторить тренировку</button></div>';

  if (s.note) html += '<div class="card" style="margin-bottom:12px"><p class="about-text" style="margin:0">' + esc(s.note) + '</p></div>';

  s.items.forEach((it) => {
    html += '<div class="ex-card"><div class="ex-head"><div>' +
      '<div class="ex-title">' + esc(it.name) + '</div>' +
      '<div class="ex-group">' + groupDot(it.group) + '<span>' + esc(it.group) + '</span></div></div>' +
      '<span class="tonnage-badge" style="height:32px;font-size:0.75rem">' + spaceNum(volumeOf(it)) + ' кг</span>' +
      '</div>' +
      '<div class="detail-sets">' + it.sets.map((x, i) =>
        (i+1) + ') ' + (num(x.w) ? fmtNum(x.w) + ' кг × ' : '') + (num(x.r) ? num(x.r) : '-') + (x.done ? ' ✓' : '')
      ).join('<br>') + '</div>';
    if (it.feedback){
      const f = it.feedback;
      html += '<div class="tags">' +
        '<span class="tag' + (f.failure === "yes" ? ' is-accent' : '') + '">' + (f.failure === "yes" ? "до отказа" : f.failure === "almost" ? "почти до отказа" : "с запасом") + '</span>' +
        '<span class="tag">чувствительность ' + f.soreness + '/5</span>' +
        '<span class="tag' + (f.pain === "yes" ? ' is-accent' : '') + '">' + (f.pain === "yes" ? 'был дискомфорт' : 'без боли') + '</span>' +
        (f.note ? '<span class="tag">' + esc(f.note) + '</span>' : '') +
      '</div>';
    }
    html += '</div>';
  });
  return html + footHTML();
}

/* ============ Экран: упражнения ============ */

function exercisesHTML(){
  const q = ui.exQuery.toLowerCase().trim();
  const list = db.exercises
    .filter(e => (!ui.group || e.group === ui.group))
    .filter(e => !q || (e.name + " " + e.alt).toLowerCase().includes(q));

  let html = '<div class="search-wrap"><span class="search-icon">' + ICONS.search + '</span>' +
    '<input class="search-input" id="ex-page-search" placeholder="Поиск упражнения" value="' + esc(ui.exQuery) + '"></div>';

  html += '<div class="chip-row">' + ["", ...GROUPS].map(g =>
    '<button class="btn-quiet' + (ui.group === g ? " is-active" : "") + '" data-act="filter-group" data-arg="' + g + '">' +
    (g ? g : "Все") + '</button>').join("") + '</div>';

  html += '<div style="margin-top:16px">';
  if (!list.length){
    html += '<div class="empty">Ничего не найдено</div>';
  } else {
    list.forEach(e => {
      const pr = personalRecord(e.id);
      html += '<div class="result-row ex-row"><div class="ex-row-main">' +
        '<div class="result-name">' + esc(e.name) + '</div>' +
        '<div class="ex-meta">' + groupDot(e.group) + '<span>' + esc(e.group) + (e.custom ? ' · своё' : '') + '</span></div>' +
        (pr ? '<div class="ex-meta"><span class="t-mono">лучший ' + fmtNum(pr.w) + ' кг × ' + fmtNum(pr.r) + '</span></div>' : '') +
        '</div>' +
        (e.custom ? '<button class="btn-icon" data-act="del-exercise" data-arg="' + e.id + '" aria-label="Удалить">' + ICONS.close + '</button>' : '') +
        '</div>';
    });
  }
  html += '</div>';

  html += '<div class="section"><button class="btn-ghost" data-act="new-exercise" style="width:100%">+ Своё упражнение</button></div>';
  return html + footHTML();
}

/* ============ Экран: прогресс ============ */

function progressHTML(){
  const used = [];
  const seen = new Set();
  for (const s of db.sessions) for (const it of s.items){
    if (seen.has(it.exId)) continue;
    seen.add(it.exId); used.push({id: it.exId, name: it.name});
  }
  if (!used.length) return '<div class="empty">Пока нет данных для графиков<br>Проведи первую тренировку</div>';

  if (!ui.progressEx || !seen.has(ui.progressEx)) ui.progressEx = used[0].id;

  const points = [];
  for (const s of db.sessions){
    for (const it of s.items){
      if (it.exId !== ui.progressEx) continue;
      const b = bestSet(it);
      if (!b) continue;
      points.push({date: s.date, w: num(b.w), r: num(b.r), one: epley(num(b.w), num(b.r))});
      break;
    }
  }
  points.sort((a,b) => a.date.localeCompare(b.date));

  let html = '<div class="select-wrap">' +
    '<select class="select-control" data-inp="progress-ex" aria-label="Упражнение">' +
    used.map(u => '<option value="' + u.id + '"' + (u.id === ui.progressEx ? " selected" : "") + '>' + esc(u.name) + '</option>').join("") +
    '</select><span class="select-chevron">' + ICONS.chevron + '</span></div>';

  const best = points.reduce((b,p) => (!b || p.one > b.one ? p : b), null);
  const first = points[0], last = points[points.length-1];
  const delta = first && last ? last.one - first.one : 0;

  html += '<div class="stat-grid">' +
    '<div class="stat-tile"><span class="stat-val">' + (best ? fmtNum(best.w) + ' кг' : '-') + '</span><span class="stat-lbl">лучший подход</span></div>' +
    '<div class="stat-tile"><span class="stat-val">' + (best ? Math.round(best.one) + ' кг' : '-') + '</span><span class="stat-lbl">расчётный 1ПМ</span></div>' +
    '<div class="stat-tile"><span class="stat-val">' + points.length + '</span><span class="stat-lbl">тренировок</span></div>' +
    '<div class="stat-tile"><span class="stat-val" style="color:' + (delta >= 0 ? 'var(--accent)' : 'var(--text)') + '">' +
      (delta >= 0 ? '+' : '−') + Math.round(Math.abs(delta)) + ' кг</span><span class="stat-lbl">динамика 1ПМ</span></div>' +
    '</div>';

  html += '<div class="card chart-card"><h2 class="t-label">Расчётный 1ПМ по тренировкам</h2>' + chartHTML(points) + '</div>';
  html += '<div class="card chart-card"><h2 class="t-label">Объём по группам, 30 дней</h2>' + groupBarsHTML() + '</div>';
  html += coachSectionHTML();
  return html + footHTML();
}

function chartHTML(points){
  if (points.length < 2) return '<div class="empty">Нужно минимум две тренировки с этим упражнением</div>';
  const W = 320, H = 112, padX = 12, padTop = 14, padBot = 14;
  const vals = points.map(p => p.one);
  const min = Math.min(...vals), max = Math.max(...vals);
  const span = (max - min) || 1;
  const xs = points.map((p, i) => padX + i * (W - padX*2) / (points.length - 1));
  const ys = points.map((p, i) => H - padBot - ((vals[i] - min) / span) * (H - padTop - padBot));
  const poly = xs.map((x, i) => x.toFixed(1) + ',' + ys[i].toFixed(1)).join(' ');

  let dots = '';
  xs.forEach((x, i) => {
    const isLast = i === xs.length - 1;
    dots += isLast
      ? '<circle cx="' + x.toFixed(1) + '" cy="' + ys[i].toFixed(1) + '" r="5" fill="#FF4D2E"/>'
      : '<circle cx="' + x.toFixed(1) + '" cy="' + ys[i].toFixed(1) + '" r="3.5" fill="#121215" stroke="#FF4D2E" stroke-width="2"/>';
  });

  const lastPoint = points[points.length-1];
  const lastX = Math.min(72, Math.max(28, xs[xs.length-1] / W * 100));
  const tooltip = '<div class="chart-tooltip" style="left:' + lastX.toFixed(1) + '%">' +
    Math.round(vals[vals.length-1]) + ' кг, ' + fmtNum(lastPoint.w) + ' × ' + fmtNum(lastPoint.r) + '</div>';

  const labels = [0, Math.round((points.length-1)/3), Math.round(2*(points.length-1)/3), points.length-1]
    .filter((v, i, arr) => arr.indexOf(v) === i)
    .map(i => '<span>' + points[i].date.slice(8,10) + '.' + points[i].date.slice(5,7) + '</span>').join("");

  return '<div class="chart-wrap">' + tooltip +
    '<svg class="chart-svg" viewBox="0 0 320 112" aria-label="График расчётного 1ПМ">' +
      '<line x1="0" y1="12" x2="320" y2="12" stroke="rgba(255,255,255,0.08)" stroke-width="1"/>' +
      '<line x1="0" y1="98" x2="320" y2="98" stroke="rgba(255,255,255,0.08)" stroke-width="1"/>' +
      '<polyline points="' + poly + '" fill="none" stroke="#FF4D2E" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>' +
      dots +
    '</svg><div class="chart-x">' + labels + '</div></div>';
}

function groupBarsHTML(){
  const since = Date.now() - 30*86400000;
  const totals = {};
  for (const s of db.sessions){
    if (!s.end) continue;
    if (new Date(s.start).getTime() < since) continue;
    for (const it of s.items) totals[it.group] = (totals[it.group] || 0) + volumeOf(it);
  }
  const entries = Object.entries(totals).sort((a,b) => b[1] - a[1]);
  if (!entries.length) return '<div class="empty">Нет данных за месяц</div>';
  const max = entries[0][1];
  return '<div class="vol-list">' + entries.map(([g, v], i) =>
    '<div><div class="vol-row-top">' +
      '<span class="vol-group">' + groupDot(g) + esc(g) + '</span>' +
      '<span class="vol-val">' + spaceNum(v) + ' кг</span></div>' +
      '<div class="vol-track"><div class="vol-fill' + (i === 0 ? ' is-leader' : '') + '" style="width:' + Math.max(4, (v/max*100)).toFixed(0) + '%"></div></div></div>'
  ).join("") + '</div>';
}

/* ============ Экран: Тело ============ */

const ACTIVITY_KINDS = ["Ходьба","Бег","Велосипед","Плавание","Другое"];
const WEIGHT_MIN = 25, WEIGHT_MAX = 350;

function weightsSorted(){
  return (db.weights || []).slice().sort((a, b) => String(a.date).localeCompare(String(b.date)));
}

function weightsSince(days){
  const from = localISO(new Date(Date.now() - days * 86400000));
  return weightsSorted().filter(w => w.date >= from);
}

function activityByDateDesc(){
  return (db.activities || []).slice().sort((a, b) => String(b.date).localeCompare(String(a.date)));
}

function logTime(iso){
  const d = new Date(iso);
  if (isNaN(d.getTime())) return "";
  return String(d.getHours()).padStart(2,"0") + ":" + String(d.getMinutes()).padStart(2,"0");
}
function logDate(iso){
  const d = new Date(iso);
  if (isNaN(d.getTime())) return "";
  return String(d.getDate()).padStart(2,"0") + "." + String(d.getMonth()+1).padStart(2,"0");
}

function weightChartHTML(points){
  if (points.length < 2) return '<div class="empty">Нужно минимум два измерения</div>';
  const W = 320, H = 112, padX = 12, padTop = 16, padBot = 16;
  const vals = points.map(p => Number(p.kg));
  const goal = num(db.settings.weightGoal) || 0;
  let min = Math.min(...vals), max = Math.max(...vals);
  if (goal){ min = Math.min(min, goal); max = Math.max(max, goal); }
  if (max - min < 1){ const mid = (max + min) / 2; min = mid - 0.5; max = mid + 0.5; }
  const span = max - min;
  const xs = points.map((p, i) => padX + i * (W - padX*2) / (points.length - 1));
  const ys = points.map((p, i) => H - padBot - ((vals[i] - min) / span) * (H - padTop - padBot));
  const poly = xs.map((x, i) => x.toFixed(1) + ',' + ys[i].toFixed(1)).join(' ');

  let dots = '';
  xs.forEach((x, i) => {
    const isLast = i === xs.length - 1;
    dots += isLast
      ? '<circle cx="' + x.toFixed(1) + '" cy="' + ys[i].toFixed(1) + '" r="5" fill="#FF4D2E"/>'
      : '<circle cx="' + x.toFixed(1) + '" cy="' + ys[i].toFixed(1) + '" r="3.5" fill="#121215" stroke="#FF4D2E" stroke-width="2"/>';
  });

  const goalY = goal ? H - padBot - ((goal - min) / span) * (H - padTop - padBot) : null;
  const goalLine = goalY != null
    ? '<line x1="0" y1="' + goalY.toFixed(1) + '" x2="320" y2="' + goalY.toFixed(1) + '" stroke="rgba(255,255,255,0.28)" stroke-width="1" stroke-dasharray="4 4"/>'
    : '';

  const last = points[points.length-1];
  const lastX = Math.min(72, Math.max(28, xs[xs.length-1] / W * 100));
  const tooltip = '<div class="chart-tooltip" style="left:' + lastX.toFixed(1) + '%">' +
    fmtNum(last.kg) + ' кг, ' + last.date.slice(8,10) + '.' + last.date.slice(5,7) + '</div>';

  const labels = [0, Math.round((points.length-1)/3), Math.round(2*(points.length-1)/3), points.length-1]
    .filter((v, i, arr) => arr.indexOf(v) === i)
    .map(i => '<span>' + points[i].date.slice(8,10) + '.' + points[i].date.slice(5,7) + '</span>').join("");

  return '<div class="chart-wrap">' + tooltip +
    '<svg class="chart-svg" viewBox="0 0 320 112" aria-label="График веса">' +
      '<line x1="0" y1="14" x2="320" y2="14" stroke="rgba(255,255,255,0.08)" stroke-width="1"/>' +
      '<line x1="0" y1="96" x2="320" y2="96" stroke="rgba(255,255,255,0.08)" stroke-width="1"/>' +
      goalLine +
      '<polyline points="' + poly + '" fill="none" stroke="#FF4D2E" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>' +
      dots +
    '</svg><div class="chart-x">' + labels + '</div></div>' +
    '<div class="hint-text">мин ' + fmtNum(min) + ' кг, макс ' + fmtNum(max) + ' кг' + weightGoalText() + '</div>';
}

function weightGoalText(){
  const goal = num(db.settings.weightGoal) || 0;
  if (!goal) return "";
  const all = weightsSorted();
  const last = all.length ? Number(all[all.length - 1].kg) : null;
  if (!last) return ", цель " + fmtNum(goal) + " кг";
  const left = last - goal;
  if (Math.abs(left) < 0.05) return ", цель " + fmtNum(goal) + " кг достигнута";
  return ", цель " + fmtNum(goal) + " кг, " + (left > 0 ? "сбросить " : "набрать ") + fmtNum(Math.abs(left)) + " кг";
}

function weightSectionHTML(){
  const all = weightsSorted();
  const last = all.length ? all[all.length - 1] : null;
  const month = weightsSince(30);
  const delta = month.length > 1 ? Number(month[month.length-1].kg) - Number(month[0].kg) : 0;

  let html = '<section class="section"><div class="section-head"><h2 class="t-label">Вес</h2></div><div class="card">';
  if (last){
    html += '<div class="weight-head"><div><div class="weight-val">' + fmtNum(last.kg) + ' кг</div>' +
      '<div class="weight-sub">' + humanDateLong(last.date) + '</div></div>' +
      (month.length > 1
        ? '<span class="tag' + (Math.abs(delta) >= 0.1 ? ' is-accent' : '') + '">' + (delta > 0 ? '+' : delta < 0 ? '−' : '') +
          fmtNum(Math.abs(delta)) + ' кг за 30 дней</span>'
        : '<span class="tag">нужно второе измерение</span>') +
      '</div>';
  } else {
    html += '<div class="empty" style="padding:8px 0">Пока нет измерений</div>';
  }

  html += weightChartHTML(month);

  html += '<div class="measure-row">' +
    '<input class="text-input weight-input" id="weight-kg" type="text" inputmode="decimal" placeholder="кг" aria-label="Вес в килограммах">' +
    '<input class="text-input date-input" id="weight-date" type="date" value="' + todayISO() + '" aria-label="Дата измерения">' +
    '<button class="btn-primary" data-act="save-weight">Записать</button></div>' +
    '<div class="hint-text" id="weight-error" hidden></div>' +
    '<div class="goal-row"><span class="t-label">Цель</span>' +
      '<input class="text-input weight-input" id="weight-goal" type="text" inputmode="decimal" placeholder="кг" aria-label="Цель по весу" value="' + (num(db.settings.weightGoal) ? fmtNum(db.settings.weightGoal) : "") + '">' +
      '<button class="btn-quiet" data-act="save-weight-goal">Сохранить цель</button></div>';

  if (all.length){
    html += '<div class="plain-list">' + all.slice().reverse().slice(0, 4).map(w =>
      '<div class="plain-row"><div class="plain-main"><div class="plain-title">' + fmtNum(w.kg) + ' кг</div>' +
      '<div class="plain-sub">' + humanDateLong(w.date) + '</div></div>' +
      '<button class="btn-icon" data-act="remove-weight" data-arg="' + esc(w.id) + '" aria-label="Удалить измерение">' + ICONS.close + '</button></div>'
    ).join("") + '</div>';
  }
  return html + '</div></section>';
}

function activitySectionHTML(){
  const today = todayISO();
  const weekFrom = localISO(new Date(Date.now() - 6 * 86400000));
  const list = activityByDateDesc();
  const sum = (arr, key) => arr.reduce((n, a) => n + Number(a[key] || 0), 0);
  const todayList = list.filter(a => a.date === today);
  const weekList = list.filter(a => a.date >= weekFrom);

  let html = '<section class="section"><div class="section-head"><h2 class="t-label">Активности</h2></div>' +
    '<div class="stat-grid">' +
      '<div class="stat-tile"><span class="stat-val">' + spaceNum(sum(todayList, "steps")) + '</span><span class="stat-lbl">шаги сегодня</span></div>' +
      '<div class="stat-tile"><span class="stat-val">' + spaceNum(sum(todayList, "minutes")) + '</span><span class="stat-lbl">минуты сегодня</span></div>' +
      '<div class="stat-tile"><span class="stat-val">' + spaceNum(sum(weekList, "steps")) + '</span><span class="stat-lbl">шаги за 7 дней</span></div>' +
      '<div class="stat-tile"><span class="stat-val">' + weekList.length + '</span><span class="stat-lbl">активностей за 7 дней</span></div>' +
    '</div>' +
    '<div class="inline-actions"><button class="btn-primary" data-act="open-activity">+ Активность</button></div>' +
    '<p class="hint-text">Ходьба, бег, велосипед и шаги за день. Шагомер телефона браузеру недоступен: в вебе шаги вносятся вручную, в Android-версии их отдаст Health Connect, оттуда же придут данные с часов.</p>';

  html += '<div class="card" style="margin-top:12px">';
  if (!list.length){
    html += '<div class="empty" style="padding:8px 0">Пока нет активностей</div>';
  } else {
    html += '<div class="plain-list">' + list.slice(0, 10).map(a => {
      const parts = [humanDateLong(a.date)];
      if (Number(a.minutes)) parts.push(spaceNum(a.minutes) + ' мин');
      if (Number(a.steps)) parts.push(spaceNum(a.steps) + ' шагов');
      if (Number(a.km)) parts.push(fmtNum(a.km) + ' км');
      return '<div class="plain-row"><div class="plain-main"><div class="plain-title">' + esc(a.kind) + '</div>' +
        '<div class="plain-sub">' + parts.join(" · ") + (a.note ? ' · ' + esc(a.note) : '') + '</div></div>' +
        '<button class="btn-icon" data-act="remove-activity" data-arg="' + esc(a.id) + '" aria-label="Удалить активность">' + ICONS.close + '</button></div>';
    }).join("") + '</div>';
  }
  return html + '</div></section>';
}

function bodyHTML(){
  return '<div class="workout-top"><div><div class="workout-date">Тело</div>' +
    '<div class="app-tagline">вес и повседневная активность</div></div></div>' +
    weightSectionHTML() + activitySectionHTML() + footHTML();
}

function activitySheetHTML(){
  return '<h3 class="t-title">Активность</h3>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="act-kind">Вид</label></div>' +
      '<select class="select-control" id="act-kind">' + ACTIVITY_KINDS.map(k => '<option>' + k + '</option>').join("") + '</select></div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="act-minutes">Минуты</label></div>' +
      '<input class="text-input" id="act-minutes" type="number" inputmode="numeric" min="0" max="600" placeholder="40"></div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="act-steps">Шаги</label>' +
      '<span class="field-value">можно оставить пустым</span></div>' +
      '<input class="text-input" id="act-steps" type="number" inputmode="numeric" min="0" max="100000" placeholder="4200"></div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="act-km">Километры</label></div>' +
      '<input class="text-input" id="act-km" type="text" inputmode="decimal" placeholder="3,1"></div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="act-note">Заметка</label></div>' +
      '<input class="text-input" id="act-note" type="text" placeholder="Например: до парка и обратно"></div>' +
    '<div class="hint-text" id="act-error" hidden></div>' +
    '<div class="sheet-actions"><button class="btn-primary" data-act="save-activity">Сохранить</button>' +
      '<button class="btn-text" data-act="close-sheet">Отмена</button></div>';
}

/* ============ Экран: настройки ============ */

function settingsHTML(){
  const dayNames = ["Пн","Вт","Ср","Чт","Пт","Сб","Вс"];
  let html = '<div class="workout-top"><div><div class="workout-date">Настройки</div>' +
    '<div class="app-tagline">Подход · прототип ' + APP_VERSION + '</div></div>' +
    '<button class="btn-ghost" data-act="tab" data-arg="home">Готово</button></div>';

  if (storageError){
    html += '<div class="card warn-card"><p class="warn-text">Не удалось сохранить данные в этом браузере: ' + esc(storageError) +
      '. Записи пропадут после перезагрузки страницы.</p></div>';
  }

  html += '<section class="section"><div class="section-head"><h2 class="t-label">Как тебя зовут</h2></div>' +
    '<input class="text-input" id="user-name" type="text" data-inp="user-name" placeholder="Имя для приветствия" value="' + esc((db.settings && db.settings.name) || "") + '"></section>';

  const st = db.settings || {};
  html += '<section class="section"><div class="section-head"><h2 class="t-label">Профиль</h2></div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="profile-height">Рост, см</label></div>' +
    '<input class="text-input" id="profile-height" type="number" min="100" max="250" inputmode="numeric" data-inp="profile-height" placeholder="182" value="' + (num(st.heightCm) || 182) + '"></div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="profile-age">Возраст</label></div>' +
    '<input class="text-input" id="profile-age" type="number" min="10" max="100" inputmode="numeric" data-inp="profile-age" placeholder="18" value="' + (num(st.age) || 18) + '"></div>' +
    '<div class="chip-row">' +
      '<button class="btn-quiet' + (st.sex !== "f" ? ' is-active' : '') + '" data-act="set-sex" data-arg="m">Парень</button>' +
      '<button class="btn-quiet' + (st.sex === "f" ? ' is-active' : '') + '" data-act="set-sex" data-arg="f">Девушка</button>' +
    '</div>' +
    '<p class="hint-text">Рост, возраст и пол уходят тренеру вместе со сводкой, чтобы он точнее оценивал вес.</p></section>';

  html += '<section class="section"><div class="section-head"><h2 class="t-label">Отдых между подходами</h2></div>' +
    '<div class="chip-row">' + [60,90,120,150,180,240].map(v =>
      '<button class="btn-quiet' + (db.settings.rest === v ? ' is-active' : '') + '" data-act="set-rest" data-arg="' + v + '">' +
      (v/60) + ' мин</button>').join("") + '</div></section>';

  html += '<section class="section"><div class="section-head"><h2 class="t-label">Дни тренировок и время</h2></div>' +
    '<div class="sched-editor">' + db.schedule.map((x, i) =>
      '<div class="sched-row' + (x.on ? '' : ' is-off') + '">' +
        '<button class="btn-quiet' + (x.on ? ' is-active' : '') + '" data-act="sched-toggle" data-arg="' + i + '" aria-pressed="' + (x.on ? 'true' : 'false') + '">' + dayNames[x.dow-1] + '</button>' +
        '<input class="text-input time-input" type="time" value="' + x.from + '" data-inp="sched-from" data-arg="' + i + '"' + (x.on ? '' : ' disabled') + ' aria-label="Начало, ' + dayNames[x.dow-1] + '">' +
        '<input class="text-input time-input" type="time" value="' + x.to + '" data-inp="sched-to" data-arg="' + i + '"' + (x.on ? '' : ' disabled') + ' aria-label="Конец, ' + dayNames[x.dow-1] + '">' +
      '</div>').join("") + '</div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="sched-title">Название плана</label></div>' +
    '<input class="text-input" id="sched-title" type="text" data-inp="sched-title" placeholder="Например: пуш / пул / ноги" value="' + esc((db.schedule.find(x => x.title) || {}).title || "") + '"></div>' +
  '</section>';

  html += '<section class="section"><div class="section-head"><h2 class="t-label">Данные</h2></div>' +
    '<div class="inline-actions">' +
      '<button class="btn-quiet" data-act="export-workouts">Экспорт тренировок</button>' +
      '<button class="btn-quiet" data-act="export-json">Бэкап JSON</button>' +
      '<button class="btn-quiet" data-act="export-csv">Экспорт CSV</button>' +
      '<button class="btn-quiet" data-act="import-json">Импорт JSON</button>' +
    '</div>' +
    '<p class="hint-text">Экспорт тренировок - JSON только с тренировками: даты, упражнения, вес, повторы, оценки и тоннаж. Подходит для разбора в Python, Excel или в Android-версии.</p>' +
    '<input type="file" id="import-file" accept="application/json" class="hidden"></section>';

  html += snapshotsSectionHTML();

  html += '<section class="section"><div class="section-head"><h2 class="t-label">Тренер</h2></div>' +
    '<div class="card"><p class="about-text" style="margin-top:0">' +
    (aiStatus.available
      ? 'Подключён ИИ: ' + esc(aiStatus.model) + '. Сводка за период уходит на локальный сервер и в API, персональные данные не отправляются.'
      : 'Сейчас работает локальный разбор по правилам. Чтобы включить ИИ, добавь MISTRAL_API_KEY в файл .env рядом с serve.js и перезапусти сервер.') +
    '</p>' +
    '<div class="field-group" style="margin-top:12px"><div class="field-label-row"><label class="field-label" for="coach-token">Токен тренера</label></div>' +
    '<input class="text-input" id="coach-token" type="password" data-inp="coach-token" autocomplete="off" spellcheck="false" placeholder="Скопируй из консоли сервера" value="' + esc((db.settings && db.settings.coachToken) || "") + '">' +
    '<p class="hint-text">Сервер печатает токен при запуске. Без него запрос к ИИ получает 401, а приложение показывает локальный разбор.</p></div>' +
    '</div></section>';

  html += logsSectionHTML();

  html += updateSectionHTML();

  html += '<section class="section"><div class="section-head"><h2 class="t-label">О приложении</h2></div>' +
    '<div class="card"><p class="about-text" style="margin-top:0">Подход · дневник силовых тренировок. Прототип ' + APP_VERSION + ', дизайн по UI-киту.<br>' +
    'Разработчик: NikkDevelop. Данные хранятся локально в браузере, ничего никуда не отправляется.</p>' +
    '<div class="inline-actions"><button class="btn-quiet btn-danger" data-act="wipe">Удалить все данные</button></div></div></section>';

  return html + footHTML();
}

/* ============ Шторки ============ */

function renderSheet(){
  let box = document.getElementById("sheet-root");
  if (!ui.sheet){
    if (box) box.remove();
    return;
  }
  if (!box){
    box = document.createElement("div");
    box.id = "sheet-root";
    document.body.appendChild(box);
  }
  box.innerHTML = '<div class="sheet-backdrop" data-act="close-sheet"><div class="sheet" data-stop="1">' +
    '<div class="grab-handle"></div>' + sheetContentHTML() + '</div></div>';
}

function sheetContentHTML(){
  const s = ui.sheet;
  if (s.type === "add-exercise") return addExerciseSheetHTML();
  if (s.type === "feedback") return feedbackSheetHTML();
  if (s.type === "new-exercise") return newExerciseSheetHTML();
  if (s.type === "finish") return finishSheetHTML();
  if (s.type === "activity") return activitySheetHTML();
  return "";
}

function filteredExercises(q){
  const needle = q.toLowerCase().trim();
  const score = (e) => {
    const n = e.name.toLowerCase();
    const a = (e.alt || "").toLowerCase();
    if (!needle) return 2;
    if (n.startsWith(needle)) return 0;
    if (n.includes(needle)) return 1;
    if (a.includes(needle)) return 2;
    return 99;
  };
  return db.exercises
    .map(e => ({e, sc: score(e)}))
    .filter(x => x.sc < 99)
    .sort((x,y) => x.sc - y.sc || x.e.name.localeCompare(y.e.name))
    .slice(0, 40);
}

function resultRowsHTML(list){
  if (!list.length) return '<div class="empty">Ничего не найдено</div>';
  return list.map(({e}) => '<button class="result-row" data-act="ex-add" data-arg="' + e.id + '">' +
    '<span class="result-name">' + esc(e.name) + '</span>' +
    '<span class="result-group">' + groupDot(e.group) + e.group + '</span></button>').join("");
}

function addExerciseSheetHTML(){
  const list = filteredExercises(ui.sheetQuery);
  return '<h3 class="t-title">Добавить упражнение</h3>' +
    '<div class="search-wrap"><span class="search-icon">' + ICONS.search + '</span>' +
    '<input class="search-input" id="ex-search" placeholder="Начни вводить название" value="' + esc(ui.sheetQuery) + '"></div>' +
    '<div class="result-list" id="ex-list">' + resultRowsHTML(list) + '</div>' +
    '<div class="sheet-actions">' +
      '<button class="btn-primary hidden" id="ex-create-btn" data-act="ex-create" data-arg=""></button>' +
      '<button class="btn-text" data-act="close-sheet">Закрыть</button>' +
    '</div>';
}

function newExerciseSheetHTML(){
  return '<h3 class="t-title">Новое упражнение</h3>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="new-ex-name">Название</label></div>' +
    '<input class="text-input" id="new-ex-name" type="text" placeholder="Например: тяга обратным хватом"></div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="new-ex-group">Группа мышц</label></div>' +
    '<select class="select-control" id="new-ex-group">' + GROUPS.map(g => '<option>' + g + '</option>').join("") + '</select></div>' +
    '<div class="sheet-actions"><button class="btn-primary" data-act="save-new-exercise">Добавить в справочник</button>' +
    '<button class="btn-text" data-act="close-sheet">Отмена</button></div>';
}

function feedbackSheetHTML(){
  const s = activeSession();
  const it = s && s.items[ui.sheet.index];
  if (!it) return '<h3 class="t-title">Упражнение не найдено</h3>';
  const fb = it.feedback || {failure: "no", soreness: 3, pain: "no", note: ""};
  const seg = (id, items, cur) => '<div class="segmented" id="' + id + '">' + items.map(([v,l]) =>
    '<button class="seg-btn' + (cur === v ? ' is-active' : '') + '" data-act="' + id + '" data-arg="' + v + '">' + l + '</button>').join("") + '</div>';

  return '<h3 class="t-title">' + esc(it.name) + ' · как прошло?</h3>' +
    '<div class="field-group"><div class="field-label-row"><span class="field-label">Дошёл до отказа?</span></div>' +
      seg("fb-failure", [["no","С запасом"],["almost","Почти"],["yes","До отказа"]], fb.failure) + '</div>' +
    '<div class="field-group"><div class="field-label-row"><span class="field-label">Чувствительность мышц (1-5)</span>' +
      '<span class="field-value" id="fb-soreness-val">' + fb.soreness + ' / 5</span></div>' +
      '<input class="slider-input" id="fb-soreness" type="range" min="1" max="5" step="1" value="' + fb.soreness + '"></div>' +
    '<div class="field-group"><div class="field-label-row"><span class="field-label">Дискомфорт или боль?</span></div>' +
      seg("fb-pain", [["no","Нет"],["yes","Есть"]], fb.pain) + '</div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="fb-note">Заметка</label></div>' +
      '<input class="text-input" id="fb-note" type="text" placeholder="Например: локоть слева" value="' + esc(fb.note || "") + '"></div>' +
    '<div class="sheet-actions"><button class="btn-primary" data-act="save-feedback">Сохранить и закрыть упражнение</button>' +
      '<button class="btn-text" data-act="skip-feedback">Пропустить опрос</button></div>';
}

function finishSheetHTML(){
  const s = activeSession();
  return '<h3 class="t-title">Закончить тренировку?</h3>' +
    '<div class="history-sub">' + (s ? exWord(s.items.length) + ' · ' + spaceNum(sessionVolume(s)) + ' кг тоннаж' : '') + '</div>' +
    '<div class="field-group"><div class="field-label-row"><label class="field-label" for="finish-note">Заметка</label></div>' +
    '<input class="text-input" id="finish-note" type="text" placeholder="Как самочувствие?" value="' + esc(s ? (s.note || "") : "") + '"></div>' +
    '<div class="sheet-actions"><button class="btn-primary" data-act="confirm-finish">Сохранить тренировку</button>' +
    '<button class="btn-text" data-act="close-sheet">Отмена</button></div>';
}

/* ============ События ============ */

document.addEventListener("click", (ev) => {
  const el = ev.target.closest("[data-act]");
  if (!el) return;
  // Клик внутри шторки не должен всплывать до подложки и закрывать её:
  // ползунок, поле заметки и текст в шторке живут без своего data-act.
  const stop = ev.target.closest("[data-stop]");
  if (stop && !stop.contains(el)) return;
  const arg = el.dataset.arg || "";
  const i = ev.target.closest("[data-i]") ? Number(ev.target.closest("[data-i]").dataset.i) : null;
  const si = ev.target.closest("[data-s]") ? Number(ev.target.closest("[data-s]").dataset.s) : null;

  switch (el.dataset.act){
    case "tab": ui.tab = arg; if (arg !== "history") ui.sessionView = null; render(); break;
    case "go-settings": ui.tab = "settings"; render(); break;
    case "start-empty": startSession(null); break;
    case "start-template": startSession(arg); break;
    case "repeat-session": {
      const source = getSession(arg) || db.sessions.filter(x => x.end).slice(-1)[0];
      repeatSession(source);
      break;
    }
    case "dismiss-onboarding": db.seenOnboarding = true; saveDB(); render({keepScroll:true}); break;
    case "finish-workout": ui.sheet = {type:"finish"}; renderSheet(); break;
    case "confirm-finish": {
      const s = activeSession();
      const noteEl = document.getElementById("finish-note");
      if (s){
        s.note = noteEl ? noteEl.value : s.note;
        s.durationMs = sessionElapsed(s);
        s.timerSince = null;
        s.end = new Date().toISOString();
      }
      ui.activeId = null; stopRest();
      ui.sheet = null; ui.tab = "history";
      saveDB(); render();
      break;
    }
    case "open-add":
      ui.sheet = {type:"add-exercise"}; ui.sheetQuery = ""; renderSheet();
      setTimeout(() => { const inp = document.getElementById("ex-search"); if (inp) inp.focus(); }, 30);
      break;
    case "ex-add": addItemNow(arg); break;
    case "ex-create": { const ex = createCustomExercise(arg, "Грудь"); addItemNow(ex.id); break; }
    case "new-exercise": ui.sheet = {type:"new-exercise"}; renderSheet(); break;
    case "save-new-exercise": {
      const nameEl = document.getElementById("new-ex-name");
      const grpEl = document.getElementById("new-ex-group");
      const name = nameEl ? nameEl.value.trim() : "";
      if (!name){ if (nameEl) nameEl.focus(); break; }
      createCustomExercise(name, grpEl ? grpEl.value : "Грудь");
      ui.sheet = null; render({keepScroll:true});
      break;
    }
    case "del-exercise": {
      if (!confirm("Удалить упражнение из справочника?")) break;
      db.exercises = db.exercises.filter(e => e.id !== arg);
      saveDB(); render({keepScroll:true});
      break;
    }
    case "filter-group": ui.group = arg; render({keepScroll:true}); break;
    case "add-set": {
      const s = activeSession(); if (!s) break;
      const it = s.items[Number(arg)];
      const prev = it.sets[it.sets.length-1] || {};
      it.sets.push({w: prev.w || "", r: prev.r || "", done: false});
      saveDB(); render({keepScroll:true});
      break;
    }
    case "remove-set": {
      const s = activeSession(); if (!s) break;
      const it = s.items[Number(arg)];
      if (it.sets.length > 1) it.sets.pop();
      saveDB(); render({keepScroll:true});
      break;
    }
    case "remove-item": {
      const s = activeSession(); if (!s) break;
      const at = Number(arg);
      const removed = s.items.splice(at, 1)[0];
      if (!removed) break;
      const sessionId = s.id;
      saveDB(); render({keepScroll:true});
      offerUndo("Упражнение убрано: " + removed.name, () => {
        const target = getSession(sessionId);
        if (!target) return;
        target.items.splice(Math.min(at, target.items.length), 0, removed);
        saveDB(); render();
      });
      break;
    }
    case "set-toggle": {
      const s = activeSession(); if (!s) break;
      const it = s.items[i]; if (!it) break;
      const set = it.sets[si]; if (!set) break;
      set.done = !set.done;
      saveDB();
      render({keepScroll:true});
      break;
    }
    case "open-feedback": ui.sheet = {type:"feedback", index: Number(arg)}; renderSheet(); break;
    case "fb-failure": case "fb-pain": {
      const grp = document.getElementById(el.dataset.act);
      if (grp){
        grp.dataset.value = arg;
        grp.querySelectorAll(".seg-btn").forEach(b => b.classList.toggle("is-active", b === el));
      }
      break;
    }
    case "save-feedback": {
      const s = activeSession(); if (!s) break;
      const it = s.items[ui.sheet.index]; if (!it) break;
      const failureEl = document.getElementById("fb-failure");
      const painEl = document.getElementById("fb-pain");
      const soreEl = document.getElementById("fb-soreness");
      const noteEl = document.getElementById("fb-note");
      const readSeg = (elm) => elm ? (elm.dataset.value || (elm.querySelector(".seg-btn.is-active") ? elm.querySelector(".seg-btn.is-active").dataset.arg : "no")) : "no";
      it.feedback = {
        failure: readSeg(failureEl),
        pain: readSeg(painEl),
        soreness: soreEl ? Number(soreEl.value) : 3,
        note: noteEl ? noteEl.value.trim() : ""
      };
      it.done = true;
      ui.sheet = null; saveDB(); render({keepScroll:true});
      break;
    }
    case "skip-feedback": {
      const s = activeSession(); if (!s) break;
      const it = s.items[ui.sheet.index]; if (it) it.done = true;
      ui.sheet = null; saveDB(); render({keepScroll:true});
      break;
    }
    case "session-timer": {
      const s = activeSession(); if (!s) break;
      if (timerRunning(s)) pauseSessionTimer(s); else resumeSessionTimer(s);
      saveDB(); render({keepScroll:true});
      break;
    }
    case "rest-toggle": {
      if (!timer.active) startRest(db.settings.rest);
      else if (timer.running) pauseRest();
      else resumeRest();
      break;
    }
    case "coach-period": ui.coach.period = arg; ui.coach.error = null; render({keepScroll:true}); break;
    case "coach-run": runCoach(); break;
    case "timer-add": addRest(Number(arg)); break;
    case "timer-stop": stopRest(); break;
    case "open-session": ui.tab = "history"; ui.sessionView = arg; render(); break;
    case "close-session": ui.sessionView = null; render(); break;
    case "set-rest": db.settings.rest = Number(arg); saveDB(); render({keepScroll:true}); break;
    case "set-sex": db.settings.sex = arg === "f" ? "f" : "m"; saveDB(); render({keepScroll:true}); break;
    case "sched-toggle": db.schedule[Number(arg)].on = !db.schedule[Number(arg)].on; saveDB(); render({keepScroll:true}); break;
    case "export-workouts": downloadFile("podhod-workouts-" + todayISO() + ".json", JSON.stringify(workoutsExport(), null, 2), "application/json"); break;
    case "export-json": {
      const backup = JSON.parse(JSON.stringify(db));
      if (backup.settings) delete backup.settings.coachToken;
      downloadFile("podhod-backup-" + todayISO() + ".json", JSON.stringify(backup, null, 2), "application/json");
      break;
    }
    case "export-csv": {
      const rows = [["дата","упражнение","группа","подход","вес_кг","повторы","сделан","до_отказа","чувствительность","боль"]];
      for (const s of db.sessions){
        for (const it of s.items){
          it.sets.forEach((x, n) => {
            rows.push([s.date, it.name, it.group, n+1, x.w, x.r, x.done ? "да" : "нет",
              it.feedback ? it.feedback.failure : "", it.feedback ? it.feedback.soreness : "", it.feedback ? it.feedback.pain : ""]);
          });
        }
      }
      const csv = rows.map(r => r.map(v => '"' + String(v).replace(/"/g, '""') + '"').join(";")).join("\r\n");
      downloadFile("podhod-" + todayISO() + ".csv", "\uFEFF" + csv, "text/csv");
      break;
    }
    case "import-json": {
      makeSnapshot("перед импортом").then(() => { snapshotsLoaded = false; });
      const inp = document.getElementById("import-file"); if (inp) inp.click(); break;
    }
    case "check-update": checkUpdate(); break;
    case "save-weight": {
      const kgEl = document.getElementById("weight-kg");
      const dateEl = document.getElementById("weight-date");
      const errEl = document.getElementById("weight-error");
      const kg = Number(String(kgEl ? kgEl.value : "").replace(",", "."));
      const date = (dateEl && dateEl.value) || todayISO();
      if (!kg || kg < WEIGHT_MIN || kg > WEIGHT_MAX){
        if (errEl){ errEl.hidden = false; errEl.textContent = "Вес должен быть числом от " + WEIGHT_MIN + " до " + WEIGHT_MAX + " кг."; }
        break;
      }
      const value = Math.round(kg * 10) / 10;
      db.weights = db.weights || [];
      const same = db.weights.find(w => w.date === date);
      if (same) same.kg = value;
      else db.weights.push({id: freshId(), date: date, kg: value});
      saveDB(); render({keepScroll:true});
      break;
    }
    case "remove-weight": {
      const removed = (db.weights || []).find(w => w.id === arg);
      db.weights = (db.weights || []).filter(w => w.id !== arg);
      saveDB(); render({keepScroll:true});
      if (removed) offerUndo("Измерение удалено: " + fmtNum(removed.kg) + " кг за " + humanDateLong(removed.date), () => {
        db.weights.push(removed);
        saveDB(); render();
      });
      break;
    }
    case "save-weight-goal": {
      const el = document.getElementById("weight-goal");
      const errEl = document.getElementById("weight-error");
      const raw = String(el ? el.value : "").trim().replace(",", ".");
      if (!raw){
        db.settings.weightGoal = null;
        saveDB(); render({keepScroll:true});
        break;
      }
      const goal = Number(raw);
      if (!goal || goal < WEIGHT_MIN || goal > WEIGHT_MAX){
        if (errEl){ errEl.hidden = false; errEl.textContent = "Цель должна быть числом от " + WEIGHT_MIN + " до " + WEIGHT_MAX + " кг."; }
        break;
      }
      db.settings.weightGoal = Math.round(goal * 10) / 10;
      saveDB(); render({keepScroll:true});
      break;
    }
    case "open-activity": ui.sheet = {type:"activity"}; renderSheet(); break;
    case "save-activity": {
      const kindEl = document.getElementById("act-kind");
      const minEl = document.getElementById("act-minutes");
      const stepsEl = document.getElementById("act-steps");
      const kmEl = document.getElementById("act-km");
      const noteEl = document.getElementById("act-note");
      const errEl = document.getElementById("act-error");
      const minutes = Math.max(0, Math.round(Number(minEl ? minEl.value : 0) || 0));
      const steps = Math.max(0, Math.round(Number(stepsEl ? stepsEl.value : 0) || 0));
      const km = Math.max(0, Number(String(kmEl ? kmEl.value : "").replace(",", ".")) || 0);
      if (!minutes && !steps && !km){
        if (errEl){ errEl.hidden = false; errEl.textContent = "Заполни хотя бы минуты, шаги или километры."; }
        break;
      }
      db.activities = db.activities || [];
      db.activities.push({
        id: freshId(),
        date: todayISO(),
        kind: (kindEl && kindEl.value) || ACTIVITY_KINDS[0],
        minutes: minutes,
        steps: steps,
        km: Math.round(km * 10) / 10,
        note: (noteEl && noteEl.value || "").trim()
      });
      ui.sheet = null;
      saveDB(); render();
      break;
    }
    case "remove-activity": {
      const removed = (db.activities || []).find(a => a.id === arg);
      db.activities = (db.activities || []).filter(a => a.id !== arg);
      saveDB(); render({keepScroll:true});
      if (removed) offerUndo("Активность удалена: " + removed.kind + " за " + humanDateLong(removed.date), () => {
        db.activities.push(removed);
        saveDB(); render();
      });
      break;
    }
    case "download-logs": {
      const entries = readLogs();
      downloadFile("podhod-logs-" + todayISO() + ".json", JSON.stringify({
        app: "Подход",
        appVersion: APP_VERSION,
        exportedAt: new Date().toISOString(),
        userAgent: navigator.userAgent,
        count: entries.length,
        entries: entries
      }, null, 2), "application/json");
      break;
    }
    case "clear-logs": localStorage.removeItem(LOG_KEY); render({keepScroll:true}); break;
    case "undo": runUndo(); break;
    case "make-snapshot": {
      makeSnapshot("вручную").then(() => {
        snapshotsLoaded = false;
        if (ui.tab === "settings") render({keepScroll:true});
      });
      break;
    }
    case "restore-snapshot": {
      if (!confirm("Вернуть данные из снимка? Текущее состояние сначала сохранится отдельным снимком.")) break;
      restoreSnapshot(arg).then((ok) => {
        snapshotsLoaded = false;
        if (!ok) logError("snapshot-restore", "снимок не найден: " + arg);
      });
      break;
    }
    case "apply-update": applyUpdate(); break;
    case "wipe": {
      if (!confirm("Удалить все данные без возможности отката? Текущее состояние сохранится в снимке.")) break;
      makeSnapshot("перед очисткой").then(() => { snapshotsLoaded = false; });
      localStorage.removeItem(DB_KEY);
      db = seedDB(); ui.activeId = null; ui.sessionView = null; ui.tab = "home";
      saveDB(); render();
      break;
    }
    case "close-sheet": ui.sheet = null; renderSheet(); break;
  }
});

document.addEventListener("input", (ev) => {
  const t = ev.target;

  if (t.id === "ex-search"){
    ui.sheetQuery = t.value;
    const box = document.getElementById("ex-list");
    if (box) box.innerHTML = resultRowsHTML(filteredExercises(ui.sheetQuery));
    renderCreateButton();
    return;
  }

  if (t.id === "ex-page-search"){
    ui.exQuery = t.value;
    render({keepScroll:true});
    const inp = document.getElementById("ex-page-search");
    if (inp){ inp.focus(); inp.setSelectionRange(inp.value.length, inp.value.length); }
    return;
  }

  if (t.id === "fb-soreness"){
    const v = document.getElementById("fb-soreness-val");
    if (v) v.textContent = t.value + " / 5";
    return;
  }

  if (t.dataset.inp === "set-w" || t.dataset.inp === "set-r"){
    const s = activeSession(); if (!s) return;
    const it = s.items[Number(t.dataset.i)];
    const set = it && it.sets[Number(t.dataset.s)];
    if (!set) return;
    if (t.dataset.inp === "set-w") set.w = t.value; else set.r = t.value;
    saveDB();
    return;
  }

  if (t.dataset.inp === "coach-token"){
    db.settings.coachToken = t.value.trim();
    saveDB(); return;
  }

  if (t.dataset.inp === "user-name"){
    db.settings.name = t.value;
    saveDB(); return;
  }

  if (t.dataset.inp === "profile-height"){
    const v = Number(t.value);
    if (v >= 100 && v <= 250){ db.settings.heightCm = Math.round(v); saveDB(); }
    return;
  }

  if (t.dataset.inp === "profile-age"){
    const v = Number(t.value);
    if (v >= 10 && v <= 100){ db.settings.age = Math.round(v); saveDB(); }
    return;
  }

  if (t.dataset.inp === "session-note"){
    const s = activeSession(); if (!s) return;
    s.note = t.value; saveDB(); return;
  }

  if (t.id === "sched-title"){
    for (const row of db.schedule) if (row.on) row.title = t.value;
    saveDB(); return;
  }

  if (t.dataset.inp === "sched-from" || t.dataset.inp === "sched-to"){
    const row = db.schedule[Number(t.dataset.arg)];
    if (!row) return;
    if (t.dataset.inp === "sched-from") row.from = t.value; else row.to = t.value;
    saveDB(); return;
  }
});

document.addEventListener("keydown", (ev) => {
  if (ev.key !== "Enter" || !ev.target) return;
  if (ev.target.id === "weight-kg" || ev.target.id === "weight-date"){
    ev.preventDefault();
    const btn = document.querySelector('[data-act="save-weight"]');
    if (btn) btn.click();
  }
});

document.addEventListener("change", (ev) => {
  const t = ev.target;

  if (t.dataset.inp === "progress-ex"){ ui.progressEx = t.value; render({keepScroll:true}); return; }

  if (t.id === "import-file" && t.files && t.files[0]){
    const reader = new FileReader();
    reader.onload = () => {
      try {
        const data = JSON.parse(String(reader.result));
        if (!data || !Array.isArray(data.exercises)) throw new Error("неверный формат");
        const prevToken = (db.settings && db.settings.coachToken) || "";
        db = parseDB(JSON.stringify(data));
        if (!db.settings.coachToken) db.settings.coachToken = prevToken;
        saveDB();
        ui.activeId = (db.sessions.find(s => !s.end) || {}).id || null;
        ui.tab = "home"; render();
        alert("Данные импортированы");
      } catch (e){
        logError("import", e);
        alert("Не удалось прочитать файл: " + e.message);
      }
    };
    reader.readAsText(t.files[0]);
  }
});

function renderCreateButton(){
  const btn = document.getElementById("ex-create-btn");
  if (!btn) return;
  const q = ui.sheetQuery.trim();
  const exact = q && db.exercises.some(e => e.name.toLowerCase() === q.toLowerCase());
  if (!q || exact){ btn.classList.add("hidden"); return; }
  btn.classList.remove("hidden");
  btn.dataset.arg = q;
  btn.textContent = "Создать «" + q + "»";
}

function downloadFile(name, content, type){
  const blob = new Blob([content], {type: type + ";charset=utf-8"});
  const a = document.createElement("a");
  a.href = URL.createObjectURL(blob);
  a.download = name;
  document.body.appendChild(a);
  a.click();
  setTimeout(() => { URL.revokeObjectURL(a.href); a.remove(); }, 500);
}

/* ============ Экспорт тренировок ============ */

function workoutsExport(){
  const sessions = db.sessions
    .filter(s => s.end)
    .map(s => ({
      id: s.id,
      date: s.date,
      start: s.start,
      end: s.end,
      durationMs: s.durationMs != null ? s.durationMs : sessionElapsed(s),
      template: s.template || null,
      note: s.note || "",
      tonnageKg: Math.round(sessionVolume(s) * 10) / 10,
      sets: s.items.reduce((n, it) => n + it.sets.filter(x => num(x.w) || num(x.r)).length, 0),
      reps: s.items.reduce((n, it) => n + it.sets.reduce((m, x) => m + num(x.r), 0), 0),
      items: s.items.map(it => ({
        exerciseId: it.exId,
        name: it.name,
        group: it.group,
        tonnageKg: Math.round(volumeOf(it) * 10) / 10,
        feedback: it.feedback ? {
          toFailure: it.feedback.failure,
          soreness: Number(it.feedback.soreness) || null,
          pain: it.feedback.pain === "yes",
          note: it.feedback.note || ""
        } : null,
        sets: it.sets.map((x, n) => ({
          n: n + 1,
          weightKg: num(x.w),
          reps: num(x.r),
          done: !!x.done
        }))
      }))
    }))
    .sort((a, b) => String(a.date).localeCompare(String(b.date)));

  return {
    app: "Подход",
    author: "NikkDevelop",
    schema: 1,
    appVersion: APP_VERSION,
    exportedAt: new Date().toISOString(),
    units: {weight: "kg", tonnage: "kg", duration: "ms"},
    count: sessions.length,
    sessions: sessions
  };
}

/* ============ Обновление с сервера ============ */

let updateStatus = {checked:false, checking:false, latest:false, version:"", date:"", notes:"", error:null, swReady:false};
let swRegistration = null;
let swWaiting = null;

function formatStamp(ms){
  const iso = new Date(ms).toISOString();
  return logDate(iso) + ", " + logTime(iso);
}

function snapshotsSectionHTML(){
  if (idbReady && !snapshotsLoaded && !snapshotsLoading){
    snapshotsLoading = true;
    listSnapshots().then((list) => {
      snapshotsCache = list;
      snapshotsLoaded = true;
      snapshotsLoading = false;
      if (ui.tab === "settings") render({keepScroll:true});
    });
  }

  let body;
  if (!idbReady){
    body = '<p class="about-text">Хранилище IndexedDB недоступно, снимки не создаются.</p>';
  } else if (!snapshotsCache.length){
    body = '<p class="about-text">Снимков пока нет. Приложение делает их раз в день и перед импортом или очисткой, хранит последние пять.</p>';
  } else {
    body = '<div class="plain-list">' + snapshotsCache.map(s =>
      '<div class="plain-row"><div class="plain-main"><div class="plain-title">' + esc(s.label || "снимок") + '</div>' +
      '<div class="plain-sub">' + formatStamp(s.time) + ' · ' + Math.max(1, Math.round(s.size / 1024)) + ' КБ</div></div>' +
      '<button class="btn-quiet" data-act="restore-snapshot" data-arg="' + s.time + '">Вернуть</button></div>'
    ).join("") + '</div>';
  }

  return '<section class="section"><div class="section-head"><h2 class="t-label">Резервные копии</h2></div><div class="card">' + body +
    '<div class="inline-actions"><button class="btn-quiet" data-act="make-snapshot">Сделать снимок</button></div></div></section>';
}

function logsSectionHTML(){
  const list = readLogs();
  const last = list[0];
  let html = '<section class="section"><div class="section-head"><h2 class="t-label">Журнал ошибок</h2></div>' +
    '<div class="card"><div class="upd-row"><span class="upd-version">Записей: ' + list.length + '</span>' +
    (last ? '<span class="tag is-accent">' + logDate(last.time) + ', ' + logTime(last.time) + '</span>' : '<span class="tag">чисто</span>') +
    '</div><p class="about-text">' + (list.length
      ? 'Сюда попадают сбои скрипта, промисов, сохранения и запросов к серверу. В скачанном файле есть ещё стек и браузер.'
      : 'Ошибок не было. Сюда попадают сбои скрипта, промисов, сохранения и запросов к серверу.') + '</p>';

  if (list.length){
    html += '<div class="plain-list">' + list.slice(0, 5).map(e =>
      '<div class="plain-row"><div class="plain-main"><div class="plain-title">' + esc(e.where) + '</div>' +
      '<div class="plain-sub">' + logDate(e.time) + ', ' + logTime(e.time) + ' · ' + esc(String(e.message || "").slice(0, 140)) + '</div></div></div>'
    ).join("") + '</div>';
  }

  html += '<div class="inline-actions">' +
    '<button class="btn-quiet" data-act="download-logs">Скачать журнал</button>' +
    (list.length ? '<button class="btn-quiet" data-act="clear-logs">Очистить</button>' : '') +
    '</div></div></section>';
  return html;
}

function updateSectionHTML(){
  const u = updateStatus;
  const hasUpdate = u.checked && !u.error && u.version && u.version !== APP_VERSION;
  let badge = '<span class="tag">не проверялась</span>';
  let text = "Приложение читает version.json рядом с собой и сравнивает со своей версией. Проверка работает и без сети, если страница уже открывалась.";
  let label = "Проверить обновления";
  let act = "check-update";
  let primary = false;

  if (u.swReady){
    badge = '<span class="tag is-accent">скачано</span>';
    text = "Новая версия уже скачана и ждёт перезапуска. Нажми кнопку, приложение перезагрузится и применит её.";
    label = "Перезапустить и применить";
    primary = true;
  } else if (u.checking){
    badge = '<span class="tag">проверяю</span>';
    text = "Читаю version.json.";
    label = "Проверяю";
  } else if (u.error){
    badge = '<span class="tag">нет связи</span>';
    text = u.error;
    label = "Повторить";
  } else if (hasUpdate){
    badge = '<span class="tag is-accent">есть ' + esc(u.version) + '</span>';
    text = "На сервере версия " + esc(u.version) + (u.date ? " от " + esc(u.date) : "") + "." +
      (u.notes ? " " + esc(u.notes) : "") +
      " Приложение перезагрузится и возьмёт свежие файлы.";
    label = "Обновить до " + esc(u.version);
    act = "apply-update";
    primary = true;
  } else if (u.checked){
    badge = '<span class="tag">последняя</span>';
    text = "Версия " + esc(APP_VERSION) + ", обновлений нет.";
    label = "Проверить снова";
  }

  return '<section class="section"><div class="section-head"><h2 class="t-label">Обновление</h2></div>' +
    '<div class="card upd-card"><div class="upd-row"><span class="upd-version">Версия ' + esc(APP_VERSION) + '</span>' + badge + '</div>' +
    '<p class="about-text">' + text + '</p>' +
    '<div class="inline-actions"><button class="' + (primary ? 'btn-primary' : 'btn-quiet') + '" data-act="' + act + '"' +
      (u.checking ? ' disabled' : '') + '>' + label + '</button></div></div></section>';
}

async function checkUpdate(){
  if (updateStatus.checking) return;
  updateStatus = {checked:false, checking:true, latest:false, version:"", date:"", notes:"", error:null, swReady: !!swWaiting};
  if (ui.tab === "settings") render({keepScroll:true});
  try {
    // version.json лежит рядом с приложением, service worker отдаёт его и без сети
    const res = await fetch("version.json?t=" + Date.now(), {cache: "no-store"});
    if (!res.ok) throw new Error("ответ " + res.status);
    const data = await res.json();
    if (!data || !data.version) throw new Error("в version.json нет поля version");
    updateStatus = {
      checked:true, checking:false,
      latest: data.version === APP_VERSION,
      version: String(data.version),
      date: String(data.date || ""),
      notes: String(data.notes || ""),
      error: null,
      swReady: !!swWaiting
    };
  } catch (e){
    logError("update", e);
    updateStatus = {
      checked:true, checking:false, latest:false, version:"", date:"", notes:"", swReady: !!swWaiting,
      error: "Нет связи и нет сохранённой версии (" + ((e && e.message) || "ошибка сети") + "). Проверь, что сервер запущен."
    };
  }
  if (ui.tab === "settings") render({keepScroll:true});
}

function applyUpdate(){
  if (swWaiting && swWaiting.postMessage){
    swWaiting.postMessage("SKIP_WAITING");
    setTimeout(() => location.reload(), 400);
    return;
  }
  const v = updateStatus.version || String(Date.now());
  location.replace(location.pathname + "?v=" + encodeURIComponent(v));
}

/* ============ Установка и service worker ============ */

function initPWA(){
  if (!("serviceWorker" in navigator)) return;
  navigator.serviceWorker.register("sw.js").then((reg) => {
    swRegistration = reg;
    if (reg.waiting) markSwReady(reg.waiting);
    reg.addEventListener("updatefound", () => {
      const worker = reg.installing;
      if (!worker) return;
      worker.addEventListener("statechange", () => {
        if (worker.state === "installed" && navigator.serviceWorker.controller) markSwReady(worker);
      });
    });
    setTimeout(() => reg.update().catch(() => null), 3000);
    setInterval(() => reg.update().catch(() => null), 60 * 60 * 1000);
  }).catch((e) => logError("sw-register", e));

  navigator.serviceWorker.addEventListener("controllerchange", () => {
    if (!swWaiting) return;
    location.reload();
  });
}

function markSwReady(worker){
  swWaiting = worker || true;
  updateStatus.swReady = true;
  if (ui.tab === "settings") render({keepScroll:true});
}


/* ============ Тренер ============ */

const COACH_PERIODS = [["day","День"],["week","Неделя"],["month","Месяц"]];
let aiStatus = {checked:false, available:false, model:""};

async function refreshAIStatus(){
  try {
    const res = await fetch("/api/health", {cache: "no-store"});
    const data = await res.json();
    aiStatus = {checked:true, available: !!data.ai, model: data.model || ""};
  } catch (e){
    aiStatus = {checked:true, available:false, model:""};
  }
  if (ui.tab === "progress" || ui.tab === "settings") render({keepScroll:true});
}

function coachRange(period){
  const now = new Date();
  if (period === "day") return {from: new Date(now.getFullYear(), now.getMonth(), now.getDate()), to: now};
  if (period === "week") return {from: startOfWeek(now), to: now};
  return {from: new Date(now.getTime() - 30*86400000), to: now};
}

function weightSeriesSample(list, limit){
  if (list.length <= limit) return list;
  const step = (list.length - 1) / (limit - 1);
  const out = [];
  for (let i = 0; i < limit; i++) out.push(list[Math.min(list.length - 1, Math.round(i * step))]);
  return out;
}

function buildBodySummary(period){
  const range = coachRange(period);
  const fromDate = localISO(range.from);
  const today = localISO(new Date());
  const all = weightsSorted().filter(w => w && w.date && w.date <= today && num(w.kg) > 0);
  const latest = all.length ? all[all.length - 1] : null;
  let start = null;
  for (const w of all) if (w.date < fromDate) start = w;
  if (!start) start = all.find(w => w.date >= fromDate) || null;
  const delta = latest && start && latest.date !== start.date
    ? Math.round((num(latest.kg) - num(start.kg)) * 10) / 10
    : null;
  const series = weightSeriesSample(all.filter(w => w.date >= fromDate), 12)
    .map(w => ({date: w.date, kg: Math.round(num(w.kg) * 10) / 10}));
  const st = db.settings || {};
  return {
    heightCm: num(st.heightCm) || 182,
    age: num(st.age) || 18,
    sex: st.sex === "f" ? "female" : "male",
    weightKg: latest ? Math.round(num(latest.kg) * 10) / 10 : null,
    weightStartKg: start ? Math.round(num(start.kg) * 10) / 10 : null,
    weightDeltaKg: delta,
    goalWeightKg: num(st.weightGoal) || null,
    weightSeries: series
  };
}

function buildSummary(period){
  const range = coachRange(period);
  const fromMs = range.from.getTime();
  const nowMs = Date.now();
  const span = Math.max(3600000, nowMs - fromMs);
  const prevFromMs = fromMs - span;

  const inRange = (s, a, b) => { const t = new Date(s.start).getTime(); return t >= a && t < b; };
  const sessions = db.sessions.filter(s => s.end && inRange(s, fromMs, nowMs + 86400000));
  const prev = db.sessions.filter(s => s.end && inRange(s, prevFromMs, fromMs));

  const sum = (arr, f) => arr.reduce((n, s) => n + f(s), 0);
  const volume = Math.round(sum(sessions, sessionVolume));
  const prevVolume = Math.round(sum(prev, sessionVolume));
  const sets = sessions.reduce((n, s) => n + s.items.reduce((m, it) => m + it.sets.filter(x => num(x.w) || num(x.r)).length, 0), 0);
  const reps = sessions.reduce((n, s) => n + s.items.reduce((m, it) => m + it.sets.reduce((k, x) => k + num(x.r), 0), 0), 0);
  const durationMin = Math.round(sum(sessions, sessionElapsed) / 60000);

  const groupMap = {};
  const exMap = {};
  const fb = {yes:0, almost:0, no:0, sorenessSum:0, sorenessCount:0, pain:0};

  for (const sess of sessions){
    for (const it of sess.items){
      groupMap[it.group] = (groupMap[it.group] || 0) + volumeOf(it);
      let ex = exMap[it.exId];
      if (!ex) ex = exMap[it.exId] = {name: it.name, group: it.group, sessions: 0, volume: 0, best: null};
      ex.sessions += 1;
      ex.volume += volumeOf(it);
      for (const x of it.sets){
        if (!num(x.w)) continue;
        const one = epley(num(x.w), num(x.r));
        if (!ex.best || one > ex.best.one) ex.best = {w: num(x.w), r: num(x.r), one: Math.round(one)};
      }
      if (it.feedback){
        fb[it.feedback.failure] = (fb[it.feedback.failure] || 0) + 1;
        fb.sorenessSum += Number(it.feedback.soreness) || 0;
        fb.sorenessCount += 1;
        if (it.feedback.pain === "yes") fb.pain += 1;
      }
    }
  }

  const groups = Object.keys(groupMap).map(name => {
    const v = groupMap[name];
    return {name, volumeKg: Math.round(v), sharePct: volume ? Math.round(v / volume * 100) : 0};
  }).sort((a, b) => b.volumeKg - a.volumeKg);

  const exList = Object.keys(exMap).map(k => exMap[k]);
  const exercises = exList.slice().sort((a, b) => b.volume - a.volume).slice(0, 6)
    .map(e => ({name: e.name, group: e.group, sessions: e.sessions, volumeKg: Math.round(e.volume), bestSet: e.best}));
  const records = exList.filter(e => e.best).sort((a, b) => b.best.one - a.best.one).slice(0, 3)
    .map(e => ({name: e.name, weightKg: e.best.w, reps: e.best.r, est1rm: e.best.one}));

  const activeDays = db.schedule.filter(x => x.on).length;
  const todayDow = ((new Date().getDay() + 6) % 7) + 1;
  let planned = 0;
  if (period === "day") planned = db.schedule.some(x => x.on && x.dow === todayDow) ? 1 : 0;
  else if (period === "week") planned = activeDays;
  else planned = Math.round(activeDays * 30 / 7);

  return {
    period,
    from: localISO(range.from),
    to: localISO(new Date()),
    sessions: sessions.length,
    volumeKg: volume,
    prevVolumeKg: prevVolume,
    volumeDeltaPct: prevVolume ? Math.round((volume - prevVolume) / prevVolume * 100) : null,
    totalSets: sets,
    totalReps: reps,
    durationMin,
    avgSessionMin: sessions.length ? Math.round(durationMin / sessions.length) : 0,
    avgSetsPerSession: sessions.length ? Math.round(sets / sessions.length) : 0,
    groups,
    exercises,
    records,
    feedback: {
      toFailure: fb.yes,
      almostToFailure: fb.almost,
      withReserve: fb.no,
      avgSoreness: fb.sorenessCount ? Math.round(fb.sorenessSum / fb.sorenessCount * 10) / 10 : null,
      painMentions: fb.pain
    },
    schedule: {plannedDays: planned, doneSessions: sessions.length},
    body: buildBodySummary(period)
  };
}

function localAdvice(period){
  const s = buildSummary(period);
  const periodWord = period === "day" ? "за сегодня" : period === "week" ? "за неделю" : "за месяц";
  if (!s.sessions){
    return "Итог: " + periodWord + " нет завершённых тренировок, разбирать пока нечего.\n\n" +
      "Что работает: ничего не сломано, просто данных за период нет.\n\n" +
      "Что подтянуть: заверши хотя бы одну тренировку, тогда появится статистика и разбор станет предметным.\n\n" +
      "Следующая тренировка: возьми шаблон на главной или начни пустую и добавь три упражнения на разные группы.";
  }

  const parts = [];
  let summaryLine = "Итог: " + s.sessions + " " + plural(s.sessions, "тренировка", "тренировки", "тренировок") + " " + periodWord + ", " + spaceNum(s.volumeKg) + " кг тоннажа и " +
    s.totalSets + " " + plural(s.totalSets, "подход", "подхода", "подходов") + ".";
  if (s.volumeDeltaPct != null){
    summaryLine += " К прошлому периоду тоннаж " + (s.volumeDeltaPct >= 0 ? "вырос на " : "упал на ") + Math.abs(s.volumeDeltaPct) + "%.";
  } else {
    summaryLine += " Сравнивать пока не с чем, это первый период с данными.";
  }
  if (s.avgSessionMin) summaryLine += " Средняя тренировка " + s.avgSessionMin + " мин и " + s.avgSetsPerSession + " подходов.";
  parts.push(summaryLine);

  const good = [];
  if (s.records.length){
    const r = s.records[0];
    good.push("Лучший подход периода: " + r.name + ", " + fmtNum(r.weightKg) + " кг на " + fmtNum(r.reps) + ", это около " + r.est1rm + " кг по 1ПМ.");
  }
  if (s.schedule.plannedDays && s.sessions >= Math.ceil(s.schedule.plannedDays * 0.7)){
    good.push("Расписание держится: " + s.sessions + " из " + s.schedule.plannedDays + " запланированных.");
  }
  if (s.groups.length >= 3 && s.groups[0].sharePct < 45){
    good.push("Нагрузка по группам разложена ровно, перекоса в одну группу нет.");
  }
  if (!good.length) good.push("Данных хватает, чтобы увидеть картину и поправить план.");
  parts.push("Что работает: " + good.join(" "));

  const bad = [];
  const weakest = s.groups.length > 1 ? s.groups[s.groups.length - 1] : null;
  if (weakest) bad.push("Меньше всего нагрузки уходит на группу «" + weakest.name + "», " + weakest.volumeKg + " кг за период.");
  const failureSets = s.feedback.toFailure + s.feedback.almostToFailure;
  if (s.totalSets && failureSets / s.totalSets > 0.6) bad.push("Больше половины подходов идут близко к отказу, стоит оставлять один-два повтора в запасе.");
  if (s.feedback.avgSoreness != null && s.feedback.avgSoreness >= 4.5) bad.push("Средняя чувствительность " + fmtNum(s.feedback.avgSoreness) + " из 5, восстановления может не хватать.");
  if (s.feedback.painMentions) bad.push("В опросниках отмечен дискомфорт. Если боль повторяется, это повод обратиться к врачу, а не тренировать через неё.");
  if (!bad.length) bad.push("Явных провалов нет, можно аккуратно поднимать рабочие веса.");
  parts.push("Что подтянуть: " + bad.join(" "));

  const target = weakest ? weakest.name : "всё тело";
  const picks = db.exercises.filter(e => e.group === target).slice(0, 3);
  const suggestions = picks.map(e => {
    const pr = personalRecord(e.id);
    return pr ? e.name + " (последний раз " + fmtNum(pr.w) + " кг на " + fmtNum(pr.r) + ")" : e.name;
  });
  parts.push("Следующая тренировка: сделай акцент на группе «" + target + "». " +
    (suggestions.length ? "Возьми " + suggestions.join(", ") + ". " : "") +
    "Три подхода по 8-10 повторений, отдых 2 минуты, вес подбирай так, чтобы последний повтор был тяжёлым, но чистым.");

  return parts.join("\n\n");
}

function inlineHTML(text){
  return esc(text).replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>");
}

function adviceHTML(text){
  const blocks = String(text || "").trim().split(/\n{2,}/).filter(Boolean);
  if (!blocks.length) return "";
  return blocks.map(block => {
    const lines = block.split("\n").map(l => l.trim()).filter(Boolean);
    if (lines.length > 1 && lines.every(l => /^([-•*]|\d+[.)])\s+/.test(l))){
      return '<ul>' + lines.map(l => '<li>' + inlineHTML(l.replace(/^([-•*]|\d+[.)])\s+/, "")) + '</li>').join("") + '</ul>';
    }
    const head = block.match(/^([^:\n]{3,48}):\s*([\s\S]*)$/);
    if (head){
      const title = head[1].replace(/^\*+|\*+$/g, "").trim();
      const rest = head[2].trim();
      return '<p><strong>' + esc(title) + ':</strong>' + (rest ? ' ' + inlineHTML(rest) : '') + '</p>';
    }
    return '<p>' + inlineHTML(block.replace(/\n/g, " ")) + '</p>';
  }).join("");
}

function coachSectionHTML(){
  const period = ui.coach.period;
  const run = (db.coachRuns || {})[period];
  const loading = ui.coach.loading;
  const badge = aiStatus.available ? "ИИ" : "локально";
  let html = '<section class="section"><div class="section-head"><h2 class="t-label">Тренер</h2>' +
    '<span class="coach-badge' + (aiStatus.available ? ' is-ai' : '') + '">' + badge + '</span></div>' +
    '<div class="segmented" id="coach-period">' + COACH_PERIODS.map(([id, label]) =>
      '<button class="seg-btn' + (period === id ? ' is-active' : '') + '" data-act="coach-period" data-arg="' + id + '">' + label + '</button>').join("") +
    '</div><div class="card coach-card">';

  if (loading){
    html += '<p class="about-text" style="margin:0">Собираю разбор, это занимает несколько секунд.</p>';
  } else if (run && run.text){
    html += '<div class="coach-text">' + adviceHTML(run.text) + '</div>' +
      '<div class="coach-meta"><span>' + (run.source === "ai" ? "ответ ИИ" : "локальный разбор") + '</span>' +
      '<span>' + humanDate(run.date) + ' · ' + run.time + '</span></div>';
  } else {
    html += '<p class="about-text" style="margin:0">Сводка за период и разбор: что идёт хорошо, что подтянуть и что делать на следующей тренировке.</p>';
  }

  if (ui.coach.error){
    html += '<p class="about-text" style="color:var(--dot-chest)">ИИ не ответил: ' + esc(ui.coach.error) + '. Показан локальный разбор.</p>';
  }

  html += '<div class="coach-actions"><button class="btn-primary" data-act="coach-run"' + (loading ? ' disabled' : '') + '>' +
    (run ? 'Обновить разбор' : 'Разобрать') + '</button>' +
    (aiStatus.available ? '' : '<button class="btn-text" style="width:100%;margin-top:4px" data-act="go-settings">ИИ не подключён, как включить</button>') +
    '</div></div></section>';
  return html;
}

async function runCoach(){
  const period = ui.coach.period;
  const summary = buildSummary(period);
  ui.coach.loading = true;
  ui.coach.error = null;
  render({keepScroll:true});

  let result = null;
  if (aiStatus.available){
    try {
      const res = await fetch("/api/coach", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "Authorization": "Bearer " + ((db.settings && db.settings.coachToken) || "")
        },
        body: JSON.stringify({period, summary})
      });
      const data = await res.json().catch(() => ({}));
      if (res.ok && data.text) result = {text: data.text, source: "ai"};
      else ui.coach.error = data.message || ("ошибка " + res.status);
    } catch (e){
      logError("coach", e);
      ui.coach.error = "сервер недоступен";
    }
  }

  if (!result) result = {text: localAdvice(period), source: "local"};
  const now = new Date();
  db.coachRuns = db.coachRuns || {};
  db.coachRuns[period] = {
    text: result.text,
    source: result.source,
    date: todayISO(),
    time: String(now.getHours()).padStart(2, "0") + ":" + String(now.getMinutes()).padStart(2, "0")
  };
  saveDB();
  ui.coach.loading = false;
  render({keepScroll:true});
}

/* ============ Старт ============ */

async function boot(){
  await initStorage();
  restoreActiveSession();
  render();
  syncCoachToken();
  setInterval(tick, 500);
  refreshAIStatus();
  if (typeof initPWA === "function") initPWA();
}

window.addEventListener("pagehide", flushDB);
document.addEventListener("visibilitychange", () => {
  if (document.visibilityState === "hidden") flushDB();
});

boot();
