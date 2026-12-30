#version 300 es
// Shows a planet painted earlier.
// A little noise hides the steps between the 256 shades on the night side.
precision highp float;
in vec2 vUv;
out vec4 oC;
uniform sampler2D uPic;
uniform float uFade;

void main() {
    vec4 c = texture(uPic, vUv);
    float n = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(.06711056, .00583715)))) - .5;
    oC = vec4(c.rgb * uFade + n / 255.0 * c.a, c.a * uFade);
}
