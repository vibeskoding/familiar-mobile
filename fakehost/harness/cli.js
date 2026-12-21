'use strict';
//   node fakehost/harness/cli.js list              the image variants and whether each is built
//   node fakehost/harness/cli.js build [variant]   build one variant, or all (from the repository root; uses the layer cache)
// Exit 0 on success, 1 on a failed build, 2 on usage.
const { VARIANTS, buildImage, imageExists, variantNamed } = require('./host');

const OK = 0;
const FAILED = 1;
const USAGE = 2;

async function main(argv, out = process.stdout, err = process.stderr) {
  const [command, name] = argv;
  if (command === 'list' && argv.length === 1) {
    for (const v of VARIANTS) out.write(`${v.name}  OpenSSH ${v.openssh}  ${v.tag}  ${(await imageExists(v)) ? 'built' : 'not built'}\n`);
    return OK;
  }
  if (command === 'build' && argv.length <= 2) {
    let chosen;
    try {
      chosen = name ? [variantNamed(name)] : VARIANTS;
    } catch (e) {
      err.write(`${e.message}\n`);
      return USAGE;
    }
    for (const v of chosen) {
      try {
        await buildImage(v);
        out.write(`built ${v.tag}\n`);
      } catch (e) {
        err.write(`${e.message}\n`);
        return FAILED;
      }
    }
    return OK;
  }
  err.write('usage: cli.js list | build [variant]\n');
  return USAGE;
}

if (require.main === module) main(process.argv.slice(2)).then((code) => process.exit(code));

module.exports = { main };
