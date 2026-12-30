#version 300 es
// Plain colors, for the sky, the stars and everything in the menus.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNor;
layout(location = 2) in vec4 aCol;
uniform mat4 uVP;
out vec4 vC;

void main() {
    vC = aCol;
    gl_Position = uVP * vec4(aPos, 1.0);
    gl_PointSize = max(1.0, aNor.x);
}
