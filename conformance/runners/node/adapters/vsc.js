'use strict';
// Adapter `vsc`: the real functions of familiar-vscode, to prove the corpus describes what that extension does.
// FAMILIAR_VSC_MODEL is the path of familiar-vscode's src/core/model.js (a checkout of that repository).
const path = require('path');

const modelPath = process.env.FAMILIAR_VSC_MODEL;
if (!modelPath) throw new Error('FAMILIAR_VSC_MODEL is not set: point it at familiar-vscode/src/core/model.js');

// familiar-vscode has no cache clock in model.js yet: FAMILIAR_VSC_CACHE_CLOCK optionally points at the module that exports
// `cacheClock(records, now, context)`; without it the cacheClock suite fails with "adapter vsc lacks cacheClock".
const adapter = { ...require(path.resolve(modelPath)) };
if (process.env.FAMILIAR_VSC_CACHE_CLOCK) Object.assign(adapter, { cacheClock: require(path.resolve(process.env.FAMILIAR_VSC_CACHE_CLOCK)).cacheClock });

module.exports = adapter;
