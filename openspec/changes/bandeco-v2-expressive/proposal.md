# Proposal

## Why

O aplicativo legado do Bandeco Unicamp (`reuni/apps/bandeco`) sofre com três problemas centrais: (1) interface com aspecto de template genérico ("AI slop") composta por 5 cards M3 empilhados que duplicam informações de cardápio e fila na mesma tela e tratam a opção vegana como item secundário; (2) um sistema de avaliação frágil que depende de 4 Workers em background fazendo polling de queda de saldo no Sistcorp e um backend no Render Free que sofre cold starts de ~50s; e (3) ausência de previsão histórica do tamanho das filas e de um fluxo próprio de distribuição/auto-atualização via GitHub Releases. Construir o **Bandeco v2** do zero em **Material 3 Expressive (Android 16)** com backend serverless gratuito na borda (**Cloudflare Workers + D1 + Cron**) resolve a experiência visual, torna o voto instantâneo e aberto durante o horário de funcionamento, e adiciona inteligência de curva histórica de filas.

## What Changes

- **Nova UI/UX Material 3 Expressive (Variação B — Editorial At-a-Glance)**:
  - Substitui a lista de 5 cards empilhados por uma **Home Editorial única** na paleta Creme (`#F6F3E9`) e Carvão (`#252923`), com tipografia **Plus Jakarta Sans** (display/títulos) + **Roboto** (corpo/rótulos) e suporte a Material You dinâmico.
  - **Grupo Conectado Empilhado Simétrico** para os pratos principais: Tradicional (`primaryContainer`, topo `22dp`, base `6dp`) e Vegano (`tertiaryContainer`, topo `6dp`, base `22dp`) com exatamente o mesmo peso tipográfico (`20sp ExtraBold`), tratando variantes por restaurante (`|`), pratos iguais e filtro por preferência de dieta.
  - **Bento Grid 2x2 nivelado** (`IntrinsicSize.Max`) para Acompanhamento, Guarnição, Salada e Sobremesa & Bebida, exibindo diferenças entre tradicional e vegano nos itens secundários com selo vegetal (`🌱`), seguido da faixa sanitizada de alergênicos.
  - **Topo vivo com Bottom Sheets sob demanda**: Pílula do Cartão RA (`R$ 18,00 · 6 ref` / `Bolsista · Isento` / `Entrar RA`) e Faixa Compacta de Filas (`🎥 RU Mod. · RA Tranq. · RS Cheio  Filas ›`) que abrem `ModalBottomSheet` dedicados com botão explícito de `↻ Atualizar`.
  - **Onboarding em 2 passos** com padrão de seleção unificado, **Ajustes em grupos conectados M3** com `Switch` nativo e chip dedicado de horário (`[🕒 10:15] | [Switch]`), e tela **Sobre & Privacidade**.
- **Sistema de Votos 1-Toque Aberto e Simétrico (Sem Polling de Saldo em Background)**:
  - **BREAKING (vs legado)**: Remove `VotoPollWorker`, `VotoConviteWorker`, `VotoExpiraWorker` e a máquina de estados `FlowEstado.CONVIDADO` baseada em queda de saldo.
  - Todos os usuários (pagantes, bolsistas ou sem login) podem votar livremente durante a janela em que o bandeco está aberto naquela refeição (+30 min após fechamento).
  - **Floating Toolbar M3 Expressive simétrica** (`Avaliar: [👍 Gostei] [👎 Ruim]`) separada do FAB circular de compartilhar (`48x48dp`), com atualização otimista instantânea (`0 ms`) e botão **`Desfazer`** (upsert/delete por `mealId + installId`).
- **Backend Serverless Cloudflare Workers + D1 + Monitor Histórico de Filas**:
  - Backend gratuito sem cold start (`backend/`) usando **Cloudflare Workers + D1 (SQLite)** com tabelas agregadas de leitura O(1) para votos (`resumo_refeicao` e `votos`).
  - **Cron Trigger a cada 5 minutos** nas janelas de refeição que coleta a contagem de pessoas das 4 câmeras da Prefeitura (`cam_ru_a2`, `cam_ru_b2`, `cam_ra2`, `cam_rs2`), descartando a imagem Base64 e agregando a **Curva Histórica da Fila por dia da semana e faixa de 15 minutos**, exibida em gráfico de barras ("Média do dia da semana vs. Hoje/Agora") no Sheet de Filas.
- **Widgets Glance Responsivos & Notificações Nativas Android SystemUI**:
  - Widgets Glance em 3 tamanhos (`2x2 Compacto`, `4x2 Médio Editorial` e `4x3 Expandido` com barra de voto simétrica via `ActionCallback` direto na tela inicial) usando o mesmo par empilhado simétrico de pratos principais.
  - Notificações nativas com `NotificationCompat.BigTextStyle` (sem `RemoteViews` customizado que quebra em Dark Mode/OEMs) para Cardápio, Avaliação e Alerta de Saldo Baixo (`2 → 1 → 0` refeições).
- **Gestão de Ciclo de Vida & Distribuição no GitHub**:
  - Verificador de **Auto-Update via GitHub Releases API** (`releases/latest`) com card na tela Sobre/Ajustes para baixar e instalar novo APK, botão de **Reportar Bug** pré-preenchido, **Remote Config** no Cloudflare Worker (`/config`) e workflows de **GitHub Actions** (CI de testes, release assinada por tag `v*` e Smoke Test diário das APIs da Unicamp).

## Capabilities

### New Capabilities
- `menu-display`: Exibição editorial do cardápio (dias, seletor Almoço/Jantar, pratos principais em grupo conectado simétrico Tradicional/Vegano, Bento Grid 2x2 nivelado, alergênicos sanitizados e tratamento de todos os edge cases da API `cardapio.php` e `info_cardapio.php`).
- `live-queues`: Faixa compacta de lotação na Home (`RU · RA · RS`), Bottom Sheet de câmeras ao vivo (`960x540` Base64 com detecção de frame congelado), tabela de horários e gráfico de Curva Histórica da Fila (`Média vs. Agora`) alimentado pelo Cron do Cloudflare Worker + D1.
- `ra-card`: Autenticação `rauser` + `Base64(SHA-512(senha))` armazenada exclusivamente no Android Keystore (`EncryptedSharedPreferences`), Bottom Sheet de Passe Universitário com medidor visual de refeições, refresh manual, suporte a Bolsista Isento, sincronização 3x/dia e alertas de saldo baixo.
- `meal-rating`: Votação aberta durante o horário de funcionamento na Floating Toolbar simétrica (`Gostei` / `Ruim`), atualização otimista instantânea com opção `Desfazer`, fila offline via WorkManager e API REST no Cloudflare Workers + D1.
- `widgets-notifications`: Widgets Android Glance responsivos (`2x2`, `4x2` e `4x3` com voto 1-toque) e notificações nativas `BigTextStyle` com agendamento configurável por chip de horário + `Switch`.
- `app-lifecycle`: Onboarding expressivo em 2 passos, Ajustes conectados, Auto-Update via GitHub Releases, Remote Config (`/config`) e automação CI/CD + Smoke Test diário no GitHub Actions.

### Modified Capabilities
<!-- None — greenfield repository -->

## Impact

- **Repositório (`/home/gustavo/Documentos/Projetos/bandeco`)**:
  - Novo projeto Android multi-pacote em módulo `:app` (Kotlin 2.x, AGP 9+, Jetpack Compose Material 3 Expressive, Glance, Room, DataStore, Hilt, WorkManager, Retrofit + Kotlinx Serialization, OkHttp com TLS estrito).
  - Novo diretório `backend/` com o projeto Cloudflare Worker + D1 (`wrangler.toml`, `schema.sql`, `src/index.ts`) para notas, curva histórica de filas e remote config.
  - Novos workflows `.github/workflows/` (`ci.yml`, `release.yml`, `api-smoke-test.yml`).
- **Design System & Referência Visual**:
  - Arquivo Figma oficial vinculado: `https://www.figma.com/design/jeV0komczKE6ILNOerajhE` (Página 2: Especificação Completa Variação B; Página 3: Protótipo Interativo).
