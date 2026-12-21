'use strict';
// Adapter `vsc`: the real functions of familiar-vscode, to prove the corpus describes what that extension does.
// FAMILIAR_VSC_MODEL is the path of familiar-vscode's src/core/model.js (a checkout of that repository).
const path = require('path');

const modelPath = process.env.FAMILIAR_VSC_MODEL;
if (!modelPath) throw new Error('FAMILIAR_VSC_MODEL is not set: point it at familiar-vscode/src/core/model.js');

module.exports = require(path.resolve(modelPath));
