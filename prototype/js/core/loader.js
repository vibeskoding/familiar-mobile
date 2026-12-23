(function (Fam) {
  'use strict';
  // Writes the script and style tags in dependency order (synchronous document.write works from file://).
  // Nobody edits a list: screens and lib slots are generated from the id ranges in screen-catalog.js.
  const CORE = ['kernel', 'bus', 'clock', 'store', 'scope', 'icons-data', 'file-icons-data', 'icons', 'model', 'name-matcher', 'status-icon', 'layout', 'ui-basic', 'ui-overlay', 'notify',
    'biometric', 'lock', 'scripts', 'routes', 'router', 'shell', 'device', 'panel', 'debug'];
  const CSS_CORE = ['tokens', 'base', 'layout', 'components', 'shell', 'panel'];
  const pad = (n) => String(n).padStart(2, '0');
  const out = [];
  const css = (href) => out.push('<link rel="stylesheet" href="' + href + '">');
  const js = (src) => out.push('<script src="' + src + '"><\/script>');

  CSS_CORE.forEach((n) => css('css/' + n + '.css'));
  Fam.LIB_MODULES.forEach((m) => { for (let k = 1; k <= Fam.LIB_SLOTS; k += 1) css('css/lib/' + m + '-' + pad(k) + '.css'); });
  Fam.screenIds().forEach((id) => css('css/screens/' + id + '.css'));
  CORE.forEach((n) => js('js/core/' + n + '.js'));
  js('vendor/familiar-vscode/reply-rules.js'); // format rules and diagram writers (tools/gen-reply-vendor.js)
  js('vendor/familiar-vscode/report-rules.js'); // shared problem-report redaction and features (tools/gen-report-vendor.js)
  js('js/data/fake-data.js');
  Fam.LIB_MODULES.forEach((m) => { for (let k = 1; k <= Fam.LIB_SLOTS; k += 1) js('js/lib/' + m + '-' + pad(k) + '.js'); });
  Fam.screenIds().forEach((id) => js('js/screens/' + id + '.js'));
  js('js/core/boot.js');
  document.write(out.join('\n'));
}(window.Fam = window.Fam || {}));
