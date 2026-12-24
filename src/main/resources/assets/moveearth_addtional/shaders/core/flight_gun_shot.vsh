#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;

uniform mat4 ShotView;
uniform mat4 ShotProjection;

out vec2 shape;
flat out vec4 params;

void main() {
    gl_Position = ShotProjection * ShotView * vec4(Position, 1.0);
    // Compress only the far end of the vanilla depth range, preserving near depth tests.
    float farZ = ShotProjection[3][2] / (ShotProjection[2][2] + 1.0);
    if (farZ > 0. && gl_Position.w > farZ * .5) {
        float z = gl_Position.w;
        float packedZ = farZ * (1. - .25 * farZ / z);
        gl_Position.z = z * (-ShotProjection[2][2] + ShotProjection[3][2] / packedZ);
    }
    shape = UV0;
    params = vec4(Color.r, round(Color.g * 255.0), Color.b, Color.a);
}
