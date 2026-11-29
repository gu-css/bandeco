# bandeco. (v2 — Material 3 Expressive)

App Android nativo em **Jetpack Compose + Material 3 Expressive** para acompanhar o cardápio, filas ao vivo com curva histórica, saldo do cartão RA e avaliação das refeições nos restaurantes universitários da **UNICAMP** (RU, RA e RS).

- **Design & Protótipo no Figma**: [bandeco. M3 Expressive](https://www.figma.com/design/jeV0komczKE6ILNOerajhE) · [Protótipo interativo](https://www.figma.com/proto/jeV0komczKE6ILNOerajhE?page-id=29%3A12&node-id=29-69&starting-point-node-id=29-69)

## Arquitetura

- **App Android (`app/`)**:
  - **UI Editorial M3 Expressive (`ui/home/`, `ui/sheets/`, `ui/settings/`, `ui/onboarding/`)**: tela inicial única sem cards empilhados, par conectado simétrico **Tradicional / Vegano** (`22dp / 6dp`), Bento Grid 2×2 para acompanhamentos com destaque de variantes veganas, faixa compacta `RU · RA · RS` e pílula de saldo que abrem `ModalBottomSheet`s.
  - **Votação aberta e otimista**: qualquer pessoa pode avaliar durante o horário de funcionamento (+30 min após fechamento), sem permissões de localização ou Bluetooth. Toque único com morph instantâneo e botão `Desfazer`, sincronizado via `VotoSyncWorker` quando offline.
  - **Glance Widgets & SystemUI (`ui/widget/`, `core/notifications/`)**: widget responsivo (`2×2`, `4×2`, `4×3`) com voto 1-toque e notificações nativas `BigTextStyle` (sem `RemoteViews` customizado).
  - **Segurança & Privacidade (`core/security/`, `di/NetworkModule.kt`)**: RA + hash `Base64(SHA-512)` armazenados apenas localmente via `EncryptedSharedPreferences` (Android Keystore), validação TLS estrita, zero rastreadores.
  - **Auto-update (`core/update/`)**: checagem periódica (24h) em GitHub Releases (`releases/latest`) e download via `DownloadManager`.
- **Backend Serverless (`backend/`)**:
  - **Cloudflare Workers + D1** (`backend/src/index.ts`, `backend/schema.sql`) com endpoints `GET /media`, `PUT /voto`, `DELETE /voto`, `GET /filas/curva` e `GET /config`.
  - **Cron Trigger (5 min)**: coleta apenas `number_of_people` das 4 câmeras da Prefeitura (`cam_ru_a2`, `cam_ru_b2`, `cam_ra2`, `cam_rs2`), descartando `image_jpg_b64`, para construir a curva histórica de lotação em slots de 15 min por dia da semana.
- **CI/CD (`.github/workflows/`)**:
  - `ci.yml`: testes unitários + `assembleDebug`.
  - `release.yml`: build de APK assinado em tags `v*` com publicação automática no GitHub Releases.
  - `api-smoke-test.yml`: verificação diária dos contratos das APIs da UNICAMP.

## Como compilar o app Android

Requisitos: **JDK 17** e **Android SDK (API 37)**.

1. Aponte o caminho do Android SDK em `local.properties`:
   ```properties
   sdk.dir=/caminho/para/Android/Sdk
   ```
2. Execute os testes unitários e gere o APK debug:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```

## Deploy do Backend (Cloudflare Workers + D1)

Requisitos: Node.js 20+ e conta Cloudflare autenticada (`npx wrangler login`).

```bash
cd backend
npm install

# 1. Criar o banco D1 (primeira vez) e colar o database_id em backend/wrangler.toml
npx wrangler d1 create bandeco-db

# 2. Aplicar o schema SQL no D1 remoto
npx wrangler d1 execute bandeco-db --remote --file=./schema.sql

# 3. Rodar os testes do Worker
npm test

# 4. Publicar o Worker (inclui o Cron Trigger de 5 min)
npx wrangler deploy
```

> Após o deploy, atualize `NetworkModule.BASE_BACKEND` em `app/src/main/java/br/unicamp/bandeco/di/NetworkModule.kt` com a URL publicada do seu Worker.

## Backlog (v1.1+)

- **Ranking semanal de refeições**: endpoint `GET /ranking` no Worker (`resumo_refeicao` com colunas de pratos populadas via Cron) + ordenação ponderada (piso mínimo de votos / Wilson score) e `ModalBottomSheet` com fallback para "Semana passada" na virada de domingo para segunda.

