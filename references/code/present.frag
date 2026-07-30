#version 330 core
in vec2 vTexCoord;

out vec4 fragColor;

uniform sampler2D resultTex;

void main() {
    fragColor = texture(resultTex, vTexCoord);
}
