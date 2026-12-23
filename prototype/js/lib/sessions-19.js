/*
 * sessions-19: redaction of a problem report. The shared rules of Familiar for Visual Studio Code, unchanged
 * (vendor/familiar-vscode/report-rules.js), with the mobile rules among them (SPEC SC-81 "Redaction"). Pure: no DOM, no store.
 *
 *   redaction.plain(text) -> the form names, chosen texts and chat lines are compared in
 *   redaction.redact(text, {names, hide, context}) -> {text, hidden: {kind: count}}
 *       names:   {literals, short, chat} known to this phone (problemReport.names()); absent for app-written text
 *       hide:    texts the user chose to hide, taken out wherever they stand
 *       context: {home, user, host} for the shared rules (a phone has none; the shared vectors pass one)
 *   redaction.chatIndex(texts) -> {lines, grams}   what a pasted or retyped piece of chat is recognised by
 *   redaction.summary(hidden) -> "3 items hidden: 2 paths, 1 host"
 *   redaction.segments(text) -> [{text, chip}]     the text cut at every mark, for the preview
 *
 * As the shared pass does, every rule runs over several forms of the text, each by itself (as it is; terminal sequences,
 * controls and invisible characters each removed or made a space, in all eight combinations; percent escapes decoded), and
 * at every place where something was removed; what any of them takes out is taken out of the input, so a normalisation
 * can only add redaction. In each form the secret rules run first, then the phone's patterns, then the shared generic runs,
 * then hosts and paths. What the user chose to hide, the known names and the chat are read by themselves (in the input and
 * in every form), so they cannot break a word a secret rule needs.
 * Time O(forms x (patterns + hidden texts) x length + total length of the names), space O(length + total length of the
 * names): every pattern starts at a literal or a look-behind and repeats only bounded or non-overlapping runs, and the known
 * names are found all at once (core/name-matcher).
 */
(function (Fam) {
  'use strict';
  const lib = (Fam.lib.system = Fam.lib.system || {});

  const MIN_NAME = 3;
  const MIN_LINE = 24;
  const GRAM_WORDS = 5;
  const FNV_OFFSET = 2166136261;
  const FNV_PRIME = 16777619;

  // ---- forms of a text ---------------------------------------------------------------------------------------------
  const shared = () => Fam.famivsReport.redaction.internals;
  const classes = () => Fam.famivsReport.redaction.CLASSES;
  // Line separators become newlines. Bidi marks, which can reorder the lines a reader sees, never stay in the result.
  const LINE_STEPS = Object.freeze([[/\r\n?|[\u2028\u2029]/g, '\n']]);
  const BIDI_MARKS = /[\u061C\u200E\u200F\u202A-\u202E\u2066-\u2069]/g;
  // Cyrillic and Greek letters that read as Latin ones, folded only in a word that also holds Latin letters.
  const LOOKALIKES = Object.freeze(Object.fromEntries([
    ...'\u0430a\u0435e\u043Eo\u0440p\u0441c\u0443y\u0445x\u0455s\u0456i\u0458j\u04BBh\u0501d\u051Bq\u051Dw\u043Ak\u043Cm\u0442t\u0432b\u043Dh'.match(/../gu),
    ...'\u0410A\u0412B\u0415E\u041AK\u041CM\u041DH\u041EO\u0420P\u0421C\u0422T\u0423Y\u0425X\u0405S\u0406I\u0408J'.match(/../gu),
    ...'\u03B1a\u03BFo\u03C1p\u03BDv\u03B9i\u03BAk\u03C5u\u0391A\u0392B\u0395E\u0396Z\u0397H\u0399I\u039AK\u039CM\u039DN\u039FO\u03A1P\u03A4T\u03A7X\u03A5Y'.match(/../gu),
  ].map((pair) => [pair[0], pair[1]])));
  const LOOKALIKE = new RegExp('[' + Object.keys(LOOKALIKES).join('') + ']', 'g');
  const unmask = (word) => (/[A-Za-z]/.test(word) ? word.replace(LOOKALIKE, (letter) => LOOKALIKES[letter]) : word);
  const UNMASK_STEP = Object.freeze([/[\p{L}\p{M}]+/gu, unmask]);
  const plainClass = () => classes().slice(0, 1);
  // The matching form of a document: invisible characters out, look-alikes made plain (as the shared rules do it, and the
  // letters of other scripts).
  const foldedDoc = (doc, context) => {
    const s = shared();
    const first = s.apply(plainClass(), doc, context);
    return s.apply(plainClass(), s.normalised(first, [s.IGNORABLES, s.LOOK_ALIKES, UNMASK_STEP]), context);
  };
  // Terminal sequences, controls and invisible characters of what the user typed, each kind removed or made a space, as the
  // shared pass forms its texts. The first combination removes all three.
  const noise = (controls) => [shared().SEQUENCES, controls, shared().IGNORABLES[0]];
  // Noise the text does not hold gives no second form: only the kinds present are combined.
  const noiseGaps = (text, patterns) => patterns.reduce((list, pattern) => {
    const gaps = text.search(pattern) < 0 ? [''] : ['', ' '];
    return list.flatMap((chosen) => gaps.map((gap) => [...chosen, gap]));
  }, [[]]);
  const lineDoc = (input) => shared().normalised(shared().documentOf(input), LINE_STEPS);
  const strippedDoc = (lines, patterns, gaps) => shared().normalised(lines, gaps.map((gap, i) => [patterns[i], gap]));
  const plain = (text) => unmask(shared().folded(strippedDoc(lineDoc(String(text)), noise(shared().CONTROLS), ['', '', '']).text));

  // ---- mobile patterns ------------------------------------------------------------------------------------------
  const HOME_PART = /\/(?:home|Users)\//;
  const SOURCE_EXTENSIONS = /\.(?:js|jsx|ts|tsx|kt|kts|java|py|go|rs|rb|php|c|h|cpp|swift|vue|md|json|yml|yaml|toml|xml|css|html|sh|txt|log|gradle)$/i;
  const octetsValid = (run) => run.split('.').every((part) => Number(part) <= 255);
  const DATE_DIGITS = /^(?:19|20)\d\d(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\d|3[01])$/;
  const TOKEN_PREFIX = 'github_pat_|glpat-|ovsx[a-z]{0,4}_|xox[abposr]-|tskey-|do[opr]_v1_|hf_';
  // A piece after the break is not the name of the next line: an identifier before ":" or "=" (the shared rule's own test).
  const NOT_A_NAME = '(?![A-Za-z]{1,40}\\d{0,3}(?:[_-][A-Za-z]{1,40}\\d{0,3}){0,8}["\']?[ \\t]{0,8}[:=])';
  // A known prefix, its token, and the pieces of it that a space or a new line split off (each with letters and digits).
  const SPLIT_TOKEN = new RegExp('(?<![A-Za-z0-9_])(?:' + TOKEN_PREFIX + ')[A-Za-z0-9_.-]{0,200}'
    + '(?:(?:[ \\t]{1,4}|[ \\t]{0,4}\\n[ \\t]{0,8})' + NOT_A_NAME + '(?=[A-Za-z0-9_-]{0,64}\\d)(?=[A-Za-z0-9_-]{0,64}[A-Za-z])[A-Za-z0-9_-]{4,200}(?![A-Za-z0-9_-])){1,6}', 'g');
  const FINGERPRINT_CHARS = 43;

  // A SHA256 fingerprint takes the following lines of base64 until it has its 43 characters.
  function fingerprint(all, label, head, tail) {
    const lines = tail.split('\n').slice(1);
    let length = head.length;
    let used = 0;
    while (used < lines.length && length < FINGERPRINT_CHARS) {
      length += lines[used].trim().length;
      used += 1;
    }
    return label + '[fingerprint]' + lines.slice(used).map((line) => '\n' + line).join('');
  }

  // By themselves, before the rest: what a shared secret rule would take only in part (a split token of another kind; an
  // MD5 fingerprint, which reads like a .pgpass line).
  const FIRST_RULES = Object.freeze([
    [SPLIT_TOKEN, '[redacted]'],
    [/(?<![\w:])(?:MD5:)?(?:[0-9a-f]{2}:){15}[0-9a-f]{2}(?![\w:])/gi, '[fingerprint]'],
  ]);

  // After the shared secret rules and before the generic runs, names and paths, which would otherwise take these shapes
  // apart or label them less precisely.
  const PHONE = Object.freeze([
    // A path under a system or storage root, before the shared base64 rule takes it for a key.
    [/\b(?:content|file):\/\/[^\s"'<>]+/gi, '[path]'],
    // A home inside it is left to the shared rules, which know names with spaces.
    [/(?<![\w~.:/\\<\]-])\/(?:storage|sdcard|data|mnt|media|root|opt|srv|var|usr|etc|tmp|run)\/[^\s"'<>|()]*/g, (run) => (HOME_PART.test(run) ? run : '[path]')],
    [/(?<![A-Za-z0-9])(SHA256:[ \t]?)([A-Za-z0-9+/_=-]{6,64})((?:\n[ \t]{0,8}[A-Za-z0-9+/_=-]{1,43}(?=[ \t]*(?:\n|$))){0,6})/g, fingerprint],
    [/\b(?:ssh-(?:ed25519|rsa|dss)|ecdsa-sha2-nistp(?:256|384|521)|sk-(?:ssh-ed25519|ecdsa-sha2-nistp256)@openssh\.com)[ \t]{1,4}AAAA[A-Za-z0-9+/=]{16,}(?:[ \t]{1,4}[^\s@]{1,64}@[^\s]{1,64})?/g, '[key]'],
    // Passwords said in short or in Indonesian, in the forms the shared rules do not read.
    [/(?<![A-Za-z])(pw[ \t]{1,4}(?:is|adalah)\b[ \t]{0,4})(?![\s[])[^\n]+/gi, '$1[redacted]'],
    [/\b((?:passwordku|sandiku|pw(?:ku|nya)|(?:sandi|pw|passcode)[ \t]{1,4}(?:saya|aku|ku|gue|gw|kami))\b[ \t]{0,4}(?:(?:[:=]|adalah\b|itu\b)[ \t]{0,4})?)(?![\s[])[^\n]+/gi, '$1[redacted]'],
    // Push tokens and endpoints (FCM, UnifiedPush, ntfy).
    [/(?<![A-Za-z0-9_-])[A-Za-z0-9_-]{6,64}:APA91[A-Za-z0-9_-]{20,}/g, '[push token]'],
    [/\bhttps?:\/\/(?:[A-Za-z0-9-]{1,63}\.){0,8}(?:ntfy|unifiedpush)(?:\.[A-Za-z0-9-]{1,63}){0,8}(?::\d{1,5})?\/[^\s"'<>]*/gi, '[push token]'],
    [/(?<![\w./-])ntfy\.[a-z]{2,8}\/[^\s"'<>]+/gi, '[push token]'],
    [/(\bntfy[ \t_-]{0,3}topic[ \t]{0,4}[:=]?[ \t]{0,4})(?![\s[:=])[^\s,;]+/gi, '$1[push token]'],
    // Pairing codes (labelled or spelled in letters), approval nonces, hook lease ids and key alias names. An error or exit
    // code is not a pairing code.
    [/(?<!\b(?:error|exit|status|http|response|return)[ \t_-]{0,3})(\b(?:(?:pairing|pair|approval)[ \t_-]{0,3}(?:code|pin)|pairing[ \t]{0,3}[:=]|code|pin)(?![A-Za-z])[^\d\n]{0,16})\d(?:[ -]?\d){5,11}(?!\d)/gi, '$1[pairing secret]'],
    [/(\b[Pp]air(?:ing)?[ \t_-]{0,3}(?:[Cc]ode|[Pp]in)?[^A-Za-z0-9\n]{0,8})[A-Z0-9]{4}(?:[ -][A-Z0-9]{4}){1,3}(?![A-Za-z0-9])/g, '$1[pairing secret]'],
    [/(\b(?:nonce|lease[ \t_-]{0,3}id|key[ \t_-]{0,3}alias)\b[ \t]{0,4}[:=]?[ \t]{0,4})(?:[0-9A-F]{8}(?:[ \t][0-9A-F]{1,8}){1,15}|(?![\s[:=])(?=[^\s,;]{0,64}\d)[^\s,;]{6,})/gi, '$1[pairing secret]'],
    // ssh, scp, sftp, mosh and rsync targets, also with spaces around the @.
    [/(\b(?:ssh|scp|sftp|mosh|rsync)\b(?:[ \t]{1,4}-[A-Za-z0-9]{1,4}(?:[ \t]{1,4}(?!-)[A-Za-z0-9._=,:/~-]{1,128})?){0,8}[ \t]{1,4})[A-Za-z0-9._-]{1,64}[ \t]{0,2}@[ \t]{0,2}[A-Za-z0-9-]{1,63}(?:\.[A-Za-z0-9-]{1,63}){0,8}/g, '$1[user]@[host]'],
    [/(\bssh[ \t]{1,4})(?:[A-Za-z0-9-]{1,63}\.){1,8}[A-Za-z]{2,24}(?![\w.-])/g, '$1[host]'],
    // A quoted path may hold spaces.
    [/(["'`])((?:~[A-Za-z0-9_-]{0,32}|[A-Za-z]:)?[\\/][^"'`\n]{0,4096})\1/g,
      (all, quote, body) => (body.split(/[\\/]/).length > 2 ? quote + '[path]' + quote : all)],
    [/(?<![\w.~-])~[A-Za-z_][A-Za-z0-9_-]{2,31}(?=[\\/])[^\s"'<>|]*/g, '~[user]/[path]'],
    [/(\bcd[ \t]{1,4})~[A-Za-z_][A-Za-z0-9_-]{2,31}(?![\w-])/g, '$1~[user]'],
  ]);

  // After the shared classes and the known names: what they leave that a phone report must not carry.
  const AFTER = Object.freeze([
    // user@host without a dot in the host (an address with a dot is an email or an ssh target already).
    [/(?<![\w.%+@#/:\]-])[A-Za-z_][A-Za-z0-9._-]{0,63}@[A-Za-z0-9-]{2,63}(?![A-Za-z0-9.@-])/g, '[user]@[host]'],
    [/(?<![\w.%+@#/:\]-])[A-Za-z_][A-Za-z0-9._-]{1,63}@(?=[ \t]*(?:\n|$))/g, '[user]@'],
    // Private network names (.local, .lan, MagicDNS and the like).
    [/(?<![\w.@-])(?:[A-Za-z0-9_-]{1,63}\.){1,10}(?:local|lan|internal|intranet|corp|localdomain|home\.arpa|ts\.net)(?![\w-]|\.\w)/gi, '[host]'],
    // A name with three labels or more in front of a port; a source file with a line number stays.
    [/(?<![\w.@/-])(?:[A-Za-z0-9-]{1,63}\.){2,10}[A-Za-z]{2,24}(?=:\d{2,5}(?!\d))/g, (name) => (SOURCE_EXTENSIONS.test(name) ? name : '[host]')],
    [/(\b(?:host|hostname)[ \t]{0,4}[:=][ \t]{0,4})(?!\[)[A-Za-z0-9._-]{2,253}/gi, '$1[host]'],
    // Eight digits on their own that are not a date: a pairing code. Cards and phone numbers are gone already.
    [/(?<![\w.:/+-])(?<!\d[ -])(?<!\b(?:error|exit|status)[ \t_-]{0,3}code[ \t:=]{0,4})\d{4}[ -]?\d{4}(?![\w:/+-]|\.\d|[ -]?\d)/gi,
      (run) => (DATE_DIGITS.test(run.replace(/\D/g, '')) ? run : '[pairing secret]')],
    // Dotted quads with leading zeros, also after a word and a dot ("ver.010.0.0.1"), and MAC addresses in the dotted form. A
    // part of a longer dotted number stays.
    [/(?<!\d\.?)\d{1,3}(?:\.\d{1,3}){3}(?!\.?\d)/g, (run) => (octetsValid(run) ? '[ip]' : run)],
    [/(?<![\w.])(?:[0-9a-f]{4}\.){2}[0-9a-f]{4}(?![\w.])/gi, '[mac]'],
    // Any other absolute path of two parts or more, and a two-part Windows path.
    [/(?<![\w~.:/\\<\]-])\/[^/\s"'<>|()[\]]{1,255}\/[^\s"'<>|()]*/g, '[path]'],
    [/(?<!\w)[A-Za-z]:\\{1,2}[^\\\s"'<>|]{1,255}\\[^\s"'<>|]*/g, '[path]'],
    [/(?<![\w./\\-])(?:id_(?:rsa|dsa|ecdsa|ed25519)(?:_sk)?(?:\.pub)?|[\w-]{1,64}(?:\.[\w-]{1,64}){0,4}\.(?:pem|ppk))(?![\w-])/g, '[key file]'],
  ]);

  const oneClass = (id, rules) => Object.freeze({ id, rules: () => rules });
  const FIRST = oneClass('phone-first', FIRST_RULES);
  const PHONE_CLASS = oneClass('phone', PHONE);
  const AFTER_CLASS = oneClass('phone-after', AFTER);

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

  // ---- known names ---------------------------------------------------------------------------------------------
  const SEPARATORS = /[\s_-]+/;
  const spelled = (value) => value.toLowerCase().split(SEPARATORS).filter(Boolean).join(' ');
  // A name is a whole word, or ends where noise was removed. A known IPv4 address only never cuts through an octet: it may
  // stand after "v" or "version" with nothing between, before any letter, and with a dotted port or prefix.
  const NAME_START = /(?<![\p{L}\p{N}_])/iuy;
  const NAME_END = /(?![\p{L}\p{N}_])/iuy;
  const WORD_CHAR = /[\p{L}\p{N}_]/u;
  const QUAD = /^\d{1,3}(?:\.\d{1,3}){3}$/;
  const QUAD_START = /(?<!\d)/y;
  const QUAD_END = /(?!\d)/y;
  const DIGIT = /\d/;
  // A name of one or two characters is hidden only where it is used as a name ("as ci", "ci@host"): "ci tools" stays.
  const AFTER_USER_WORD = /(?<=(?<![\w-])(?:user|as|account|login|-l|-u|--user)[ \t]{1,4})/iuy;
  const AFTER_NAME_CHAR = /(?<=[\p{L}\p{N}_.-])/iuy;
  const holds = (boundary, text, at) => {
    boundary.lastIndex = at;
    return boundary.test(text);
  };
  const compiled = new WeakMap();

  // A rule over known names: the shared pass runs it through Symbol.matchAll, the phone reads it at the seams itself.
  // `find(text, atSeam)` answers index -> end of the name taken there, or -1; at a seam nothing before the index counts.
  function nameRule(find, markOf) {
    function* matches(text) {
      const endAt = find(text, false);
      for (let i = 0; i < text.length;) {
        const end = endAt(i);
        if (end < 0) {
          i += 1;
        } else {
          yield Object.assign([text.slice(i, end)], { index: i, input: text });
          i = end;
        }
      }
    }
    return Object.freeze({ find, markOf, pattern: Object.freeze({ [Symbol.matchAll]: matches }) });
  }

  // Every literal, looked for at once. Between the parts of a name any run of spaces, line breaks, "_" or "-" counts.
  // `rule` reads whole words; `edges` finds the names wherever they stand, for readEdges. Built once per names object.
  function literalRules(literals) {
    if (compiled.has(literals)) return compiled.get(literals);
    const marks = new Map();
    literals.forEach(([value, mark]) => {
      const name = plain(value || '').trim();
      const key = spelled(name);
      if (name.length >= MIN_NAME && key && !marks.has(key)) marks.set(key, [name, mark]);
    });
    const names = Array.from(marks.values(), ([name]) => name);
    const words = names.filter((name) => !QUAD.test(name));
    const wordNames = Fam.nameMatcher(words, { separated: true, never: WORD_CHAR });
    const quadNames = Fam.nameMatcher(names.filter((name) => QUAD.test(name)), { separated: true, never: DIGIT });
    const markOf = (found) => (marks.get(spelled(found)) || [found, '[hidden]'])[1];
    const find = (text, atSeam) => {
      const word = wordNames.endsOf(text, (all, start, end) => holds(NAME_END, all, end));
      const quad = quadNames.endsOf(text, (all, start, end) => holds(QUAD_END, all, end));
      return (i) => {
        if (word[i] >= 0 && (atSeam || holds(NAME_START, text, i))) return word[i];
        return quad[i] >= 0 && (atSeam || holds(QUAD_START, text, i)) ? quad[i] : -1;
      };
    };
    const rules = { rule: names.length ? nameRule(find, markOf) : null, edges: words.length ? wordNames : null, markOf };
    compiled.set(literals, rules);
    return rules;
  }

  const usedAsName = (text, start, end) => (holds(AFTER_USER_WORD, text, start) && holds(NAME_END, text, end))
    || (text[end] === '@' && !holds(AFTER_NAME_CHAR, text, start));
  const beforeAt = (text, start, end) => text[end] === '@';

  function shortRule(short) {
    const keyOf = (name) => Array.from(name, Fam.nameMatcher.fold).join('');
    const marks = new Map();
    short.forEach(([value, mark]) => {
      const name = plain(value).trim();
      if (name && !marks.has(keyOf(name))) marks.set(keyOf(name), [name, mark]);
    });
    if (!marks.size) return null;
    const matcher = Fam.nameMatcher(Array.from(marks.values(), ([name]) => name));
    const find = (text, atSeam) => {
      const ends = matcher.endsOf(text, atSeam ? beforeAt : usedAsName);
      return (i) => ends[i];
    };
    return nameRule(find, (found) => marks.get(keyOf(found))[1]);
  }

  // ---- pasted or retyped chat ----------------------------------------------------------------------------------
  const lineKey = (line) => {
    const key = line.trim().replace(/\s+/g, ' ');
    return key.length >= MIN_LINE ? key : '';
  };
  const wordsOf = (text) => Array.from(text.matchAll(/[\p{L}\p{N}]+/gu), (m) => ({ word: m[0].toLowerCase(), start: m.index, end: m.index + m[0].length }));

  // FNV-1a over GRAM_WORDS words from `from`; a collision only hides more.
  function gramHash(words, from) {
    let hash = FNV_OFFSET;
    for (let i = from; i < from + GRAM_WORDS; i += 1) {
      const word = words[i].word + ' ';
      for (let k = 0; k < word.length; k += 1) hash = Math.imul(hash ^ word.charCodeAt(k), FNV_PRIME) >>> 0;
    }
    return hash;
  }

  // Time and space O(total length of the texts).
  function chatIndex(texts) {
    const lines = new Set();
    const grams = new Set();
    texts.forEach((raw) => {
      const text = plain(raw);
      text.split('\n').forEach((line) => {
        const key = lineKey(line);
        if (key) lines.add(key);
      });
      const words = wordsOf(text);
      for (let i = 0; i + GRAM_WORDS <= words.length; i += 1) grams.add(gramHash(words, i));
    });
    return { lines, grams };
  }

  // Whole lines, and any run of GRAM_WORDS words that stands in the chat, however the lines break: ranges of the input.
  function chatRanges(doc, chat, hidden) {
    const push = (start, end) => hidden.push({ from: doc.from[start], to: doc.to[end - 1], mark: '[chat text]' });
    let offset = 0;
    doc.text.split('\n').forEach((line) => {
      if (line && chat.lines.has(lineKey(line))) push(offset, offset + line.length);
      offset += line.length + 1;
    });
    const words = chat.grams.size ? wordsOf(doc.text) : [];
    for (let i = 0; i + GRAM_WORDS <= words.length; i += 1) {
      if (chat.grams.has(gramHash(words, i))) push(words[i].start, words[i + GRAM_WORDS - 1].end);
    }
  }

  // What the user chose to hide, then the names this phone knows, as one class of the pass.
  function knownClass(names, hide) {
    const chosen = hide.map((part) => plain(part)).filter(Boolean).map((part) => [new RegExp(escapeRegex(part), 'g'), '[hidden]']);
    const literal = names && names.literals ? literalRules(names.literals) : null;
    const named = [literal && literal.rule, shortRule((names && names.short) || [])].filter(Boolean);
    const rules = chosen.concat(named.map((each) => [each.pattern, each.markOf]));
    return { id: 'known', rules: () => rules, chosen: { id: 'chosen', rules: () => chosen }, named, literal };
  }

  // The names at the seams, as the shared pass reads a rule there: a name may start where noise was removed.
  function namesAtSeams(doc, rule, hidden) {
    const { text, from, to } = doc;
    let endAt = null;
    let done = 0;
    for (let i = 1; i < text.length; i += 1) {
      if (i < done || from[i] <= to[i - 1]) continue;
      endAt = endAt || rule.find(text, true);
      const end = endAt(i);
      if (end < 0) continue;
      done = end;
      hidden.push({ from: from[i], to: to[end - 1], mark: rule.markOf(text.slice(i, end)) });
    }
  }

  // A name counts where noise was removed at either of its ends, as the shared pass reads this machine's names: one kind of
  // noise can join at one place what it has to separate at another, which no form reads. O(length).
  function readEdges(doc, literal, hidden) {
    const { text, from, to } = doc;
    if (!from.some((at, i) => i > 0 && at > to[i - 1])) return; // nothing was removed: the whole-word rule has read it all
    const open = (i, beside) => i <= 0 || i >= text.length || from[i] > to[i - 1] || !WORD_CHAR.test(text[beside]);
    literal.edges.endsOf(text).forEach((end, index) => {
      if (end >= 0 && open(index, index - 1) && open(end, end)) hidden.push({ from: from[index], to: to[end - 1], mark: literal.markOf(text.slice(index, end)) });
    });
  }

  // ---- the pass ------------------------------------------------------------------------------------------------
  // What the user chose to hide, the names this phone knows and its chat.
  function readKnown(doc, known, context, chat, hidden) {
    if (chat) chatRanges(doc, chat, hidden);
    shared().apply([known], doc, context, hidden);
  }

  // Every rule over one form; what it takes out goes into `hidden` as ranges of the input. As in the shared pass, the
  // classes marked `alone` run by themselves and the others as one chain.
  function readForm(doc, known, context, chat, hidden) {
    const s = shared();
    const [, ...all] = classes();
    const chain = all.filter((each) => !each.alone);
    const at = chain.findIndex((each) => each.id === 'base64-run');
    const chains = [[FIRST], [...chain.slice(0, at), PHONE_CLASS, ...chain.slice(at), AFTER_CLASS], ...all.filter((each) => each.alone).map((each) => [each])];
    readKnown(doc, known, context, chat, hidden);
    chains.forEach((each) => s.apply(each, doc, context, hidden));
    s.atEdges(doc, context, hidden);
    return chains.flat();
  }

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

  const PERCENT_RUN = /(?:%[0-9A-Fa-f]{2})+/g;
  const PERCENT_ANY = /%[0-9A-Fa-f]{2}/;
  // The words a text still shows, marks and punctuation aside.
  const shown = (text) => text.replace(MARK_PATTERN, '').replace(/[^\p{L}\p{N}]+/gu, '');
  // A run that is not valid UTF-8 stays as written.
  function decodeRun(run) {
    try { return decodeURIComponent(run); } catch (error) { return run; }
  }

  // The noise forms of a document of lines, folded for matching. A text with percent-encoded control bytes is formed twice:
  // with them kept, and with them read as controls. `joined` are the forms with everything joined, the one to show first.
  function noiseForms(lines, context) {
    const s = shared();
    const variants = lines.text.search(s.PERCENT_CONTROLS) < 0 ? [s.CONTROLS] : [s.CONTROLS, s.ANY_CONTROLS];
    const sets = variants.map((controls) => {
      const patterns = noise(controls);
      return noiseGaps(lines.text, patterns).map((gaps) => foldedDoc(strippedDoc(lines, patterns, gaps), context));
    });
    return { forms: sets.flat(), joined: sets.map((set) => set[0]) };
  }

  // Every rule over each distinct form, `[doc, context]`. Where something was removed from a `joined` form, a token may start
  // although that text shows no boundary; so may a known name, which may end there too.
  function readForms(forms, joined, context, known, chat, hidden) {
    const s = shared();
    const read = new Set();
    let rules = [];
    forms.forEach(([doc, names]) => {
      // A form equal to one already read has nothing new to show the rules.
      if (read.has(doc.text)) return;
      read.add(doc.text);
      rules = readForm(doc, known, names, chat, hidden);
    });
    joined.forEach((doc) => {
      s.atSeams(rules, doc, context, hidden);
      s.atSeams([known.chosen], doc, context, hidden);
      known.named.forEach((rule) => namesAtSeams(doc, rule, hidden));
      if (known.literal && known.literal.edges) readEdges(doc, known.literal, hidden);
    });
  }

  // Percent escapes can carry a name, a secret or noise ("%00" inside a name): the decoded text is read in every noise form
  // like the input, and what it takes out counts when that hides a word the others show.
  function readDecoded(main, known, context, chat, hidden) {
    const s = shared();
    const { forms, joined } = noiseForms(s.normalised(main, [[PERCENT_RUN, decodeRun]]), context);
    const [first] = joined;
    const found = [];
    readForms(forms.map((doc) => [doc, context]), joined, context, known, chat, found);
    if (found.length && shown(s.masked(first, hidden.slice())) !== shown(s.masked(first, hidden.concat(found)))) hidden.push(...found);
  }

  function redact(input, options) {
    if (typeof input !== 'string') return { text: '', hidden: {} };
    const o = options || {};
    const s = shared();
    const context = o.context || {};
    const own = s.foldedContext(context);
    const chat = o.names && o.names.chat;
    const known = knownClass(o.names, o.hide || []);
    const lines = lineDoc(input);
    const { forms: [main, ...others], joined } = noiseForms(lines, own);
    const asIs = s.apply(plainClass(), s.documentOf(input), context);
    const hidden = [];
    // The text as typed, before any form of it: a name or a hidden text stands there as the user wrote it.
    readKnown(s.documentOf(input), known, context, chat, hidden);
    readForms([[asIs, context], [main, own], ...others.map((doc) => [doc, own])], joined, own, known, chat, hidden);
    if (PERCENT_ANY.test(main.text)) readDecoded(main, known, own, chat, hidden);
    // With nothing taken out, the text keeps its own characters (emoji joiners, typography), as the shared pass does.
    if (!hidden.length) return { text: s.apply(plainClass(), strippedDoc(lines, noise(s.CONTROLS), ['', '']), own).text.replace(BIDI_MARKS, ''), hidden: {} };
    const text = s.masked(main, hidden);
    return { text, hidden: hiddenBetween(main.text, text) };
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

  lib.redaction = Object.freeze({ plain, redact, chatIndex, summary, segments });
}(window.Fam = window.Fam || {}));
