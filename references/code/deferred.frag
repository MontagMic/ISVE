#version 330 core
in vec2 vTexCoord;

out vec4 fragColor;

uniform sampler2D albedoMap;
uniform sampler2D normalMap;
uniform vec3 lightDirection;

void main() {
    vec4 albedo = texture(albedoMap, vTexCoord);

    vec3 normal = normalize(texture(normalMap, vTexCoord).xyz * 2.0 - 1.0);
    vec3 lightDir = normalize(lightDirection);

    float diff = max(dot(normal, lightDir), 0.0);
    float ambient = 0.3;
    float intensity = ambient + (1.0 - ambient) * diff;

    fragColor = vec4(albedo.rgb * intensity, 1.0);
}
