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
    shape = UV0;
    params = vec4(Color.r, round(Color.g * 255.0), Color.b, Color.a);
}
