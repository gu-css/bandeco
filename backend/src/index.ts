export interface Env {
  DB: D1Database;
}

type RestauranteSigla = "RU" | "RA" | "RS";

interface ResumoRow {
  positivos: number;
  negativos: number;
}

interface VotoRow {
  gostou: number;
}

interface CurvaRow {
  slot_15min: string;
  soma_pessoas: number;
  amostras: number;
  hoje_data: string | null;
  hoje_pessoas: number | null;
}

interface ConfigRow {
  chave: string;
  valor: string;
}

interface CameraPayload {
  number_of_people?: string | number;
  last_update?: string;
  image_jpg_b64?: string;
}

export interface SlotFilaResponse {
  horario: string;
  mediaHistorica: number;
  hojePessoas: number | null;
  slotAtual: boolean;
}

const VALID_RESTAURANTES = new Set<RestauranteSigla>(["RU", "RA", "RS"]);

const CAMERA_ENDPOINTS = [
  { id: "cam_ru_a2", restaurante: "RU" as const },
  { id: "cam_ru_b2", restaurante: "RU" as const },
  { id: "cam_ra2", restaurante: "RA" as const },
  { id: "cam_rs2", restaurante: "RS" as const },
];

const CAMERA_BASE_URL = "https://webservices.prefeitura.unicamp.br/cameras";

const DEFAULT_PRECOS = {
  ESTUDANTE: { refeicao: 3.0, cafe: 2.0 },
  BOLSISTA: { refeicao: 0.0, cafe: 0.0 },
  SERVIDOR_ATE_4_SM: { refeicao: 10.0, cafe: 3.3 },
  SERVIDOR_ACIMA_4_SM: { refeicao: 16.25, cafe: 5.35 },
  VISITANTE: { refeicao: 21.0, cafe: 7.0 },
};

const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, PUT, DELETE, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
};

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
    },
  });
}

function errorResponse(message: string, status: number): Response {
  return jsonResponse({ error: message }, status);
}

function normalizeRequiredString(value: unknown, maxLen = 128): string | null {
  if (typeof value !== "string") return null;
  const trimmed = value.trim();
  if (trimmed.length === 0 || trimmed.length > maxLen) return null;
  return trimmed;
}

const MEAL_ID_REGEX = /^\d{4}-\d{2}-\d{2}\|(ALMOCO|JANTAR)$/;
const UUID_REGEX = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function normalizeMealId(value: unknown): string | null {
  const s = normalizeRequiredString(value, 32);
  return s && MEAL_ID_REGEX.test(s) ? s : null;
}

function normalizeInstallId(value: unknown): string | null {
  const s = normalizeRequiredString(value, 64);
  return s && UUID_REGEX.test(s) ? s.toLowerCase() : null;
}

const BRT_OFFSET_MS = 3 * 60 * 60 * 1000;
const STALE_CAMERA_MS = 15 * 60 * 1000;

export function isFreshCameraUpdate(lastUpdate: unknown, now: Date = new Date()): boolean {
  if (typeof lastUpdate !== "string") return false;
  const m = lastUpdate.trim().match(/^(\d{4})[:-](\d{2})[:-](\d{2})\s+(\d{2}):(\d{2}):(\d{2})$/);
  if (!m) return false;
  const [, y, mo, d, h, mi, s] = m;
  // Interpreta last_update em BRT (UTC-03) e compara com o instante atual.
  const updatedUtcMs =
    Date.UTC(Number(y), Number(mo) - 1, Number(d), Number(h), Number(mi), Number(s)) + BRT_OFFSET_MS;
  const ageMs = now.getTime() - updatedUtcMs;
  return Number.isFinite(ageMs) && ageMs <= STALE_CAMERA_MS && ageMs >= -5 * 60 * 1000;
}

function buildMediaPayload(
  mealId: string,
  resumo: ResumoRow | undefined | null,
  meuVoto: boolean | null,
) {
  const positivos = Number(resumo?.positivos ?? 0);
  const negativos = Number(resumo?.negativos ?? 0);
  const votos = positivos + negativos;
  const pctGostou = votos > 0 ? Math.round((positivos * 100) / votos) : 0;
  return { mealId, pctGostou, votos, meuVoto };
}

export function getBrtParts(date: Date = new Date()): {
  dateStr: string;
  diaSemana: number;
  slot15min: string;
} {
  const formatter = new Intl.DateTimeFormat("en-CA", {
    timeZone: "America/Sao_Paulo",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
    weekday: "short",
  });

  const parts = new Map<string, string>();
  for (const part of formatter.formatToParts(date)) {
    parts.set(part.type, part.value);
  }

  const year = parts.get("year") ?? "1970";
  const month = parts.get("month") ?? "01";
  const day = parts.get("day") ?? "01";
  const hourRaw = parts.get("hour") ?? "00";
  const hour = hourRaw === "24" ? "00" : hourRaw;
  const minuteNum = Number.parseInt(parts.get("minute") ?? "0", 10);
  const slotMinute = String(Math.floor(minuteNum / 15) * 15).padStart(2, "0");

  const weekdayMap: Record<string, number> = {
    Mon: 1,
    Tue: 2,
    Wed: 3,
    Thu: 4,
    Fri: 5,
    Sat: 6,
    Sun: 7,
  };
  const diaSemana = weekdayMap[parts.get("weekday") ?? "Mon"] ?? 1;

  return {
    dateStr: `${year}-${month}-${day}`,
    diaSemana,
    slot15min: `${hour}:${slotMinute}`,
  };
}

function isMealWindowSlot(slot: string, diaSemana?: number): boolean {
  if (diaSemana === 7 && slot >= "17:30") return false;
  return (slot >= "10:30" && slot <= "14:15") || (slot >= "17:30" && slot <= "19:45");
}

function formatSlotLabel(slot: string): string {
  return slot.replace(":", "h");
}

function addMinutesToSlot(slot: string, minutes: number): string {
  const [hStr, mStr] = slot.split(":");
  const total = Number(hStr) * 60 + Number(mStr) + minutes;
  const hh = String(Math.floor(total / 60) % 24).padStart(2, "0");
  const mm = String(total % 60).padStart(2, "0");
  return `${hh}:${mm}`;
}

export function computeCurvaSummary(slots: SlotFilaResponse[]): {
  picoDescricao: string;
  melhorHorarioDescricao: string;
} {
  if (slots.length === 0) {
    return {
      picoDescricao: "Sem dados",
      melhorHorarioDescricao: "Sem dados",
    };
  }

  let peak = slots[0];
  let best = slots[0];
  for (const slot of slots) {
    if (slot.mediaHistorica > peak.mediaHistorica) peak = slot;
    if (slot.mediaHistorica < best.mediaHistorica) best = slot;
  }

  const picoEnd = addMinutesToSlot(peak.horario, 15);
  return {
    picoDescricao: `${formatSlotLabel(peak.horario)} às ${formatSlotLabel(picoEnd)}`,
    melhorHorarioDescricao: formatSlotLabel(best.horario),
  };
}

async function handleGetMedia(url: URL, env: Env): Promise<Response> {
  const mealId = normalizeMealId(url.searchParams.get("mealId"));
  if (!mealId) {
    return errorResponse("Parâmetro mealId inválido (esperado YYYY-MM-DD|ALMOCO ou JANTAR)", 400);
  }
  const rawInstallId = url.searchParams.get("installId");
  const installId = rawInstallId == null ? null : normalizeInstallId(rawInstallId);

  if (installId) {
    const results = await env.DB.batch<ResumoRow | VotoRow>([
      env.DB.prepare("SELECT positivos, negativos FROM resumo_refeicao WHERE meal_id = ?1").bind(mealId),
      env.DB.prepare("SELECT gostou FROM votos WHERE meal_id = ?1 AND install_id = ?2").bind(
        mealId,
        installId,
      ),
    ]);
    const resumo = results[0]?.results?.[0] as ResumoRow | undefined;
    const votoRow = results[1]?.results?.[0] as VotoRow | undefined;
    const meuVoto = votoRow == null ? null : Number(votoRow.gostou) === 1;
    return jsonResponse(buildMediaPayload(mealId, resumo, meuVoto));
  }

  const resumo = await env.DB.prepare(
    "SELECT positivos, negativos FROM resumo_refeicao WHERE meal_id = ?1",
  )
    .bind(mealId)
    .first<ResumoRow>();
  return jsonResponse(buildMediaPayload(mealId, resumo, null));
}

async function handlePutVoto(request: Request, env: Env): Promise<Response> {
  let payload: unknown;
  try {
    payload = await request.json();
  } catch {
    return errorResponse("JSON inválido", 400);
  }

  if (typeof payload !== "object" || payload === null) {
    return errorResponse("Corpo da requisição inválido", 400);
  }

  const body = payload as Record<string, unknown>;
  const mealId = normalizeMealId(body.mealId);
  const installId = normalizeInstallId(body.installId);
  if (!mealId || !installId || typeof body.gostou !== "boolean") {
    return errorResponse("Campos obrigatórios inválidos: mealId, installId (UUID) e gostou (boolean)", 400);
  }

  const newGostou = body.gostou ? 1 : 0;
  const now = Date.now();

  // Execute delta calculation and upsert in a single D1 batch transaction to avoid double-counting.
  const results = await env.DB.batch<ResumoRow>([
    env.DB.prepare(
      "INSERT INTO resumo_refeicao (meal_id, positivos, negativos) VALUES (?1, 0, 0) ON CONFLICT(meal_id) DO NOTHING",
    ).bind(mealId),
    env.DB.prepare(
      `UPDATE resumo_refeicao
       SET
         positivos = MAX(0, positivos
           + CASE WHEN ?3 = 1 AND NOT EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2) THEN 1 ELSE 0 END
           + CASE WHEN ?3 = 1 AND EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2 AND gostou = 0) THEN 1 ELSE 0 END
           - CASE WHEN ?3 = 0 AND EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2 AND gostou = 1) THEN 1 ELSE 0 END),
         negativos = MAX(0, negativos
           + CASE WHEN ?3 = 0 AND NOT EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2) THEN 1 ELSE 0 END
           + CASE WHEN ?3 = 0 AND EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2 AND gostou = 1) THEN 1 ELSE 0 END
           - CASE WHEN ?3 = 1 AND EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2 AND gostou = 0) THEN 1 ELSE 0 END)
       WHERE meal_id = ?1`,
    ).bind(mealId, installId, newGostou),
    env.DB.prepare(
      `INSERT INTO votos (meal_id, install_id, gostou, updated_at)
       VALUES (?1, ?2, ?3, ?4)
       ON CONFLICT(meal_id, install_id) DO UPDATE SET
         gostou = excluded.gostou,
         updated_at = excluded.updated_at`,
    ).bind(mealId, installId, newGostou, now),
    env.DB.prepare("SELECT positivos, negativos FROM resumo_refeicao WHERE meal_id = ?1").bind(
      mealId,
    ),
  ]);

  const resumo = results[3]?.results?.[0];
  return jsonResponse(buildMediaPayload(mealId, resumo, body.gostou));
}

async function handleDeleteVoto(url: URL, env: Env): Promise<Response> {
  const mealId = normalizeMealId(url.searchParams.get("mealId"));
  const installId = normalizeInstallId(url.searchParams.get("installId"));
  if (!mealId || !installId) {
    return errorResponse("Parâmetros mealId e installId (UUID) são obrigatórios", 400);
  }

  const results = await env.DB.batch<ResumoRow>([
    env.DB.prepare(
      `UPDATE resumo_refeicao
       SET
         positivos = MAX(0, positivos - CASE WHEN EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2 AND gostou = 1) THEN 1 ELSE 0 END),
         negativos = MAX(0, negativos - CASE WHEN EXISTS (SELECT 1 FROM votos WHERE meal_id = ?1 AND install_id = ?2 AND gostou = 0) THEN 1 ELSE 0 END)
       WHERE meal_id = ?1`,
    ).bind(mealId, installId),
    env.DB.prepare("DELETE FROM votos WHERE meal_id = ?1 AND install_id = ?2").bind(
      mealId,
      installId,
    ),
    env.DB.prepare("SELECT positivos, negativos FROM resumo_refeicao WHERE meal_id = ?1").bind(
      mealId,
    ),
  ]);

  const resumo = results[2]?.results?.[0];
  return jsonResponse(buildMediaPayload(mealId, resumo, null));
}

async function handleGetCurva(url: URL, env: Env, now: Date = new Date()): Promise<Response> {
  const restRaw = normalizeRequiredString(url.searchParams.get("restaurante"), 8)?.toUpperCase();
  if (!restRaw || !VALID_RESTAURANTES.has(restRaw as RestauranteSigla)) {
    return errorResponse("Parâmetro restaurante deve ser RU, RA ou RS", 400);
  }

  const brt = getBrtParts(now);
  const diaParam = url.searchParams.get("diaSemana");
  const diaSemana = diaParam === null ? brt.diaSemana : Number(diaParam);
  if (!Number.isInteger(diaSemana) || diaSemana < 1 || diaSemana > 7) {
    return errorResponse("Parâmetro diaSemana deve ser um inteiro entre 1 e 7", 400);
  }

  const { results } = await env.DB.prepare(
    `SELECT slot_15min, soma_pessoas, amostras, hoje_data, hoje_pessoas
     FROM curva_fila
     WHERE restaurante = ?1 AND dia_semana = ?2
     ORDER BY slot_15min ASC`,
  )
    .bind(restRaw, diaSemana)
    .all<CurvaRow>();

  const slots: SlotFilaResponse[] = (results ?? []).map((row) => ({
    horario: row.slot_15min,
    mediaHistorica: row.amostras > 0 ? Math.round(row.soma_pessoas / row.amostras) : 0,
    hojePessoas: row.hoje_data === brt.dateStr ? row.hoje_pessoas : null,
    slotAtual: diaSemana === brt.diaSemana && row.slot_15min === brt.slot15min,
  }));

  const summary = computeCurvaSummary(slots);
  return jsonResponse({
    restaurante: restRaw,
    diaSemana,
    slots,
    ...summary,
  });
}

async function handleGetConfig(env: Env): Promise<Response> {
  const { results } = await env.DB.prepare("SELECT chave, valor FROM remote_config").all<ConfigRow>();
  const map = new Map<string, string>();
  for (const row of results ?? []) {
    map.set(row.chave, row.valor);
  }

  let precos = DEFAULT_PRECOS;
  const precosRaw = map.get("precos");
  if (precosRaw) {
    try {
      const parsed = JSON.parse(precosRaw);
      if (typeof parsed === "object" && parsed !== null) {
        precos = parsed;
      }
    } catch {
      // Fallback to default prices if remote_config holds malformed JSON.
    }
  }

  return jsonResponse({
    minSupportedVersion: map.get("minSupportedVersion") ?? "1.0.0",
    bannerAviso: map.get("bannerAviso") ?? "",
    precos,
  });
}

export async function collectCameraReadings(
  env: Env,
  fetchFn: typeof fetch = fetch,
  now: Date = new Date(),
): Promise<void> {
  const brt = getBrtParts(now);
  if (!isMealWindowSlot(brt.slot15min, brt.diaSemana)) {
    return;
  }

  const restaurantesAbertos = new Set<RestauranteSigla>(
    brt.diaSemana === 6 || brt.diaSemana === 7 ? ["RS"] : ["RU", "RA", "RS"],
  );

  const cacheBust = now.getTime();
  const endpoints = CAMERA_ENDPOINTS.filter((cam) => restaurantesAbertos.has(cam.restaurante));
  const responses = await Promise.allSettled(
    endpoints.map(async (cam) => {
      const res = await fetchFn(`${CAMERA_BASE_URL}/${cam.id}.json?data=${cacheBust}`, {
        headers: { Accept: "application/json" },
      });
      if (!res.ok) {
        throw new Error(`HTTP ${res.status} for ${cam.id}`);
      }
      const data = (await res.json()) as CameraPayload;
      // Discard image_jpg_b64 immediately; ignore stale (> 15 min) or malformed readings.
      if (!isFreshCameraUpdate(data.last_update, now)) {
        throw new Error(`Stale or invalid last_update for ${cam.id}`);
      }
      const count = Number.parseInt(String(data.number_of_people ?? ""), 10);
      if (!Number.isFinite(count) || count < 0) {
        throw new Error(`Invalid number_of_people for ${cam.id}`);
      }
      return { restaurante: cam.restaurante, count };
    }),
  );

  // RU has two cameras (entrance + internal queue); only record RU when both cameras succeed.
  const expectedCounts = new Map<RestauranteSigla, number>([
    ["RU", 2],
    ["RA", 1],
    ["RS", 1],
  ]);
  const readings = new Map<RestauranteSigla, { total: number; ok: number }>();
  for (const outcome of responses) {
    if (outcome.status !== "fulfilled") continue;
    const { restaurante, count } = outcome.value;
    const current = readings.get(restaurante) ?? { total: 0, ok: 0 };
    readings.set(restaurante, { total: current.total + count, ok: current.ok + 1 });
  }

  const completeTotals = Array.from(readings.entries()).filter(
    ([restaurante, reading]) => reading.ok === expectedCounts.get(restaurante),
  );
  if (completeTotals.length === 0) return;

  const statements = completeTotals.map(([restaurante, reading]) =>
    env.DB.prepare(
      `INSERT INTO curva_fila (restaurante, dia_semana, slot_15min, soma_pessoas, amostras, hoje_data, hoje_pessoas)
       VALUES (?1, ?2, ?3, ?4, 1, ?5, ?4)
       ON CONFLICT(restaurante, dia_semana, slot_15min) DO UPDATE SET
         soma_pessoas = curva_fila.soma_pessoas + excluded.soma_pessoas,
         amostras = curva_fila.amostras + 1,
         hoje_data = excluded.hoje_data,
         hoje_pessoas = excluded.hoje_pessoas`,
    ).bind(restaurante, brt.diaSemana, brt.slot15min, reading.total, brt.dateStr),
  );

  await env.DB.batch(statements);
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    try {
      if (url.pathname === "/media" && request.method === "GET") {
        return await handleGetMedia(url, env);
      }
      if (url.pathname === "/voto" && request.method === "PUT") {
        return await handlePutVoto(request, env);
      }
      if (url.pathname === "/voto" && request.method === "DELETE") {
        return await handleDeleteVoto(url, env);
      }
      if (url.pathname === "/filas/curva" && request.method === "GET") {
        return await handleGetCurva(url, env);
      }
      if (url.pathname === "/config" && request.method === "GET") {
        return await handleGetConfig(env);
      }
      if (url.pathname === "/media" || url.pathname === "/voto" || url.pathname === "/filas/curva" || url.pathname === "/config") {
        return errorResponse("Método não permitido", 405);
      }
      return errorResponse("Rota não encontrada", 404);
    } catch (err) {
      console.error("Worker error:", err);
      return errorResponse("Erro interno do servidor", 500);
    }
  },

  async scheduled(controller: ScheduledController, env: Env, ctx: ExecutionContext): Promise<void> {
    const scheduledDate = controller?.scheduledTime ? new Date(controller.scheduledTime) : new Date();
    ctx.waitUntil(collectCameraReadings(env, fetch, scheduledDate));
  },
};
