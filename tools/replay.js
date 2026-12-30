// Plays recorded GL frames in headless Chromium's WebGL2 and saves screenshots.
// It also compiles the real shaders with a GLSL ES 3.00 compiler, which catches shader errors without a phone.
// Usage: node replay.js <frameDir> <outDir>
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');

const WIDTH = +(process.env.W || 1560), HEIGHT = +(process.env.H || 720);
const PAGE = require('./gl/page.js')(WIDTH, HEIGHT);

(async () => {
  const [frameDir, outDir] = process.argv.slice(2);
  fs.mkdirSync(outDir, { recursive: true });
  const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
  const page = await browser.newPage({ viewport: { width: WIDTH, height: HEIGHT } });
  await page.setContent(PAGE);
  if (!await page.evaluate(() => window.ready)) { console.log('NO WEBGL2'); process.exit(2); }
  let total = 0;
  // Setup holds shader builds and static meshes and may also hold frames: replay in order.
  const setup = fs.readFileSync(path.join(frameDir, 'setup.frame'), 'utf8');
  const lines = setup.split('\n');
  for (let i = 0; i < lines.length; i += 400) {
    const errs = await page.evaluate((t) => window.run(t), lines.slice(i, i + 400).join('\n'));
    for (const e of errs) { console.log('setup:', e); total++; }
  }
  for (const f of fs.readdirSync(frameDir).filter(n => n.endsWith('.frame') && n !== 'setup.frame' && n !== 'tmp.frame').sort()) {
    const t = fs.readFileSync(path.join(frameDir, f), 'utf8');
    const errs = await page.evaluate((x) => window.run(x), t);
    for (const e of errs) { console.log(f + ':', e); total++; }
    await page.locator('#c').screenshot({ path: path.join(outDir, f.replace('.frame', '.png')) });
    console.log('ok', f, 'calls', t.split('\n').length);
  }
  console.log(total ? total + ' GL ERRORS' : 'NO GL ERRORS');
  await browser.close();
})();
