# Spec Delta

## Purpose

Defines the University Card (RA) balance integration with Sistcorp, Android Keystore credential security, top-bar wallet pill states, the Google Wallet-inspired RA Pass Bottom Sheet with manual refresh, scholarship (Bolsista) exemption handling, and low-balance notifications.

## ADDED Requirements

### Requirement: Zero-Plaintext Keystore Credential Storage and Strict TLS
The system SHALL authenticate against `POST https://sistcorp.unicamp.br/Mobile/ConsultaSaldo` using zero-padded 6-digit numeric RAs (`rauser`) and `Base64(SHA-512(senha))` (`rapassword3`), storing only the RA and the SHA-512 hash in `EncryptedSharedPreferences` backed by Android Keystore, and enforcing strict system TLS verification.

#### Scenario: User logs in via the Connect RA Bottom Sheet
- **WHEN** the user enters their RA (numeric keyboard) and password (with eye visibility toggle) and taps `"Entrar e sincronizar saldo"`
- **THEN** the system SHALL compute `Base64(SHA-512(senha))` in memory, discard the plaintext password immediately, verify credentials with Sistcorp, persist only the RA and hash in Keystore, and transition the sheet to the logged-in University Card Pass view

#### Scenario: Handling Sistcorp HTTP 200 business errors and 3-strike auth policy
- **WHEN** `ConsultaSaldo` returns HTTP 200 with `{"erro": "Username/senha inválidos ou senha expirada"}`
- **THEN** the system SHALL count it as an authentication failure (clearing stored credentials only after 3 consecutive authentication failures), whereas transient network timeouts or unknown server errors SHALL preserve the cached balance and login

### Requirement: Top-Bar Wallet Pill and Interactive RA Pass Bottom Sheet
The system SHALL display a tappable Wallet Pill in the Home top app bar reflecting the user's current card state (`R$ XX,XX · N ref`, `R$ ••••`, `Bolsista · Isento`, or `Entrar RA`), which opens the RA Card Bottom Sheet on tap.

#### Scenario: Manual balance refresh inside the RA Pass Bottom Sheet
- **WHEN** the user taps the `"↻ Atualizar"` button in the header of the `Cartão Universitário` Bottom Sheet (e.g., after recharging via Pix)
- **THEN** the system SHALL immediately query `ConsultaSaldo`, update the displayed balance, remaining meal count, visual 8-segment meter, and home screen widget

#### Scenario: Scholarship student (Bolsista) exemption display
- **WHEN** the user's category is set to `Bolsista` (`Isento`)
- **THEN** the top-bar pill and card pass SHALL display `"Bolsista · Isento"` without dividing balance by zero or triggering low-balance alerts

#### Scenario: Low-balance notification after meal closing
- **WHEN** the background balance sync (scheduled 3x/day at 09:00, 14:30, and 20:15) detects that remaining meals dropped to 2, 1, or 0 for a paying category and low-balance alerts are enabled
- **THEN** the system SHALL post a native notification alerting the student of the remaining meal count with a shortcut to open the Carteirinha recharge app
