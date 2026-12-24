# Third-party notices: Familiar for Mobile prototype

This throwaway prototype (`prototype/`) is never shipped. It contains, or uses values from, the third-party material
below. Licences were checked live on 2026-12-21 (sources listed under each entry). Not legal advice.

## 1. Material Symbols (UI icon SVG paths)

- **Title:** Material Symbols (`@material-symbols/svg-400`, Outlined style, weight 400), the Google icon set used on Android.
- **Author:** Google LLC.
- **Source:** https://github.com/marella/material-symbols (SVG packaging, npm `@material-symbols/svg-400` 0.51.0, field `license`:
  `Apache-2.0`); artwork: https://fonts.google.com/icons.
- **Licence:** Apache License 2.0, https://www.apache.org/licenses/LICENSE-2.0 (the package `LICENSE` file).
- **Changes made:** only a subset (about 190 icons) is embedded as SVG path data in `js/core/icons-data.js` and drawn with `currentColor`;
  no shapes were edited. The codicon-name to Material-name map (`Fam.CODICON_TO_MATERIAL`) is ours.
- **Trademarks:** the licence grants no right to Google names or logos. The prototype uses none. Sparkle and star glyphs are not vendored.

Attribution text (About screen, SC-65):

> Icons: Material Symbols by Google, https://fonts.google.com/icons, licensed under the Apache License 2.0
> (https://www.apache.org/licenses/LICENSE-2.0). A subset is embedded as SVG paths; no other changes.

## 1b. Material Icon Theme (file and folder icons)

- **Title:** Material Icon Theme (`material-icon-theme` 5.41.0), the file icon set used in VS Code.
- **Author:** Material Extensions, Copyright (c) 2025 Material Extensions.
- **Source:** https://github.com/material-extensions/vscode-material-icon-theme, tag `v5.41.0`, commit `fc676cab6b20f7db908c22bebc518a51349bf8e0`
  (npm `material-icon-theme` 5.41.0, field `license`: `MIT`; checked 2026-12-22).
- **Licence:** MIT (the package `LICENSE` file), full text:

```
The MIT License (MIT)
Copyright (c) 2025 Material Extensions

Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
```

- **Changes made:** none to the artwork. 288 SVGs (only the icons that the 162 supported extensions, 73 file names and 106 folder names resolve to, plus the
  defaults and 12 light-theme variants) are embedded as markup in `js/core/file-icons-data.js`, written by `tools/gen-file-icons.js` from the package's own
  association tables (`dist/material-icons.json`). The generator keeps the root presentation attributes (`fill="none"`), removes element ids that nothing
  references and makes the ids that gradients and clip paths use unique per icon. Which name gets which icon is the theme's decision, not ours.
- **Not vendored:** icons whose name matches an AI vendor or a spark shape (`claude`, `anthropic`, `gemini`, `copilot`, `openai`, `sparkle`, `star`); the
  generator refuses them (project rule: no spark or asterisk shapes, no vendor marks). A `.claude` folder therefore shows the default folder icon.
- **Trademarks:** the licence grants no right to the names or logos of the technologies the icons depict (JavaScript, Docker, Git, ...); they are
  used only to label file types in the way the theme does.

## 2. Visual Studio Code colour registry (default colour values)

The prototype's state colours reuse default hex values of these VS Code theme colours: `charts.blue` (=
`editorInfo.foreground`), `charts.green`, `charts.purple`, `terminal.ansiBrightYellow`, `foreground`,
`disabledForeground`, `focusBorder`, `editor.background` (dark), and the 16 terminal ANSI defaults. Sources (branch
`main`, read 2026-12-21):
`src/vs/platform/theme/common/colors/chartsColors.ts`, `baseColors.ts`, `editorColors.ts`, and
`src/vs/workbench/contrib/terminal/common/terminalColorRegistry.ts` in https://github.com/microsoft/vscode.

Licence of that source (https://github.com/microsoft/vscode/blob/main/LICENSE.txt):

```
MIT License

Copyright (c) 2015 - present Microsoft Corporation

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

Only colour values are reused; no VS Code code is included.

## 3. Familiar for Visual Studio Code (our own)

The brand glyph (`media/activity.svg`, `media/icon.png`), the state model rules ported from `src/core/model.js`, and
the colours `familiar.failed` and `familiar.otherFolder` come from https://github.com/vibeskoding/familiar-vscode,
MIT licence, copyright Vibeskoding.

The problem report (SC-81) bundles `src/core/redact.js` and `src/core/report-features.js` of the same repository at commit `712fa009`,
**unchanged**, into `vendor/familiar-vscode/report-rules.js` (the shim also hands out the redactor's own primitives), and copies `test/fixtures/report-vectors.json` (synthetic test values only)
next to it, both written by `tools/gen-report-vendor.js`.

## 4. Product names

"Works with Claude Code" appears as plain text only. Familiar is an independent, unofficial project. It is not
affiliated with, endorsed by, or sponsored by Anthropic. Claude and Claude Code are trademarks of Anthropic PBC.
"Visual Studio Code" names the editor the companion extension runs in; it is a trademark of Microsoft Corporation.

## 5. Code colour themes (syntax colours of the code viewer, diffs and chat code blocks)

- **Title:** 40 theme variants of 16 families (list below), read from the npm package `tm-themes` 1.12.13 (https://github.com/shikijs/textmate-grammars-themes,
  MIT, Copyright (c) 2021 Pine Wu, Copyright (c) 2023 Anthony Fu), which redistributes each theme under the licence of the theme's own repository. Package
  table read 2026-12-22; a theme whose licence is not MIT, BSD or Apache-2.0 is rejected by the generator (the package also holds GPL-3.0 Aurora X: not used).
- **Changes made:** only colours are used, no code or artwork: `tools/gen-code-themes.js` takes, for each theme, the colours of its own TextMate rules for
  the scopes keyword, control, string, number, comment, function, type, variable, tag and attribute, the editor background and foreground, and the hue of
  its added and removed colours for diff tints (10 % line, 20 % word). A colour below 4.5:1 on the background is moved along its lightness (hue and
  saturation kept) to 4.8:1; 120 of 440 role colours are adjusted and each original is kept in the data (`adjusted`). Result: `js/lib/system-14.js`.
- **Sources, copyright and licence per repository** (each licence text is in the `NOTICE` file of `tm-themes` and at the URL given):

- **microsoft/vscode** (MIT). Variants: VS Code Light+ (`light-plus`), VS Code Dark+ (`dark-plus`), Monokai (`monokai`), Solarized Light (`solarized-light`), Solarized Dark (`solarized-dark`). Copyright (c) 2015 - present Microsoft Corporation Licence: https://raw.githubusercontent.com/microsoft/vscode/main/LICENSE.txt
- **primer/github-vscode-theme** (MIT). Variants: GitHub Light (`github-light`), GitHub Light high contrast (`github-light-high-contrast`), GitHub Dark (`github-dark`), GitHub Dark dimmed (`github-dark-dimmed`), GitHub Dark high contrast (`github-dark-high-contrast`). Copyright (c) 2020 Primer Licence: https://raw.githubusercontent.com/primer/github-vscode-theme/main/LICENSE
- **akamud/vscode-theme-onelight** (MIT). Variants: One Light (`one-light`). Copyright (c) 2015 Mahmoud Ali Licence: https://raw.githubusercontent.com/akamud/vscode-theme-onelight/master/LICENSE
- **Binaryify/OneDark-Pro** (MIT). Variants: One Dark (`one-dark-pro`). Copyright (c) 2013-2022 Binaryify Licence: https://raw.githubusercontent.com/Binaryify/OneDark-Pro/master/LICENSE.txt
- **dracula/visual-studio-code** (MIT). Variants: Dracula (`dracula`), Dracula Soft (`dracula-soft`). Copyright (c) 2016 Dracula Theme Licence: https://raw.githubusercontent.com/dracula/visual-studio-code/main/LICENSE
- **arcticicestudio/nord-visual-studio-code** (MIT). Variants: Nord (`nord`). Copyright (c) 2016-present Sven Greb <development@svengreb.de> (https://www.svengreb.de) Licence: https://raw.githubusercontent.com/nordtheme/visual-studio-code/develop/license
- **enkia/tokyo-night-vscode-theme** (MIT). Variants: Tokyo Night (`tokyo-night`). Copyright (c) 2018-present Enkia Licence: https://raw.githubusercontent.com/tokyo-night/tokyo-night-vscode-theme/master/LICENSE.txt
- **catppuccin/vscode** (MIT). Variants: Catppuccin Latte (`catppuccin-latte`), Catppuccin Mocha (`catppuccin-mocha`), Catppuccin Macchiato (`catppuccin-macchiato`), Catppuccin Frappé (`catppuccin-frappe`). Copyright (c) 2021 Catppuccin Licence: https://raw.githubusercontent.com/catppuccin/vscode/main/LICENSE
- **jdinhify/vscode-theme-gruvbox** (MIT). Variants: Gruvbox Light (`gruvbox-light-medium`), Gruvbox Dark (`gruvbox-dark-medium`). Copyright © 2017 JD Licence: https://raw.githubusercontent.com/jdinhify/vscode-theme-gruvbox/main/LICENSE
- **antfu/vsc-material-theme** (Apache-2.0). Copyright 2017 Mattia Astorino and Material Theme contributors. Variants: Material Lighter (`material-theme-lighter`), Material Default (`material-theme`), Material Darker (`material-theme-darker`), Material Ocean (`material-theme-ocean`), Material Palenight (`material-theme-palenight`). Licence: https://raw.githubusercontent.com/antfu/vsc-material-theme/main/LICENSE
- **sdras/night-owl-vscode-theme** (MIT). Variants: Night Owl Light (`night-owl-light`), Night Owl (`night-owl`). Copyright (c) 2018 Sarah Drasner Licence: https://raw.githubusercontent.com/sdras/night-owl-vscode-theme/main/LICENSE.md
- **ayu-theme/vscode-ayu** (MIT). Variants: Ayu Light (`ayu-light`), Ayu Dark (`ayu-dark`), Ayu Mirage (`ayu-mirage`). Copyright (c) 2016 Ike Kurghinyan Licence: https://raw.githubusercontent.com/ayu-theme/vscode-ayu/master/LICENSE
- **rose-pine/vscode** (MIT). Variants: Rosé Pine Dawn (`rose-pine-dawn`), Rosé Pine (`rose-pine`), Rosé Pine Moon (`rose-pine-moon`). Copyright (c) 2021 Rosé Pine Licence: https://raw.githubusercontent.com/rose-pine/vscode/main/LICENSE
- **sainnhe/everforest-vscode** (MIT). Variants: Everforest Light (`everforest-light`), Everforest Dark (`everforest-dark`). Copyright (c) 2020 sainnhe Licence: https://raw.githubusercontent.com/sainnhe/everforest-vscode/master/LICENSE
- **antfu/vscode-theme-vitesse** (MIT). Variants: Vitesse Light (`vitesse-light`), Vitesse Dark (`vitesse-dark`), Vitesse Black (`vitesse-black`). Copyright (c) 2020 Primer Copyright (c) 2021 Anthony Fu Licence: https://raw.githubusercontent.com/antfu/vscode-theme-vitesse/main/LICENSE.md

- **MIT text** (the same words in all MIT entries above, with that entry's copyright line):

```
Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

- **Apache-2.0** (Material, `antfu/vsc-material-theme`): https://www.apache.org/licenses/LICENSE-2.0; the colours are used unmodified except the contrast adjustment
  above, and the adjusted values are marked in the data.
- **Trademarks:** theme and product names (GitHub, Dracula, Monokai, Solarized, Nord, Tokyo Night, Catppuccin, Gruvbox, Material, Night Owl, Ayu, Rosé Pine,
  Everforest, Vitesse, VS Code) name the colour schemes only; Familiar is not affiliated with their authors.

## 6. Mermaid (diagram renderer for ```mermaid blocks)

- **Title:** Mermaid 12.4.1 (`mermaid` on npm, https://github.com/mermaid-js/mermaid), the bundle `dist/mermaid.min.js` (5.76 MB; 13.0.0, used before, was
  2.66 MB), **modified by Familiar** (below), in `vendor/mermaid/` and loaded once, on the first diagram, from the app folder (no network). Loaded with
  `securityLevel: "strict"` and SVG labels; the SVG it returns is cleaned before it enters the page. 12.4.1 is the version familiar-vscode ships (DEC-171).
- **Licence:** MIT (npm field `license`; tarball integrity checked against the registry, 2026-12-23; the package `LICENSE` is `vendor/mermaid/LICENSE`). The
  bundle carries third-party code under other permissive licences; the package file `THIRD_PARTY_NOTICES` is in `vendor/mermaid/` (Pele, MIT), and the bundle's
  header comments name the rest. **[UNVERIFIED]** for 12.4.1: the ISC parts listed for 13.0.0 (d3 modules) are still inside; the licence inventory of the
  shipped app's renderer is US-154 and OB-22.
- **Modification (2026-12-24):** the YAML loader inside the bundle (js-yaml) refuses every alias (`*name`): its one function `readAlias` throws, so neither the
  front matter nor `@{...}` data can expand without bound. Nothing else changes. The edit is an exact replacement in `tools/mermaid-no-alias.js`, applied by
  `tools/gen-reply-vendor.js` (`--mermaid <package folder>`); a Mermaid version without exactly one such reader fails there. SHA-256 of `mermaid.min.js`:
  - as published (npm 12.4.1): `9b5293fd4b93ee841010d1089147c585d2a29a7f9605070d2a0d8d3c32f90820`
  - as vendored: `0d0bd51cce64d5bf2e719a6d5063155bf867caa4f2110df240cb24e8733332c9`

## 7. draw.io, Excalidraw, CSV, path and math rules (our own, from familiar-vscode)

- **Title:** modules of https://github.com/vibeskoding/familiar-vscode at commit `e5f82b6a`, MIT, copyright Vibeskoding, bundled **unchanged** into
  `vendor/familiar-vscode/reply-rules.js` by `tools/gen-reply-vendor.js`: format detection, path scanning, the draw.io and Excalidraw SVG writers, the math
  delimiters and the MathML cleaner, the CSV/TSV parser, the ANSI colour parser, the SVG-to-`data:` URL rule and the alignment rule of table columns (`src/webview/table-columns.js`). The table of
  slash commands in `js/lib/files-17.js` is a copy of the data in its `src/core/command-routes.js` at `6e048b3`.
- The draw.io writer is our own: no draw.io code or stencil library is included; an unknown shape is a rectangle with its library name. "draw.io" and
  "Excalidraw" name the file formats only.
- The Excalidraw writer follows the drawing behaviour of Excalidraw (https://github.com/excalidraw/excalidraw), MIT, Copyright (c) 2020 Excalidraw (MIT text as
  in section 2, with that copyright line).
- The Excalidraw fonts that familiar-vscode embeds are **not** included (SIL Open Font License, outside the shipped list): the phone's fonts draw the text.

## 8. rough.js and perfect-freehand (hand-drawn strokes of Excalidraw scenes)

- **rough.js** 4.6.6 (https://github.com/rough-stuff/rough), MIT, Copyright (c) 2019 Preet Shihn; its own dependencies `hachure-fill`, `path-data-parser`,
  `points-on-curve`, `points-on-path` (MIT, same author) are inside its bundled build. **perfect-freehand** 1.2.3
  (https://github.com/steveruizok/perfect-freehand), MIT, Copyright (c) 2021 Stephen Ruiz Ltd. Both inside `vendor/familiar-vscode/reply-rules.js`, whose
  header holds both MIT texts; versions and integrity checked against the npm registry, 2026-12-23; OSV listed no vulnerability for them that day.

## 9. Temml (math)

- **Title:** Temml 0.14.1 (https://github.com/ronkok/Temml), TeX to MathML, `vendor/temml/temml.min.js`, **modified by Familiar** and loaded on the first
  formula; `temml.css` is the package's `Temml-Local.css` without its `@font-face` rule (the one font file is not included).
- **Modification (2026-12-23):** an output budget. `renderToString(tex, {budget: {cells, elements, tokens}})` counts table cells and MathML elements
  where they are built and written, and macro tokens where they are expanded, and throws a `ParseError` when one runs out; nothing else changes.
  The edits are exact replacements in `tools/temml-budget.js`, applied by `tools/gen-reply-vendor.js`; a Temml version they do not fit fails there.
- **Licence:** MIT, `vendor/temml/LICENSE`. Loaded with `trust: false` (no links, images or raw attributes from a formula); the MathML is cleaned as well.
  The prototype parses Temml's MathML string: its DOM builder (`temml.render`) is quadratic in the formula's length (32,000 characters 1.8 s in
  Chromium, measured 2026-12-23), the string output is linear.

## 10. Choice of renderers (compared 2026-12-23, npm registry and OSV)

| Need | Chosen | Compared with | Why |
|---|---|---|---|
| draw.io | own SVG writer (MIT, no dependency) | `@maxgraph/core` 0.25.3 (Apache-2.0, 7.2 MB unpacked, modules that need a bundler, draws into the page's DOM); `mxgraph` 4.2.2 (deprecated, CVE-2022-40440) | a picture as `data:` URL cannot run or load anything; nothing to fetch |
| Excalidraw | own SVG writer with rough.js and perfect-freehand | `@excalidraw/utils` 0.1.10 (MIT, 96 MB unpacked, 8 dependencies); `@excalidraw/excalidraw` 0.18.1 (MIT, needs React, 31 dependencies) | two small libraries, offline |
| Math | Temml 0.14.1 (MIT, 169 KB, no dependency) | KaTeX 0.19.1 (MIT, JS, CSS and fonts); MathJax 4.1.3 (Apache-2.0, 20 MB unpacked) | MathML is drawn by the browser; smallest |
