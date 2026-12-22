# dec-0002: design tokens, themes and icons (TE-05, TE-165)

Date: 2026-12-21. Decided by: the M0 build agent; to be ratified by the tech lead. Values: `prototype/css/tokens.css` and
`docs/plan/02-architecture.md` section 3.4.

## Where the data lives
Token **data** (colours, dp values, durations) is in `shared-core` (`com.vibeskoding.familiar.core.design`), so a later iOS
app reads the same numbers. `ui-system` only binds it to Compose (`FamiliarTheme`, `Argb.toColor()`,
`Dp.toComposeDp()`). Screens hold no literal colour, dp/sp length or duration: the architecture test fails the build on one
(`composeCodeUsesTokensOnly`), and on the forbidden brand colour `#D97757` and spark or star glyphs and icons.

## Contrast, measured (WCAG 2.x relative luminance; asserted by `ThemesTest`)

| Pair | Light | Dark | Gate |
|---|---|---|---|
| text on background / surface / surface-2 | 16.48 / 15.25 / 13.95 | 10.26 / 9.30 / 7.87 | 4.5 |
| muted text on background / surface / surface-2 | 6.90 / 6.38 / 5.84 | 6.08 / 5.51 / 4.66 | 4.5 |
| accent, danger, warning, success, waiting text on background | min 4.89 (waiting on surface) | min 5.38 | 4.5 |
| on-accent on accent | 6.31 | 7.94 | 4.5 |
| code syntax on code background | 4.59 to 21.00 | 5.00 to 11.80 | 4.5 |
| focus, state colours, accent on background | min 3.35 (focus) | min 4.66 | 3.0 |

## The one value that differs from the prototype
The light **code background is `#ffffff`**, not `#f8f8f8`. On `#f8f8f8` the VS Code Light+ number colour `#098658` and
type colour `#267f99` reach only 4.33:1 and 4.32:1. On `#ffffff`, the VS Code Light+ editor background, they reach 4.60:1
and 4.59:1 with every Light+ colour unchanged. Undo: restore `#f8f8f8` and darken those two colours.

## Contrast exemptions, with the reason
- `border` (1.48:1 light, 1.72:1 dark) is a decorative divider; no information depends on it alone (WCAG 1.4.11).
- The `brand` mark on `surface` (2.99:1 light) is decorative and is never a state indicator (DEC-111); on the background it
  is 3.23:1.

## Icons (TE-165)
- **Material Symbols, Outlined, weight 400** (`@material-symbols/svg-400` 0.51.0, Apache-2.0) and **Material Icon Theme**
  (`material-icon-theme` 5.41.0, MIT), vendored as Android vector drawables by `tools/icons/vendor_icons.py`. No icon library
  at runtime.
- M1 subset: **93 UI icons and 15 file icons.** The UI list is every icon named in a screen tagged M1 in `prototype/SPEC.md`
  (55 screens), in the shared UI code and in the action-to-icon table, minus the state shapes drawn natively (dot, ring,
  spinner). `folder_special` was dropped on review: its artwork is a folder with a five-point star, which the trademark rule forbids; the brand guard now checks icon names against an explicit denylist **and** the geometry of every path (a star-shaped sub-path), in resources and in the icon lists. File icons are the families the prototype distinguishes plus defaults.
- Size: 71 KB of XML on disk (57 KB zipped) for 108 vectors, 0.5 % of the 12 MB per-ABI target (NFR-R7); the M0 release
  APK is 1,084,122 B because R8 removes icons that no code uses yet.
- One action-to-icon map (`ActionIcons.of`, an exhaustive `when` over `UiAction`, so an action without an icon does not
  compile) and one file-icon helper (`FileIcons.forFile`). The architecture test requires every function named `*MenuItem`,
  `*SettingsRow`, `*OptionRow` or `*SheetAction` to take a non-null `icon` or `action`.

## Spacing, type and the code-block edge (review m9, m13)
`SpacingTokens` (the 4 dp grid 4 to 48, padding 12, gaps 8 and 12), `TypeTokens` (the prototype's text sizes, the 1.35 and 1.5
line heights and the 1.5 large-text cap) and `PaneTokens.DRAWER_SHARE` (0.85) are added, so the first screen can pad and size
text without writing a literal. `CodeColours.border` (the border token) gives a code block an edge in the light theme, where
its `#ffffff` background equals the page background (1.00:1). Still deferred to TE-166: elevation, and the git, file-type and
terminal colours.

## Not in this task
Type roles (fonts), the layout policy, the full table value test against section 3.4 and the Compose primitives are TE-166 and
later tasks of E-43.
