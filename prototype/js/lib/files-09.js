(function (Fam) {
  'use strict';
  // files-09: structured-data viewer (JSON, YAML, TOML, XML): parsers -> one node model -> accessible tree, pretty print,
  // validation message and source highlighting. Node model: {type, text?, children?: [{key, node}]}.
  // Parsing is O(n); the tree builds children lazily on first expand and shows at most CHILD_CHUNK per step.
  const h = Fam.h;
  const files = (Fam.lib.files = Fam.lib.files || {});
  const { RESTRICTION, TOKEN } = files;

  const MAX_DEPTH = 200;
  const AUTO_EXPAND_DEPTH = 1;
  const CHILD_CHUNK = 200;
  const VALUE_PREVIEW_CHARS = 200;
  const TITLE_CHARS = 1000;
  const PRETTY_INDENT = 2;
  const PRETTY_FAMILIES = ['json', 'xml'];
  const MINIFIED_MAX_LINES = 3;
  const MINIFIED_MIN_CHARS = 200;
  const SNIFF_JSON = 0.85;
  const SNIFF_XML = 0.85;
  const SNIFF_TOML = 0.7;
  const SNIFF_YAML = 0.6;

  const scalar = (type, text) => ({ type, text });
  const container = (type, children) => ({ type, children });
  const parseFail = (line, message) => ({ parseError: true, line, message });
  const isFail = (e) => e && e.parseError === true;
  // Turns a throwing parser into one that returns the failure object; other errors still propagate.
  const failSafe = (parse) => (text) => {
    try {
      return parse(text);
    } catch (e) {
      if (isFail(e)) return e;
      throw e;
    }
  };

  // ---- JSON (strict, RFC 8259) --------------------------------------------------------------------------------------

  const JSON_NUMBER = /-?(?:0|[1-9]\d*)(?:\.\d+)?(?:[eE][+-]?\d+)?/y;
  const JSON_ESCAPES = '"\\/bfnrtu';
  const HEX4 = /^[0-9a-fA-F]{4}$/;

  const lineAt = (text, pos) => {
    let n = 1;
    for (let i = 0; i < pos && i < text.length; i += 1) if (text[i] === '\n') n += 1;
    return n;
  };

  const parseJson = failSafe((text) => {
    let i = 0;
    const unexpected = (at) => parseFail(lineAt(text, at), at >= text.length ? 'unexpected end of input' : 'unexpected "' + files.escapeVisible(text[at]) + '"');
    const ws = () => { while (i < text.length && ' \t\n\r'.includes(text[i])) i += 1; };

    function str() {
      const start = i;
      i += 1;
      while (i < text.length && text[i] !== '"') {
        const c = text[i];
        if (c < ' ') throw unexpected(i);
        if (c === '\\') {
          const e = text[i + 1];
          if (e === undefined || !JSON_ESCAPES.includes(e) || (e === 'u' && !HEX4.test(text.substr(i + 2, 4)))) throw unexpected(i + 1);
          i += e === 'u' ? 6 : 2;
        } else i += 1;
      }
      if (i >= text.length) throw unexpected(i);
      i += 1;
      return JSON.parse(text.slice(start, i));
    }

    function value(depth) {
      if (depth > MAX_DEPTH) throw parseFail(lineAt(text, i), 'nested too deeply');
      ws();
      const c = text[i];
      if (c === '{') return object(depth);
      if (c === '[') return array(depth);
      if (c === '"') return scalar('string', str());
      JSON_NUMBER.lastIndex = i;
      const num = c === '-' || (c >= '0' && c <= '9') ? JSON_NUMBER.exec(text) : null;
      if (num) { i += num[0].length; return scalar('number', num[0]); }
      const literal = ['true', 'false', 'null'].find((w) => text.startsWith(w, i));
      if (literal) { i += literal.length; return scalar(literal === 'null' ? 'null' : 'boolean', literal); }
      throw unexpected(i);
    }

    function list(depth, close, item) {
      const children = [];
      i += 1;
      ws();
      if (text[i] === close) { i += 1; return children; }
      for (;;) {
        children.push(item(depth + 1, children.length));
        ws();
        if (text[i] === ',') { i += 1; ws(); } else if (text[i] === close) { i += 1; return children; } else throw unexpected(i);
      }
    }

    function object(depth) {
      return container('object', list(depth, '}', (d) => {
        if (text[i] !== '"') throw unexpected(i);
        const key = str();
        ws();
        if (text[i] !== ':') throw unexpected(i);
        i += 1;
        return { key, node: value(d) };
      }));
    }

    function array(depth) {
      return container('array', list(depth, ']', (d, n) => ({ key: String(n), node: value(d) })));
    }

    const node = value(0);
    ws();
    if (i < text.length) throw unexpected(i);
    return node;
  });

  // ---- YAML (block subset: maps, sequences, scalars, flow collections, block scalars) --------------------------

  const YAML_KEY = /^("[^"]*"|'[^']*'|[^\s:#"'\-[{][^:#]*?|-[^\s:][^:#]*?)\s*:(?:\s+(.*))?$/;
  const YAML_NUMBER = /^[-+]?(?:\d[\d_]*(?:\.\d+)?(?:[eE][+-]?\d+)?|0x[0-9a-fA-F]+|\.inf)$/;
  const YAML_BLOCK_SCALAR = /^[|>][+-]?$/;
  const YAML_NULLS = ['~', 'null', 'Null', 'NULL'];
  const YAML_BOOLS = ['true', 'false', 'True', 'False', 'TRUE', 'FALSE'];

  function stripYamlComment(line) {
    let quote = '';
    for (let i = 0; i < line.length; i += 1) {
      const c = line[i];
      if (quote) { if (c === quote) quote = ''; } else if (c === '"' || c === "'") quote = c;
      else if (c === '#' && (i === 0 || /\s/.test(line[i - 1]))) return line.slice(0, i);
    }
    return line;
  }

  function yamlScalar(str, line) {
    const s = str.trim();
    if (s === '') return scalar('null', 'null');
    if (s[0] === '"' || s[0] === "'") {
      if (s.length < 2 || s[s.length - 1] !== s[0]) throw parseFail(line, 'unterminated string');
      const inner = s.slice(1, -1);
      return scalar('string', s[0] === '"' ? inner.replace(/\\(["\\nt])/g, (m, c) => ({ n: '\n', t: '\t' }[c] || c)) : inner.replace(/''/g, "'"));
    }
    if (YAML_NULLS.includes(s)) return scalar('null', 'null');
    if (YAML_BOOLS.includes(s)) return scalar('boolean', s.toLowerCase());
    if (YAML_NUMBER.test(s)) return scalar('number', s);
    return scalar('string', s.replace(/^[&!]\S+\s+/, ''));
  }

  function yamlFlow(str, line) {
    let i = 0;
    const ws = () => { while (str[i] === ' ') i += 1; };
    function plain(stops) {
      const start = i;
      let quote = '';
      while (i < str.length && (quote || !stops.includes(str[i]))) {
        if (quote && str[i] === quote) quote = '';
        else if (!quote && (str[i] === '"' || str[i] === "'")) quote = str[i];
        i += 1;
      }
      return str.slice(start, i).trim();
    }
    function value() {
      ws();
      if (str[i] === '[') return seq();
      if (str[i] === '{') return map();
      return yamlScalar(plain(',]}'), line);
    }
    function seq() {
      const children = [];
      i += 1;
      ws();
      while (i < str.length && str[i] !== ']') {
        children.push({ key: String(children.length), node: value() });
        ws();
        if (str[i] === ',') i += 1;
        ws();
      }
      if (str[i] !== ']') throw parseFail(line, 'unterminated flow sequence');
      i += 1;
      return container('array', children);
    }
    function map() {
      const children = [];
      i += 1;
      ws();
      while (i < str.length && str[i] !== '}') {
        const key = yamlScalar(plain(':,}'), line).text;
        if (str[i] !== ':') throw parseFail(line, 'expected ":" in flow mapping');
        i += 1;
        children.push({ key, node: value() });
        ws();
        if (str[i] === ',') i += 1;
        ws();
      }
      if (str[i] !== '}') throw parseFail(line, 'unterminated flow mapping');
      i += 1;
      return container('object', children);
    }
    const node = value();
    ws();
    if (i < str.length) throw parseFail(line, 'unexpected "' + str[i] + '"');
    return node;
  }

  const parseYaml = failSafe((text) => {
    const raw = text.split(/\r\n|\r|\n/);
    const rows = [];
    raw.forEach((l, idx) => {
      const t = stripYamlComment(l).replace(/\s+$/, '');
      if (t.trim() === '' || /^(---|\.\.\.)\s*$/.test(t.trim())) return;
      if (/^ *\t/.test(l)) throw parseFail(idx + 1, 'tabs are not allowed for indentation');
      rows.push({ indent: l.search(/\S/), text: t.trim(), line: idx + 1, idx });
    });
    let pos = 0;
    const isDash = (row) => row.text === '-' || row.text.startsWith('- ');

    function blockScalar(row, style) {
      const body = [];
      let j = row.idx + 1;
      while (j < raw.length && (raw[j].trim() === '' || raw[j].search(/\S/) > row.indent)) { body.push(raw[j].trim()); j += 1; }
      while (pos < rows.length && rows[pos].idx < j) pos += 1;
      const joined = style[0] === '|' ? body.join('\n') : body.join(' ');
      return scalar('string', style.endsWith('-') ? joined.replace(/\s+$/, '') : joined);
    }

    function inlineValue(rest, row) {
      if (YAML_BLOCK_SCALAR.test(rest)) return blockScalar(row, rest);
      if (rest[0] === '[' || rest[0] === '{') return yamlFlow(rest, row.line);
      return yamlScalar(rest, row.line);
    }

    function nested(row, parentIndent) {
      const next = rows[pos];
      if (next && (next.indent > parentIndent || (next.indent === parentIndent && isDash(next) && !isDash(row)))) return parseNode(next.indent, row.line);
      return scalar('null', 'null');
    }

    function parseSeq(indent) {
      const children = [];
      while (pos < rows.length && rows[pos].indent === indent && isDash(rows[pos])) {
        const row = rows[pos];
        pos += 1;
        const rest = row.text.slice(1).trim();
        let node;
        if (rest === '') node = nested(row, indent);
        else if (YAML_KEY.test(rest) && rest[0] !== '[' && rest[0] !== '{' && rest[0] !== '"') {
          rows.splice(pos, 0, { indent: indent + row.text.indexOf(rest, 1), text: rest, line: row.line, idx: row.idx });
          node = parseNode(rows[pos].indent, row.line);
        } else node = inlineValue(rest, row);
        children.push({ key: String(children.length), node });
      }
      return container('array', children);
    }

    function parseMap(indent) {
      const children = [];
      while (pos < rows.length && rows[pos].indent === indent && !isDash(rows[pos])) {
        const row = rows[pos];
        const m = YAML_KEY.exec(row.text);
        if (!m) throw parseFail(row.line, 'expected "key: value"');
        pos += 1;
        const key = m[1][0] === '"' || m[1][0] === "'" ? m[1].slice(1, -1) : m[1].trim();
        const rest = (m[2] || '').trim();
        children.push({ key, node: rest === '' ? nested(row, indent) : inlineValue(rest, row) });
      }
      return container('object', children);
    }

    function parseNode(indent, line) {
      const row = rows[pos];
      if (!row) throw parseFail(line, 'unexpected end of document');
      if (isDash(row)) return parseSeq(indent);
      if (YAML_KEY.test(row.text)) return parseMap(indent);
      pos += 1;
      return inlineValue(row.text, row);
    }

    if (rows.length === 0) return scalar('null', 'null');
    const node = parseNode(rows[0].indent, 1);
    if (pos < rows.length) throw parseFail(rows[pos].line, 'unexpected indentation');
    return node;
  });

  // ---- TOML (tables, array tables, dotted keys, scalars, arrays, inline tables) ------------------------------------------

  const TOML_DATETIME = /^\d{4}-\d\d-\d\d(?:[Tt ]\d\d:\d\d:\d\d(?:\.\d+)?(?:[Zz]|[+-]\d\d:\d\d)?)?$|^\d\d:\d\d:\d\d(?:\.\d+)?$/;
  const TOML_NUMBER = /^[+-]?(?:inf|nan|0x[0-9a-fA-F_]+|0o[0-7_]+|0b[01_]+|\d[\d_]*(?:\.\d[\d_]*)?(?:[eE][+-]?\d+)?)$/;
  const TOML_KEY_LINE = /^((?:[\w-]+|"[^"]*"|'[^']*')(?:\s*\.\s*(?:[\w-]+|"[^"]*"|'[^']*'))*)\s*=\s*(.*)$/;
  const TOML_QUOTED = /^"(?:\\.|[^"\\])*"/;

  function splitTop(str, sep) {
    const parts = [];
    let depth = 0;
    let quote = '';
    let start = 0;
    for (let i = 0; i < str.length; i += 1) {
      const c = str[i];
      if (quote) { if (c === '\\' && quote === '"') i += 1; else if (c === quote) quote = ''; } else if (c === '"' || c === "'") quote = c;
      else if (c === '[' || c === '{') depth += 1;
      else if (c === ']' || c === '}') depth -= 1;
      else if (c === sep && depth === 0) { parts.push(str.slice(start, i)); start = i + 1; }
    }
    parts.push(str.slice(start));
    return parts;
  }

  const tomlKeyPath = (str) => splitTop(str, '.').map((k) => k.trim().replace(/^["']|["']$/g, ''));

  function tomlValue(src, line) {
    const s = src.trim();
    if (s.startsWith('"""') || s.startsWith("'''")) return scalar('string', s.slice(3, s.length - 3));
    if (s[0] === '"') {
      const m = TOML_QUOTED.exec(s);
      if (!m || m[0].length !== s.length) throw parseFail(line, 'unterminated string');
      return scalar('string', JSON.parse(m[0]));
    }
    if (s[0] === "'") {
      if (s.length < 2 || s[s.length - 1] !== "'") throw parseFail(line, 'unterminated string');
      return scalar('string', s.slice(1, -1));
    }
    if (s === 'true' || s === 'false') return scalar('boolean', s);
    if (TOML_DATETIME.test(s)) return scalar('datetime', s);
    if (TOML_NUMBER.test(s)) return scalar('number', s);
    if (s[0] === '[' && s[s.length - 1] === ']') {
      const items = splitTop(s.slice(1, -1), ',').filter((p) => p.trim() !== '');
      return container('array', items.map((p, n) => ({ key: String(n), node: tomlValue(p, line) })));
    }
    if (s[0] === '{' && s[s.length - 1] === '}') {
      const pairs = splitTop(s.slice(1, -1), ',').filter((p) => p.trim() !== '');
      const table = container('object', []);
      pairs.forEach((p) => {
        const m = TOML_KEY_LINE.exec(p.trim());
        if (!m) throw parseFail(line, 'expected "key = value" in inline table');
        assignPath(table, tomlKeyPath(m[1]), tomlValue(m[2], line), line);
      });
      return table;
    }
    throw parseFail(line, s === '' ? 'missing value' : 'unexpected value "' + files.escapeVisible(s.slice(0, VALUE_PREVIEW_CHARS)) + '"');
  }

  function childOf(table, key, make) {
    let entry = table.children.find((c) => c.key === key);
    if (!entry) { entry = { key, node: make() }; table.children.push(entry); }
    return entry.node;
  }

  function assignPath(table, path, node, line) {
    const parent = path.slice(0, -1).reduce((t, k) => {
      const next = childOf(t, k, () => container('object', []));
      return next.type === 'array' ? next.children[next.children.length - 1].node : next;
    }, table);
    const last = path[path.length - 1];
    if (parent.children.some((c) => c.key === last)) throw parseFail(line, 'duplicate key "' + last + '"');
    parent.children.push({ key: last, node });
  }

  function stripTomlComment(line) {
    let quote = '';
    for (let i = 0; i < line.length; i += 1) {
      const c = line[i];
      if (quote) { if (c === '\\' && quote === '"') i += 1; else if (c === quote) quote = ''; } else if (c === '"' || c === "'") quote = c;
      else if (c === '#') return line.slice(0, i).replace(/\s+$/, '');
    }
    return line.replace(/\s+$/, '');
  }

  // Open brackets minus closed brackets outside strings: > 0 means the value continues on the next line.
  function bracketBalance(str) {
    let depth = 0;
    let quote = '';
    for (let i = 0; i < str.length; i += 1) {
      const c = str[i];
      if (quote) { if (c === '\\' && quote === '"') i += 1; else if (c === quote) quote = ''; } else if (c === '"' || c === "'") quote = c;
      else if (c === '[' || c === '{') depth += 1;
      else if (c === ']' || c === '}') depth -= 1;
    }
    return depth;
  }

  const parseToml = failSafe((text) => {
    const root = container('object', []);
    let table = root;
    const lines = text.split(/\r\n|\r|\n/);
    for (let n = 0; n < lines.length; n += 1) {
      const line = stripTomlComment(lines[n]).trim();
      if (line === '') continue;
      const header = /^\[(\[)?\s*([^\]]+?)\s*\]\]?$/.exec(line);
      if (header) { table = tomlHeader(root, header[2], Boolean(header[1]), n + 1); continue; }
      const m = TOML_KEY_LINE.exec(line);
      if (!m) throw parseFail(n + 1, 'expected "key = value"');
      let value = m[2];
      while (bracketBalance(value) > 0 && n + 1 < lines.length) { n += 1; value += ' ' + stripTomlComment(lines[n]).trim(); }
      if ((value.startsWith('"""') || value.startsWith("'''")) && !(value.length >= 6 && value.endsWith(value.slice(0, 3)))) {
        const close = value.slice(0, 3);
        while (n + 1 < lines.length && !value.endsWith(close)) { n += 1; value += '\n' + lines[n]; }
      }
      assignPath(table, tomlKeyPath(m[1]), tomlValue(value, n + 1), n + 1);
    }
    return root;
  });

  function tomlHeader(root, name, isArray, line) {
    const path = tomlKeyPath(name);
    const parent = path.slice(0, -1).reduce((t, k) => {
      const next = childOf(t, k, () => container('object', []));
      return next.type === 'array' ? next.children[next.children.length - 1].node : next;
    }, root);
    const last = path[path.length - 1];
    if (!isArray) {
      const existing = parent.children.find((c) => c.key === last);
      if (existing && existing.node.type !== 'object') throw parseFail(line, 'table "' + last + '" redefines a value');
      return childOf(parent, last, () => container('object', []));
    }
    const list = childOf(parent, last, () => container('array', []));
    const item = container('object', []);
    list.children.push({ key: String(list.children.length), node: item });
    return item;
  }

  // ---- XML (DOMParser; the document is never attached to the page) -----------------------------------------------------

  function xmlNode(el) {
    const children = [];
    Array.from(el.attributes).forEach((a) => children.push({ key: '@' + a.name, node: scalar('string', a.value) }));
    Array.from(el.childNodes).forEach((n) => {
      if (n.nodeType === Node.ELEMENT_NODE) children.push({ key: n.tagName, node: xmlNode(n) });
      else if ((n.nodeType === Node.TEXT_NODE || n.nodeType === Node.CDATA_SECTION_NODE) && n.nodeValue.trim() !== '') children.push({ key: '#text', node: scalar('string', n.nodeValue.trim()) });
      else if (n.nodeType === Node.COMMENT_NODE) children.push({ key: '#comment', node: scalar('comment', n.nodeValue.trim()) });
    });
    return container('element', children);
  }

  function parseXml(text) {
    const doc = new DOMParser().parseFromString(text, 'application/xml');
    const error = doc.getElementsByTagName('parsererror')[0];
    if (error) {
      const m = /line\s+(\d+)/i.exec(error.textContent);
      const reason = /error[^:]*:\s*([^\n]+)/i.exec(error.textContent);
      return parseFail(m ? Number(m[1]) : 1, reason ? reason[1].trim() : 'not well-formed XML');
    }
    return { type: 'document', children: [{ key: doc.documentElement.tagName, node: xmlNode(doc.documentElement) }] };
  }

  // ---- pretty print ----------------------------------------------------------------------------------------------------

  // Re-serialises from the node model so number literals keep their exact digits.
  function jsonPretty(node, depth) {
    if (node.type === 'string') return JSON.stringify(node.text);
    if (!node.children) return node.text;
    if (node.children.length === 0) return node.type === 'array' ? '[]' : '{}';
    const pad = ' '.repeat((depth + 1) * PRETTY_INDENT);
    const items = node.children.map((c) => pad + (node.type === 'object' ? JSON.stringify(c.key) + ': ' : '') + jsonPretty(c.node, depth + 1));
    const [open, close] = node.type === 'array' ? ['[', ']'] : ['{', '}'];
    return open + '\n' + items.join(',\n') + '\n' + ' '.repeat(depth * PRETTY_INDENT) + close;
  }

  function xmlPretty(node, name, depth) {
    const pad = ' '.repeat(depth * PRETTY_INDENT);
    const attrs = node.children.filter((c) => c.key[0] === '@').map((c) => ' ' + c.key.slice(1) + '="' + c.node.text + '"').join('');
    const body = node.children.filter((c) => c.key[0] !== '@');
    if (body.length === 0) return pad + '<' + name + attrs + '/>';
    if (body.length === 1 && body[0].key === '#text') return pad + '<' + name + attrs + '>' + body[0].node.text + '</' + name + '>';
    const inner = body.map((c) => {
      if (c.key === '#text') return pad + ' '.repeat(PRETTY_INDENT) + c.node.text;
      if (c.key === '#comment') return pad + ' '.repeat(PRETTY_INDENT) + '<!-- ' + c.node.text + ' -->';
      return xmlPretty(c.node, c.key, depth + 1);
    });
    return [pad + '<' + name + attrs + '>'].concat(inner, [pad + '</' + name + '>']).join('\n');
  }

  function prettyText(family, node) {
    if (family === 'json') return jsonPretty(node, 0);
    const root = node.children[0];
    return xmlPretty(root.node, root.key, 0);
  }

  // ---- tree view -------------------------------------------------------------------------------------------------------

  const SCALAR_CLASS = Object.freeze({ string: TOKEN.string, number: TOKEN.number, boolean: TOKEN.keyword, null: TOKEN.keyword, datetime: TOKEN.number, comment: TOKEN.comment });

  function summaryOf(node) {
    if (node.type === 'object') return '{' + node.children.length + '}';
    if (node.type === 'array') return '[' + node.children.length + ']';
    return node.children.length + ' ' + (node.children.length === 1 ? 'item' : 'items');
  }

  function valueNode(node) {
    const shown = node.type === 'string' ? '"' + Fam.text.truncate(node.text, VALUE_PREVIEW_CHARS) + '"' : node.text;
    return h('span', { class: ['files-tree__value', SCALAR_CLASS[node.type]], title: node.text.length > VALUE_PREVIEW_CHARS ? node.text.slice(0, TITLE_CHARS) : null }, files.escapeVisible(shown));
  }

  function createTree(rootNode, label) {
    const nodes = new WeakMap();
    const tree = h('div', { class: 'files-tree', role: 'tree', aria: { label } });

    function toggle(item, open) {
      const group = item.querySelector(':scope > [role="group"]');
      if (!group) return;
      if (open && group.childElementCount === 0) fill(group, nodes.get(item), Number(item.getAttribute('aria-level')), 0);
      group.hidden = !open;
      item.setAttribute('aria-expanded', String(open));
      item.querySelector('.files-tree__twisty').replaceChildren(Fam.icon(open ? 'chevron-down' : 'chevron-right', { size: 16 }));
    }

    function fill(group, node, level, from) {
      group.querySelector('.files-tree__more')?.remove();
      const end = Math.min(from + CHILD_CHUNK, node.children.length);
      for (let i = from; i < end; i += 1) group.append(buildItem(node.children[i].key, node.children[i].node, level + 1));
      if (end < node.children.length) {
        group.append(h('button', {
          type: 'button', class: 'files-tree__more',
          on: { click: () => fill(group, node, level, end) },
        }, 'Show ' + Math.min(CHILD_CHUNK, node.children.length - end) + ' more of ' + (node.children.length - end)));
      }
    }

    function buildItem(key, node, level) {
      const branch = Boolean(node.children);
      const item = h('div', { role: 'treeitem', class: 'files-tree__item', tabindex: '-1', aria: { level: String(level), expanded: branch ? 'false' : null } });
      nodes.set(item, node);
      const row = h('div', { class: 'files-tree__row' },
        h('span', { class: 'files-tree__twisty', 'aria-hidden': 'true' }, branch ? Fam.icon('chevron-right', { size: 16 }) : null),
        key === null ? null : h('span', { class: ['files-tree__key', key[0] === '@' ? TOKEN.attr : TOKEN.key] }, files.escapeVisible(key)),
        key === null ? null : h('span', { class: 'files-tree__sep', 'aria-hidden': 'true' }, ': '),
        branch ? h('span', { class: 'files-tree__summary' }, summaryOf(node)) : valueNode(node));
      row.addEventListener('click', () => { focusItem(item); if (branch) toggle(item, item.getAttribute('aria-expanded') !== 'true'); });
      item.append(row);
      if (branch) {
        item.append(h('div', { role: 'group', hidden: true }));
        if (level - 1 <= AUTO_EXPAND_DEPTH) toggle(item, true);
      }
      return item;
    }

    const visibleItems = () => Array.from(tree.querySelectorAll('[role="treeitem"]')).filter((el) => !el.parentElement.closest('[role="group"][hidden]'));

    function focusItem(item) {
      tree.querySelectorAll('[role="treeitem"][tabindex="0"]').forEach((el) => el.setAttribute('tabindex', '-1'));
      item.setAttribute('tabindex', '0');
      item.focus();
    }

    function onKey(e) {
      const item = e.target.closest('[role="treeitem"]');
      if (!item || e.target.closest('.files-tree__more')) return;
      const items = visibleItems();
      const at = items.indexOf(item);
      const open = item.getAttribute('aria-expanded');
      const actions = {
        ArrowDown: () => items[Math.min(at + 1, items.length - 1)],
        ArrowUp: () => items[Math.max(at - 1, 0)],
        Home: () => items[0],
        End: () => items[items.length - 1],
        ArrowRight: () => { if (open === 'false') { toggle(item, true); return item; } return open === 'true' ? item.querySelector('[role="treeitem"]') : item; },
        ArrowLeft: () => { if (open === 'true') { toggle(item, false); return item; } return item.parentElement.closest('[role="treeitem"]') || item; },
        Enter: () => { if (open) toggle(item, open !== 'true'); return item; },
        ' ': () => { if (open) toggle(item, open !== 'true'); return item; },
      };
      if (!actions[e.key]) return;
      e.preventDefault();
      e.stopPropagation();
      const target = actions[e.key]();
      if (target) focusItem(target);
    }

    const root = buildItem(null, rootNode, 1);
    tree.append(root);
    tree.addEventListener('keydown', onKey);
    root.setAttribute('tabindex', '0');
    return tree;
  }

  // ---- source tokenizers ----------------------------------------------------------------------------------------------

  function regexTokenizer(rules) {
    return Object.freeze({
      stateless: true,
      init: () => undefined,
      line(text) {
        const b = files.tokenBuilder();
        let i = 0;
        while (i < text.length) {
          let hit = null;
          for (let r = 0; r < rules.length && !hit; r += 1) {
            rules[r][0].lastIndex = i;
            const m = rules[r][0].exec(text);
            if (m && m[0].length > 0) hit = { cls: rules[r][1], text: m[0] };
          }
          if (hit) { b.emit(hit.cls, hit.text); i += hit.text.length; } else { b.plain(text[i]); i += 1; }
        }
        return { nodes: b.done(), state: undefined };
      },
    });
  }

  const JSON_RULES = [
    [/"(?:\\.|[^"\\])*"(?=\s*:)/y, TOKEN.key], [/"(?:\\.|[^"\\])*"/y, TOKEN.string],
    [/-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?/y, TOKEN.number], [/\b(?:true|false|null)\b/y, TOKEN.keyword],
  ];
  const YAML_RULES = [
    [/(?<=^|\s)#.*/y, TOKEN.comment], [/^(?:---|\.\.\.)/y, TOKEN.meta],
    [/(?<=^\s*(?:-\s+)?)(?:"[^"]*"|'[^']*'|[^\s#:'"\-[{][^#:]*?)(?=:(?:\s|$))/y, TOKEN.key],
    [/"(?:\\.|[^"\\])*"|'(?:''|[^'])*'/y, TOKEN.string], [/[&*!]\S+/y, TOKEN.meta],
    [/-?\d[\d_]*(?:\.\d+)?\b/y, TOKEN.number], [/\b(?:true|false|null|yes|no|True|False|~)\b/y, TOKEN.keyword],
  ];
  const TOML_RULES = [
    [/#.*/y, TOKEN.comment], [/(?<=^\s*)\[\[?[^\]]+\]\]?/y, TOKEN.heading],
    [/(?<=^\s*)[\w.-]+(?=\s*=)/y, TOKEN.key], [/"(?:\\.|[^"\\])*"|'[^']*'/y, TOKEN.string],
    [/\d{4}-\d\d-\d\d(?:[Tt ]\d\d:\d\d:\d\d(?:\.\d+)?(?:[Zz]|[+-]\d\d:\d\d)?)?/y, TOKEN.number],
    [/[+-]?\d[\d_]*(?:\.\d+)?(?:[eE][+-]?\d+)?/y, TOKEN.number], [/\b(?:true|false)\b/y, TOKEN.keyword],
  ];
  const XML_TAG_RULES = [
    [/"[^"]*"|'[^']*'/y, TOKEN.string], [/[\w:.-]+(?=\s*=)/y, TOKEN.attr], [/\/?>/y, TOKEN.punct],
  ];

  const xmlTokenizer = Object.freeze({
    init: () => ({ comment: false, tag: false }),
    line(text, state) {
      const b = files.tokenBuilder();
      let comment = Boolean(state && state.comment);
      let tag = Boolean(state && state.tag);
      let i = 0;
      while (i < text.length) {
        if (comment) {
          const end = text.indexOf('-->', i);
          const stop = end < 0 ? text.length : end + 3;
          b.emit(TOKEN.comment, text.slice(i, stop));
          if (end >= 0) comment = false;
          i = stop;
        } else if (tag) {
          i = scanTag(b, text, i);
          if (text[i - 1] === '>') tag = false;
        } else if (text.startsWith('<!--', i)) {
          comment = true;
        } else if (text[i] === '<') {
          const m = /<[/?!]?[\w:.-]*/y;
          m.lastIndex = i;
          const hit = m.exec(text);
          b.emit(TOKEN.tag, hit[0]);
          i += hit[0].length;
          tag = true;
        } else {
          const next = text.indexOf('<', i);
          const stop = next < 0 ? text.length : next;
          b.plain(text.slice(i, stop));
          i = stop;
        }
      }
      return { nodes: b.done(), state: { comment, tag } };
    },
  });

  function scanTag(b, text, i) {
    let hit = null;
    for (let r = 0; r < XML_TAG_RULES.length && !hit; r += 1) {
      XML_TAG_RULES[r][0].lastIndex = i;
      const m = XML_TAG_RULES[r][0].exec(text);
      if (m) hit = { cls: XML_TAG_RULES[r][1], text: m[0] };
    }
    if (!hit) { b.plain(text[i]); return i + 1; }
    b.emit(hit.cls, hit.text);
    return i + hit.text.length;
  }

  files.tokenizers.register('json', regexTokenizer(JSON_RULES));
  files.tokenizers.register('yaml', regexTokenizer(YAML_RULES));
  files.tokenizers.register('toml', regexTokenizer(TOML_RULES));
  files.tokenizers.register('xml', xmlTokenizer);
  files.tokenizers.alias('html', 'xml');
  files.tokenizers.alias('svg', 'xml');

  // ---- sniffing --------------------------------------------------------------------------------------------------------

  const PARSERS = Object.freeze({ json: parseJson, yaml: parseYaml, toml: parseToml, xml: parseXml });
  const LABELS = Object.freeze({ json: 'JSON', yaml: 'YAML', toml: 'TOML', xml: 'XML' });

  // A table header plus a key line, or two spaced `key = value` lines (a bare KEY=VALUE file is not TOML).
  function looksLikeToml(head) {
    const keyLines = head.match(/^\s*[\w.-]+ = \S/gm) || [];
    const header = /^\s*\[\[?[\w."' -]+\]\]?\s*$/m.test(head);
    return !/^\s*[\w.-]+:\s/m.test(head) && ((header && /^\s*[\w.-]+\s*=\s*\S/m.test(head)) || keyLines.length >= 2);
  }

  function sniffFamily(text) {
    const head = text.trimStart();
    if (/^\{\s*["}]|^\[\s*(["{[\]]|-?\d|true\b|false\b|null\b)/.test(head)) return { family: 'json', score: SNIFF_JSON };
    if (/^(?:<\?xml\b|<!DOCTYPE\s+(?!html)|<[A-Za-z][\w:.-]*[\s>/])/.test(head) && !/^<(!doctype html|html|svg)\b/i.test(head)) return { family: 'xml', score: SNIFF_XML };
    if (looksLikeToml(head)) return { family: 'toml', score: SNIFF_TOML };
    if (/^(?:---\s*$|\s*[\w.-]+:(?:\s|$)|\s*-\s+\S)/m.test(head) && /^\s*(?:[\w.-]+:(?:\s+\S.*)?|-\s+\S.*)$/m.test(head) && !/[;{}]\s*$/m.test(head)) return { family: 'yaml', score: SNIFF_YAML };
    return null;
  }

  const parsed = new WeakMap();
  function parseFor(file, family) {
    const cached = parsed.get(file);
    if (cached && cached.family === family) return cached.result;
    const { text } = files.source(file).text(files.DEFAULT_LIMIT_BYTES);
    const result = PARSERS[family](text);
    parsed.set(file, { family, result });
    return result;
  }

  // The detected family, or a re-sniff when this viewer was chosen with "View as".
  function structuredFamily(file, detection) {
    if (PARSERS[detection.family]) return detection.family;
    const hit = sniffFamily(files.source(file).text(files.DEFAULT_LIMIT_BYTES).text);
    return hit ? hit.family : null;
  }

  function structuredViews() {
    return [{ id: 'tree', label: 'Tree' }, { id: 'source', label: 'Source' }];
  }

  // Source pretty-prints a minified file (a few very long lines); "Show original" turns that off.
  function isMinified(file) {
    const source = files.source(file);
    return source.lineCount <= MINIFIED_MAX_LINES && source.text(files.DEFAULT_LIMIT_BYTES).text.length >= MINIFIED_MIN_CHARS;
  }

  function renderInvalid(ctx, host, file, opts, family, failure) {
    const message = 'Line ' + failure.line + ': ' + failure.message;
    host.append(Fam.ui.banner({ tone: 'error', title: 'Not valid ' + LABELS[family], text: message }));
    const source = files.source(file);
    const view = files.lineView.create({
      ctx, source, tokenizer: files.tokenizers.get(family), wrap: opts.wrap, label: LABELS[family] + ' source',
      lineClass: (i) => (i === failure.line - 1 ? 'files-line--error' : ''),
    });
    host.append(view.el);
    view.scrollToLine(failure.line - 1);
    return { detected: LABELS[family] + ', invalid', supportsWrap: true, setWrap: view.setWrap, find: view.find, cleanup: view.dispose };
  }

  function renderPretty(ctx, host, file, opts, family, node) {
    const source = files.textSource(prettyText(family, node));
    const view = files.lineView.create({ ctx, source, tokenizer: files.tokenizers.get(family), wrap: opts.wrap, label: 'Pretty-printed ' + LABELS[family] });
    host.append(view.el);
    return { detected: LABELS[family] + ', valid', supportsWrap: true, setWrap: view.setWrap, find: view.find, cleanup: view.dispose };
  }

  function renderTree(host, family, node) {
    const wrapper = h('div', { class: 'files-structured' },
      createTree(node, LABELS[family] + ' tree'));
    host.append(wrapper);
    const finder = files.domFinder(wrapper.querySelector('.files-tree'));
    return { detected: LABELS[family] + ', valid', find: finder.find, cleanup: finder.clear };
  }

  files.registry.register({
    id: 'tree',
    title: 'Structured data',
    families: ['json', 'yaml', 'toml', 'xml'],
    restriction: RESTRICTION.TEXT,
    priority: 1,
    views: structuredViews,
    sniff(sample) {
      if (!sample.isText || !sample.text) return null;
      const hit = sniffFamily(sample.text);
      return hit ? { family: hit.family, score: hit.score, label: LABELS[hit.family] } : null;
    },
    render(ctx, host, file, opts) {
      const family = structuredFamily(file, opts.detection);
      if (!family) return files.registry.renderSource(ctx, host, file, opts);
      const result = parseFor(file, family);
      if (isFail(result)) return renderInvalid(ctx, host, file, opts, family, result);
      if (opts.view !== 'source') return renderTree(host, family, result);
      return !opts.original && PRETTY_FAMILIES.includes(family) && isMinified(file)
        ? renderPretty(ctx, host, file, opts, family, result)
        : files.registry.renderSource(ctx, host, file, opts);
    },
  });

  files.structured = Object.freeze({ parseJson, parseYaml, parseToml, parseXml });
})(window.Fam = window.Fam || {});
