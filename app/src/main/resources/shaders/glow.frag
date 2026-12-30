#version 300 es
// Soft round light added to the picture: shots, engines, explosions and shields.
precision mediump float;
in vec2 vUv;
in vec4 vC;
out vec4 oC;

void main() {
    float d = length(vUv);
    float a = max(1.0 - d, 0.0);
    a = a * a;
    if (vC.a < 0.0) {
        a = smoothstep(0.82, 0.92, d) * smoothstep(1.0, 0.94, d);
        oC = vec4(vC.rgb * a * -vC.a, 1.0);
        return;
    }
    oC = vec4(vC.rgb * vC.a * (a + a * a * a * 2.0), 1.0);
}
