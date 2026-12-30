// Turns what Film.java recorded into pictures and films. film.sh runs both; see there.
//   node film.js <folder> <width> <height> draft|film <shot...>
// draft makes <shot>-draft.jpg, a sheet with a picture every third of a second. film makes <shot>.mp4, without sound.
const { chromium } = require('playwright');
const { spawn } = require('child_process');
const fs = require('fs'), path = require('path'), readline = require('readline');

(async () => {
  const [dir, w, h, how, ...shots] = process.argv.slice(2);
  const draft = how === 'draft';
  const browser = await chromium.launch({ args: ['--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'] });
  for (const shot of shots) {
    const page = await browser.newPage({ viewport: { width: +w, height: +h } });
    await page.setContent(require('../gl/page.js')(+w, +h));
    const out = path.join(dir, shot + (draft ? '-draft.jpg' : '.part.mp4')), began = Date.now();
    const end = draft ? ['-vf', 'tile=4x8', '-frames:v', '1', '-q:v', '3'] : ['-c:v', 'libx264', '-preset', 'veryfast', '-crf', '14', '-pix_fmt', 'yuv420p'];
    const pipe = spawn('ffmpeg', ['-y', '-loglevel', 'error', '-f', 'image2pipe', '-c:v', 'mjpeg', '-framerate', '30', '-i', '-', ...end, out], { stdio: ['pipe', 'inherit', 'inherit'] });
    const done = new Promise((r) => pipe.on('close', r));
    let calls = [], n = 0;
    for await (const line of readline.createInterface({ input: fs.createReadStream(path.join(dir, shot + '.calls')) })) {
      if (line !== '["picture"]') { calls.push(line); continue; }
      const got = await page.evaluate((t) => window.film(t), calls.join('\n'));
      calls = [];
      for (const e of got.errs) console.log(shot, n, e);
      if (!pipe.stdin.write(Buffer.from(got.jpg, 'base64'))) await new Promise((r) => pipe.stdin.once('drain', r));
      n++;
    }
    pipe.stdin.end();
    if (await done !== 0) { console.log(shot + ': ffmpeg failed'); process.exit(1); }
    if (!draft) fs.renameSync(out, path.join(dir, shot + '.mp4'));
    console.log(`${shot}: ${n} pictures, ${((Date.now() - began) / 1000).toFixed(0)} s`);
    await page.close();
  }
  await browser.close();
})();
