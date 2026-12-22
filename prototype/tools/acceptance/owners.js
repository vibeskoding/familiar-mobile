'use strict';
// SC -> builder (builder-brief.md, 2026-12-21). SCs not listed there have no builder yet: proto-shell triages.
const OWNERS = {
  'b02-sess-actions': ['SC-19', 'SC-58'], 'b03-inbox': ['SC-09', 'SC-77'], 'b04-projects': ['SC-10', 'SC-11', 'SC-76', 'SC-12'],
  'b05-background': ['SC-49', 'SC-50', 'SC-51', 'SC-52', 'SC-53'], 'b07-composer': ['SC-21', 'SC-22'],
  'b08-cards': ['SC-24', 'SC-26', 'SC-27', 'SC-28', 'SC-61'], 'b09-chat-screen': ['SC-15', 'SC-18'], 'b10-terminal': ['SC-16', 'SC-60'],
  'b12-viewers-b': ['SC-69', 'SC-70', 'SC-36'], 'b13-browser': ['SC-29', 'SC-17', 'SC-71'], 'b14-preview': ['SC-31', 'SC-79', 'SC-30'],
  'b15-sys-lib': ['SC-73', 'SC-43', 'SC-75'], 'b16-settings': ['SC-39', 'SC-80', 'SC-65'], 'b17-connection': ['SC-66', 'SC-68', 'SC-37', 'SC-38', 'SC-74'],
  'b18-shade': ['SC-83', 'SC-84', 'SC-44', 'SC-45', 'SC-46', 'SC-47', 'SC-48'], 'b19-onboard-a': ['SC-01', 'SC-02', 'SC-03', 'SC-04'],
  'b20-onboard-b': ['SC-05', 'SC-06', 'SC-07', 'SC-08', 'SC-13'],
};
const FALLBACK = 'proto-shell (no builder assigned)';
function ownerOf(scs) {
  for (const sc of scs || []) for (const o of Object.keys(OWNERS)) if (OWNERS[o].includes(sc)) return o;
  return FALLBACK;
}
module.exports = { OWNERS, ownerOf };
