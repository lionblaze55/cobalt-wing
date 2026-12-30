#version 300 es
// Ships, rocks, terrain and stations: lit by the sun, with fog.
// World coordinates overflow mediump on many phone GPUs.
precision highp float;
in vec3 vN;
in vec3 vW;
in vec4 vC;
in vec3 vO;
in vec3 vM;
out vec4 oC;
uniform float uHull;
uniform float uGrain;
uniform vec3 uSun;
uniform vec3 uSunCol;
uniform vec3 uAmb;
uniform vec3 uCam;
uniform vec3 uFogCol;
uniform float uFog;
uniform vec3 uTint;
uniform vec3 uFlash;
uniform vec3 uRim;

// The dreadnought's hull, close up: two sizes of armor panels with seams, and decks of lit windows on its sides.
// Everything fades to its average before it gets smaller than a pixel, so it never shimmers.
float hash(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * .1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec2 panels(vec2 p, vec2 s, float w, float px) {
    float row = floor(p.y / s.y);
    p.x += hash(vec2(row, s.x)) * s.x;
    vec2 f = fract(p / s) * s, e = min(f, s - f);
    float d = min(e.x, e.y);
    float keep = 1.0 - smoothstep(.12, .5, px / s.y);
    return vec2((hash(floor(p / s) + s) * 2.0 - 1.0) * keep,
                (1.0 - smoothstep(w, w + px, d)) * min(1.0, w * 2.0 / px) * keep);
}

void hullDetail(inout vec3 base, inout vec3 light) {
    vec3 a = abs(vM);
    vec2 p = (a.y > .6 ? vO.xz : a.x > a.z ? vO.zy : vO.xy) * uGrain;
    vec2 g = fwidth(p);
    float px = max(max(g.x, g.y), .0001);
    vec2 big = panels(p, vec2(19.0, 7.5), .05, px),
         small = panels(p + 3.7, vec2(4.4, 1.9), .022, px);
    base *= 1.0 + big.x * .13 + small.x * .09;
    base *= 1.0 - .55 * big.y - .38 * small.y;
    if (a.y < .5 && vC.r > .09 && vC.r < vC.g * 1.6) {
        vec2 cell = vec2(.62, 1.45), block = floor(p / vec2(9.3, 4.35));
        float on = step(.66, hash(block + 5.0));
        if (on > 0.0) {
            vec2 id = floor(p / cell), f = abs(fract(p / cell) - .5) * cell;
            float lit = step(.5, hash(id + 9.0));
            vec2 e = 1.0 - smoothstep(vec2(.13, .17) - px * .5, vec2(.13, .17) + px * .5, f);
            float fine = e.x * e.y * lit, far = .075, k = mix(fine, far, smoothstep(.25, .8, px));
            float warm = hash(id + 2.0);
            light += mix(vec3(1.35, .62, .2), vec3(1.1, .95, .75), step(.8, warm)) * k *
                     (.7 + .6 * warm);
            base *= 1.0 - .5 * e.x * e.y * (1.0 - smoothstep(.25, .8, px));
        }
    }
}

void main() {
    vec3 n = normalize(vN);
    vec3 v = normalize(uCam - vW);
    float d = max(dot(n, uSun), 0.0);
    vec3 h = normalize(uSun + v);
    float s = pow(max(dot(n, h), 0.0), 36.0) * 0.8;
    float rim = pow(1.0 - max(dot(n, v), 0.0), 3.0) * 0.35;
    vec3 base = vC.rgb, light = vec3(0.0);
    if (uHull > 0.0 && vC.a < .01) {
        hullDetail(base, light);
    }
    base *= uTint;
    light *= uTint * uHull;
    vec3 c = light + base * (uAmb + uSunCol * d) + base * uAmb * max(dot(n, -uSun), 0.0) * 0.9 +
             uSunCol * s * (0.3 + d) + uAmb * rim + uRim * pow(1.0 - max(dot(n, v), 0.0), 2.2) +
             base * vC.a * 1.6 + uFlash;
    c = vec3(1.0) - exp(-c * 1.25);
    float dist = length(uCam - vW);
    float f = exp(-uFog * dist);
    c = mix(uFogCol, c, f);
    oC = vec4(c, 1.0);
}
