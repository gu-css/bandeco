# Spec Delta

## Purpose

Defines the live queue status strip on the Home screen, the interactive Live Cameras Bottom Sheet, stale camera frame detection, restaurant operating hours table, and the historical vs. live Queue Curve chart powered by Cloudflare Workers and D1.

## ADDED Requirements

### Requirement: Compact Non-Overflowing Live Queue Strip on Home Screen
The system SHALL display a single-line interactive queue summary strip near the top of the Home screen showing all three restaurants in fixed canonical order (`RU`, `RA`, `RS`) with semantic color dots and compact status labels (`Vazio`, `Tranq.`, `Mod.`, `Cheio`, `Lotado`), without overflowing on 320dp–392dp screens.

#### Scenario: Tapping the live queue strip opens the Queue Bottom Sheet
- **WHEN** the user taps anywhere on the live queue strip (`🎥 RU Mod. · RA Tranq. · RS Cheio  Filas ›`)
- **THEN** the system SHALL open the `Filas e câmeras` ModalBottomSheet with a smooth bottom-up transition

#### Scenario: Restaurant closed on weekends or outside operating hours
- **WHEN** only `RS` is open on a weekend
- **THEN** the strip SHALL display the live status for `RS` and summarize `"RU e RA fechados"` without querying or displaying misleading crowd levels for closed restaurants

### Requirement: Live Camera Viewer with Sub-Camera Switching and Stale Frame Detection
Inside the `Filas e câmeras` Bottom Sheet, the system SHALL display selectable cards for `RU`, `RA`, and `RS` in canonical order, a 16:9 camera frame viewer with manual refresh (`↻ Atualizar`) and 30-second auto-refresh while visible, and a camera switcher when a restaurant has multiple cameras (`1. Entrada externa` and `2. Fila interna` for RU).

#### Scenario: Detecting a frozen or stale camera feed
- **WHEN** a camera endpoint returns a `last_update` timestamp older than 15 minutes during active meal hours
- **THEN** the system SHALL mark the feed as stale (`"Imagem parada às HH:MM"`) in error/warning styling so the student does not rely on an outdated queue image

#### Scenario: Camera network failure or unavailable image
- **WHEN** the camera request fails or `image_jpg_b64` cannot be decoded
- **THEN** the 16:9 viewer SHALL display an explicit fallback message (`"Câmera indisponível no momento"`) with a retry action

### Requirement: Historical vs. Live Queue Curve Chart
The system SHALL collect crowd counts from the 4 camera endpoints every 5 minutes during meal windows via a Cloudflare Worker Cron Trigger (discarding `image_jpg_b64` before database storage) and expose a 15-minute slot historical average per restaurant and day of week (`GET /filas/curva`), rendered as a comparative bar chart inside the `Filas e câmeras` Bottom Sheet.

#### Scenario: Comparing current queue size against the historical weekday average
- **WHEN** the user opens the `Filas e câmeras` Bottom Sheet for a selected restaurant (e.g., `RU` on Tuesday)
- **THEN** the sheet SHALL display the `CURVA DA FILA` bar chart from opening to closing in 15-minute slots, plotting the historical weekday average alongside today's observed camera readings, highlighting the current time slot (`Agora`), and showing a summary badge (`"Agora: Abaixo da média"`, `"Na média"`, or `"Acima da média"`) plus the typical peak window
