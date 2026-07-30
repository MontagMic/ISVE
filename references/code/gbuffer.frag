#version 330 core
in vec2 vTexCoord;
in vec3 vWorldPos;

layout(location = 0) out vec4 fragAlbedo;
layout(location = 1) out vec4 fragNormal;

uniform sampler2D textureAtlas;

void main() {
    vec4 texColor = texture(textureAtlas, vTexCoord);
    fragAlbedo = texColor;
    vec3 normal = normalize(cross(dFdx(vWorldPos), dFdy(vWorldPos)));
    fragNormal = vec4(normal * 0.5 + 0.5, 1.0);
}
