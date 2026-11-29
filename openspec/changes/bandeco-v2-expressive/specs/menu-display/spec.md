# Spec Delta

## Purpose

Defines the editorial menu display, day and meal period navigation, symmetric main dish pairing (Tradicional and Vegano), 2x2 Bento grid for accompaniments, allergen sanitization, and handling of all Prefeitura API edge cases.

## ADDED Requirements

### Requirement: Single Editorial Menu Screen with Integrated Day and Period Controls
The system SHALL display the dining hall menu on a single editorial screen without duplicate summary/detail cards, providing a horizontal day selector chip bar and an integrated segmented period selector (`Almoço` and `Jantar`) directly below the day selector.

#### Scenario: Auto-focusing the active or upcoming meal on launch
- **WHEN** the user opens the app on a weekday at 11:30
- **THEN** the day chip for today (`Hoje`) and the `Almoço` period segment SHALL be selected by default, displaying the open indicator dot and operating window (`10h30–14h`)

#### Scenario: Advancing focus to dinner after lunch closes
- **WHEN** the user opens the app on a weekday after 14:00 and before 19:45
- **THEN** the system SHALL default to today's `Jantar` segment (`17h30–19h45`)

#### Scenario: Switching days and periods without vertical scrolling
- **WHEN** the user taps a future day chip (e.g., `Qua 25`) and taps `Jantar` in the top segmented control
- **THEN** the editorial canvas SHALL immediately transition to show that day's dinner items in place

### Requirement: Symmetric Connected Main Dish Display
When the user's diet preference is set to show both diets (`Ambos`), the system SHALL render the Traditional main dish and the Vegan main dish as a connected vertical pair with identical typography scale, padding, and visual hierarchy: the top container (`Tradicional`) uses 22dp top corners and 6dp bottom corners, and the bottom container (`Vegano`) uses 6dp top corners and 22dp bottom corners.

#### Scenario: Displaying distinct traditional and vegan main dishes
- **WHEN** the selected meal has `PRATO_PRINCIPAL` for both Traditional and Vegan options and they differ
- **THEN** both dishes SHALL be rendered stacked with equal `20sp ExtraBold` typography in their respective tonal containers (`primaryContainer` for Traditional, `tertiaryContainer` for Vegan)

#### Scenario: Filtering by single diet preference
- **WHEN** the user has selected `Tradicional` only (or `Vegano` only) in Onboarding or Settings
- **THEN** only the selected diet's main dish container SHALL be rendered, using 22dp rounded corners on all four corners, and secondary item comparisons for the other diet SHALL be omitted

#### Scenario: Identical traditional and vegan main dishes
- **WHEN** the Traditional and Vegan `PRATO_PRINCIPAL` texts are semantically identical
- **THEN** the system SHALL merge them into a single hero container with both diet badges (`TRADICIONAL & VEGANO`) rather than duplicating the same dish twice

#### Scenario: Restaurant-specific dish variants separated by pipe (`|`)
- **WHEN** any dish field contains pipe-separated variants by restaurant (e.g., `"TORTA DE GRÃO DE BICO (RU, RA)|torta de grão de bico com brócolis (RS)"`)
- **THEN** the system SHALL format each variant as a distinct bulleted line (`• Torta de grão de bico (RU, RA)` and `• Torta de grão de bico com brócolis (RS)`) and expand the container height without truncation

### Requirement: Equal-Height 2x2 Bento Grid for Secondary Items with Vegan Diff Support
The system SHALL display secondary meal items in a 2x2 Bento Grid (`Acompanhamento`, `Guarnição`, `Salada`, and `Sobremesa & Bebida`) where adjacent tiles in the same row always share equal height.

#### Scenario: Secondary item differs between Traditional and Vegan
- **WHEN** the user views `Ambos` and a secondary item (such as `GUARNICAO`, `SALADA`, `SOBREMESA`, or `BEBIDA`) differs between the Traditional and Vegan payloads beyond trivial rice wording (`branco` vs `integral`)
- **THEN** the corresponding Bento tile SHALL display the Traditional item on top and the Vegan variant below it prefixed with a leaf icon in tertiary olive color, while both tiles in that row expand to the same height

### Requirement: Sanitized Allergen Strip and Observation Parsing
The system SHALL parse the raw `OBS` field from `cardapio.php` and `CARDAPIO_INFORMACAO` from `info_cardapio.php` to extract open restaurants, weekend hours, and breakfast menu, while stripping legacy HTML tags (`<FONT COLOR="RED">`, `<br>`), cup reminders (`"SEM COPO"`), and schedule lines from the allergen notice box.

#### Scenario: Weekend or holiday service restricted to RS
- **WHEN** the meal's `OBS` states `"As refeições serão servidas no RS."` and includes weekend hours
- **THEN** the subtitle above the main dish SHALL display `"SERVIDO SOMENTE NO RS"` with the parsed hours, and the live queue strip SHALL mark `RU e RA fechados`

#### Scenario: Sunday or holiday with no dinner service
- **WHEN** the selected day has lunch items but `Jantar` is omitted on a Sunday or holiday
- **THEN** the `Jantar` segment SHALL indicate `"Jantar · Não servido"`

#### Scenario: Weekday with dinner not yet published by Prefeitura
- **WHEN** a future weekday has `Almoço` published in the API but `Jantar` is not yet present
- **THEN** selecting `Jantar` SHALL display an informative state `"Jantar ainda não divulgado pela Prefeitura"`

#### Scenario: Protecting local cache against degraded API responses
- **WHEN** `cardapio.php` returns HTTP 200 with an empty array or records where all `PRATO_PRINCIPAL` fields are blank
- **THEN** the system SHALL reject the degraded payload, keep the last valid cached menu in local storage, and display the cached data
