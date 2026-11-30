import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";
import { describe, it } from "node:test";
import worker, { collectCameraReadings, getBrtParts } from "../src/index.ts";

const SCHEMA_SQL = readFileSync(new URL("../schema.sql", import.meta.url), "utf8");

/** Minimal in-memory Cloudflare D1 mock backed by node:sqlite so real SQL executes cleanly. */
function createInMemoryD1() {
  const sqlite = new DatabaseSync(":memory:");
  sqlite.exec(SCHEMA_SQL);

  function createStatement(sql, params = []) {
    return {
      bind(...bound) {
        return createStatement(sql, bound);
      },
      async first() {
        const row = sqlite.prepare(sql).get(...params);
        return row ?? null;
      },
      async all() {
        const results = sqlite.prepare(sql).all(...params);
        return { success: true, results };
      },
      async run() {
        const info = sqlite.prepare(sql).run(...params);
        return { success: true, meta: info };
      },
      _execRaw() {
        const stmt = sqlite.prepare(sql);
        const trimmed = sql.trimStart().toUpperCase();
        if (trimmed.startsWith("SELECT")) {
          return { success: true, results: stmt.all(...params) };
        }
        const info = stmt.run(...params);
        return { success: true, results: [], meta: info };
      },
    };
  }

  return {
    sqlite,
    prepare(sql) {
      return createStatement(sql);
    },
    async batch(statements) {
      sqlite.exec("BEGIN");
      try {
        const out = statements.map((st) => st._execRaw());
        sqlite.exec("COMMIT");
        return out;
      } catch (err) {
        sqlite.exec("ROLLBACK");
        throw err;
      }
    },
  };
}

async function reqJson(env, path, init = {}) {
  const res = await worker.fetch(new Request(`https://bandeco.test${path}`, init), env);
  const data = res.status === 204 ? null : await res.json();
  return { status: res.status, data };
}

describe("Bandeco Cloudflare Worker", () => {
  it("supports PUT, idempotent PUT, vote change, DELETE, and O(1) GET /media without double counting", async () => {
    const db = createInMemoryD1();
    const env = { DB: db };
    const mealId = "2026-11-25|ALMOCO";
    const inst1 = "11111111-1111-4111-8111-111111111111";
    const inst2 = "22222222-2222-4222-8222-222222222222";

    // Empty state
    const initial = await reqJson(env, `/media?mealId=${encodeURIComponent(mealId)}&installId=${inst1}`);
    assert.equal(initial.status, 200);
    assert.deepEqual(initial.data, { mealId, pctGostou: 0, votos: 0, meuVoto: null });

    // First vote: Gostei
    const put1 = await reqJson(env, "/voto", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mealId, installId: inst1, gostou: true }),
    });
    assert.equal(put1.status, 200);
    assert.deepEqual(put1.data, { mealId, pctGostou: 100, votos: 1, meuVoto: true });

    // Repeat same vote: must NOT double count
    const putSame = await reqJson(env, "/voto", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mealId, installId: inst1, gostou: true }),
    });
    assert.deepEqual(putSame.data, { mealId, pctGostou: 100, votos: 1, meuVoto: true });

    // Second user votes Ruim
    await reqJson(env, "/voto", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mealId, installId: inst2, gostou: false }),
    });

    const mid = await reqJson(env, `/media?mealId=${encodeURIComponent(mealId)}&installId=${inst1}`);
    assert.deepEqual(mid.data, { mealId, pctGostou: 50, votos: 2, meuVoto: true });

    // Change inst1 vote from true -> false
    const changed = await reqJson(env, "/voto", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mealId, installId: inst1, gostou: false }),
    });
    assert.deepEqual(changed.data, { mealId, pctGostou: 0, votos: 2, meuVoto: false });

    // Change back false -> true
    const changedBack = await reqJson(env, "/voto", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mealId, installId: inst1, gostou: true }),
    });
    assert.deepEqual(changedBack.data, { mealId, pctGostou: 50, votos: 2, meuVoto: true });

    // Undo inst1 vote via DELETE
    const del = await reqJson(
      env,
      `/voto?mealId=${encodeURIComponent(mealId)}&installId=${inst1}`,
      { method: "DELETE" },
    );
    assert.equal(del.status, 200);
    assert.deepEqual(del.data, { mealId, pctGostou: 0, votos: 1, meuVoto: null });

    // Idempotent repeat DELETE
    const delAgain = await reqJson(
      env,
      `/voto?mealId=${encodeURIComponent(mealId)}&installId=${inst1}`,
      { method: "DELETE" },
    );
    assert.deepEqual(delAgain.data, { mealId, pctGostou: 0, votos: 1, meuVoto: null });

    // GET /media without installId
    const noInstall = await reqJson(env, `/media?mealId=${encodeURIComponent(mealId)}`);
    assert.deepEqual(noInstall.data, { mealId, pctGostou: 0, votos: 1, meuVoto: null });
  });

  it("collects camera counts without storing image_jpg_b64 and serves GET /filas/curva", async () => {
    const db = createInMemoryD1();
    const env = { DB: db };

    // 12:10 BRT on 2026-11-24 (Tuesday, diaSemana = 2) -> 15:10 UTC
    const tuesdayLunch = new Date("2026-11-24T15:10:00Z");
    const brt = getBrtParts(tuesdayLunch);
    assert.equal(brt.dateStr, "2026-11-24");
    assert.equal(brt.diaSemana, 2);
    assert.equal(brt.slot15min, "12:00");

    // Seed historical data for RU Tuesday (11:00 current day, 12:00 stale day from last week)
    db.sqlite
      .prepare(
        `INSERT INTO curva_fila (restaurante, dia_semana, slot_15min, soma_pessoas, amostras, hoje_data, hoje_pessoas)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      )
      .run("RU", 2, "11:00", 30, 3, "2026-11-17", 12);
    db.sqlite
      .prepare(
        `INSERT INTO curva_fila (restaurante, dia_semana, slot_15min, soma_pessoas, amostras, hoje_data, hoje_pessoas)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
      )
      .run("RU", 2, "12:00", 100, 2, "2026-11-17", 48);

    const mockFetch = async (url) => {
      const counts = {
        cam_ru_a2: "15",
        cam_ru_b2: "25",
        cam_ra2: "8",
        cam_rs2: "12",
      };
      const key = Object.keys(counts).find((k) => String(url).includes(k));
      return new Response(
        JSON.stringify({
          number_of_people: counts[key],
          last_update: "2026:11:24 12:09:00",
          image_jpg_b64: "/9j/FAKE_BASE64_SHOULD_BE_DISCARDED",
        }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );
    };

    await collectCameraReadings(env, mockFetch, tuesdayLunch);

    // Ensure no image data leaked anywhere in curva_fila
    const rawRows = db.sqlite.prepare("SELECT * FROM curva_fila").all();
    assert.equal(JSON.stringify(rawRows).includes("FAKE_BASE64"), false);

    // Request curve for RU on Tuesday using same "today" date via mocked current date?
    // Since handleGetCurva uses `new Date()`, let's check current BRT date vs seeded date:
    const curva = await reqJson(env, "/filas/curva?restaurante=RU&diaSemana=2");
    assert.equal(curva.status, 200);
    assert.equal(curva.data.restaurante, "RU");
    assert.equal(curva.data.diaSemana, 2);
    assert.equal(curva.data.slots.length, 2);

    const slot11 = curva.data.slots.find((s) => s.horario === "11:00");
    const slot12 = curva.data.slots.find((s) => s.horario === "12:00");
    assert.equal(slot11.mediaHistorica, 10);
    assert.equal(slot11.hojePessoas, null); // stale date 2026-11-17 !== today
    // 100 + (15 + 25) = 140 / 3 = 46.67 -> 47
    assert.equal(slot12.mediaHistorica, 47);
    assert.equal(curva.data.picoDescricao, "12h00 às 12h15");
    assert.equal(curva.data.melhorHorarioDescricao, "11h00");

    // Verify RA & RS were also recorded
    const ra = await reqJson(env, "/filas/curva?restaurante=RA&diaSemana=2");
    assert.equal(ra.data.slots[0].mediaHistorica, 8);
    const rs = await reqJson(env, "/filas/curva?restaurante=RS&diaSemana=2");
    assert.equal(rs.data.slots[0].mediaHistorica, 12);

    // Verify hojePessoas and slotAtual when row matches today's BRT date and current slot
    const nowBrt = getBrtParts(new Date());
    db.sqlite
      .prepare(
        `INSERT INTO curva_fila (restaurante, dia_semana, slot_15min, soma_pessoas, amostras, hoje_data, hoje_pessoas)
         VALUES (?, ?, ?, ?, ?, ?, ?)
         ON CONFLICT(restaurante, dia_semana, slot_15min) DO UPDATE SET
           soma_pessoas = excluded.soma_pessoas,
           amostras = excluded.amostras,
           hoje_data = excluded.hoje_data,
           hoje_pessoas = excluded.hoje_pessoas`,
      )
      .run("RA", nowBrt.diaSemana, nowBrt.slot15min, 20, 2, nowBrt.dateStr, 14);
    const todayCurva = await reqJson(env, `/filas/curva?restaurante=RA&diaSemana=${nowBrt.diaSemana}`);
    const todaySlot = todayCurva.data.slots.find((s) => s.horario === nowBrt.slot15min);
    assert.equal(todaySlot.mediaHistorica, 10);
    assert.equal(todaySlot.hojePessoas, 14);
    assert.equal(todaySlot.slotAtual, true);

    // Validation errors return 400
    const badVote = await reqJson(env, "/voto", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mealId: "", installId: "x", gostou: "yes" }),
    });
    assert.equal(badVote.status, 400);
    const badRest = await reqJson(env, "/filas/curva?restaurante=XX");
    assert.equal(badRest.status, 400);
  });

  it("returns remote config from GET /config", async () => {
    const db = createInMemoryD1();
    const env = { DB: db };
    const res = await reqJson(env, "/config");
    assert.equal(res.status, 200);
    assert.equal(res.data.minSupportedVersion, "1.0.0");
    assert.equal(res.data.bannerAviso, "");
    assert.equal(res.data.precos.ESTUDANTE.refeicao, 3.0);
    assert.equal(res.data.precos.SERVIDOR_ACIMA_4_SM.refeicao, 16.25);
  });

  it("skips RU in curva_fila when only one of the two RU cameras responds and ignores stale cameras", async () => {
    const db = createInMemoryD1();
    const env = { DB: db };
    const tuesdayLunch = new Date("2026-11-24T15:10:00Z");

    const partialFetch = async (url) => {
      if (String(url).includes("cam_ru_b2")) {
        return new Response("upstream error", { status: 500 });
      }
      if (String(url).includes("cam_rs2")) {
        // Stale camera (> 15 min behind 12:10 BRT) must be discarded
        return new Response(
          JSON.stringify({ number_of_people: "42", last_update: "2026:11:24 11:40:00" }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      }
      const counts = { cam_ru_a2: "15", cam_ra2: "6" };
      const key = Object.keys(counts).find((k) => String(url).includes(k));
      return new Response(
        JSON.stringify({ number_of_people: counts[key], last_update: "2026:11:24 12:09:00" }),
        { status: 200, headers: { "Content-Type": "application/json" } },
      );
    };

    await collectCameraReadings(env, partialFetch, tuesdayLunch);

    const ru = await reqJson(env, "/filas/curva?restaurante=RU&diaSemana=2");
    assert.equal(ru.data.slots.length, 0);
    const ra = await reqJson(env, "/filas/curva?restaurante=RA&diaSemana=2");
    assert.equal(ra.data.slots[0].mediaHistorica, 6);
    const rs = await reqJson(env, "/filas/curva?restaurante=RS&diaSemana=2");
    assert.equal(rs.data.slots.length, 0);

    // Rejects invalid mealId or non-UUID installId
    const badMeal = await reqJson(env, "/media?mealId=invalid");
    assert.equal(badMeal.status, 400);
    const badUuid = await reqJson(env, "/voto", {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ mealId: "2026-11-25|ALMOCO", installId: "not-a-uuid", gostou: true }),
    });
    assert.equal(badUuid.status, 400);
  });

  it("ignores Sunday dinner readings since RU, RA, and RS do not serve Sunday dinner", async () => {
    const db = createInMemoryD1();
    const env = { DB: db };
    // 18:00 BRT on Sunday 2026-11-29 (diaSemana = 7) -> 21:00 UTC
    const sundayDinner = new Date("2026-11-29T21:00:00Z");
    let fetchCalls = 0;

    await collectCameraReadings(
      env,
      async () => {
        fetchCalls += 1;
        return new Response(
          JSON.stringify({ number_of_people: "0", last_update: "2026:11:29 17:58:00" }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        );
      },
      sundayDinner,
    );

    assert.equal(fetchCalls, 0);
    const rs = await reqJson(env, "/filas/curva?restaurante=RS&diaSemana=7");
    assert.equal(rs.data.slots.length, 0);
  });
});
