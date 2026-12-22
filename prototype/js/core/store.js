(function (Fam) {
  'use strict';
  // Observable immutable tree. Writes copy the path (O(depth)); notification compares each subscriber's value
  // before and after (O(subscribers x depth)).
  let state = {};
  const subs = new Set();
  let batchDepth = 0;
  let batchPrev = null;

  const segs = (path) => (path ? String(path).split('.') : []);

  function getIn(obj, s) {
    let cur = obj;
    for (let i = 0; i < s.length; i += 1) {
      if (cur === null || cur === undefined) return undefined;
      cur = cur[s[i]];
    }
    return cur;
  }

  function setIn(obj, s, i, value) {
    if (i === s.length) return value;
    const key = s[i];
    const src = obj === null || obj === undefined ? {} : obj;
    const copy = Array.isArray(src) ? src.slice() : Object.assign({}, src);
    copy[key] = setIn(src[key], s, i + 1, value);
    return copy;
  }

  function flush(prev) {
    Array.from(subs).forEach((sub) => {
      if (!sub.active) return;
      const before = getIn(prev, sub.segs);
      const after = getIn(state, sub.segs);
      if (!Object.is(before, after)) sub.fn(after, before, sub.path);
    });
  }

  function commit(next) {
    const prev = state;
    state = next;
    if (batchDepth > 0) { if (batchPrev === null) batchPrev = prev; return; }
    flush(prev);
  }

  const store = {
    init(initial) { state = initial; },
    get(path) { return getIn(state, segs(path)); },
    set(path, value) { commit(path ? setIn(state, segs(path), 0, value) : value); },
    update(path, fn) { store.set(path, fn(store.get(path))); },
    patch(path, partial) { store.update(path, (cur) => Object.assign({}, cur, partial)); },
    upsert(path, item, idKey) {
      const key = idKey || 'id';
      store.update(path, (arr) => {
        const list = arr || [];
        const i = list.findIndex((x) => x[key] === item[key]);
        if (i < 0) return list.concat([item]);
        const copy = list.slice();
        copy[i] = item;
        return copy;
      });
    },
    patchById(path, id, partial, idKey) {
      const key = idKey || 'id';
      const list = store.get(path) || [];
      const i = list.findIndex((x) => x[key] === id);
      if (i < 0) { console.warn('store.patchById: no item', path, id); return; }
      const copy = list.slice();
      copy[i] = Object.assign({}, list[i], partial);
      store.set(path, copy);
    },
    removeById(path, id, idKey) {
      const key = idKey || 'id';
      store.update(path, (arr) => (arr || []).filter((x) => x[key] !== id));
    },
    append(path, item) { store.update(path, (arr) => (arr || []).concat([item])); },
    batch(fn) {
      batchDepth += 1;
      try { fn(); } finally {
        batchDepth -= 1;
        if (batchDepth === 0 && batchPrev !== null) { const prev = batchPrev; batchPrev = null; flush(prev); }
      }
    },
    subscribe(path, fn, opts) {
      const sub = { path: path || '', segs: segs(path), fn, active: true };
      subs.add(sub);
      if (opts && opts.immediate) fn(getIn(state, sub.segs), undefined, sub.path);
      return () => { sub.active = false; subs.delete(sub); };
    },
    unsubscribe(fn) { subs.forEach((s) => { if (s.fn === fn) { s.active = false; subs.delete(s); } }); },
    select(selector, cb, equals) {
      const eq = equals || Fam.shallowEqual;
      if (cb) {
        let last = selector(state);
        return store.subscribe('', () => {
          const next = selector(state);
          if (!eq(last, next)) { last = next; cb(next); }
        });
      }
      return { get() { return selector(state); }, subscribe(fn) { return store.select(selector, fn, eq); } };
    },
    reset() {
      const prev = state;
      state = Fam.data.create();
      flush(prev);
    },
    subscriberCount() { return subs.size; },
  };
  Fam.store = store;
}(window.Fam = window.Fam || {}));
