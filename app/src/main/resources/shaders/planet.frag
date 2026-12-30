#version 300 es
// Paints a planet once, into a texture. See Planets.
// The planet is a ball of radius 1 at the origin. The eye is uDist away from it, looking along uDir.
precision highp float;
precision highp int;
in vec2 vP;
out vec4 oC;
uniform float uKind;
uniform float uDist;
uniform float uHalf;
uniform float uPx;
uniform float uFine;
uniform vec3 uSun;
uniform vec3 uDir;
uniform vec3 uRight;
uniform vec3 uUp;
uniform vec3 uAxis;

// Smooth noise from hashed lattice points.
float hash(ivec3 p) {
    uvec3 q = uvec3(p + 4096) * uvec3(1597334673u, 3812015801u, 2798796415u);
    uint n = (q.x ^ q.y ^ q.z) * 1597334673u;
    n = (n ^ (n >> 15u)) * 2246822519u;
    return float((n ^ (n >> 13u)) >> 8u) / 16777216.0;
}

float noise(vec3 p) {
    vec3 i = floor(p), f = p - i;
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    ivec3 c = ivec3(i);
    return mix(mix(mix(hash(c), hash(c + ivec3(1, 0, 0)), f.x),
                   mix(hash(c + ivec3(0, 1, 0)), hash(c + ivec3(1, 1, 0)), f.x), f.y),
               mix(mix(hash(c + ivec3(0, 0, 1)), hash(c + ivec3(1, 0, 1)), f.x),
                   mix(hash(c + ivec3(0, 1, 1)), hash(c + ivec3(1, 1, 1)), f.x), f.y),
               f.z);
}

float fbm(vec3 p, int n) {
    float s = 0.0, a = .5;
    for (int i = 0; i < n; i++) {
        s += a * noise(p);
        p = vec3(p.y * .8 + p.z * .6, p.z * .8 - p.y * .6, p.x) * 2.03 + 7.1;
        a *= .5;
    }
    return s;
}

// Craters: a bowl with a raised rim around a random point in some of the cells.
float craters(vec3 p, float some) {
    ivec3 c = ivec3(floor(p));
    float h = 0.0;
    for (int z = -1; z <= 1; z++) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                ivec3 q = c + ivec3(x, y, z);
                if (hash(q + 17) > some) {
                    continue;
                }
                vec3 o = vec3(q) + .25 + .5 * vec3(hash(q), hash(q + 31), hash(q + 67));
                float r = .16 + .3 * hash(q + 5), d = length(p - o) / r;
                h += r * (smoothstep(1.0, .35, d) * -.9 + .45 * exp(-24.0 * (d - 1.0) * (d - 1.0)));
            }
        }
    }
    return h;
}

vec3 P;
// Turns the world's axes into the planet's own.
mat3 R;

float moonHeight(vec3 q) {
    return craters(q * 3.0, .35) * .33 + craters(q * 7.0 + 3.0, .4) * .15 +
           craters(q * 17.0 + 9.0, .45) * .062 + craters(q * 41.0, .5) * .026 +
           fbm(q * 9.0, 5) * .05;
}

float marsHeight(vec3 q) {
    return fbm(q * 2.6 + fbm(q * 3.0, 3) * .7, 7) * .5 + craters(q * 6.0, .22) * .1 +
           craters(q * 15.0, .25) * .04;
}

float crack(vec3 q) {
    float a = abs(fbm(q * 3.0 + 2.0, 5) * 2.0 - 1.0), b = abs(fbm(q * 6.5 + 11.0, 5) * 2.0 - 1.0);
    return max(smoothstep(.045, .0, a), smoothstep(.04, .0, b) * .6);
}

float height(vec3 q) {
    return uKind < 3.5 ? moonHeight(q) : uKind < 4.5 ? marsHeight(q) : fbm(q * 4.0, 7) * .5;
}

vec3 bump(vec3 n, vec3 q, float k) {
    vec3 t = normalize(cross(n, abs(n.y) < .9 ? vec3(0.0, 1.0, 0.0) : vec3(1.0, 0.0, 0.0))),
         b = cross(n, t);
    float e = .0025, h = height(q);
    return normalize(
        n - k * ((height(q + R * t * e) - h) / e * t + (height(q + R * b * e) - h) / e * b));
}

// Gas giants: bands along the latitude, stirred up where two of them meet.
float bands(vec3 q, float warp, out float fine) {
    vec3 s = vec3(q.x, q.y * 5.0, q.z);
    float w = fbm(s * 2.2, 5) - .5, y = q.y + w * warp;
    y += warp * .35 * (fbm(vec3(q.x * 6.0, y * 22.0, q.z * 6.0), 4) - .5);
    fine = fbm(vec3(3.0, y * 46.0, 1.0), 4);
    return fbm(vec3(7.0, y * 9.0, 2.0), 3);
}

float ringAt(float r) {
    if (r < 1.24 || r > 2.42) {
        return 0.0;
    }
    float d = .25 + .95 * fbm(vec3(r * 9.0, 1.0, 2.0), 3) * .9 +
              .55 * (noise(vec3(r * 70.0, 5.0, 1.0)) - .5) +
              .3 * (noise(vec3(r * 190.0, 3.0, 8.0)) - .5);
    d *= smoothstep(1.24, 1.55, r) * .75 + .25;
    d *= 1.0 - .93 * smoothstep(1.985, 2.0, r) * smoothstep(2.085, 2.07, r);
    d *= 1.0 - .7 * smoothstep(2.30, 2.305, r) * smoothstep(2.325, 2.32, r);
    return clamp(d, 0.0, .96) * smoothstep(2.42, 2.405, r) * smoothstep(1.24, 1.26, r);
}

vec3 surface(vec3 n, vec3 v) {
    vec3 q = R * n;
    float sun = dot(n, uSun), day = smoothstep(-.06, .34, sun), lit = max(sun, 0.0);
    vec3 c;
    if (uKind < 1.5) {
        // Earth
        vec3 w = q * 1.7 * uFine + uFine * 3.0;
        float land = fbm(w + .55 * (vec3(fbm(w * 1.7, 4), fbm(w * 1.7 + 9.0, 4),
                                         fbm(w * 1.7 + 21.0, 4)) -
                                    .5),
                         8) -
                     .515,
              lat = abs(q.y), rough = fbm(q * 14.0 * uFine, 5);
        float wet = fbm(q * 3.2 * uFine + 40.0, 4) + (.18 - abs(lat - .05) * .3);
        vec3 soil = mix(vec3(.46, .34, .19), vec3(.07, .17, .05), smoothstep(.44, .6, wet));
        soil = mix(soil, vec3(.16, .19, .11), smoothstep(.55, .75, lat));
        soil *= .62 + .75 * rough;
        soil = mix(soil, vec3(.30, .26, .22) * (.6 + rough), smoothstep(.10, .2, land));
        vec3 sea = mix(vec3(.012, .055, .15), vec3(.03, .20, .27), smoothstep(-.075, .0, land));
        float dry = smoothstep(-.002, .004, land);
        c = mix(sea, soil, dry);
        float ice = smoothstep(.83, .88, lat + (rough - .5) * .12 + land * .12);
        c = mix(c, vec3(.82, .88, .93), ice);
        vec3 k = vec3(q.x, q.y * 1.5, q.z) * 2.6 * uFine;
        k += .9 * (vec3(fbm(k + 5.0, 4), fbm(k + 15.0, 4), fbm(k + 25.0, 4)) - .5);
        float cl = smoothstep(.50, .76, fbm(k * 1.25, 8) + .12 * (fbm(k * .6 + 50.0, 3) - .5));
        vec3 ks = k - (R * uSun) * .045;
        float sh = smoothstep(.5, .72, fbm(ks * 1.25, 5));
        c *= 1.0 - .5 * sh * (1.0 - cl);
        vec3 hv = normalize(uSun + v);
        float gl = pow(max(dot(n, hv), 0.0), 60.0) * (1.0 - dry) * (1.0 - ice) * (1.0 - cl);
        vec3 warm = mix(vec3(1.0, .55, .32), vec3(1.0), smoothstep(.0, .3, sun));
        vec3 o = c * day * (.1 + 1.35 * lit) * warm + vec3(1.0, .85, .6) * gl * .55;
        o = mix(o, vec3(1.0, 1.0, 1.02) * day * (.07 + 1.12 * lit) * warm, cl * .94);
        float city = smoothstep(.60, .78, noise(q * 95.0 * uFine)) *
                     smoothstep(.5, .66, fbm(q * 11.0 * uFine + 70.0, 4)) * dry * (1.0 - ice);
        o += vec3(1.0, .62, .25) * city * (1.0 - smoothstep(-.12, .05, sun)) * .55 *
             (1.0 - cl * .85);
        float rim = pow(1.0 - max(dot(n, v), 0.0), 3.2);
        return o + vec3(.16, .42, 1.0) * rim * smoothstep(-.2, .45, sun) * .85 +
               vec3(.05, .13, .32) * day * .13;
    }
    if (uKind < 2.5) {
        // Saturn, with the shadow of its rings
        float f, b = bands(q, .035, f);
        c = mix(vec3(.52, .37, .21), vec3(.93, .80, .57), smoothstep(.3, .62, b));
        c = mix(c, vec3(.74, .60, .42), .35 * smoothstep(.4, .6, f));
        c *= .86 + .28 * f;
        c = mix(c, vec3(.42, .44, .42), smoothstep(.75, 1.0, abs(q.y)) * .5);
        float t = -dot(n, uAxis) / dot(uSun, uAxis),
              s = t > 0.0 ? ringAt(length(n + uSun * t)) : 0.0;
        return c * day * (.05 + 1.12 * lit) * (1.0 - .86 * s) *
               mix(1.0, .72, pow(1.0 - max(dot(n, v), 0.0), 2.5));
    }
    if (uKind < 3.5) {
        // The Moon
        float h = moonHeight(q), sea = smoothstep(.46, .60, fbm(q * 1.5 + 2.0, 5));
        c = mix(vec3(.52, .51, .49), vec3(.25, .25, .27), sea) * (.75 + .5 * fbm(q * 22.0, 4));
        vec3 m = bump(n, q, .55 - .2 * sea);
        float l = max(dot(m, uSun), 0.0) * smoothstep(-.03, .12, sun);
        return c * (l * 1.35 + .006);
    }
    if (uKind < 4.5) {
        // A rusty desert world
        float h = fbm(q * 1.6 + fbm(q * 2.4 + 8.0, 4) * 1.1, 6), d = fbm(q * 13.0, 5);
        c = mix(vec3(.62, .29, .13), vec3(.27, .12, .08), smoothstep(.44, .6, h));
        c = mix(c, vec3(.78, .47, .26), smoothstep(.55, .72, fbm(q * 2.1 + 30.0, 5)) * .7);
        c *= .72 + .56 * d;
        float ice = smoothstep(.86, .9, abs(q.y) + (d - .5) * .12);
        c = mix(c, vec3(.88, .86, .84), ice);
        vec3 m = bump(n, q, .3);
        return c * (max(dot(m, uSun), 0.0) * day * 1.3 + .012) +
               vec3(.85, .42, .22) * pow(1.0 - max(dot(n, v), 0.0), 3.5) * day * .38;
    }
    if (uKind < 5.5) {
        // A violet gas giant with a storm on it
        vec3 s = normalize(R * normalize(-uDir * .8 + uRight * .25 - uUp * .32));
        float d = length((q - s) * vec3(1.0, 1.9, 1.0));
        float a = 2.6 * exp(-d * d * 26.0);
        vec3 ax = s;
        q = q * cos(a) + cross(ax, q) * sin(a) + ax * dot(ax, q) * (1.0 - cos(a));
        float f, b = bands(q, .10, f);
        c = mix(vec3(.16, .07, .34), vec3(.60, .33, .78), smoothstep(.3, .65, b));
        c = mix(c, vec3(.88, .66, .90), smoothstep(.5, .72, f) * .45);
        c = mix(c, vec3(.95, .72, .82), exp(-d * d * 150.0) * .75);
        return c * day * (.05 + 1.2 * lit) +
               vec3(.45, .3, 1.0) * pow(1.0 - max(dot(n, v), 0.0), 3.0) * day * .5;
    }
    if (uKind < 6.5) {
        // The Hollow's world: dead rock, burning underneath
        float h = fbm(q * 4.0, 7), k = crack(q);
        c = mix(vec3(.13, .075, .085), vec3(.27, .13, .13), smoothstep(.35, .65, h));
        vec3 m = bump(n, q, .4);
        float heat = smoothstep(.40, .62, fbm(q * 2.0 + 60.0, 4));
        return c * (max(dot(m, uSun), 0.0) * day * 1.5 + .02) +
               vec3(1.5, .24, .05) * k * (.25 + heat) + vec3(1.0, .8, .35) * k * k * k * heat * .6 +
               vec3(.8, .1, .05) * pow(1.0 - max(dot(n, v), 0.0), 3.0) * .25;
    }
    // Titan: nothing but haze
    float hz = fbm(vec3(q.x * 2.0, q.y * 7.0, q.z * 2.0), 5);
    c = mix(vec3(.72, .39, .13), vec3(.95, .62, .26), smoothstep(.3, .7, hz) * .6 + .25);
    c = mix(c, vec3(.5, .27, .14), smoothstep(.6, .95, q.y) * .6);
    return c * day * (.06 + 1.0 * lit) +
           vec3(.95, .55, .25) * pow(1.0 - max(dot(n, v), 0.0), 2.6) * day * .35;
}

vec3 airColor() {
    return uKind < 1.5   ? vec3(.24, .52, 1.15)
           : uKind < 2.5 ? vec3(0.0)
           : uKind < 3.5 ? vec3(0.0)
           : uKind < 4.5 ? vec3(.75, .40, .24) * .5
           : uKind < 5.5 ? vec3(.5, .32, 1.0) * .7
           : uKind < 6.5 ? vec3(.9, .14, .06) * .45
                         : vec3(.55, .5, .85) * .9;
}

vec4 ring(vec3 ro, vec3 rd, out float t) {
    float dn = dot(rd, uAxis);
    t = -dot(ro, uAxis) / dn;
    if (t < 0.0) {
        return vec4(0.0);
    }
    vec3 p = ro + rd * t;
    float r = length(p), a = ringAt(r);
    if (a <= 0.0) {
        return vec4(0.0);
    }
    float b = dot(p, uSun), shade = b < 0.0 ? smoothstep(.985, 1.02, length(p - uSun * b)) : 1.0;
    vec3 c = mix(vec3(.58, .47, .34), vec3(.92, .83, .68), noise(vec3(r * 26.0, 2.0, 4.0)));
    return vec4(c * (.03 + .97 * shade) * (.55 + .6 * abs(dot(uSun, uAxis))) * a, a);
}

void main() {
    vec3 ro = -uDir * uDist, rd = normalize(uDir + (uRight * vP.x + uUp * vP.y) * uHalf);
    vec3 ex = normalize(cross(uAxis, vec3(.31, .22, .93))), ez = cross(ex, uAxis);
    R = transpose(mat3(ex, uAxis, ez));
    float b = -dot(ro, rd);
    vec3 near = ro + rd * b;
    float d = length(near), t = 1e9;
    vec4 o = vec4(0.0);
    float cover = 1.0 - smoothstep(1.0 - uPx, 1.0 + uPx * .5, d);
    if (cover > 0.0) {
        float q = max(1.0 - d * d, 0.0);
        t = b - sqrt(q);
        vec3 n = normalize(ro + rd * t);
        vec3 c = surface(n, -rd);
        c = 1.0 - exp(-c * 1.35);
        o = vec4(c * cover, cover);
    }
    vec3 air = airColor();
    if (air.b > 0.0) {
        float up = max(d - 1.0, 0.0), thick = uKind > 6.5 ? 26.0 : uKind < 1.5 ? 34.0 : 40.0;
        vec3 e = normalize(near);
        float s = smoothstep(-.35, .6, dot(e, uSun));
        o.rgb += air * s * (exp(-up * thick) * .85 + exp(-up * thick * .33) * .16) * (1.0 - cover) *
                 (1.0 - smoothstep(.05, .13, up));
    }
    if (uKind > 1.5 && uKind < 2.5) {
        float tr;
        vec4 r = vec4(0.0);
        for (int i = 0; i < 4; i++) {
            vec2 j = vec2(float(i & 1) - .5, float(i >> 1) - .5) * uPx / uDist / uHalf;
            vec3 rr =
                normalize(uDir + (uRight * (vP.x + j.x * .5) + uUp * (vP.y + j.y * .5)) * uHalf);
            r += ring(ro, rr, tr) * .25;
        }
        o = tr < t || cover <= 0.0 ? r + o * (1.0 - r.a) : o + r * (1.0 - o.a);
    }
    oC = vec4(clamp(o.rgb, 0.0, 1.0), clamp(o.a, 0.0, 1.0));
}
