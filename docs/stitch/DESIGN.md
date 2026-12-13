---
name: Hesap Defteri — Mizan
version: 1.0.0
colors:
  light:
    primary: "#155A6B"
    primary-hover: "#0F4654"
    on-primary: "#FFFFFF"
    primary-subtle: "#E0EDF0"
    primary-subtle-text: "#0F4654"
    focus-ring: "#1F6F86"
    background: "#F3F5F6"
    surface: "#FFFFFF"
    surface-sunken: "#E8ECEE"
    divider: "#D3DADD"
    input-border: "#7A888E"
    text-primary: "#14232A"
    text-secondary: "#46565D"
    text-tertiary: "#57666D"
    axis-ochre: "#A86F0C"
    success: "#1B6A42"
    success-tint: "#E1F1E7"
    success-chip-text: "#155232"
    danger: "#B3261E"
    danger-tint: "#FBE6E3"
    danger-chip-text: "#8C1D17"
    warning: "#8A5200"
    warning-tint: "#FCEFD8"
    warning-chip-text: "#6E4100"
    info: "#1E4E9A"
    info-tint: "#E4EBF7"
    info-chip-text: "#173E7B"
    neutral-chip-text: "#3F4D53"
    chart-1: "#155A6B"
    chart-2: "#C27800"
    chart-3: "#6A5AA8"
    chart-4: "#3D6DB3"
    chart-5: "#6B7A81"
  dark:
    primary: "#6FB4C7"
    primary-hover: "#8DC6D5"
    on-primary: "#0A2A33"
    link-logo-focus: "#7DC0D2"
    primary-subtle: "#17363F"
    primary-subtle-text: "#B6DCE6"
    background: "#0E171B"
    surface: "#142127"
    surface-raised: "#1B2B32"
    neutral-subtle: "#24363E"
    divider: "#2B3D45"
    input-border: "#6B8089"
    text-primary: "#E3EAF0"
    text-secondary: "#A4B4BA"
    text-tertiary: "#93A3AA"
    axis-ochre: "#E0A43A"
    success: "#74C79B"
    success-tint: "#163728"
    success-chip-text: "#A9E0C0"
    danger: "#F2958B"
    on-danger: "#2A0A07"
    danger-tint: "#3C1D1A"
    danger-chip-text: "#F7C2BC"
    warning: "#E6B460"
    warning-tint: "#3A2B12"
    warning-chip-text: "#F3D49C"
    info: "#90B6F0"
    info-tint: "#1A2A45"
    info-chip-text: "#C3D6F7"
    neutral-chip-text: "#C3CFD4"
    chart-1: "#6FB4C7"
    chart-2: "#E6B460"
    chart-3: "#A99BE2"
    chart-4: "#5A86D6"
    chart-5: "#9AAAB1"
typography:
  balance-display: { fontFamily: "Source Sans 3", fontSize: 36px, fontWeight: 600, lineHeight: 44px, letterSpacing: 0 }
  kpi: { fontFamily: "Source Sans 3", fontSize: 28px, fontWeight: 600, lineHeight: 36px, letterSpacing: 0 }
  h1: { fontFamily: "Archivo Narrow", fontSize: 28px, fontWeight: 600, lineHeight: 36px, letterSpacing: 0 }
  h2: { fontFamily: "Archivo Narrow", fontSize: 22px, fontWeight: 600, lineHeight: 28px, letterSpacing: 0 }
  h3: { fontFamily: "Archivo Narrow", fontSize: 18px, fontWeight: 600, lineHeight: 24px, letterSpacing: 0 }
  body-customer: { fontFamily: "Source Sans 3", fontSize: 16px, fontWeight: 400, lineHeight: 24px, letterSpacing: 0 }
  body-admin: { fontFamily: "Source Sans 3", fontSize: 14px, fontWeight: 400, lineHeight: 20px, letterSpacing: 0 }
  table-amount: { fontFamily: "Source Sans 3", fontSize: 14px, fontWeight: 600, lineHeight: 20px, letterSpacing: 0 }
  totals-row: { fontFamily: "Source Sans 3", fontSize: 15px, fontWeight: 700, lineHeight: 22px, letterSpacing: 0 }
  label: { fontFamily: "Source Sans 3", fontSize: 13px, fontWeight: 600, lineHeight: 18px, letterSpacing: 0 }
  button: { fontFamily: "Source Sans 3", fontSize: 14px, fontWeight: 600, lineHeight: 20px, letterSpacing: 0 }
  caption: { fontFamily: "Source Sans 3", fontSize: 13px, fontWeight: 400, lineHeight: 18px, letterSpacing: 0 }
  mono-id: { fontFamily: "JetBrains Mono", fontSize: 13px, fontWeight: 400, lineHeight: 20px, letterSpacing: 0 }
rounded:
  none: 0px
  chip: 2px
  control: 4px
  container: 6px
spacing: [4, 8, 12, 16, 24, 32, 48, 64]
motion:
  duration-fast: 120ms
  duration-base: 200ms
  easing: "cubic-bezier(0.2, 0, 0, 1)"
components:
  button-height: 40px
  button-height-small: 32px
  input-height: 40px
  table-header-height: 36px
  table-row-height-admin: 40px
  table-row-height-customer: 48px
  status-chip-height: 24px
  sidebar-width: 240px
  top-bar-height: 56px
---

# Hesap Defteri — Mizan design system

## Overview (Brand & Style)

Hesap Defteri is a double-entry money system with two faces: a back office for operations staff (customers, accounts, all transactions, reconciliation, audit log, institution reports) and a web app for retail customers (own accounts, deposit, withdraw, transfer, history, statement, reports).

The identity is called **Mizan**. In Turkish accounting the mizan is the trial balance, where every borç (debit) must meet its alacak (credit); the word also means a weighing scale. The product presents itself as a well-run public utility, not a startup: exact, calm, auditable. One petrol-blue ink on cool lead-grey paper, ruled tables instead of floating cards, and four ledger devices used only where money is shown:

1. **Denge ekseni (balance axis):** a 2px ochre vertical line between the outgoing and incoming amount columns, at the centre of the T-account, and as the zero line of in/out charts. Graphic only, never text or fill.
2. **Subtotal rule:** 1px ink line above a subtotal row.
3. **Double rule:** `border-bottom: 3px double` in ink under every total and under the main balance figure.
4. **Reference in mono:** every transaction reference (TRX20261209-00000042) and account number (1000000001) in JetBrains Mono.

All UI copy is Turkish. Formal "siz". Light theme first; dark theme is a separate pass using the dark tokens.

### Logo

- **Mark ("Mizan T")**, on a 32×32 grid, square corners, no tile behind it in the app:
  - Beam: filled rectangle x=0, y=4, 32×4.
  - Left column: filled rectangle x=2, y=12, 12×16.
  - Right column: x=18, y=12, 12×16, drawn as a 2px inside stroke with no fill.
  - The 4px gap under the beam reads as the stem of a T: a T-account and a balance scale at once. Both columns are always the same height.
  - Colour #155A6B on light, #7DC0D2 on dark; one-colour versions #14232A or #FFFFFF. Render at 16, 32 or 48px only.
- **Wordmark:** "Hesap Defteri" in Archivo Narrow 600, sentence case, letter-spacing 0, #14232A (dark #E3EAF0). Never all caps.
- **Lockups:** app header mark 32px + 12px gap + wordmark 22px. Login and statement header mark 48px + 16px gap + wordmark 32px. Admin variant adds a 1×20px vertical rule (#D3DADD) and "Yönetim" in Source Sans 3 600 14px #57666D.
- **Favicon 16px:** #155A6B square, 3px radius, white mark inside.

## Colors

Light theme (default). Body text is at least 4.5:1 on its background; controls and graphics at least 3:1.

| Role | Hex | Use |
|---|---|---|
| Page background | #F3F5F6 | App canvas. Cool lead-grey, never cream |
| Surface | #FFFFFF | Panels, tables, forms, dialogs, drawer |
| Surface sunken | #E8ECEE | Table header row, filter bar, admin sidebar, neutral chip fill |
| Divider | #D3DADD | 1px row rules and panel borders |
| Input border | #7A888E | Text fields, selects, secondary button outline |
| Text primary (ink) | #14232A | Body, headings, all amounts, total rules (16.1:1 on white) |
| Text secondary | #46565D | Labels, table headers, inactive nav |
| Text tertiary | #57666D | Helper text, timestamps, captions (5.0:1 on sunken) |
| Primary (petrol) | #155A6B | Primary button, links, active nav bar, logo, chart series 1 |
| Primary hover | #0F4654 | Primary button hover and pressed |
| Primary subtle | #E0EDF0 | Selected nav row and selected table row (with 3px #155A6B left bar) |
| Focus ring | #1F6F86 | 2px outline, 2px offset |
| Denge ekseni (ochre) | #A86F0C | 2px balance axis only |
| Success / Giren | #1B6A42 | Incoming amounts (with + and icon), success icons |
| Success tint / chip text | #E1F1E7 / #155232 | Başarılı, Aktif chips, success banner |
| Danger | #B3261E | Validation errors, Başarısız, destructive buttons. Never ordinary outgoing money |
| Danger tint / chip text | #FBE6E3 / #8C1D17 | Error chips and banners |
| Warning | #8A5200 | Beklemede |
| Warning tint / chip text | #FCEFD8 / #6E4100 | Beklemede chip, warning banner |
| Info | #1E4E9A | Info icons and text |
| Info tint / chip text | #E4EBF7 / #173E7B | Info banner |
| Neutral chip text | #3F4D53 | Pasif chip on #E8ECEE |

Dark theme tokens are in the YAML header (page #0E171B, surface #142127, ink #E3EAF0, primary #6FB4C7, ochre #E0A43A).

## Typography

Google Fonts, latin + latin-ext subsets (Turkish ç ğ ı İ ö ş ü):

- **Archivo Narrow** 600: wordmark, page titles, section and panel headings only. Never amounts.
- **Source Sans 3** 400/600/700: all UI, body, table cells and every monetary amount. Always `font-variant-numeric: tabular-nums lining-nums` on figures.
- **JetBrains Mono** 400: transaction references, account numbers, audit subject ids. Never money (it has no ₺).

Scale (px, size/line-height): balance 36/44 · KPI 28/36 · H1 28/36 · H2 22/28 · H3 18/24 · body customer 16/24 · body admin and table 14/20 · table amount 14/20 600 · totals 15/22 700 · label and table header 13/18 600 · caption 13/18.

Sentence case everywhere. No uppercase transforms (they break Turkish İ). Letter-spacing 0.

## Layout

- **Admin:** 240px left sidebar on surface sunken, content fluid to 1440px with 24px padding, 12-column grid, 24px gutters. Screens lead with full-width ruled tables with sticky headers. Table header 36px, rows 40px.
- **Customer:** 56px top bar on white with a 1px bottom divider (logo left, nav tabs "Hesaplarım", "Raporlar", user menu right), content centred at 960px, rows 48px.
- **KPIs:** one bordered panel split by 1px vertical rules into a ruled strip, never a grid of separate cards.
- Spacing steps 4, 8, 12, 16, 24, 32, 48, 64. Panel padding 24px (admin 20px). Form field gap 16px. Section gap 32px.

## Elevation & Depth

Panels and tables are flat with a 1px divider border. Only floating layers (dialog, drawer, menu, date picker, tooltip) get a shadow: `0 8px 24px rgba(10,30,38,0.16)`. No gradients, glass, blur or decorative shadows.

## Shapes

Radius by tier: 0 for table rows and rules; 2px for status chips and checkboxes (rectangular tags, never pills); 4px for buttons, inputs, selects; 6px for panels, dialogs, drawer, menus. Nothing above 6px. No circular avatars.

## Motion

Quiet and functional: 120–200ms fades and slides for dialogs, drawer and menus. No looping, bouncing or confetti.

## Voice & Content Strategy

Formal "siz", plain Turkish, like a reliable public office that explains itself. Verb-first buttons ("Para gönder", "Hesabı aç", "Bilgileri kaydet"). When money moves, give the amount and the İşlem no. No exclamation marks, emoji, slang or superlatives. Links name their destination and never end in an arrow.

Money format is tr-TR: `₺12.450,75`, `$1.200,00`, `€0,00`; currency sign first, no space, always two decimals. Outgoing amounts use the true minus sign U+2212 (`−₺4.500,00`), incoming get `+`. Dates `09 Ara 2026 14:32` (Europe/Istanbul). Percentages `%97,1`.

## Components

- **Buttons:** 40px (small 32px), 16px horizontal padding, 4px radius. Primary solid petrol with white label. Secondary 1px input-border outline with ink label. Tertiary petrol text, underlined on hover. Destructive solid danger.
- **Inputs:** 40px, label above the field (never floating), helper or error text below with an error icon. Amount input right-aligned, tabular, with the currency code as a fixed suffix.
- **Status chips:** 24px, 2px radius, 16px icon + sentence-case word, chip text on tint. Başarılı = check_circle success; Başarısız = cancel danger; Beklemede = schedule warning; Aktif = check_circle success; Pasif = block neutral.
- **Tables:** ruled (1px divider under each row, no zebra), header row on surface sunken with 13px 600 labels, amounts right-aligned tabular. Outgoing column "Çıkan" in ink with −; incoming column "Giren" in success green with +; the 2px ochre denge ekseni runs between them. Failed attempts are muted (tertiary text), never struck through; their chip and reason explain them.
- **Balance figure:** label "Kullanılabilir bakiye" above, 36px figure, 3px double rule under it as wide as the number.
- **T-account (Defter kaydı):** two columns "Borç (çıkan)" | "Alacak (giren)" split by the ochre axis, 2px ink top rule, footer "İki tarafın toplamı eşit" with the amount over a double rule. Neither side is coloured red.
- **Alerts:** 6px radius, tint fill, 1px border in the status colour, 20px icon, Turkish sentence.
- **Pagination:** "Sayfa başına" select, range "1–20 / 134", icon buttons for first, previous, next, last.
- **Icons:** Material Symbols Outlined, weight 400, fill 0 (fill 1 only for the active nav item). 20px in tables and buttons, 24px in nav. Every icon sits next to a visible label except row-level icon buttons with tooltips.
- **Charts:** Giren bars in petrol above a 2px ochre zero line, Çıkan bars in slate #6B7A81 with 45° hatching below it, direct labels "Giren" and "Çıkan". Horizontal gridlines only. Never a red/green pair.

## Do's and Don'ts

- Do keep every UI string in Turkish, exactly as given.
- Do show direction three ways: word or column, sign, icon.
- Don't use bank or fintech looks: Garanti green, İş Bankası navy, Ziraat/Akbank red, QNB/Enpara/Papara purple, Wise lime, Revolut black gradients.
- Don't use cream or beige backgrounds, terracotta, near-black with acid green, or newspaper styling.
- Don't use grids of identical rounded cards with soft grey shadows, gradients, glassmorphism or blobs.
- Don't use all-caps or letter-spaced eyebrow labels, middle-dot meta strings or arrow-suffixed links.
- Don't use ochre as text, fill, button or accent; it is only the 2px axis.
- Don't colour outgoing money red; red means error or failure only.
- Don't use pill-shaped chips or buttons, radius above 6px, circular avatars.
- Don't add illustrations, mascots, 3D coins, emoji, stock photos or dashboards that don't exist.
