# Spec Delta

## Purpose

Defines the 2-step expressive onboarding flow, connected-group Settings screen, GitHub Releases in-app auto-updater, remote configuration endpoint, and GitHub Actions CI/CD + daily Unicamp API smoke test automation.

## ADDED Requirements

### Requirement: 2-Step Expressive Onboarding with Unified Selection Pattern
On first launch, the system SHALL present a 2-step onboarding flow: Step 1 collects Diet Preference (`Ambos`, `Tradicional`, `Vegano`) and Price Category (`Estudante`, `Bolsista`, `Servidor`) using a unified selectable card pattern; Step 2 offers optional 1-tap Widget pinning and RA Card login with an explicit `"Pular ›"` action.

#### Scenario: Reflecting completed optional actions in Step 2
- **WHEN** the user pins the widget or connects their RA card during Onboarding Step 2
- **THEN** the corresponding card SHALL immediately transition to a confirmed state (`"✓ Widget fixado na tela inicial"` / `"✓ Cartão RA conectado"`) before the user taps `"Abrir o bandeco."`

### Requirement: GitHub Releases Auto-Update and 1-Tap Bug Reporting
Because the app is distributed via GitHub Releases outside the Play Store, the system SHALL check `GET https://api.github.com/repos/<owner>/<repo>/releases/latest` at most once every 24 hours and display an update card on the `Sobre` screen (and a subtle badge in Settings) whenever a newer semantic version tag is available.

#### Scenario: Downloading and installing a new APK release from GitHub
- **WHEN** a new release (e.g., `v1.1.0`) is available on GitHub and the user taps `"Baixar e atualizar APK"`
- **THEN** the system SHALL download the signed release APK asset via Android `DownloadManager` and trigger the system package installer intent

#### Scenario: Reporting a bug or suggestion
- **WHEN** the user taps `"Reportar bug ↗"` on the `Sobre` screen
- **THEN** the system SHALL open the repository's GitHub Issues creation URL pre-populated with the app version (`BuildConfig.VERSION_NAME`) and Android API level

### Requirement: Remote Configuration and Automated API Smoke Testing
The Cloudflare Worker backend SHALL expose a `GET /config` endpoint returning remote price overrides, optional emergency campus banners (e.g., strike/holiday notices), and `minSupportedVersion`, while a scheduled GitHub Actions workflow runs daily contract smoke tests against Unicamp's live endpoints.

#### Scenario: Prefeitura changes meal prices or posts an emergency notice
- **WHEN** `/config` returns updated category meal prices or a non-empty `bannerAviso`
- **THEN** the app SHALL cache and apply those prices for remaining-meal calculations and display the notice banner without requiring a new APK release
