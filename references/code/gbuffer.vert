#version 330 core
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec2 aTexCoord;

out vec2 vTexCoord;
out vec3 vWorldPos;

layout(std140) uniform Matrices {
    mat4 projectionMatrix;
    mat4 modelViewMatrix;
};

void main() {
    vec4 worldPos = vec4(aPos, 1.0);
    gl_Position = projectionMatrix * modelViewMatrix * worldPos;
    vTexCoord = aTexCoord;
    vWorldPos = aPos;
}
