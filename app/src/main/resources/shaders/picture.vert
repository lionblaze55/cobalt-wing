#version 300 es
// Shows a planet painted earlier.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec2 aUv;
uniform mat4 uVP;
out vec2 vUv;

void main() {
    vUv = aUv;
    gl_Position = uVP * vec4(aPos, 1.0);
}
