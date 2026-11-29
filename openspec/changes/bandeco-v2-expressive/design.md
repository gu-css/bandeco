# Design

## Context

See [proposal.md](./proposal.md) for motivation and capability boundaries, and `specs/*/spec.md` for behavioral contracts.
The new application lives in `/home/gustavo/Documentos/Projetos/bandeco` as a standalone Android + Cloudflare Worker repository (independent from the legacy `../reuni` monorepo, while reusing the empirically verified Unicamp API contracts from `../reuni/apps/bandeco/AGENTS.md` and `Documentacao_API_app.md`).

Visual source of truth in Figma:
- **File**: `https://www.figma.com/design/jeV0komczKE6ILNOerajhE`
- **Page 2 (`9:12`)**: Complete M3 Expressive Specification (13 screens, widgets, and notifications)
- **Page 3 (`29:12`)**: Interactive Clickable Prototype (46 wired reactions)

## Goals / Non-Goals

**Goals:**
- Standalone, single-module Android app (`:app`) with zero coupling to external monorepo modules so builds, GitHub Actions CI/CD, and subagent parallelization are fast and self-contained.
- Material 3 Expressive design system (`ui/theme`) implementing connected surface groups (`22dp`/`6dp`), Plus Jakarta Sans display typography + Roboto body typography, and full Light (`#F6F3E9` Creme) / Dark (`#252923` Carvão) / Material You support.
- Zero-cold-start, $0/month Cloudflare Worker + D1 backend (`backend/`) that serves meal ratings, historical queue curves via a 5-minute Cron Trigger, and remote configuration within Cloudflare Free Tier limits (O(1) indexed row reads).
- File-isolated package architecture so `/teamwork` subagents can implement backend, domain/data, Home/Sheets UI, and Widgets/Settings in parallel without file collisions.

**Non-Goals:**
- DAC/SIGA academic portal integration or WebView scraping.
- Location (`ACCESS_FINE_LOCATION`) or Bluetooth (`BLUETOOTH_SCAN`) permissions.
- Background balance-drop polling (`VotoPollWorker`) to gate voting.

## Decisions

### 1. Standalone Repository Layout vs. Monorepo Dependency
- **Decision**: Build a self-contained repository in `/home/gustavo/Documentos/Projetos/bandeco` containing `:app` (Android), `backend/` (Cloudflare Worker + D1), and `.github/workflows/`.
- **Rationale**: The user wants to start from scratch and distribute via GitHub Releases. Inlining the few necessary theme tokens (`MarcaBandeco`, `EncryptedPrefs`) directly into `:app/src/main/java/br/unicamp/bandeco/core/` and `ui/theme/` eliminates cross-repo Gradle dependencies and allows GitHub Actions to build the APK out of the box.
- **Alternatives considered**: Keeping `:shared:design` from `../reuni` — rejected because `SecaoCard` and the old dashboard conventions were the main source of the generic stacked-card look.

### 2. Package Structure Designed for Parallel Subagents (`/teamwork`)
```
bandeco/
├── app/
│   └── src/main/java/br/unicamp/bandeco/
│       ├── core/
│       │   ├── datastore/      # Preferences DataStore (Configuracoes, cache saldo, votos locais)
│       │   ├── security/       # Keystore EncryptedSharedPreferences (RA + SHA-512 Base64)
│       │   ├── util/           # TextoCardapio, RefeicaoTexto, HashSenha, LotacaoFila
│       │   └── update/         # GitHubReleaseUpdater (DownloadManager + PackageInstaller)
│       ├── domain/
│       │   ├── model/          # DiaCardapio, Refeicao, Restaurante, Cartao, CurvaFila, MediaVoto
│       │   ├── menu/           # CardapioParser, FocoRefeicao (pure Kotlin, 100% unit-tested)
│       │   └── saldo/          # SaldoSyncPolicy, SaldoAvisoPolicy
│       ├── data/
│       │   ├── remote/         # CardapioApi, CameraApi, SaldoApi, BandecoBackendApi, GitHubApi
│       │   ├── local/          # Room (BandecoDatabase, CardapioDao)
│       │   ├── repository/     # MenuRepository, CameraRepository, CardRepository, RatingRepository
│       │   └── worker/         # MenuNotifierWorker, SaldoSyncWorker, VotoSyncWorker
│       ├── di/                 # Hilt NetworkModule (5 qualified Retrofits, strict TLS)
│       └── ui/
│           ├── theme/          # BandecoTheme, PlusJakartaSans/Roboto Typography, ConnectedShapes
│           ├── home/           # HomeEditorialScreen, SymmetricMainDishes, BentoGrid, FloatingVoteBar
│           ├── sheets/         # QueueCamerasSheet (with QueueCurveChart), RaPassSheet, RaLoginSheet
│           ├── onboarding/     # ExpressiveOnboardingScreen (2 steps, unified cards)
│           ├── settings/       # ConnectedSettingsScreen (TimeChip + M3 Switch), AboutScreen
│           └── widget/         # BandecoGlanceWidget (2x2, 4x2, 4x3 with VoteActionCallback)
├── backend/                    # Cloudflare Worker + D1 (SQLite at the Edge)
│   ├── wrangler.toml           # D1 binding + Cron Trigger `*/5 13-17,20-23 * * *` (UTC -> BRT meal windows)
│   ├── schema.sql              # Tables: votos, resumo_refeicao, leituras_fila, curva_fila, remote_config
│   └── src/index.ts            # Routes: GET /media, PUT /voto, DELETE /voto, GET /filas/curva, GET /config + scheduled()
└── .github/workflows/
    ├── ci.yml                  # Unit tests + assembleDebug + worker typecheck
    ├── release.yml             # Signed APK build + GitHub Release upload on tag v*
    └── api-smoke-test.yml      # Daily cron checking Unicamp endpoints
```

### 3. Cloudflare D1 Schema Optimized for Free Tier (O(1) Row Reads)
- **Decision**: Pre-aggregate vote counts in `resumo_refeicao` and 15-minute queue averages in `curva_fila` on write/cron rather than running `GROUP BY` scans on every read.
- **Rationale**: Cloudflare D1 Free Tier allows 5,000,000 rows read/day, counting *scanned* rows. Pre-aggregated tables ensure `GET /media` scans 1 row (by primary key `meal_id`) and `GET /filas/curva` scans at most 16 rows (by composite primary key `(restaurante, dia_semana, slot_15min)`).
- **Schema (`backend/schema.sql`)**:
  ```sql
  CREATE TABLE IF NOT EXISTS votos (
    meal_id TEXT NOT NULL,
    install_id TEXT NOT NULL,
    gostou INTEGER NOT NULL, -- 1 = Gostei, 0 = Ruim
    updated_at INTEGER NOT NULL,
    PRIMARY KEY (meal_id, install_id)
  );

  CREATE TABLE IF NOT EXISTS resumo_refeicao (
    meal_id TEXT PRIMARY KEY,
    positivos INTEGER NOT NULL DEFAULT 0,
    negativos INTEGER NOT NULL DEFAULT 0
  );

  CREATE TABLE IF NOT EXISTS curva_fila (
    restaurante TEXT NOT NULL, -- 'RU', 'RA', 'RS'
    dia_semana INTEGER NOT NULL, -- 1 (Seg) .. 7 (Dom)
    slot_15min TEXT NOT NULL, -- '10:30', '10:45', ..., '19:45'
    soma_pessoas INTEGER NOT NULL DEFAULT 0,
    amostras INTEGER NOT NULL DEFAULT 0,
    hoje_data TEXT,
    hoje_pessoas INTEGER,
    PRIMARY KEY (restaurante, dia_semana, slot_15min)
  );
  ```

### 4. Open-Window Optimistic Voting with Undo (`PUT /voto` & `DELETE /voto`)
- **Decision**: Eliminate all background balance polling (`VotoPollWorker`) and invitation state machines. Voting is available to everyone whenever `VotoJanela.abertaAgora(agora, horariosDoDia)` is true (from earliest restaurant opening until 30 minutes after latest closing).
- **Rationale**: In the legacy app, background WorkManager throttling caused missed invitations for paying students while unauthenticated users could already vote freely. With open-window optimistic voting:
  1. Tapping `Gostei` or `Ruim` writes the vote immediately to local DataStore (`meuVoto_$mealId`), updates the UI in `0 ms` to `"✓ Voto enviado · XX% (N) [Desfazer]"`, and fires `PUT /voto`.
  2. Tapping `Desfazer` clears `meuVoto_$mealId`, restores the symmetric `[👍 Gostei] [👎 Ruim]` buttons, and fires `DELETE /voto`.
  3. If offline, `VotoSyncWorker` (with `NetworkType.CONNECTED`) flushes the latest desired state for `mealId`.

## Risks / Trade-offs

- **[Risk] Unicamp camera count oscillation between frames (e.g., 11 → 5 → 11)** → **Mitigation**: For the live badge on the Home screen and camera sheet, display the raw level honestly (`Vazio`/`Tranquilo`/`Moderado`/`Cheio`/`Lotado`), while the Cloudflare Cron Trigger averages readings falling within the same 15-minute slot (`soma_pessoas / amostras`) to produce a smooth historical curve.
- **[Risk] Sistcorp `ConsultaSaldo` slow response (~3–7s on valid credentials)** → **Mitigation**: Configure `@SistcorpRetrofit` with a 25s read timeout, always render cached balance immediately on app/widget launch, and show a non-blocking progress indicator during manual `"↻ Atualizar"` in the RA Pass Bottom Sheet.
- **[Risk] AGP 9 built-in Kotlin plugin conflict** → **Mitigation**: Do not apply `org.jetbrains.kotlin.android` when using AGP 9.x (mirroring the verified setup in `../reuni/gradle/libs.versions.toml`).
