#version 300 es
// Ships, rocks, terrain and stations: lit by the sun, with fog.
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNor;
layout(location = 2) in vec4 aCol;
uniform mat4 uVP;
uniform mat4 uM;
out vec3 vN;
out vec3 vW;
out vec4 vC;
out vec3 vO;
out vec3 vM;

void main() {
    vec4 w = uM * vec4(aPos, 1.0);
    vW = w.xyz;
    vO = aPos;
    vM = aNor;
    vN = mat3(uM) * aNor;
    vC = aCol;
    gl_Position = uVP * w;
}
