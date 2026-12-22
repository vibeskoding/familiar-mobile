(function (Fam) {
  'use strict';
  // system-06: onboarding helpers (owner b19-onboard-a), used by SC-01..SC-06 and reusable by SC-38 (edit computer).
  //   Fam.lib.system.onboarding.validate   {name, address, port, user}  -> error string ('' = valid) or address info
  //   Fam.lib.system.onboarding.sshConfig  {parse(text), isBinary(text), MAX_BYTES}
  //   Fam.lib.system.onboarding.identity   {monogramOf, nextAccent, uniqueName, newId, fakeFingerprint, groups, buildComputer}
  //   Fam.lib.system.onboarding.phoneKey   {ensure(), line(key), command(key)}
  //   Fam.lib.system.onboarding.bindLayout(ctx, el)   mirrors the size class on a screen root (data-size/-height/-posture)
  //   Fam.lib.system.onboarding.copyText(text) -> Promise<boolean>
  // All validators are pure (no DOM, no store), so they run in plain node.
  const h = Fam.h;
  const lib = (Fam.lib.system = Fam.lib.system || {});

  const LIMITS = Object.freeze({ nameChars: 100, userChars: 255, hostChars: 253, labelChars: 63, portMin: 1, portMax: 65535, defaultPort: 22, importEntries: 200 });
  const SSH_CONFIG_MAX_BYTES = 256 * 1024;
  const ACCENTS = Object.freeze(['teal', 'pink', 'slate', 'amber']);
  const FINGERPRINT_BODY_CHARS = 39;
  const FINGERPRINT_GROUP_CHARS = 4;
  const BASE64_ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
  const FNV_OFFSET = 2166136261;
  const FNV_PRIME = 16777619;
  const LCG_MUL = 1664525;
  const LCG_ADD = 1013904223;
  const TAILSCALE_SECOND_OCTET = Object.freeze({ min: 64, max: 127 });
  const HOME_ROOT = '/home';
  const PHONE_DEVICE = 'Pixel-Fold';
  const TAILSCALE_CIDR = '100.64.0.0/10';
  const DEFAULT_LAN_CIDR = '192.168.1.0/24';
  const FAKE_KEY = Object.freeze({ type: 'ssh-ed25519', blob: 'AAAAC3NzaC1lZDI1NTE5AAAAIFAKEFAKEFAKEexampleOnlyNotARealKey000000000' });
  const SUPPORTED_OPTIONS = Object.freeze(['host', 'hostname', 'user', 'port']);
  const CONTROL_CHARS = /[\u0000-\u001F\u007F-\u009F\u061C\u200B-\u200F\u202A-\u202E\u2060-\u2064\u2066-\u2069\uFEFF]/;

  const MSG = Object.freeze({
    address: 'Enter only the computer\'s name or IP address',
    addressEmpty: 'Enter the computer\'s address',
    port: 'Port must be 1 to 65535',
    userEmpty: 'Enter the user name on that computer',
    user: 'Use letters, digits, dot, dash or underscore (up to 255, the longest user name the app can store)',
    nameUsed: 'Name already used',
    nameLong: 'Use 100 characters or fewer, the longest name the app can store',
    nameChars: 'Names cannot contain control or hidden characters',
    noUser: 'No User line in this entry',
  });

  // ---- Validation ------------------------------------------------------------------------------------------------
  const IPV4 = /^\d{1,3}(\.\d{1,3}){3}$/;
  const HOST_LABEL = /^[A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?$/;
  const USER_NAME = /^[A-Za-z_][A-Za-z0-9_.-]*$/;

  function isIpv6(text) {
    if (!/^[0-9A-Fa-f:]+$/.test(text) || (text.match(/:/g) || []).length < 2) return false;
    if ((text.match(/::/g) || []).length > 1 || text.indexOf(':::') >= 0) return false;
    const groups = text.split(':');
    return groups.length <= 8 + 1 && groups.every((g) => g.length <= 4);
  }

  function ipv4Octets(text) {
    const octets = text.split('.').map(Number);
    return octets.every((o) => o >= 0 && o <= 255) ? octets : null;
  }

  function isHostname(text) {
    if (text.length > LIMITS.hostChars) return false;
    return text.split('.').every((label) => label.length <= LIMITS.labelChars && HOST_LABEL.test(label));
  }

  function routeOfIpv4(o) {
    if (o[0] === 100 && o[1] >= TAILSCALE_SECOND_OCTET.min && o[1] <= TAILSCALE_SECOND_OCTET.max) return 'tailscale';
    const privateRange = o[0] === 10 || (o[0] === 172 && o[1] >= 16 && o[1] <= 31) || (o[0] === 192 && o[1] === 168) || (o[0] === 169 && o[1] === 254);
    return privateRange ? 'lan' : 'other';
  }

  function routeOfName(text) {
    const lower = text.toLowerCase();
    if (/\.ts\.net$/.test(lower)) return 'tailscale';
    return /\.(local|lan|home\.arpa|internal)$/.test(lower) || lower.indexOf('.') < 0 ? 'lan' : 'other';
  }

  const HINT = Object.freeze({ tailscale: 'Tailscale address', lan: 'Home network address: works on the same network or over Tailscale', other: '' });

  // Returns {ok, error, hint, route}. Time O(n) in the address length.
  function validateAddress(raw) {
    const text = String(raw || '').trim();
    if (!text) return { ok: false, error: MSG.addressEmpty, hint: '', route: 'other' };
    const bad = { ok: false, error: MSG.address, hint: '', route: 'other' };
    if (isIpv6(text)) return { ok: true, error: '', hint: HINT.other, route: 'other' };
    if (IPV4.test(text)) {
      const octets = ipv4Octets(text);
      if (!octets) return bad;
      const route = routeOfIpv4(octets);
      return { ok: true, error: '', hint: HINT[route], route };
    }
    if (!isHostname(text)) return bad;
    const route = routeOfName(text);
    return { ok: true, error: '', hint: HINT[route], route };
  }

  function validatePort(raw) {
    const text = String(raw === undefined || raw === null ? '' : raw).trim();
    if (!text) return '';
    if (!/^\d{1,5}$/.test(text)) return MSG.port;
    const n = Number(text);
    return n >= LIMITS.portMin && n <= LIMITS.portMax ? '' : MSG.port;
  }

  const portOf = (raw) => (String(raw === undefined || raw === null ? '' : raw).trim() ? Number(String(raw).trim()) : LIMITS.defaultPort);

  function validateUser(raw) {
    const text = String(raw || '').trim();
    if (!text) return MSG.userEmpty;
    return text.length <= LIMITS.userChars && USER_NAME.test(text) ? '' : MSG.user;
  }

  const lowerKey = (s) => String(s).trim().toLocaleLowerCase();

  // `computers` is the store list; `selfId` is excluded when editing. An empty name falls back to the address.
  function validateName(raw, address, computers, selfId) {
    const effective = String(raw || '').trim() || String(address || '').trim();
    if (CONTROL_CHARS.test(effective)) return MSG.nameChars;
    if (Array.from(effective).length > LIMITS.nameChars) return MSG.nameLong;
    const taken = (computers || []).some((c) => c.id !== selfId && lowerKey(c.name) === lowerKey(effective));
    return taken ? MSG.nameUsed : '';
  }

  // ---- ssh_config parser -----------------------------------------------------------------------------------------
  const isBinary = (text) => text.indexOf('\u0000') >= 0;

  function lineTokens(rest) {
    const tokens = [];
    const re = /"([^"]*)"|(\S+)/g;
    let m = re.exec(rest);
    while (m) {
      if (m[2] !== undefined && m[2][0] === '#') break;
      tokens.push(m[1] !== undefined ? m[1] : m[2]);
      m = re.exec(rest);
    }
    return tokens;
  }

  function parseLine(line) {
    const m = /^\s*([A-Za-z][A-Za-z0-9]*)\s*(?:=\s*|\s+)(.*)$/.exec(line);
    return m ? { key: m[1], tokens: lineTokens(m[2]) } : null;
  }

  const isWildcardPattern = (p) => /[*?]/.test(p) || p[0] === '!';

  function addIgnored(entry, key) {
    if (!entry.ignored.some((k) => lowerKey(k) === lowerKey(key))) entry.ignored.push(key);
  }

  function entryProblem(e) {
    if (!e.user) return MSG.noUser;
    return validateAddress(e.host).error || validatePort(e.port) || validateUser(e.user);
  }

  // Parses the Host blocks. `Host *` style blocks, `Match` and options outside a block are not listed. As in ssh, the first
  // value of an option wins and blocks naming the same alias merge. Time O(lines), space O(entries <= importEntries).
  function parseSshConfig(text) {
    const byAlias = new Map();
    let block = [];
    let truncated = false;
    String(text || '').split(/\r\n|\r|\n/).forEach((raw) => {
      const line = parseLine(raw);
      if (!line) return;
      const key = line.key.toLowerCase();
      if (key === 'host') {
        block = [];
        line.tokens.filter((p) => !isWildcardPattern(p)).forEach((alias) => {
          if (!byAlias.has(alias) && byAlias.size >= LIMITS.importEntries) { truncated = true; return; }
          if (!byAlias.has(alias)) byAlias.set(alias, { alias, host: '', port: '', user: '', ignored: [] });
          block.push(byAlias.get(alias));
        });
        return;
      }
      if (key === 'match') { block = []; return; }
      block.forEach((entry) => {
        const value = line.tokens[0] || '';
        if (SUPPORTED_OPTIONS.indexOf(key) < 0) addIgnored(entry, line.key);
        else if (key === 'hostname' && !entry.host) entry.host = value;
        else if (key === 'user' && !entry.user) entry.user = value;
        else if (key === 'port' && !entry.port) entry.port = value;
      });
    });
    const entries = Array.from(byAlias.values()).map((e) => {
      const entry = Object.assign({}, e, { host: e.host || e.alias, port: e.port || String(LIMITS.defaultPort) });
      return Object.assign(entry, { problem: entryProblem(entry) });
    });
    return { entries, truncated };
  }

  // ---- Identity of a new computer --------------------------------------------------------------------------------
  function monogramOf(name) {
    const text = String(name || '').trim();
    if (!text) return '?';
    const first = typeof Intl !== 'undefined' && Intl.Segmenter
      ? Array.from(new Intl.Segmenter(undefined, { granularity: 'grapheme' }).segment(text))[0].segment
      : Array.from(text)[0];
    return first.toLocaleUpperCase();
  }

  // The accent used by the fewest computers; ties go to the earlier swatch.
  function nextAccent(computers) {
    const used = (computers || []).reduce((m, c) => m.set(c.accent, (m.get(c.accent) || 0) + 1), new Map());
    return ACCENTS.reduce((best, a) => ((used.get(a) || 0) < (used.get(best) || 0) ? a : best), ACCENTS[0]);
  }

  function uniqueName(name, computers) {
    const taken = new Set((computers || []).map((c) => lowerKey(c.name)));
    if (!taken.has(lowerKey(name))) return name;
    let n = 2;
    while (taken.has(lowerKey(name + ' ' + n))) n += 1;
    return name + ' ' + n;
  }

  function newId(computers) {
    const ids = new Set((computers || []).map((c) => c.id));
    if (!ids.has('c-new')) return 'c-new';
    let n = 2;
    while (ids.has('c-new-' + n)) n += 1;
    return 'c-new-' + n;
  }

  // Deterministic, visibly fake SHA256-style fingerprint (FNV-1a seed, LCG stream). Time O(host length).
  function fakeFingerprint(seedText) {
    let seed = FNV_OFFSET;
    for (let i = 0; i < seedText.length; i += 1) seed = Math.imul(seed ^ seedText.charCodeAt(i), FNV_PRIME) >>> 0;
    let body = 'FAKE';
    for (let i = 0; i < FINGERPRINT_BODY_CHARS; i += 1) {
      seed = (Math.imul(seed, LCG_MUL) + LCG_ADD) >>> 0;
      body += BASE64_ALPHABET[(seed >>> 16) % BASE64_ALPHABET.length];
    }
    return 'SHA256:' + body;
  }

  // Splits a fingerprint into groups so it wraps on a phone and never truncates.
  function groups(fp) {
    const m = /^(SHA256:)(.*)$/.exec(fp) || ['', '', fp];
    const parts = [];
    for (let i = 0; i < m[2].length; i += FINGERPRINT_GROUP_CHARS) parts.push(m[2].slice(i, i + FINGERPRINT_GROUP_CHARS));
    return { prefix: m[1], parts };
  }

  function buildComputer(o, computers) {
    const host = o.address.trim();
    const info = validateAddress(host);
    const name = uniqueName(o.name.trim() || host, computers);
    return {
      id: newId(computers), name, monogram: monogramOf(name), accent: o.accent || nextAccent(computers), user: o.user.trim(),
      os: '', addresses: [{ host, port: portOf(o.port), route: info.route }],
      status: 'disconnected', routeInUse: null, attempt: 0, lastUpdated: Fam.clock.now(),
      hostKey: { fp: fakeFingerprint(host), pinned: false }, keyAccepted: false,
      claudeVersion: '', hook: 'missing', passwordAuth: true, currentProjectId: null, home: HOME_ROOT + '/' + o.user.trim(),
    };
  }

  // ---- This phone's key ------------------------------------------------------------------------------------------
  const phoneKey = {
    // Creates the one fake key of this phone on first use and keeps it in app.phoneKey.
    ensure() {
      const existing = Fam.store.get('app.phoneKey');
      if (existing) return existing;
      const key = { type: FAKE_KEY.type, blob: FAKE_KEY.blob, device: PHONE_DEVICE, created: Fam.clock.now() };
      Fam.store.patch('app', { phoneKey: key });
      return key;
    },
    // Source networks for "Limit to my networks": Tailscale plus the /24 of the computer's private IPv4 address (else a default LAN).
    allowedFrom(computer) {
      const host = computer && computer.addresses && computer.addresses[0] ? computer.addresses[0].host : '';
      const v = validateAddress(host);
      const lan = v.ok && v.route === 'lan' && IPV4.test(host) ? host.split('.').slice(0, 3).join('.') + '.0/24' : DEFAULT_LAN_CIDR;
      return TAILSCALE_CIDR + ',' + lan;
    },
    // `opts.from` (optional) prefixes the line with from="..." (US-003.3). Never includes anything private.
    line(key, opts) { return (opts && opts.from ? 'from="' + opts.from + '",' : '') + 'restrict,pty ' + key.type + ' ' + key.blob + ' familiar@' + key.device + ' ' + Fam.format.date(key.created); },
    command(key, opts) { return 'mkdir -p ~/.ssh && echo \'' + phoneKey.line(key, opts) + '\' >> ~/.ssh/authorized_keys'; },
  };

  // ---- DOM helpers -----------------------------------------------------------------------------------------------
  function bindLayout(ctx, el) {
    ctx.onLayout((lay) => {
      el.dataset.size = lay.sizeClass;
      el.dataset.height = lay.heightClass;
      el.dataset.posture = lay.posture;
    });
  }

  function legacyCopy(text) {
    const area = h('textarea', { class: 'fam-sr-only', readonly: true, 'aria-hidden': 'true', tabindex: '-1' });
    area.value = text;
    document.body.append(area);
    area.select();
    let ok = false;
    try { ok = document.execCommand('copy'); } catch (err) { ok = false; }
    area.remove();
    return ok;
  }

  function copyText(text) {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      return navigator.clipboard.writeText(text).then(() => true, () => legacyCopy(text));
    }
    return Promise.resolve(legacyCopy(text));
  }

  const SAMPLE_CONFIG = [
    '# Sample ssh_config (fictional computers)',
    'Host studio',
    '  HostName studio.home.arpa',
    '  User dev',
    '  IdentityFile ~/.ssh/id_studio',
    '  ProxyJump bastion',
    '',
    'Host home-server',
    '  HostName home-server.home.arpa',
    '  User dev',
    '',
    'Host lab',
    '  HostName 100.90.14.22',
    '  User ops',
    '  Port 2222',
    '',
    'Host nouser',
    '  HostName nouser.home.arpa',
    '',
    'Host *',
    '  ServerAliveInterval 30',
    '',
  ].join('\n');
  const OVERSIZE_EXTRA_BYTES = 1024;
  const SAMPLE_BINARY_BYTES = 2048;
  const SAMPLE_AGES_MS = Object.freeze([2 * Fam.MS.hour, 3 * Fam.MS.day, 9 * Fam.MS.day, 30 * Fam.MS.day]);

  // The fake files the simulated document picker offers when importing: a normal config, an empty file, a binary file
  // and one over the size limit.
  function sampleFiles() {
    const now = Fam.clock.now();
    const specs = [
      { id: 'f-config', name: 'config', content: SAMPLE_CONFIG, size: new TextEncoder().encode(SAMPLE_CONFIG).length },
      { id: 'f-config-empty', name: 'config.empty', content: '', size: 0 },
      { id: 'f-key-bin', name: 'phone-backup.bin', content: '\u0000\u0001\u0002', size: SAMPLE_BINARY_BYTES },
      { id: 'f-config-big', name: 'config.large', content: '', size: SSH_CONFIG_MAX_BYTES + OVERSIZE_EXTRA_BYTES },
    ];
    return specs.map((f, i) => Object.assign({ modified: now - SAMPLE_AGES_MS[i] }, f));
  }

  // Copies and tells the user; the clipboard text is never shown in the toast (it may be a key line).
  function copyWithToast(text, what) {
    return copyText(text).then((ok) => {
      Fam.ui.toast({ text: ok ? what + ' copied' : 'Could not copy. Select the text and copy it by hand.', tone: ok ? undefined : 'error' });
      return ok;
    });
  }

  // A read-only monospace block that wraps and never truncates; focusable so it can be selected and copied by keyboard.
  function monoBlock(text, label) {
    return h('pre', { class: 'fam-onb-mono fam-onb-block', tabindex: '0', role: 'group', 'aria-label': label }, text);
  }

  const STEP_LABELS = Object.freeze(['What you need', 'Add computer', 'Check']);

  // "1 of 3" step indicator; `current` is 1-based.
  function stepIndicator(current) {
    return h('ol', { class: 'fam-onb-steps', 'aria-label': 'Step ' + current + ' of ' + STEP_LABELS.length },
      STEP_LABELS.map((label, i) => h('li', { class: ['fam-onb-steps__item', i + 1 === current ? 'is-current' : ''], 'aria-current': i + 1 === current ? 'step' : null },
        h('span', { class: 'fam-onb-steps__num', 'aria-hidden': 'true' }, String(i + 1)), label)));
  }

  // Fingerprint wrapped in groups of 4 characters, monospace, never truncated.
  function fingerprintBlock(fp, label) {
    const g = groups(fp);
    return h('div', { class: 'fam-onb-fp', role: 'group', 'aria-label': label },
      g.prefix ? h('span', { class: 'fam-onb-fp__prefix' }, g.prefix) : null,
      g.parts.map((p) => h('span', null, p)));
  }

  lib.onboarding = Object.freeze({
    LIMITS, ACCENTS, STEP_LABELS, sampleFiles, copyWithToast, monoBlock, stepIndicator, fingerprintBlock,
    validate: Object.freeze({ address: validateAddress, port: validatePort, portOf, user: validateUser, name: validateName }),
    sshConfig: Object.freeze({ parse: parseSshConfig, isBinary, MAX_BYTES: SSH_CONFIG_MAX_BYTES }),
    identity: Object.freeze({ monogramOf, nextAccent, uniqueName, newId, fakeFingerprint, groups, buildComputer }),
    phoneKey: Object.freeze(phoneKey),
    bindLayout, copyText,
  });
}(window.Fam = window.Fam || {}));
