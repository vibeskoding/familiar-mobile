(function (Fam) {
  'use strict';
  // The status shapes of the familiar-vscode matrix (tools/status-icons/generate.js there), drawn in a 16 x 16 box with currentColor:
  // root = disc, inside = ring with its lower-left half filled, outside = hollow ring; a fork has a diagonal gap or two breaks; running is
  // one arc for every place. Cut shapes are drawn as paths, so no mask ids are needed. O(1).
  const SVG_NS = 'http://www.w3.org/2000/svg';
  const CENTRE = 8;
  const RADIUS = 5.5;
  const RING_WIDTH = 1.5;
  const CUT_WIDTH = 1.6;
  const BREAK_WIDTH = 1.6;
  const ARC_WIDTH = 2.6;
  // Degrees clockwise from 12 o'clock. The diagonal runs from the upper left (315) to the lower right (135).
  const DIAGONAL = Object.freeze([315, 135]);
  const RING_BREAKS = Object.freeze([310, 130]);
  const HALF_RING_BREAKS = Object.freeze([325, 118]);
  const ARC = Object.freeze([290, 100]);
  const NORMALS = Object.freeze([45, 225]); // the two sides of the diagonal

  const round = (v) => Math.round(v * 100) / 100;
  const degreesOf = (radians) => (radians * 180) / Math.PI;

  function at(degrees, radius) {
    const angle = (degrees * Math.PI) / 180;
    return round(CENTRE + radius * Math.sin(angle)) + ' ' + round(CENTRE - radius * Math.cos(angle));
  }

  const sweepOf = (from, to) => ((to - from) % 360 + 360) % 360;
  const arcPath = (from, to, radius) => 'M' + at(from, radius) + 'A' + radius + ' ' + radius + ' 0 ' + (sweepOf(from, to) > 180 ? 1 : 0) + ' 1 ' + at(to, radius);

  const node = (name, attrs) => {
    const el = document.createElementNS(SVG_NS, name);
    Object.keys(attrs).forEach((key) => el.setAttribute(key, attrs[key]));
    return el;
  };
  const filled = (d) => node('path', { d, fill: 'currentColor' });
  const stroked = (d, width, extra) => node('path', Object.assign({ d, fill: 'none', stroke: 'currentColor', 'stroke-width': width }, extra));
  const disc = () => node('circle', { cx: CENTRE, cy: CENTRE, r: RADIUS, fill: 'currentColor' });
  const ringRadius = RADIUS - RING_WIDTH / 2;
  const ring = () => node('circle', { cx: CENTRE, cy: CENTRE, r: ringRadius, fill: 'none', stroke: 'currentColor', 'stroke-width': RING_WIDTH });

  // The ring without a gap of BREAK_WIDTH at each of the two angles.
  function brokenRing(breaks) {
    const gap = degreesOf(Math.asin(BREAK_WIDTH / 2 / ringRadius));
    return [[breaks[0], breaks[1]], [breaks[1], breaks[0]]].map(([from, to]) => stroked(arcPath(from + gap, to - gap, ringRadius), RING_WIDTH));
  }

  // The disc cut by a diagonal gap: one circle segment on each side of it.
  function splitDisc() {
    const half = degreesOf(Math.acos(CUT_WIDTH / 2 / RADIUS));
    return NORMALS.map((normal) => filled(arcPath(normal - half, normal + half, RADIUS) + 'Z'));
  }

  const lowerHalf = () => filled('M' + at(DIAGONAL[0], RADIUS) + 'L' + at(DIAGONAL[1], RADIUS) + 'A' + RADIUS + ' ' + RADIUS + ' 0 0 1 ' + at(DIAGONAL[0], RADIUS) + 'Z');

  const SHAPES = Object.freeze({
    root: () => [disc()],
    'root-fork': splitDisc,
    inside: () => [ring(), lowerHalf()],
    'inside-fork': () => brokenRing(HALF_RING_BREAKS).concat(lowerHalf()),
    outside: () => [ring()],
    'outside-fork': () => brokenRing(RING_BREAKS),
  });

  const runningArc = () => [stroked(arcPath(ARC[0], ARC[1], RADIUS - ARC_WIDTH / 2), ARC_WIDTH, { class: 'fam-status__arc' })];

  /** The decorative SVG of {status, location, fork}; the caller gives it its accessible name. */
  Fam.statusIcon = function statusIcon(spec) {
    const shape = spec.status === 'running' ? 'running' : spec.location + (spec.fork ? '-fork' : '');
    const svg = node('svg', { viewBox: '0 0 16 16', width: 16, height: 16, 'aria-hidden': 'true', focusable: 'false', 'data-shape': shape });
    svg.append(...(shape === 'running' ? runningArc() : SHAPES[shape]()));
    return svg;
  };
}(window.Fam = window.Fam || {}));
