// The page that replay.js and film/film.js draw recorded GL calls on: WebGL2 standing in for a phone's OpenGL ES 3.
module.exports = (WIDTH, HEIGHT) => `<!doctype html><canvas id=c width=${WIDTH} height=${HEIGHT} style="display:block"></canvas><script>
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
 bufferData:(t,d,u)=>gl.bufferData(t,b64(d),u), bufferNull:(t,s,u)=>gl.bufferData(t,s,u), bufferSub:(t,d,u)=>gl.bufferData(t,b64(d),u),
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
// For films: errors are only looked at once a picture, because asking after every call is slow. Comes back as a JPEG.
window.film=(text)=>{for(const line of text.split('\\n')){if(!line)continue;const a=JSON.parse(line);F[a[0]](...a.slice(1));}const e=gl.getError();if(e)errs.push('gl error '+e);return {errs:errs.splice(0),jpg:document.getElementById('c').toDataURL('image/jpeg',.95).slice(23)};};
window.ready=!!gl;
</script>`;
