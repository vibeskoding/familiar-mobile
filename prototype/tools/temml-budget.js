#!/usr/bin/env node
'use strict';
// Familiar's patch to the vendored Temml (0.14.1, MIT): an output budget, so that no formula can freeze the screen or run out of memory.
// What a formula produces cannot be told from its source (macros copy arguments, some commands typeset theirs two or three times, padded
// arrays and CD diagrams make cells nobody wrote), so it is counted where it is produced, and the typesetting stops with a ParseError.
//
//   renderToString(tex, {budget: {cells, elements, tokens}})   the three counts are used up in place: formulas given one object share it
//     cells     every <mtd> element built (arrays, CD diagrams, line breaks, tags)
//     elements  every MathML element built, and every one written to the string (a subtree used twice is written twice); a text counts
//               one per 16 characters
//     tokens    every token a macro expansion puts back, its copied arguments included
//
// patch(source) applies the edits below to the pristine dist/temml.min.js; each anchor must be found exactly once, so a new Temml version
// fails here instead of shipping without the budget. Run by gen-reply-vendor.js; alone: node prototype/tools/temml-budget.js <file>.

const MARK = '/*familiar-budget*/';

const EDITS = [
  ['e.prototype.__proto__=Error.prototype;', 'e.prototype.__proto__=Error.prototype;' + MARK
    + 'let famBudget=null;const famCharge=function(n,k){if(famBudget&&(famBudget[k]-=n)<0)throw new e("The formula is too large to draw")};'],
  // MathML elements and table cells, as they are built
  ['class C{constructor(e,t,r,n){this.type=e,', 'class C{constructor(e,t,r,n){famCharge(1,"elements"),"mtd"===e&&famCharge(1,"cells"),this.type=e,'],
  // every writer of the string (and of plain text), so that a reused subtree is paid for each time
  ['toMarkup(){let e="<"+this.type;', 'toMarkup(){famCharge(1,"elements");let e="<"+this.type;'],
  ['toText(){return this.children.map(e=>e.toText()).join("")}}class N{', 'toText(){return famCharge(1,"elements"),this.children.map(e=>e.toText()).join("")}}class N{'],
  ['A=function(e){let t=`<${e}`;', 'A=function(e){famCharge(1,"elements");let t=`<${e}`;'],
  ['toMarkup(){let e="";for(let t=0;t<this.children.length;t++)e+=this.children[t].toMarkup();return e}',
    'toMarkup(){famCharge(1,"elements");let e="";for(let t=0;t<this.children.length;t++)e+=this.children[t].toMarkup();return e}'],
  ['toMarkup(){return a(this.toText())}', 'toMarkup(){return famCharge(1+(this.text.length>>4),"elements"),a(this.toText())}'],
  ['toMarkup(){return a(this.text)}};class O{', 'toMarkup(){return famCharge(1+(this.text.length>>4),"elements"),a(this.text)}};class O{'],
  // macro expansion: the copied argument before it is spliced in, then the whole body as it goes back on the stack
  ['o.splice(t,2,...a[+r.text-1])', 'famCharge(a[+r.text-1].length,"tokens"),o.splice(t,2,...a[+r.text-1])'],
  ['return this.pushTokens(o),o.length}expandAfterFuture', 'return famCharge(o.length+1,"tokens"),this.pushTokens(o),o.length}expandAfterFuture'],
  // the entry point the app uses
  ['renderToString:function(e,t){return In(e,t).toMarkup()}', 'renderToString:function(e,t){famBudget=t&&t.budget||null;try{return In(e,t).toMarkup()}finally{famBudget=null}}'],
];

function patch(source) {
  if (source.includes(MARK)) throw new Error('temml-budget: the source is already patched');
  return EDITS.reduce((text, [anchor, replacement]) => {
    const parts = text.split(anchor);
    if (parts.length !== 2) throw new Error('temml-budget: expected once, found ' + (parts.length - 1) + ' times: ' + anchor.slice(0, 60));
    return parts.join(replacement);
  }, source);
}

module.exports = { patch, MARK };

if (require.main === module) {
  const fs = require('fs');
  const file = process.argv[2];
  if (!file) throw new Error('usage: node temml-budget.js <temml.min.js>');
  fs.writeFileSync(file, patch(fs.readFileSync(file, 'utf8')));
}
