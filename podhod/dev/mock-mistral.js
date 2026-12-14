const http = require("http");
const fs = require("fs");

// Минимальная заглушка Mistral chat/completions для проверки прокси без реального ключа.
const capture = process.env.CAPTURE || __dirname + "/mock-request.json";

http.createServer((req, res) => {
  if (req.method === "POST" && req.url === "/v1/chat/completions"){
    let body = "";
    req.on("data", (chunk) => { body += chunk; });
    req.on("end", () => {
      try { fs.writeFileSync(capture, body); } catch (e) {}
      let payload = {};
      try { payload = JSON.parse(body); } catch (e) {}

      const answer = [
        "Итог: за неделю одна тренировка и 480 кг тоннажа, это старт, а не провал.",
        "Что работает: база заложена, подходы записаны с весом и повторами, есть с чем работать дальше.",
        "Что подтянуть: одной тренировки мало, добавь вторую и распредели нагрузку на спину и ноги.",
        "Следующая тренировка: приседания со штангой 3×8, жим ногами 3×10, разгибание ног 3×12, отдых 2 минуты."
      ].join("\n\n");

      res.writeHead(200, {"Content-Type": "application/json"});
      res.end(JSON.stringify({
        id: "mock-1",
        model: payload.model || "mock",
        choices: [{index: 0, message: {role: "assistant", content: answer}, finish_reason: "stop"}],
        usage: {prompt_tokens: 420, completion_tokens: 90, total_tokens: 510}
      }));
    });
    return;
  }
  res.writeHead(404, {"Content-Type": "application/json"});
  res.end(JSON.stringify({error: "not found"}));
}).listen(8799, "127.0.0.1", () => console.log("mock mistral: http://127.0.0.1:8799"));
