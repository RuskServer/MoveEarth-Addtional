#version 150

#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec3 RegionOffset;
uniform int FogShape;

out float vertexDistance;
out vec4 vertexColor;
out float localY;
out vec2 localXZ;
out vec2 cameraXZ;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    // Compress only the far end of the vanilla depth range, preserving near depth tests.
    float farZ = ProjMat[3][2] / (ProjMat[2][2] + 1.0);
    if (farZ > 0. && gl_Position.w > farZ * .5) {
        float z = gl_Position.w;
        float packedZ = farZ * (1. - .25 * farZ / z);
        gl_Position.z = z * (-ProjMat[2][2] + ProjMat[3][2] / packedZ);
    }
    // Camera-relative position, same convention as vanilla chunk rendering (Position + ChunkOffset).
    vertexDistance = fog_distance(Position + RegionOffset, FogShape);
    localY = Position.y;
    localXZ = Position.xz;
    cameraXZ = Position.xz + RegionOffset.xz;
    vertexColor = Color;
}
