#version 300 es
// Soft round light added to the picture: shots, engines, explosions and shields.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec2 aUv;
layout(location = 2) in vec4 aCol;
uniform mat4 uVP;
out vec2 vUv;
out vec4 vC;

void main() {
    vUv = aUv;
    vC = aCol;
    gl_Position = uVP * vec4(aPos, 1.0);
}
