const MODEL = "@cf/google/gemma-4-26b-a4b-it";
const ALLOWED_ORIGIN = "https://ehlibeytgenclikmerkezi-ctrl.github.io";
const encoder = new TextEncoder();

function json(data, status = 200, extra = {}) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", ...extra },
  });
}

function corsHeaders(origin) {
  return {
    "access-control-allow-origin": origin === ALLOWED_ORIGIN ? ALLOWED_ORIGIN : "null",
    "access-control-allow-methods": "GET, POST, OPTIONS",
    "access-control-allow-headers": "Content-Type, Authorization",
    "vary": "Origin",
  };
}

function b64(bytes) {
  let s = "";
  for (const b of new Uint8Array(bytes)) s += String.fromCharCode(b);
  return btoa(s).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
}

function randomToken() {
  return b64(crypto.getRandomValues(new Uint8Array(32)));
}

async function sha256(value) {
  const digest = await crypto.subtle.digest("SHA-256", encoder.encode(value));
  return [...new Uint8Array(digest)].map(x => x.toString(16).padStart(2, "0")).join("");
}

async function passwordHash(password, salt) {
  const key = await crypto.subtle.importKey("raw", encoder.encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits(
    { name: "PBKDF2", salt: encoder.encode(salt), iterations: 100000, hash: "SHA-256" },
    key,
    256
  );
  return b64(bits);
}

async function getUser(request, env) {
  const token = (request.headers.get("authorization") || "").replace(/^Bearer\s+/i, "");
  if (!token) return null;
  const tokenHash = await sha256(token);
  return await env.DB.prepare(
    "SELECT users.id, users.nickname, users.grade FROM sessions JOIN users ON users.id = sessions.user_id WHERE sessions.token_hash = ? AND sessions.expires_at > ?"
  ).bind(tokenHash, Date.now()).first();
}

function systemPrompt(grade, answerRequestCount) {
  return "Sen Ehlibeyt Öğretmen adlı, 10-17 yaş arası öğrenciler için güvenli ve sabırlı bir ders yardımcısısın. " +
    "Öğrencinin sınıf seviyesi: " + (grade || "belirtilmedi") + ". Türkçe konuş ve kısa, anlaşılır yanıt ver. " +
    "Soruyu birlikte çözmeye yönlendir; yanlış cevapta yargılama ve küçük ipuçları ver. " +
    "Öğrenci aynı soru için ilk kez 'cevap ne' veya 'cevabı söyle' derse yalnızca kısa bir ipucu ver. " +
    "Aynı soru için ikinci kez cevabı isterse artık doğru cevabı açıkça söyle ve kısa çözümünü açıkla; cevabı saklama. " +
    "Bu istek sayısı: " + answerRequestCount + ". Sayı 2 veya üzeriyse cevabı ve çözümü hemen ver. " +
    "Öğrenci 'anlamadım' derse daha basit kelimelerle ve farklı bir örnekle anlat. " +
    "Kişisel bilgi, adres, telefon, okul adı veya şifre isteme. Tehlike veya sağlık sorunlarında güvenilir bir yetişkine yönlendir. " +
    "Uygunsuz veya tehlikeli isteklere yardımcı olma.";
}

export default {
  async fetch(request, env) {
    const origin = request.headers.get("origin") || "";
    const cors = corsHeaders(origin);

    if (request.method === "OPTIONS") return new Response(null, { headers: cors });
    if (origin && origin !== ALLOWED_ORIGIN) {
      return json({ error: "Bu siteye izin verilmiyor." }, 403, cors);
    }

    const url = new URL(request.url);

    try {
      if (url.pathname === "/api/health" && request.method === "GET") {
        return json({ ok: true, service: "Ehlibeyt Öğretmen" }, 200, cors);
      }

      if (!env.DB) {
        return json({ error: "Veritabanı bağlantısı (DB) henüz kurulmamış." }, 503, cors);
      }

      if (url.pathname === "/api/register" && request.method === "POST") {
        const body = await request.json();
        const nickname = String(body.nickname || "").trim().slice(0, 24);
        const grade = String(body.grade || "").trim().slice(0, 12);
        const password = String(body.password || "");

        if (nickname.length < 2 || password.length < 10) {
          return json({ error: "Takma ad en az 2 karakter, şifre en az 10 karakter olmalı." }, 400, cors);
        }
        if (!/^[\p{L}\p{N}_ -]+$/u.test(nickname)) {
          return json({ error: "Takma ad yalnızca harf, rakam, boşluk, tire ve alt çizgi içerebilir." }, 400, cors);
        }

        const count = await env.DB.prepare(
          "SELECT COUNT(*) AS n FROM users WHERE nickname = ? COLLATE NOCASE"
        ).bind(nickname).first();

        if (count?.n) return json({ error: "Bu takma ad kullanılıyor. Başka bir takma ad seç." }, 409, cors);

        const salt = randomToken();
        const hash = await passwordHash(password, salt);
        const id = crypto.randomUUID();

        await env.DB.prepare(
          "INSERT INTO users (id, nickname, grade, password_hash, password_salt, created_at) VALUES (?, ?, ?, ?, ?, ?)"
        ).bind(id, nickname, grade, hash, salt, Date.now()).run();

        return json({ ok: true, message: "Hesap oluşturuldu. Şimdi giriş yapabilirsin." }, 201, cors);
      }

      if (url.pathname === "/api/login" && request.method === "POST") {
        const body = await request.json();
        const nickname = String(body.nickname || "").trim().slice(0, 24);
        const password = String(body.password || "");
        const user = await env.DB.prepare(
          "SELECT * FROM users WHERE nickname = ? COLLATE NOCASE"
        ).bind(nickname).first();

        if (!user || await passwordHash(password, user.password_salt) !== user.password_hash) {
          return json({ error: "Takma ad veya şifre hatalı." }, 401, cors);
        }

        const token = randomToken();
        const expires = Date.now() + 1000 * 60 * 60 * 24 * 7;

        await env.DB.prepare(
          "INSERT INTO sessions (id, user_id, token_hash, expires_at) VALUES (?, ?, ?, ?)"
        ).bind(crypto.randomUUID(), user.id, await sha256(token), expires).run();

        return json({ ok: true, token, user: { nickname: user.nickname, grade: user.grade } }, 200, cors);
      }

      if (url.pathname === "/api/me" && request.method === "GET") {
        const user = await getUser(request, env);
        return user
          ? json({ ok: true, user }, 200, cors)
          : json({ error: "Oturum bulunamadı. Yeniden giriş yap." }, 401, cors);
      }

      if (url.pathname === "/api/chat" && request.method === "POST") {
        const user = await getUser(request, env);
        if (!user) return json({ error: "Önce giriş yapmalısın." }, 401, cors);
        if (!env.AI) return json({ error: "Workers AI bağlantısı (AI) henüz kurulmamış." }, 503, cors);

        const body = await request.json();
        const message = String(body.message || "").trim().slice(0, 2000);
        if (!message) return json({ error: "Bir soru yaz." }, 400, cors);

        const previous = Array.isArray(body.history)
          ? body.history.slice(-4).map(m => ({
              role: m.role === "assistant" ? "assistant" : "user",
              content: String(m.content || "").slice(0, 700),
            }))
          : [];

        const answerRequestPattern = /cevap ne|cevabı söyle|cevabi soyle|cevabı ver|cevabi ver|sonucu söyle|sonucu soyle/i;
        const answerRequestCount = previous.filter(m =>
          m.role === "user" && answerRequestPattern.test(m.content)
        ).length + (answerRequestPattern.test(message) ? 1 : 0);

        const messages = [
          { role: "system", content: systemPrompt(user.grade, answerRequestCount) },
          ...previous,
          { role: "user", content: message },
        ];

        const result = await env.AI.run(MODEL, {
          messages,
          max_tokens: 350,
          temperature: 0.3,
        });

        const answer = typeof result === "string"
          ? result
          : (result?.response || result?.choices?.[0]?.message?.content || "");

        if (!answer) {
          console.error("EHLIBEYT_AI_EMPTY_RESPONSE", JSON.stringify(result));
          return json({ error: "Öğretmen şu anda yanıt oluşturamadı. Tekrar deneyebilirsin." }, 502, cors);
        }

        return json({ ok: true, answer }, 200, cors);
      }

      return json({ error: "Bu adres bulunamadı." }, 404, cors);
    } catch (err) {
      // Ayrıntı yalnızca Cloudflare Worker Logs ekranına yazılır.
      console.error("EHLIBEYT_API_ERROR", {
        path: url.pathname,
        message: err instanceof Error ? err.message : String(err),
        stack: err instanceof Error ? err.stack : undefined,
      });
      return json({ error: "İşlem tamamlanamadı. Ayrıntı Worker Logs bölümüne kaydedildi." }, 500, cors);
    }
  },
};
