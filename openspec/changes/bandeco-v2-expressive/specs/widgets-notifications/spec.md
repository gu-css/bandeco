# Spec Delta

## Purpose

Defines the responsive Android Glance home screen widgets (2x2 Compact, 4x2 Medium Editorial, and 4x3 Expanded with direct 1-tap voting) and native Android SystemUI notifications (`BigTextStyle`) with split time-chip and switch configuration.

## ADDED Requirements

### Requirement: Responsive Glance Widgets in 3 Sizes with Symmetric Main Dishes
The system SHALL provide a responsive Glance AppWidget supporting `2x2` (Compact), `4x2` (Medium Editorial), and `4x3` (Expanded) layouts using the Bandeco brand palette (or Material You dynamic colors when enabled) and rendering Traditional and Vegan main dishes as a symmetric stacked pair.

#### Scenario: 2x2 Compact Widget displays temporal state, balance pill, and main dishes
- **WHEN** the user places the `2x2` widget on the home screen
- **THEN** it SHALL display the active/upcoming meal header with temporal boundary (e.g., `ALMOÇO · ATÉ 14H` or `JANTAR · 17H30`), the remaining meals pill (`6 ref`), and the stacked Traditional and Vegan main dishes

#### Scenario: 4x3 Expanded Widget enables 1-tap voting directly from the Android Launcher
- **WHEN** the user resizes or places the `4x3` widget during an active meal window
- **THEN** the widget SHALL render the symmetric voting bar (`Avaliar almoço: [👍 Gostei] [👎 Ruim]`) at the bottom and the Share button in the top-right header, executing the vote via Glance `ActionCallback` without opening the full app

### Requirement: Native Android SystemUI Notifications and Split Time-Chip Settings
The system SHALL build all notifications (`Cardápio`, `Avaliação`, and `Saldo Baixo`) using standard Android `NotificationCompat.BigTextStyle` and native notification actions (without custom `RemoteViews` that break dark mode or OEM skins), and configure meal notification times in Settings using a dedicated clickable Time Chip (`[🕒 10:15]`) separated by a vertical divider from a native Material 3 `Switch`.

#### Scenario: Changing notification time via the dedicated Time Chip in Settings
- **WHEN** the user taps the `[🕒 10:15]` chip on the `"Aviso do almoço"` row in Settings
- **THEN** the system SHALL open the Material 3 TimePicker dialog and reschedule the daily `MenuNotifierWorker` to the newly selected time, while tapping the adjacent `Switch` toggles the notification on or off independently
