#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV2;
out vec3 localRay;
flat out float jetLength;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;

out vec2 plumeUv;
out vec4 plumeParams;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    plumeUv = UV0;
    plumeParams = Color;
    jetLength = float(UV2.y) / 2048.0;
    localRay = vec3(0.0);
    if (UV2.x > 0) {
        int corner = UV2.x - 1;
        vec3 local = vec3((corner & 1) == 0 ? -1.0 : 1.0,
                          (corner & 2) == 0 ? -1.0 : 1.0,
                          (corner & 4) == 0 ? 0.0 : jetLength);
        localRay = local - vec3(0.0,UV0);
        // Inside the volume the exit can be behind the ground or the nozzle.
        if ((corner & 8) != 0) gl_Position.z = -0.999 * gl_Position.w;
    }
}
