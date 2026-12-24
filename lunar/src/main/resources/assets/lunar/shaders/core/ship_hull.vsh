#version 150

#moj_import <light.glsl>
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform mat4 VolumeMat;
uniform int FogShape;
uniform vec2 HullLight;

uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;

out float vertexDistance;
out vec4 vertexColor;
out vec2 texCoord0;
out vec2 baseLightUv;
out vec3 lightVolumeCoord;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // Compress only the far end of the vanilla depth range, preserving near depth tests.
    float farZ = ProjMat[3][2] / (ProjMat[2][2] + 1.0);
    if (farZ > 0. && gl_Position.w > farZ * .5) {
        float z = gl_Position.w;
        float packedZ = farZ * (1. - .25 * farZ / z);
        gl_Position.z = z * (-ProjMat[2][2] + ProjMat[3][2] / packedZ);
    }

    vertexDistance = fog_distance(Position, FogShape);
    vertexColor = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, Color);
    texCoord0 = UV0;
    baseLightUv = clamp(max(vec2(UV2), HullLight) / 256.0, vec2(0.5 / 16.0), vec2(15.5 / 16.0));
    lightVolumeCoord = (VolumeMat * vec4(Position, 1.0)).xyz;
}
