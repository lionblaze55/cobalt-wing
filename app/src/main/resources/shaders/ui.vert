#version 300 es
// Menus and the flight display. It shares flat.frag.
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec4 aCol;
uniform vec2 uScale;
out vec4 vC;

void main() {
    vC = aCol;
    gl_Position = vec4(aPos.x * uScale.x - 1.0, 1.0 - aPos.y * uScale.y, 0.0, 1.0);
}
