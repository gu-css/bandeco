# Tasks

## 1. Fundação Gradle, Tema M3 Expressive e Modelos de Domínio (Sequencial — Base)

- [x] 1.1 Criar estrutura raiz do projeto Android (`settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/libs.versions.toml`, wrapper e `app/build.gradle.kts` compatível com AGP 9 + Compose M3 + Glance + Room + Hilt + Serialization) e verificar que `./gradlew help` executa com sucesso.
- [x] 1.2 Implementar o sistema de design M3 Expressive em `app/src/main/java/br/unicamp/bandeco/ui/theme/` (`Color.kt` com paleta Creme `#F6F3E9`, Carvão `#252923`, Terracota `#E44732` e Oliva `#4C662B`; `Type.kt` com Plus Jakarta Sans + Roboto; `Shapes.kt` com formas conectadas `22dp`/`6dp`; `BandecoTheme.kt` com Light/Dark/Material You) e verificar a compilação do pacote `ui.theme`.
- [x] 1.3 Implementar os modelos de domínio puros em `app/src/main/java/br/unicamp/bandeco/domain/model/` (`Restaurante`, `PeriodoRefeicao`, `TipoRefeicao`, `Refeicao`, `DiaCardapio`, `CategoriaRefeicao`, `ConteudoExibicao`, `TemaApp`, `Cartao`, `CurvaFila`, `SlotFila`, `MediaVoto`, `ReleaseUpdate`) e verificar com teste unitário básico de modelos.

## 2. Trilha Paralela A — Backend Cloudflare Workers + D1 e Automação GitHub (`backend/`, `.github/`)

- [x] 2.1 Criar `backend/wrangler.toml`, `backend/package.json` e `backend/schema.sql` com as tabelas indexadas O(1) (`votos`, `resumo_refeicao`, `curva_fila`) e verificar a sintaxe SQL aplicando o schema em banco SQLite local.
- [x] 2.2 Implementar `backend/src/index.ts` com os endpoints `GET /media`, `PUT /voto`, `DELETE /voto`, `GET /filas/curva`, `GET /config` e o handler `scheduled()` do Cron Trigger de 5 minutos que coleta `number_of_people` das 4 câmeras (`cam_ru_a2`, `cam_ru_b2`, `cam_ra2`, `cam_rs2`), descartando `image_jpg_b64`, e verificar com testes automatizados do Worker (`backend/test/worker.test.ts`).
- [x] 2.3 Criar os workflows `.github/workflows/ci.yml` (testes unitários + `assembleDebug`), `.github/workflows/release.yml` (build de APK assinado em tags `v*` e upload no GitHub Releases) e `.github/workflows/api-smoke-test.yml` (cron diário verificando os endpoints da Unicamp) e validar a sintaxe YAML dos 3 arquivos.

## 3. Trilha Paralela B — Parsers, Criptografia Keystore, Rede e Repositórios (`core/`, `domain/`, `data/`, `di/`)

- [x] 3.1 Implementar `domain/menu/CardapioParser.kt`, `domain/menu/FocoRefeicao.kt`, `core/util/TextoCardapio.kt` e `core/util/RefeicaoTexto.kt` cobrindo todos os edge cases (`|` por restaurante, diferenças entre itens secundários tradicional/vegano, sanitização de `OBS`, fim de semana só no RS e domingo sem jantar) e verificar que todos os testes unitários em `CardapioParserTest`, `FocoRefeicaoTest`, `TextoCardapioTest` e `RefeicaoTextoTest` passam.
- [x] 3.2 Implementar `core/util/HashSenha.kt` (normalização RA 6 dígitos + `Base64(SHA-512)`), `core/security/CredencialStore.kt` (`EncryptedSharedPreferences` via Android Keystore), `domain/saldo/SaldoSyncPolicy.kt` (regra das 3 falhas apenas em erro de autenticação) e `domain/saldo/SaldoAvisoPolicy.kt` (cálculo de refeições restantes e tratamento de `Bolsista` isento) e verificar com `HashSenhaTest`, `SaldoSyncPolicyTest` e `SaldoAvisoPolicyTest`.
- [x] 3.3 Implementar `domain/rating/VotoJanela.kt` (cálculo da janela aberta de votação durante o horário de funcionamento + 30 min após fechamento para todos os usuários) e `core/util/LotacaoFila.kt` (classificação de lotação e detecção de câmera defasada > 15 min) e verificar com `VotoJanelaTest` e `LotacaoFilaTest`.
- [x] 3.4 Implementar DTOs, APIs Retrofit (`CardapioApi`, `CameraApi`, `SaldoApi`, `BandecoBackendApi`, `GitHubReleaseApi`), Room (`BandecoDatabase`, `CardapioDao` com proteção contra payload degradado), `ConfiguracoesRepository` (DataStore) e `di/NetworkModule.kt` (TLS estrito) e verificar compilação e testes unitários de serialização/repositório.

## 4. Trilha Paralela C — UI Home Editorial, Grupo Conectado Simétrico e Bottom Sheets (`ui/home/`, `ui/sheets/`)

- [x] 4.1 Implementar `ui/home/SymmetricMainDishes.kt` (par conectado Tradicional `22dp/6dp` + Vegano `6dp/22dp` em `20sp ExtraBold`, fusão quando iguais, bullets quando separados por `|`, e canto `22dp` único quando filtrado por dieta) e `ui/home/BentoSidesGrid.kt` (grid 2x2 com `IntrinsicSize.Max`, variante vegana com ícone `🌱` nos itens secundários e faixa de alergênicos) e verificar com testes de estado de UI.
- [x] 4.2 Implementar `ui/home/FloatingVoteToolbar.kt` (barra flutuante M3 Expressive com botões simétricos `[👍 Gostei]` e `[👎 Ruim]`, morph otimista instantâneo para `"✓ Voto enviado · XX% (N) [Desfazer]"` e FAB circular de `48x48dp` separado para compartilhamento) e `ui/home/HomeEditorialScreen.kt` (top bar com pílula do cartão RA, faixa compacta `RU · RA · RS` sem overflow, seletor de dias e segmented control `Almoço | Jantar`) e verificar compilação e testes de formatação de compartilhamento.
- [x] 4.3 Implementar `ui/sheets/QueueCamerasSheet.kt` (seletores `RU · RA · RS`, visualizador 16:9 com switch Entrada/Fila Interna, botão `↻ Atualizar`, alerta de imagem parada, gráfico `QueueCurveChart.kt` comparando Média Histórica vs. Hoje/Agora e tabela enxuta de horários) e verificar com testes de estado da fila (`QueueUiStateTest`).
- [x] 4.4 Implementar `ui/sheets/RaPassSheet.kt` (cartão estilo Google Wallet com medidor de 8 segmentos, botão `↻ Atualizar`, seletor rápido de categoria, `Switch` M3 de alerta de saldo baixo e atalho para o app Carteirinha) e `ui/sheets/RaLoginSheet.kt` (teclado numérico no RA, toggle de olho na senha e aviso de segurança em linguagem simples) e verificar compilação.

## 5. Trilha Paralela D — Widgets Glance, Notificações SystemUI, Onboarding, Ajustes e Auto-Update (`ui/widget/`, `ui/onboarding/`, `ui/settings/`, `core/notifications/`, `core/update/`)

- [x] 5.1 Implementar `ui/widget/BandecoGlanceWidget.kt` com `SizeMode.Responsive` nos 3 tamanhos (`2x2 Compacto` com estado temporal, `4x2 Médio Editorial` e `4x3 Expandido` com pratos empilhados simétricos, voto 1-toque simétrico via `ActionCallback` e botão de compartilhar no topo) + `res/xml/cardapio_widget_info.xml` e verificar compilação do widget.
- [x] 5.2 Implementar `core/notifications/Notificacoes.kt` usando `NotificationCompat.BigTextStyle` nativo do Android SystemUI (sem `RemoteViews` customizado) para Cardápio, Avaliação e Saldo Baixo, além dos workers `MenuNotifierWorker`, `SaldoSyncWorker` e `VotoSyncWorker`, e verificar compilação.
- [x] 5.3 Implementar `ui/onboarding/ExpressiveOnboardingScreen.kt` (2 passos com padrão unificado de seleção para Dieta e Categoria no Passo 1, estado confirmado para Widget/Cartão RA e botão `"Pular ›"` no Passo 2) e `ui/settings/ConnectedSettingsScreen.kt` (grupos conectados M3 `22dp/6dp`, `Switch` M3 nativo para booleanos, chevrons `▾` para seletores e controle duplo `[🕒 HH:MM] | [Switch]` para horários de notificação) e verificar compilação.
- [x] 5.4 Implementar `core/update/GitHubReleaseUpdater.kt` (checagem 24h em `releases/latest` e download via `DownloadManager`) e `ui/settings/AboutScreen.kt` (compromisso de privacidade, card de atualização disponível no GitHub com `"Baixar e atualizar APK"` e botão `"Reportar bug ↗"`) e verificar com teste unitário de comparação de versão semântica (`VersionCompareTest`).

## 6. Integração Final, Navegação Principal e Verificação Completa (Sequencial)

- [x] 6.1 Conectar `BandecoApplication.kt`, `MainActivity.kt`, `BandecoApp.kt` e `AndroidManifest.xml` (sem permissões de localização ou Bluetooth) e verificar que `./gradlew assembleDebug testDebugUnitTest` passa 100% sem erros.
- [x] 6.2 Atualizar `README.md` com instruções de build, arquitetura M3 Expressive, deploy do Cloudflare Worker (`wrangler d1 execute` + `wrangler deploy`) e link para o arquivo do Figma.

## Workflow follow-up

- Archive the change with `/openspec-archive-change` after implementation and verification are complete.
