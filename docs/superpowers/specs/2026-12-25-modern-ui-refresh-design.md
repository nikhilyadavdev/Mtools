# Mtools — Modern UI refresh + custom update dialogs (Design)

Date: 2026-12-25

## Intent

Make the whole app feel modern and polished without adding libraries, while
replacing the default AlertDialog/ProgressDialog update flow with custom
designed dialogs. Ship as v2.2.0 through GitHub Actions.

## User decisions

- Full UI refresh: Home, Passbook Maker, Image to A4 PDF, Crop/Arrange,
  buttons/colors/fonts, and every update dialog.
- Typography: system Roboto with better hierarchy (no bundled font file).
- Constraints preserved: framework Java only, minSdk 24 / target 34, package
  name and signing key unchanged, no local heavy builds on the phone.

## Design system

- Palette: refined blue brand (`primary #2563EB`, `primary_dark #1E40AF`,
  `primary_light #3B82F6`, `primary_tint #EFF6FF`) with cool slate neutrals
  (`bg #F4F7FB`, `text #0F172A`, `muted #64748B`, `outline #E2E8F0`), semantic
  green/orange/red tones. Existing resource names kept; extra helpers added.
- Typography: Roboto (`sans-serif`) with bold titles, medium/strong buttons,
  readable label sizes (field labels 11sp, body 12.5–13sp, titles 18–24sp,
  no 9.5sp essentials). Consistent line spacing.
- Shape/elevation: cards radius 18–20dp with subtle stroke + 1–2dp elevation;
  inputs radius 12dp with filled light surface and focused blue border;
  buttons radius 12–16dp pills, ripple feedback.
- Headers: richer blue gradient with rounded bottom corners (24dp); toolbar
  back button in translucent circle; pill badges.
- Buttons: Download = blue gradient primary; Share = soft-blue tonal (no more
  green share); Remove/Cancel-danger = soft red; ghost/secondary = white with
  outline; dialog buttons full-width primary + ghost. Icons resized cleanly.
- Snackbar: dark slate pill with medium font.

## Screen changes

- **Home**: rounded gradient hero header, 2×2 icon, version pill; refreshed
  section heading; tool cards with larger icon tile, improved title/body,
  tonal "Kholein →" action pill; cleaner footer.
- **Passbook Maker**: refreshed intro card, segmented nominee control, filled
  inputs with bigger labels and 48dp height, modern bank-logo toggle card,
  chips, preview page card + stats cards, primary/tonal bottom actions, and
  modern tab bar. All IDs/behavior preserved.
- **Image to A4 PDF**: modern slot cards, rounded thumbnails, dashed empty
  slot, tonal gallery/crop buttons, soft-red remove, taller primary Arrange
  button.
- **Crop / Arrange**: refined dark bottom bar buttons and gradients; arrange
  quick actions restyled; ArrangeView canvas colors aligned with new palette.
- **Replace-image picker**: custom dialog matching the new dialog style.

## Update flow redesign

- New reusable `util/UiDialogs` creates transparent-window centered card
  dialogs (max width 420dp, 40dp horizontal margin, dim 0.55).
- `dialog_update.xml`: blue gradient header with download icon, title and
  version subtitle; version comparison chips (Installed vs Latest); "What's
  new" box with cleaned release notes; full-width primary "Update" and ghost
  "Baad me" buttons.
- `dialog_update_progress.xml`: custom downloading card with app/version,
  text, rounded horizontal progress bar and percent label. Replaces deprecated
  `ProgressDialog`.
- `dialog_update_message.xml`: shared modern message dialog for install
  permission and download-failure states, using tone-aware icon tile and
  primary/secondary buttons.
- `update/UpdateNotes.java`: pure-Java formatter strips markdown headings,
  `**`, converts `-`/`*` bullets to `•`, trims/truncates; covered by unit tests
  added to `AllTests`.
- `dialog_replace_image.xml`: modern Gallery / Camera / Cancel chooser for
  Image to A4 PDF.

## Version / delivery

- Bump `version.properties` to `2.2.0` / `VERSION_CODE=9`, update
  `release-notes.md`, README, `home_version`, design/plan docs.
- Push to `main`; GitHub Actions runs tests, signed build, signature verify,
  publishes Release `v2.2.0` with `Mtools-2.2.0.apk`.
- Verify API release asset digest vs downloaded SHA-256, manifest version and
  signature; clean temp files.

## Approaches considered

- Native XML backgrounds/styles + pure-Java dialog helpers (picked): phone-safe,
  zero dependencies, works on existing framework theme.
- Bundle custom font + Material-like library: rejected (extra size/dependency).
- Only restyle dialogs: rejected because user approved full modern refresh.
