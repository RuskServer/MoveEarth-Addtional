#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform sampler2D Sampler2;
uniform sampler3D Sampler1;

uniform float UseLightVolume;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
in vec2 texCoord0;
in vec2 baseLightUv;
in vec3 lightVolumeCoord;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.1) {
        discard;
    }

    vec2 lightUv = baseLightUv;
    if (UseLightVolume > 0.5
            && all(greaterThanEqual(lightVolumeCoord, vec3(0.0)))
            && all(lessThanEqual(lightVolumeCoord, vec3(1.0)))) {
        vec2 volLight = texture(Sampler1, lightVolumeCoord).rg;
        vec2 volUv = clamp(volLight * (15.0 / 16.0) + vec2(0.5 / 16.0), vec2(0.5 / 16.0), vec2(15.5 / 16.0));
        lightUv = max(lightUv, volUv);
    }

    vec4 lightColor = texture(Sampler2, lightUv);
    color *= vertexColor * lightColor * ColorModulator;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
