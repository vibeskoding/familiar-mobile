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
- **Source:** https://github.com/material-extensions/vscode-material-icon-theme (npm `material-icon-theme`, field `license`: `MIT`).
- **Licence:** MIT (the package `LICENSE` file): permission is granted, free of charge, to use, copy, modify and distribute the software, provided
  the copyright notice and the permission notice are included in all copies or substantial portions of it; the software is provided "as is"
  without warranty of any kind.
- **Changes made:** a subset (51 icons: folders and their open variants for src, docs, images, config, test, node, git, github and vscode;
  file icons for markdown, html, css, javascript, typescript, react, json, yaml, toml, xml, table, svg, image, pdf, zip, lock, env, git, docker,
  python, shell, log and a default) is embedded as SVG markup in `js/core/file-icons-data.js` with the element ids removed; colours unchanged.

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

## 4. Product names

"Works with Claude Code" appears as plain text only. Familiar is an independent, unofficial project. It is not
affiliated with, endorsed by, or sponsored by Anthropic. Claude and Claude Code are trademarks of Anthropic PBC.
"Visual Studio Code" names the editor the companion extension runs in; it is a trademark of Microsoft Corporation.
