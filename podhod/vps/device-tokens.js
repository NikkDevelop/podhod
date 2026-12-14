#!/usr/bin/env node
/**
 * Управление токенами устройств для тренера.
 *
 *   node vps/device-tokens.js add "Xiaomi 13T"
 *   node vps/device-tokens.js list
 *   node vps/device-tokens.js revoke <id>
 *   node vps/device-tokens.js rotate <id>
 *
 * В файле лежат только SHA-256 хеши токенов. Сам токен показывается один раз
 * при создании и больше нигде не хранится.
 */
const crypto = require("crypto");
const fs = require("fs");
const path = require("path");
const { execFileSync } = require("child_process");

const file = process.env.DEVICE_TOKENS_FILE || path.join(__dirname, "..", ".device-tokens.json");

function load() {
  try {
    const parsed = JSON.parse(fs.readFileSync(file, "utf8"));
    if (Array.isArray(parsed.devices)) return parsed.devices;
  } catch (e) {}
  return [];
}

function save(devices) {
  const temp = file + ".tmp";
  fs.writeFileSync(temp, JSON.stringify({ devices }, null, 2), { mode: 0o600 });
  fs.renameSync(temp, file);
  try { fs.chmodSync(file, 0o600); } catch (e) {}
  try { execFileSync("chown", ["podhod:podhod", file], { stdio: "ignore" }); } catch (e) {}
}

function hash(token) {
  return crypto.createHash("sha256").update(token).digest("hex");
}

function newToken() {
  return "pdk_" + crypto.randomBytes(24).toString("hex");
}

function newId(devices) {
  const used = new Set(devices.map((d) => String(d.id)));
  for (let i = 0; i < 50; i++) {
    const id = crypto.randomBytes(4).toString("hex");
    if (!used.has(id)) return id;
  }
  throw new Error("не удалось подобрать id");
}

function find(devices, id) {
  const found = devices.find((d) => String(d.id) === String(id));
  if (!found) {
    console.error("нет устройства с id " + id);
    console.error("список: node vps/device-tokens.js list");
    process.exit(1);
  }
  return found;
}

function usage() {
  console.log("использование:");
  console.log("  node vps/device-tokens.js add \"Имя устройства\"");
  console.log("  node vps/device-tokens.js list");
  console.log("  node vps/device-tokens.js revoke <id>");
  console.log("  node vps/device-tokens.js rotate <id>");
}

const [command, argument] = process.argv.slice(2);
const devices = load();

switch (command) {
  case "add": {
    const label = String(argument || "устройство").slice(0, 60);
    const token = newToken();
    const id = newId(devices);
    devices.push({
      id,
      label,
      hash: hash(token),
      createdAt: new Date().toISOString(),
      revokedAt: null,
      lastUsedAt: null
    });
    save(devices);
    console.log("устройство: " + id + " (" + label + ")");
    console.log("токен: " + token);
    console.log("вставь его в настройках приложения. повторно он не показывается.");
    break;
  }
  case "list": {
    if (!devices.length) {
      console.log("пусто: устройства не добавлены, работает запасной общий токен");
      break;
    }
    for (const device of devices) {
      const state = device.revokedAt ? "отозван " + device.revokedAt : "активен";
      console.log(
        [
          String(device.id).padEnd(10),
          state.padEnd(28),
          "создан: " + String(device.createdAt || "-"),
          "последний вход: " + String(device.lastUsedAt || "-"),
          "(" + String(device.label || "") + ")"
        ].join(" ")
      );
    }
    break;
  }
  case "revoke": {
    const device = find(devices, argument);
    if (device.revokedAt) {
      console.log("уже отозван: " + device.revokedAt);
      break;
    }
    device.revokedAt = new Date().toISOString();
    save(devices);
    console.log("отозван: " + device.id + " (" + device.label + ")");
    break;
  }
  case "rotate": {
    const device = find(devices, argument);
    const token = newToken();
    device.hash = hash(token);
    device.revokedAt = null;
    device.rotatedAt = new Date().toISOString();
    save(devices);
    console.log("новый токен для " + device.id + " (" + device.label + ")");
    console.log("токен: " + token);
    break;
  }
  default:
    usage();
    process.exit(command ? 1 : 0);
}
