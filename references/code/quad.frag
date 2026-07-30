#version 330 core
in vec2 vTexCoord;
in vec4 vColor;

out vec4 fragColor;

uniform sampler2D tex;
uniform bool useTexture;

void main() {
    if (useTexture) {
        fragColor = vColor * texture(tex, vTexCoord);
    } else {
        fragColor = vColor;
    }
}
