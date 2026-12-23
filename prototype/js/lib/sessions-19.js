/*
 * sessions-19: redaction of a problem report. The shared classes of Familiar for Visual Studio Code, unchanged
 * (vendor/familiar-vscode/report-rules.js), with the mobile classes around them (SPEC SC-81 "Redaction"). Pure: no DOM, no store.
 *
 *   redaction.redact(text, {names, hide, context}) -> {text, hidden: {kind: count}}
 *       hide:    texts the user chose to hide, taken out wherever they stand
 *       names:   {literals: [[value, mark]], lines: Set of chat lines} known to this phone; absent for app-written text
 *       context: {home, user, host} for the shared classes (a phone has none; the shared vectors pass one)
 *   redaction.summary(hidden) -> "3 items hidden: 2 paths, 1 host"
 *   redaction.segments(text) -> [{text, chip}]   the text cut at every mark, for the preview
 *   redaction.lineKey(line) -> the form a chat line is compared in ('' when too short to be recognised)
 *
 * Order: whole chat lines, literal names, the mobile patterns that must see a text before the shared ones, the shared
 * classes, the mobile patterns for what is left. Time O((patterns + hidden texts) x length + total length of the names), space O(length):
 * every pattern starts at a literal or a look-behind and repeats only bounded or non-overlapping runs.
 */
(function (Fam) {
  'use strict';
  const lib = (Fam.lib.system = Fam.lib.system || {});

  const MIN_NAME = 3;
  const MIN_LINE = 24;

  // Invisible characters inside a word go first (a soft hyphen must not split a token); bidi and control characters that
  // remain are shown as text, so a note cannot reorder the layout.
  const WORD_SPLITTERS = /(?<=[\w-])[\u00AD\u200B-\u200D\u2060\uFEFF]+(?=[\w-])/g;
  const CONTROLS = /[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F-\u009F\u061C\u200E\u200F\u202A-\u202E\u2066-\u2069]/g;
  const visible = (c) => '<U+' + c.charCodeAt(0).toString(16).toUpperCase().padStart(4, '0') + '>';

  const HOME_PART = /\/(?:home|Users)\//;
  const octetsValid = (run) => run.split('.').every((part) => Number(part) <= 255);
  const SOURCE_EXTENSIONS = /\.(?:js|jsx|ts|tsx|kt|kts|java|py|go|rs|rb|php|c|h|cpp|swift|vue|md|json|yml|yaml|toml|xml|css|html|sh|txt|log|gradle)$/i;

  // Before the shared classes: shapes a wider shared rule would otherwise take apart or label less precisely.
  const BEFORE = Object.freeze([
    [/\b(?:content|file):\/\/[^\s"'<>]+/gi, '[path]'],
    // A path under a system or storage root, before the shared base64 rule takes it for a key. A home inside it is left
    // to the shared rules, which know names with spaces.
    [/(?<![\w~.:/\\<\]-])\/(?:storage|sdcard|data|mnt|media|root|opt|srv|var|usr|etc|tmp|run)\/[^\s"'<>|()]*/g, (run) => (HOME_PART.test(run) ? run : '[path]')],
    // A SHA256 fingerprint, also wrapped over two lines.
    [/(?<![A-Za-z0-9])(SHA256:[ \t]?)([A-Za-z0-9+/_=-]{6,})(\r?\n[ \t]{0,8}[A-Za-z0-9+/_=-]{1,43}(?=[ \t]*(?:\r?\n|$)))?/g,
      (all, label, head, tail) => label + '[fingerprint]' + (tail && head.length >= 43 ? tail : '')],
    [/(?<![\w:])(?:MD5:)?(?:[0-9a-f]{2}:){15}[0-9a-f]{2}(?![\w:])/gi, '[fingerprint]'],
    [/\b(?:ssh-(?:ed25519|rsa|dss)|ecdsa-sha2-nistp(?:256|384|521)|sk-(?:ssh-ed25519|ecdsa-sha2-nistp256)@openssh\.com)[ \t]{1,4}AAAA[A-Za-z0-9+/=]{16,}(?:[ \t]{1,4}[^\s@]{1,64}@[^\s]{1,64})?/g, '[key]'],
    // Push tokens and endpoints (FCM, UnifiedPush, ntfy).
    [/(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{6,64}:APA91[A-Za-z0-9_-]{20,}/g, '[push token]'],
    [/\bhttps?:\/\/(?:[A-Za-z0-9-]{1,63}\.){0,8}(?:ntfy|unifiedpush)(?:\.[A-Za-z0-9-]{1,63}){0,8}(?::\d{1,5})?\/[^\s"'<>]*/gi, '[push token]'],
    [/(?<![\w./-])ntfy\.[a-z]{2,8}\/[^\s"'<>]+/gi, '[push token]'],
    [/(\bntfy[ \t_-]{0,3}topic[ \t]{0,4}[:=]?[ \t]{0,4})(?![\s[:=])[^\s,;]+/gi, '$1[push token]'],
    // Pairing codes, approval nonces, hook lease ids and key alias names.
    [/(\b(?:(?:pairing|pair|approval)[ \t_-]{0,3})?(?:code|pin)\b[^\d\r\n]{0,16})\d(?:[ -]?\d){5,11}(?!\d)/gi, '$1[pairing secret]'],
    [/(\b(?:nonce|lease[ \t_-]{0,3}id|key[ \t_-]{0,3}alias)\b[ \t]{0,4}[:=]?[ \t]{0,4})(?:[0-9A-F]{8}(?:[ \t][0-9A-F]{1,8}){1,15}|(?![\s[:=])(?=[^\s,;]{0,64}\d)[^\s,;]{6,})/gi, '$1[pairing secret]'],
    // ssh, scp, sftp, mosh and rsync targets, also with spaces around the @.
    [/(\b(?:ssh|scp|sftp|mosh|rsync)\b(?:[ \t]{1,4}-[A-Za-z0-9]{1,4}(?:[ \t]{1,4}(?!-)[A-Za-z0-9._=,:/~-]{1,128})?){0,8}[ \t]{1,4})[A-Za-z0-9._-]{1,64}[ \t]{0,2}@[ \t]{0,2}[A-Za-z0-9-]{1,63}(?:\.[A-Za-z0-9-]{1,63}){0,8}/g, '$1[user]@[host]'],
    [/(\bssh[ \t]{1,4})(?:[A-Za-z0-9-]{1,63}\.){1,8}[A-Za-z]{2,24}(?![\w.-])/g, '$1[host]'],
    // A quoted path may hold spaces.
    [/(["'`])((?:~[A-Za-z0-9_-]{0,32}|[A-Za-z]:)?[\\/][^"'`\r\n]{0,4096})\1/g,
      (all, quote, body) => (body.split(/[\\/]/).length > 2 ? quote + '[path]' + quote : all)],
    [/(?<![\w.~-])~[A-Za-z_][A-Za-z0-9_-]{2,31}(?=[\\/])[^\s"'<>|]*/g, '~[user]/[path]'],
    [/(\bcd[ \t]{1,4})~[A-Za-z_][A-Za-z0-9_-]{2,31}(?![\w-])/g, '$1~[user]'],
  ]);

  // After the shared classes: what they leave that a phone report must not carry.
  const AFTER = Object.freeze([
    // user@host without a dot in the host (an address with a dot is an email or an ssh target already).
    [/(?<![\w.%+@#/:\]-])[A-Za-z_][A-Za-z0-9._-]{0,63}@[A-Za-z0-9-]{1,63}(?![A-Za-z0-9.@-])/g, '[user]@[host]'],
    [/(?<![\w.%+@#/:\]-])[A-Za-z_][A-Za-z0-9._-]{1,63}@(?=[ \t]*(?:\r?\n|$))/g, '[user]@'],
    // Private network names (.local, .lan, MagicDNS and the like).
    [/(?<![\w.@-])(?:[A-Za-z0-9_-]{1,63}\.){1,10}(?:local|lan|internal|intranet|corp|localdomain|home\.arpa|ts\.net)(?![\w-]|\.\w)/gi, '[host]'],
    // A name with three labels or more in front of a port; a source file with a line number stays.
    [/(?<![\w.@/-])(?:[A-Za-z0-9-]{1,63}\.){2,10}[A-Za-z]{2,24}(?=:\d{2,5}(?!\d))/g, (name) => (SOURCE_EXTENSIONS.test(name) ? name : '[host]')],
    [/(\b(?:host|hostname)[ \t]{0,4}[:=][ \t]{0,4})(?!\[)[A-Za-z0-9._-]{2,253}/gi, '$1[host]'],
    // Dotted quads with leading zeros.
    [/(?<![\d.])\d{1,3}(?:\.\d{1,3}){3}(?!\.?\d)/g, (run) => (octetsValid(run) ? '[ip]' : run)],
    // Any other absolute path of two parts or more, and a two-part Windows path.
    [/(?<![\w~.:/\\<\]-])\/[^/\s"'<>|()[\]]{1,255}\/[^\s"'<>|()]*/g, '[path]'],
    [/(?<!\w)[A-Za-z]:\\{1,2}[^\\\s"'<>|]{1,255}\\[^\s"'<>|]*/g, '[path]'],
    [/(?<![\w./\\-])(?:id_(?:rsa|dsa|ecdsa|ed25519)(?:_sk)?(?:\.pub)?|[\w-]{1,64}(?:\.[\w-]{1,64}){0,4}\.(?:pem|ppk))(?![\w-])/g, '[key file]'],
  ]);

  // mark -> kind, and kind -> [one, many] for the summary line.
  const MARKS = Object.freeze({
    '[redacted]': 'secret', '[key]': 'key', '[fingerprint]': 'fingerprint', '[key file]': 'key file', '[push token]': 'push token',
    '[pairing secret]': 'pairing secret', '[host]': 'host', '[ip]': 'address', '[mac]': 'address', '[user]': 'name', '[computer]': 'name',
    '[session]': 'name', '[project]': 'name', '[device]': 'name', '[path]': 'path', '[email]': 'email', '[number]': 'number',
    '[phone]': 'number', '[remote]': 'remote', '[chat text]': 'chat line', '[hidden]': 'hidden text',
  });
  const PLURALS = Object.freeze({
    secret: 'secrets', key: 'keys', fingerprint: 'fingerprints', 'key file': 'key files', 'push token': 'push tokens',
    'pairing secret': 'pairing secrets', host: 'hosts', address: 'addresses', name: 'names', path: 'paths', email: 'emails',
    number: 'numbers', remote: 'remotes', 'chat line': 'chat lines', 'hidden text': 'hidden texts',
  });
  const MARK_PATTERN = new RegExp(Object.keys(MARKS).map((m) => m.replace(/[[\]]/g, '\\$&')).join('|'), 'g');
  // A bare "~" the shared classes put for a home folder (not the one in front of /[path] or [user]).
  const HOME_MARK = /~(?!\/\[path\]|\[user\])/g;

  const escapeRegex = (value) => value.replace(/[.*+?^${}()|[\]\\/]/g, '\\$&');
  const lineKey = (line) => {
    const key = String(line).normalize('NFC').trim().replace(/\s+/g, ' ');
    return key.length >= MIN_LINE ? key : '';
  };

  const compiled = new WeakMap();
  // One alternation of every literal, the longest first, so "Atlas web" wins over "Atlas". Compiled once per names object.
  function literalRule(literals) {
    if (compiled.has(literals)) return compiled.get(literals);
    const marks = new Map();
    literals.forEach(([value, mark]) => {
      const name = String(value || '').normalize('NFC').trim();
      if (name.length >= MIN_NAME && !marks.has(name.toLowerCase())) marks.set(name.toLowerCase(), [name, mark]);
    });
    const names = Array.from(marks.values()).map(([name]) => name).sort((a, b) => b.length - a.length);
    const rule = names.length ? [new RegExp('(?<![\\p{L}\\p{N}_])(?:' + names.map(escapeRegex).join('|') + ')(?![\\p{L}\\p{N}_])', 'giu'),
      (found) => (marks.get(found.toLowerCase()) || [found, '[hidden]'])[1]] : null;
    compiled.set(literals, rule);
    return rule;
  }

  function hideNames(text, names) {
    let out = text;
    if (names.lines && names.lines.size) out = out.split('\n').map((line) => (names.lines.has(lineKey(line)) ? '[chat text]' : line)).join('\n');
    const rule = names.literals ? literalRule(names.literals) : null;
    return rule ? out.replace(rule[0], rule[1]) : out;
  }

  const apply = (text, rules) => rules.reduce((out, [pattern, replacement]) => out.replace(pattern, replacement), text);

  function tally(text) {
    const counts = new Map();
    (text.match(MARK_PATTERN) || []).forEach((mark) => counts.set(mark, (counts.get(mark) || 0) + 1));
    counts.set('~', (text.match(HOME_MARK) || []).length);
    return counts;
  }

  // What the pass added: the marks of the result that the input did not have.
  function hiddenBetween(before, after) {
    const had = tally(before);
    const hidden = {};
    tally(after).forEach((count, mark) => {
      const gained = count - (had.get(mark) || 0);
      const kind = mark === '~' ? 'path' : MARKS[mark];
      if (gained > 0) hidden[kind] = (hidden[kind] || 0) + gained;
    });
    return hidden;
  }

  function redact(input, options) {
    if (typeof input !== 'string') return { text: '', hidden: {} };
    const o = options || {};
    const start = input.normalize('NFC').replace(WORD_SPLITTERS, '');
    const chosen = (o.hide || []).reduce((out, part) => (part ? out.split(part.normalize('NFC')).join('[hidden]') : out), start);
    const named = o.names ? hideNames(chosen, o.names) : chosen;
    const shared = Fam.famivsReport.redaction.redactReport(apply(named, BEFORE), o.context || {});
    const text = apply(shared, AFTER).replace(CONTROLS, visible);
    return { text, hidden: hiddenBetween(start, text) };
  }

  function summary(hidden) {
    const entries = Object.entries(hidden).sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]));
    const total = entries.reduce((sum, [, count]) => sum + count, 0);
    if (!total) return 'Nothing hidden';
    return total + (total === 1 ? ' item' : ' items') + ' hidden: ' + entries.map(([kind, count]) => count + ' ' + (count === 1 ? kind : PLURALS[kind])).join(', ');
  }

  function segments(text) {
    const out = [];
    let from = 0;
    for (const found of text.matchAll(MARK_PATTERN)) {
      if (found.index > from) out.push({ text: text.slice(from, found.index), chip: false });
      out.push({ text: found[0], chip: true });
      from = found.index + found[0].length;
    }
    if (from < text.length) out.push({ text: text.slice(from), chip: false });
    return out;
  }

  lib.redaction = Object.freeze({ redact, summary, segments, lineKey });
}(window.Fam = window.Fam || {}));
