#version 300 es
// Paints a planet once, into a texture. See Planets.
layout(location = 0) in vec3 aPos;
out vec2 vP;

void main() {
    vP = aPos.xy;
    gl_Position = vec4(aPos.xy, 0.0, 1.0);
}
