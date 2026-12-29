// Plays recorded GL frames in headless Chromium's WebGL2 and saves screenshots.
// It also compiles the real shaders with a GLSL ES 3.00 compiler, which catches shader errors without a phone.
// Usage: node replay.js <frameDir> <outDir>
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path');

const WIDTH = +(process.env.W || 1560), HEIGHT = +(process.env.H || 720);
const PAGE = `<!doctype html><canvas id=c width=${WIDTH} height=${HEIGHT} style="display:block"></canvas><script>
const gl=document.getElementById('c').getContext('webgl2',{alpha:false,antialias:true,preserveDrawingBuffer:true,depth:true});
const P={},S={},U={},B={},V={},T={},FB={};const errs=[];let cur=0;
function b64(s){const b=atob(s),a=new Uint8Array(b.length);for(let i=0;i<b.length;i++)a[i]=b.charCodeAt(i);return new Float32Array(a.buffer);}
const F={
 createProgram:(i)=>P[i]=gl.createProgram(), createShader:(i,t)=>S[i]=gl.createShader(t),
 shaderSource:(s,src)=>gl.shaderSource(S[s],src),
 compileShader:(s)=>{gl.compileShader(S[s]);if(!gl.getShaderParameter(S[s],gl.COMPILE_STATUS))errs.push('compile: '+gl.getShaderInfoLog(S[s]));},
 attachShader:(p,s)=>gl.attachShader(P[p],S[s]),
 linkProgram:(p)=>{gl.linkProgram(P[p]);if(!gl.getProgramParameter(P[p],gl.LINK_STATUS))errs.push('link: '+gl.getProgramInfoLog(P[p]));},
 uniformLoc:(i,p,n)=>{U[i]=gl.getUniformLocation(P[p],n);if(!U[i])errs.push('missing uniform '+n);},
 useProgram:(p)=>gl.useProgram(P[p]),
 genBuffer:(i)=>B[i]=gl.createBuffer(), genVao:(i)=>V[i]=gl.createVertexArray(),
 delBuffer:(i)=>{}, delVao:(i)=>{}, // All resources are created before frames replay, so keep them alive.
 bindVao:(i)=>gl.bindVertexArray(i?V[i]:null), bindBuffer:(t,i)=>gl.bindBuffer(t,i?B[i]:null),
 bufferData:(t,d,u)=>gl.bufferData(t,b64(d),u), bufferNull:(t,s,u)=>gl.bufferData(t,s,u), bufferSub:(t,o,d)=>gl.bufferSubData(t,o,b64(d)),
 enableAttr:(i)=>gl.enableVertexAttribArray(i), attrPtr:(i,s,t,n,st,o)=>gl.vertexAttribPointer(i,s,t,n,st,o),
 drawArrays:(m,f,c)=>gl.drawArrays(m,f,c),
 uMat4:(l,v)=>gl.uniformMatrix4fv(U[l],false,JSON.parse(v)),
 u1f:(l,x)=>gl.uniform1f(U[l],x),u2f:(l,x,y)=>gl.uniform2f(U[l],x,y),u3f:(l,x,y,z)=>gl.uniform3f(U[l],x,y,z),
genTex:(i)=>T[i]=gl.createTexture(), delTex:(i)=>{}, bindTex:(t,i)=>gl.bindTexture(t,i?T[i]:null),
 texNull:(t,l,n,w,h,b,f,y)=>gl.texImage2D(t,l,n,w,h,b,f,y,null), texParam:(t,p,v)=>gl.texParameteri(t,p,v), mipmap:(t)=>gl.generateMipmap(t),
 genFbo:(i)=>FB[i]=gl.createFramebuffer(), delFbo:(i)=>{}, bindFbo:(t,i)=>gl.bindFramebuffer(t,i?FB[i]:null),
 fboTex:(t,a,k,i,l)=>{gl.framebufferTexture2D(t,a,k,T[i],l);if(gl.checkFramebufferStatus(t)!=gl.FRAMEBUFFER_COMPLETE)errs.push('incomplete framebuffer');},
 clearColor:(r,g,b,a)=>gl.clearColor(r,g,b,a),clear:(m)=>gl.clear(m),enable:(c)=>gl.enable(c),disable:(c)=>gl.disable(c),
 depthMask:(b)=>gl.depthMask(b),cullFace:(m)=>gl.cullFace(m),blendFunc:(a,b)=>gl.blendFunc(a,b),viewport:(x,y,w,h)=>gl.viewport(x,y,w,h)};
window.run=(text)=>{for(const line of text.split('\\n')){if(!line)continue;const a=JSON.parse(line);F[a[0]](...a.slice(1));const e=gl.getError();if(e)errs.push(a[0]+' gl error '+e);}return errs.splice(0);};
window.ready=!!gl;
</script>`;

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
