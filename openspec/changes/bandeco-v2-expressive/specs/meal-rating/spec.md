# Spec Delta

## Purpose

Defines the open-window 1-tap meal rating system, symmetric Floating Toolbar UX with optimistic update and Undo, offline retry queue, and the O(1) Cloudflare Workers + D1 rating API.

## ADDED Requirements

### Requirement: Open Voting Window During Operating Hours for All Users
The system SHALL allow any user (logged-in paying student, scholarship student, or unauthenticated user) to rate the active meal during its operating window (from earliest restaurant opening until 30 minutes after latest restaurant closing for that meal period) without requiring location permissions or background balance-drop polling.

#### Scenario: Voting bar active during lunch and dinner service windows
- **WHEN** the current time is within today's active meal window (e.g., 10:30 to 14:30 for Lunch, or 17:30 to 20:15 for Dinner) and meal ratings are enabled
- **THEN** the Home screen SHALL display the symmetric Floating Toolbar (`Avaliar: [👍 Gostei] [👎 Ruim]`) separated by a 10dp gap from the circular 48x48dp Share FAB

### Requirement: Unbiased Symmetric Controls with Instant Optimistic Morph and Undo
The `[👍 Gostei]` and `[👎 Ruim]` buttons in the Floating Toolbar and 4x3 Glance Widget SHALL have equal visual weight, neutral surface colors, and minimum 48dp touch targets. Tapping either option SHALL immediately morph the bar into the confirmed state with an `"Desfazer"` action.

#### Scenario: 1-tap vote with optimistic UI update
- **WHEN** the user taps `[👍 Gostei]` (or `[👎 Ruim]`)
- **THEN** the Floating Toolbar SHALL immediately morph (`0 ms` perceived latency) to show `"✓ Voto enviado · XX% (N)"` and the `"Desfazer"` button, updating the meal's approval badge in place while sending `PUT /voto` to the Cloudflare Worker backend

#### Scenario: Undoing an accidental vote
- **WHEN** the user taps `"Desfazer"` on the confirmed Floating Toolbar during the active window
- **THEN** the system SHALL revert the local vote state back to `Avaliar: [👍 Gostei] [👎 Ruim]`, decrement the local count, and send `DELETE /voto` for `(mealId, installId)` to the backend

#### Scenario: Voting while offline inside the dining hall
- **WHEN** the user taps a vote button while `eduroam` or mobile data is offline
- **THEN** the UI SHALL still transition optimistically to the voted state, persist the pending vote locally, and enqueue a `NetworkType.CONNECTED` WorkManager job to sync with the Cloudflare Worker once connectivity returns

### Requirement: Idempotent O(1) Rating Aggregation on Cloudflare D1
The backend SHALL store votes keyed by `(meal_id, install_id)` and maintain an aggregated `resumo_refeicao(meal_id PRIMARY KEY, positivos, negativos)` row so that `GET /media?mealId=...` reads a single indexed row in D1.

#### Scenario: Changing a vote from Gostei to Ruim
- **WHEN** a client sends `PUT /voto` for an existing `(meal_id, install_id)` with a different vote value before the window closes
- **THEN** the backend SHALL atomically update the vote record and adjust `positivos` and `negativos` in `resumo_refeicao` without double-counting the installation
