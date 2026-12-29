package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import io.github.lionblaze55.cobaltwing.core.V3;

/**
 * Planets. Each is painted once by a shader, as seen from where it will be looked at, into a picture that is then drawn
 * like any other. That affords continents, craters, clouds and shadows at the screen's full sharpness for the price of
 * one texture. The sky's planet never moves against the stars, so one picture of it is always right.
 */
public final class Planets {
    public static final int NONE = 0, EARTH = 1, SATURN = 2, MOON = 3, MARS = 4, VIOLET = 5, HOLLOW = 6, TITAN = 7;

    private static final String BAKE_VS = "#version 300 es\n"
        + "layout(location=0) in vec3 aPos;\nout vec2 vP;\nvoid main(){ vP=aPos.xy; gl_Position=vec4(aPos.xy,0.0,1.0); }\n";
    /** The planet is a ball of radius 1 at the origin. The eye is uDist away from it, looking along uDir. */
    private static final String BAKE_FS = "#version 300 es\nprecision highp float;\nprecision highp int;\n"
        + "in vec2 vP;\nout vec4 oC;\nuniform float uKind;\nuniform float uDist;\nuniform float uHalf;\nuniform float uPx;\nuniform float uFine;\nuniform vec3 uSun;\nuniform vec3 uDir;\nuniform vec3 uRight;\nuniform vec3 uUp;\nuniform vec3 uAxis;\n"
        // Smooth noise from hashed lattice points.
        + "float hash(ivec3 p){ uvec3 q=uvec3(p+4096)*uvec3(1597334673u,3812015801u,2798796415u); uint n=(q.x^q.y^q.z)*1597334673u; n=(n^(n>>15u))*2246822519u; return float((n^(n>>13u))>>8u)/16777216.0; }\n"
        + "float noise(vec3 p){ vec3 i=floor(p),f=p-i; f=f*f*f*(f*(f*6.0-15.0)+10.0); ivec3 c=ivec3(i);\n"
        + " return mix(mix(mix(hash(c),hash(c+ivec3(1,0,0)),f.x),mix(hash(c+ivec3(0,1,0)),hash(c+ivec3(1,1,0)),f.x),f.y),\n"
        + "  mix(mix(hash(c+ivec3(0,0,1)),hash(c+ivec3(1,0,1)),f.x),mix(hash(c+ivec3(0,1,1)),hash(c+ivec3(1,1,1)),f.x),f.y),f.z); }\n"
        + "float fbm(vec3 p,int n){ float s=0.0,a=.5; for(int i=0;i<n;i++){ s+=a*noise(p); p=vec3(p.y*.8+p.z*.6,p.z*.8-p.y*.6,p.x)*2.03+7.1; a*=.5; } return s; }\n"
        // Craters: a bowl with a raised rim around a random point in some of the cells.
        + "float craters(vec3 p,float some){ ivec3 c=ivec3(floor(p)); float h=0.0; for(int z=-1;z<=1;z++)for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++){ ivec3 q=c+ivec3(x,y,z); if(hash(q+17)>some) continue;\n"
        + "  vec3 o=vec3(q)+.25+.5*vec3(hash(q),hash(q+31),hash(q+67)); float r=.16+.3*hash(q+5), d=length(p-o)/r; h+=r*(smoothstep(1.0,.35,d)*-.9+.45*exp(-24.0*(d-1.0)*(d-1.0))); } return h; }\n"
        + "vec3 P; mat3 R;\n" // R turns the world's axes into the planet's own.
        + "float moonHeight(vec3 q){ return craters(q*3.0,.35)*.33+craters(q*7.0+3.0,.4)*.15+craters(q*17.0+9.0,.45)*.062+craters(q*41.0,.5)*.026+fbm(q*9.0,5)*.05; }\n"
        + "float marsHeight(vec3 q){ return fbm(q*2.6+fbm(q*3.0,3)*.7,7)*.5+craters(q*6.0,.22)*.1+craters(q*15.0,.25)*.04; }\n"
        + "float crack(vec3 q){ float a=abs(fbm(q*3.0+2.0,5)*2.0-1.0), b=abs(fbm(q*6.5+11.0,5)*2.0-1.0); return max(smoothstep(.045,.0,a),smoothstep(.04,.0,b)*.6); }\n"
        + "float height(vec3 q){ return uKind<3.5?moonHeight(q):uKind<4.5?marsHeight(q):fbm(q*4.0,7)*.5; }\n"
        + "vec3 bump(vec3 n,vec3 q,float k){ vec3 t=normalize(cross(n,abs(n.y)<.9?vec3(0.0,1.0,0.0):vec3(1.0,0.0,0.0))),b=cross(n,t); float e=.0025,h=height(q);\n"
        + " return normalize(n-k*((height(q+R*t*e)-h)/e*t+(height(q+R*b*e)-h)/e*b)); }\n"
        // Gas giants: bands along the latitude, stirred up where two of them meet.
        + "float bands(vec3 q,float warp,out float fine){ vec3 s=vec3(q.x,q.y*5.0,q.z); float w=fbm(s*2.2,5)-.5, y=q.y+w*warp; y+=warp*.35*(fbm(vec3(q.x*6.0,y*22.0,q.z*6.0),4)-.5); fine=fbm(vec3(3.0,y*46.0,1.0),4); return fbm(vec3(7.0,y*9.0,2.0),3); }\n"
        + "float ringAt(float r){ if(r<1.24||r>2.42) return 0.0; float d=.25+.95*fbm(vec3(r*9.0,1.0,2.0),3)*.9+.55*(noise(vec3(r*70.0,5.0,1.0))-.5)+.3*(noise(vec3(r*190.0,3.0,8.0))-.5);\n"
        + " d*=smoothstep(1.24,1.55,r)*.75+.25; d*=1.0-.93*smoothstep(1.985,2.0,r)*smoothstep(2.085,2.07,r); d*=1.0-.7*smoothstep(2.30,2.305,r)*smoothstep(2.325,2.32,r); return clamp(d,0.0,.96)*smoothstep(2.42,2.405,r)*smoothstep(1.24,1.26,r); }\n"
        + "vec3 surface(vec3 n,vec3 v){\n"
        + " vec3 q=R*n; float sun=dot(n,uSun), day=smoothstep(-.06,.34,sun), lit=max(sun,0.0); vec3 c;\n"
        + " if(uKind<1.5){\n" // Earth
        + "  vec3 w=q*1.7*uFine+uFine*3.0; float land=fbm(w+.55*(vec3(fbm(w*1.7,4),fbm(w*1.7+9.0,4),fbm(w*1.7+21.0,4))-.5),8)-.515, lat=abs(q.y), rough=fbm(q*14.0*uFine,5);\n"
        + "  float wet=fbm(q*3.2*uFine+40.0,4)+(.18-abs(lat-.05)*.3); vec3 soil=mix(vec3(.46,.34,.19),vec3(.07,.17,.05),smoothstep(.44,.6,wet)); soil=mix(soil,vec3(.16,.19,.11),smoothstep(.55,.75,lat)); soil*=.62+.75*rough; soil=mix(soil,vec3(.30,.26,.22)*(.6+rough),smoothstep(.10,.2,land));\n"
        + "  vec3 sea=mix(vec3(.012,.055,.15),vec3(.03,.20,.27),smoothstep(-.075,.0,land)); float dry=smoothstep(-.002,.004,land); c=mix(sea,soil,dry); float ice=smoothstep(.83,.88,lat+(rough-.5)*.12+land*.12); c=mix(c,vec3(.82,.88,.93),ice);\n"
        + "  vec3 k=vec3(q.x,q.y*1.5,q.z)*2.6*uFine; k+=.9*(vec3(fbm(k+5.0,4),fbm(k+15.0,4),fbm(k+25.0,4))-.5); float cl=smoothstep(.50,.76,fbm(k*1.25,8)+.12*(fbm(k*.6+50.0,3)-.5)); vec3 ks=k-(R*uSun)*.045; float sh=smoothstep(.5,.72,fbm(ks*1.25,5));\n"
        + "  c*=1.0-.5*sh*(1.0-cl); vec3 hv=normalize(uSun+v); float gl=pow(max(dot(n,hv),0.0),60.0)*(1.0-dry)*(1.0-ice)*(1.0-cl); vec3 warm=mix(vec3(1.0,.55,.32),vec3(1.0),smoothstep(.0,.3,sun));\n"
        + "  vec3 o=c*day*(.1+1.35*lit)*warm+vec3(1.0,.85,.6)*gl*.55; o=mix(o,vec3(1.0,1.0,1.02)*day*(.07+1.12*lit)*warm,cl*.94);\n"
        + "  float city=smoothstep(.60,.78,noise(q*95.0*uFine))*smoothstep(.5,.66,fbm(q*11.0*uFine+70.0,4))*dry*(1.0-ice); o+=vec3(1.0,.62,.25)*city*(1.0-smoothstep(-.12,.05,sun))*.55*(1.0-cl*.85);\n"
        + "  float rim=pow(1.0-max(dot(n,v),0.0),3.2); return o+vec3(.16,.42,1.0)*rim*smoothstep(-.2,.45,sun)*.85+vec3(.05,.13,.32)*day*.13; }\n"
        + " if(uKind<2.5){\n" // Saturn, with the shadow of its rings
        + "  float f,b=bands(q,.035,f); c=mix(vec3(.52,.37,.21),vec3(.93,.80,.57),smoothstep(.3,.62,b)); c=mix(c,vec3(.74,.60,.42),.35*smoothstep(.4,.6,f)); c*=.86+.28*f; c=mix(c,vec3(.42,.44,.42),smoothstep(.75,1.0,abs(q.y))*.5);\n"
        + "  float t=-dot(n,uAxis)/dot(uSun,uAxis), s=t>0.0?ringAt(length(n+uSun*t)):0.0; return c*day*(.05+1.12*lit)*(1.0-.86*s)*mix(1.0,.72,pow(1.0-max(dot(n,v),0.0),2.5)); }\n"
        + " if(uKind<3.5){\n" // The Moon
        + "  float h=moonHeight(q), sea=smoothstep(.46,.60,fbm(q*1.5+2.0,5)); c=mix(vec3(.52,.51,.49),vec3(.25,.25,.27),sea)*(.75+.5*fbm(q*22.0,4)); vec3 m=bump(n,q,.55-.2*sea); float l=max(dot(m,uSun),0.0)*smoothstep(-.03,.12,sun); return c*(l*1.35+.006); }\n"
        + " if(uKind<4.5){\n" // A rusty desert world
        + "  float h=fbm(q*1.6+fbm(q*2.4+8.0,4)*1.1,6), d=fbm(q*13.0,5); c=mix(vec3(.62,.29,.13),vec3(.27,.12,.08),smoothstep(.44,.6,h)); c=mix(c,vec3(.78,.47,.26),smoothstep(.55,.72,fbm(q*2.1+30.0,5))*.7); c*=.72+.56*d; float ice=smoothstep(.86,.9,abs(q.y)+(d-.5)*.12); c=mix(c,vec3(.88,.86,.84),ice);\n"
        + "  vec3 m=bump(n,q,.3); return c*(max(dot(m,uSun),0.0)*day*1.3+.012)+vec3(.85,.42,.22)*pow(1.0-max(dot(n,v),0.0),3.5)*day*.38; }\n"
        + " if(uKind<5.5){\n" // A violet gas giant with a storm on it
        + "  vec3 s=normalize(R*normalize(-uDir*.8+uRight*.25-uUp*.32)); float d=length((q-s)*vec3(1.0,1.9,1.0)); float a=2.6*exp(-d*d*26.0); vec3 ax=s; q=q*cos(a)+cross(ax,q)*sin(a)+ax*dot(ax,q)*(1.0-cos(a));\n"
        + "  float f,b=bands(q,.10,f); c=mix(vec3(.16,.07,.34),vec3(.60,.33,.78),smoothstep(.3,.65,b)); c=mix(c,vec3(.88,.66,.90),smoothstep(.5,.72,f)*.45); c=mix(c,vec3(.95,.72,.82),exp(-d*d*150.0)*.75); return c*day*(.05+1.2*lit)+vec3(.45,.3,1.0)*pow(1.0-max(dot(n,v),0.0),3.0)*day*.5; }\n"
        + " if(uKind<6.5){\n" // The Hollow's world: dead rock, burning underneath
        + "  float h=fbm(q*4.0,7), k=crack(q); c=mix(vec3(.13,.075,.085),vec3(.27,.13,.13),smoothstep(.35,.65,h)); vec3 m=bump(n,q,.4); float heat=smoothstep(.40,.62,fbm(q*2.0+60.0,4));\n"
        + "  return c*(max(dot(m,uSun),0.0)*day*1.5+.02)+vec3(1.5,.24,.05)*k*(.25+heat)+vec3(1.0,.8,.35)*k*k*k*heat*.6+vec3(.8,.1,.05)*pow(1.0-max(dot(n,v),0.0),3.0)*.25; }\n"
        // Titan: nothing but haze
        + " float hz=fbm(vec3(q.x*2.0,q.y*7.0,q.z*2.0),5); c=mix(vec3(.72,.39,.13),vec3(.95,.62,.26),smoothstep(.3,.7,hz)*.6+.25); c=mix(c,vec3(.5,.27,.14),smoothstep(.6,.95,q.y)*.6); return c*day*(.06+1.0*lit)+vec3(.95,.55,.25)*pow(1.0-max(dot(n,v),0.0),2.6)*day*.35; }\n"
        + "vec3 airColor(){ return uKind<1.5?vec3(.24,.52,1.15):uKind<2.5?vec3(0.0):uKind<3.5?vec3(0.0):uKind<4.5?vec3(.75,.40,.24)*.5:uKind<5.5?vec3(.5,.32,1.0)*.7:uKind<6.5?vec3(.9,.14,.06)*.45:vec3(.55,.5,.85)*.9; }\n"
        + "vec4 ring(vec3 ro,vec3 rd,out float t){ float dn=dot(rd,uAxis); t=-dot(ro,uAxis)/dn; if(t<0.0) return vec4(0.0); vec3 p=ro+rd*t; float r=length(p), a=ringAt(r); if(a<=0.0) return vec4(0.0);\n"
        + " float b=dot(p,uSun), shade=b<0.0?smoothstep(.985,1.02,length(p-uSun*b)):1.0; vec3 c=mix(vec3(.58,.47,.34),vec3(.92,.83,.68),noise(vec3(r*26.0,2.0,4.0)));\n"
        + " return vec4(c*(.03+.97*shade)*(.55+.6*abs(dot(uSun,uAxis)))*a,a); }\n"
        + "void main(){\n"
        + " vec3 ro=-uDir*uDist, rd=normalize(uDir+(uRight*vP.x+uUp*vP.y)*uHalf);\n"
        + " vec3 ex=normalize(cross(uAxis,vec3(.31,.22,.93))), ez=cross(ex,uAxis); R=transpose(mat3(ex,uAxis,ez));\n"
        + " float b=-dot(ro,rd); vec3 near=ro+rd*b; float d=length(near), t=1e9; vec4 o=vec4(0.0);\n"
        + " float cover=1.0-smoothstep(1.0-uPx,1.0+uPx*.5,d);\n"
        + " if(cover>0.0){ float q=max(1.0-d*d,0.0); t=b-sqrt(q); vec3 n=normalize(ro+rd*t); vec3 c=surface(n,-rd); c=1.0-exp(-c*1.35); o=vec4(c*cover,cover); }\n"
        + " vec3 air=airColor(); if(air.b>0.0){ float up=max(d-1.0,0.0), thick=uKind>6.5?26.0:uKind<1.5?34.0:40.0; vec3 e=normalize(near); float s=smoothstep(-.35,.6,dot(e,uSun)); o.rgb+=air*s*(exp(-up*thick)*.85+exp(-up*thick*.33)*.16)*(1.0-cover)*(1.0-smoothstep(.05,.13,up)); }\n"
        + " if(uKind>1.5&&uKind<2.5){ float tr; vec4 r=vec4(0.0); for(int i=0;i<4;i++){ vec2 j=vec2(float(i&1)-.5,float(i>>1)-.5)*uPx/uDist/uHalf; vec3 rr=normalize(uDir+(uRight*(vP.x+j.x*.5)+uUp*(vP.y+j.y*.5))*uHalf); r+=ring(ro,rr,tr)*.25; }\n"
        + "  o=tr<t||cover<=0.0?r+o*(1.0-r.a):o+r*(1.0-o.a); }\n"
        + " oC=vec4(clamp(o.rgb,0.0,1.0),clamp(o.a,0.0,1.0)); }\n";
    static final String PIC_VS = "#version 300 es\n"
        + "layout(location=0) in vec3 aPos;\nlayout(location=1) in vec2 aUv;\nuniform mat4 uVP;\nout vec2 vUv;\nvoid main(){ vUv=aUv; gl_Position=uVP*vec4(aPos,1.0); }\n";
    /** A little noise hides the steps between the 256 shades on the night side. */
    static final String PIC_FS = "#version 300 es\nprecision highp float;\nin vec2 vUv;\nout vec4 oC;\nuniform sampler2D uPic;\nuniform float uFade;\n"
        + "void main(){ vec4 c=texture(uPic,vUv); float n=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))))-.5; oC=vec4(c.rgb*uFade+n/255.0*c.a,c.a*uFade); }\n";
    static String[][] shaders() { return new String[][]{{"planet", BAKE_VS, BAKE_FS}, {"picture", PIC_VS, PIC_FS}}; }

    private int bakeP; private final int picP, uVP, uFade;
    private final Gfx.Batch quad = new Gfx.Batch(6, new int[]{3, 2});
    private Gfx.Mesh square;
    private final int[] icon = new int[8]; private int sky; private float skyHalf; private final V3 skyDir = new V3(), skyRight = new V3(), skyUp = new V3();
    int pxW = 16, pxH = 16;

    Planets() {
        picP = Gfx.program(PIC_VS, PIC_FS);
        uVP = glGetUniformLocation(picP, "uVP"); uFade = glGetUniformLocation(picP, "uFade");
    }

    /** Paints one planet. half is how much the picture spans: the tangent of the angle from its middle to its edge. */
    private int bake(int kind, int size, float dist, float half, V3 dir, V3 right, V3 up, V3 sun, V3 axis, boolean mip) {
        int[] tex = new int[1], fbo = new int[1];
        glGenTextures(1, tex, 0); glBindTexture(GL_TEXTURE_2D, tex[0]);
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, size, size, 0, GL_RGBA, GL_UNSIGNED_BYTE, null);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, mip ? GL_LINEAR_MIPMAP_LINEAR : GL_LINEAR); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE); glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE);
        glGenFramebuffers(1, fbo, 0); glBindFramebuffer(GL_FRAMEBUFFER, fbo[0]);
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, tex[0], 0);
        if (bakeP == 0) { bakeP = Gfx.program(BAKE_VS, BAKE_FS); }
        if (square == null) { float[] q = new float[60]; float[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}}; for (int i = 0; i < 6; i++) { q[i * 10] = c[i][0]; q[i * 10 + 1] = c[i][1]; } square = new Gfx.Mesh(q, 60, GL_TRIANGLES); }
        glViewport(0, 0, size, size);
        glDisable(GL_BLEND); glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE);
        glUseProgram(bakeP);
        set("uKind", kind); set("uDist", dist); set("uFine", mip ? 1 : 2.1f); // From up close there is more to see than one continent.
        set("uHalf", half); set("uPx", 2 * half * dist / size * 1.2f);
        set("uSun", sun); set("uDir", dir); set("uRight", right); set("uUp", up); set("uAxis", axis);
        square.draw();
        glBindFramebuffer(GL_FRAMEBUFFER, 0);
        glDeleteFramebuffers(1, fbo, 0);
        glViewport(0, 0, pxW, pxH);
        if (mip) { glBindTexture(GL_TEXTURE_2D, tex[0]); glGenerateMipmap(GL_TEXTURE_2D); }
        return tex[0];
    }
    private void set(String n, float v) { glUniform1f(glGetUniformLocation(bakeP, n), v); }
    private void set(String n, V3 v) { glUniform3f(glGetUniformLocation(bakeP, n), v.x, v.y, v.z); }

    /** Readies the planet in an arena's sky, or none. */
    void load(int kind, V3 sun) {
        if (sky != 0) { glDeleteTextures(1, new int[]{sky}, 0); sky = 0; }
        if (kind == NONE) return;
        // Where it hangs, how many of its radii away it is, and which way its north points.
        skyDir.set((kind == EARTH ? new V3(.15f, -.75f, -.65f) : kind == SATURN ? new V3(-.6f, -.12f, -.8f) : new V3(-.85f, .04f, -.36f)).norm());
        float dist = kind == EARTH ? 30 / 19f : kind == SATURN ? 30 / 10.5f : 30 / 8f, reach = kind == EARTH ? 1.14f : kind == SATURN ? 2.46f : 1.03f;
        V3 axis = kind == SATURN ? new V3(-.34f, .90f, .26f).norm() : new V3(.45f, .55f, -.70f).norm();
        skyRight.set(skyDir.cross(new V3(0, 1, 0)).norm()); skyUp.set(skyRight.cross(skyDir).norm());
        skyHalf = (float) Math.tan(Math.asin(Math.min(.97f, reach / dist)));
        sky = bake(kind, 1536, dist, skyHalf, skyDir, skyRight, skyUp, sun, axis, false);
    }
    void drawSky(float[] skyVP) {
        if (sky == 0) return;
        float[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        for (float[] q : c) { V3 p = skyDir.plus(skyRight.times(q[0] * skyHalf)).plus(skyUp.times(q[1] * skyHalf)).times(30); put(p.x, p.y, p.z, q[0] * .5f + .5f, q[1] * .5f + .5f); }
        show(sky, skyVP, 1);
    }

    private final float[] flat = new float[16];
    private int lastBaked = -1;
    /** Call once a frame before drawing icons: at most one new picture is painted in each. */
    public void newFrame() { lastBaked = -1; }
    /** Draws a planet on a menu, in its units, with its middle at (x, y) and radius r. The menu must have been flushed. */
    public void drawIcon(Ui ui, int kind, float x, float y, float r, float fade) {
        float reach = kind == SATURN ? 2.46f : 1.2f, dist = 9;
        if (icon[kind] == 0) {
            if (lastBaked >= 0) return;
            lastBaked = kind;
            V3 axis = kind == SATURN ? new V3(-.36f, .85f, .38f).norm() : new V3(.3f, .93f, .2f).norm();
            icon[kind] = bake(kind, kind == SATURN ? 768 : 512, dist, reach / dist, new V3(0, 0, -1), new V3(1, 0, 0), new V3(0, 1, 0), new V3(-.62f, .42f, .66f).norm(), axis, true);
        }
        float s = r * reach;
        float[][] c = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
        for (float[] q : c) put(x + q[0] * s, y - q[1] * s, 0, q[0] * .5f + .5f, q[1] * .5f + .5f);
        java.util.Arrays.fill(flat, 0); flat[0] = 2 / ui.w; flat[5] = -2 / ui.h; flat[10] = 1; flat[12] = -1; flat[13] = 1; flat[15] = 1;
        glDisable(GL_DEPTH_TEST); glDisable(GL_CULL_FACE); glDepthMask(false);
        show(icon[kind], flat, fade);
    }
    private void put(float x, float y, float z, float u, float v) { float[] d = quad.data; int n = quad.n; d[n] = x; d[n + 1] = y; d[n + 2] = z; d[n + 3] = u; d[n + 4] = v; quad.n = n + 5; }
    private void show(int tex, float[] m, float fade) {
        glUseProgram(picP); glUniformMatrix4fv(uVP, 1, false, m, 0); glUniform1f(uFade, fade);
        glBindTexture(GL_TEXTURE_2D, tex);
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA);
        quad.flush();
        glDisable(GL_BLEND);
    }
}
