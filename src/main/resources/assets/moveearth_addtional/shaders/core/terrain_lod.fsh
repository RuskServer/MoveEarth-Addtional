#version 150

#moj_import <fog.glsl>

uniform vec4 ColorModulator;
uniform vec2 LodRange;

uniform vec4 FogColor;

in float vertexDistance;
in vec4 vertexColor;
uniform float FluidTime;
in float localY;
in vec2 localXZ;
in vec2 cameraXZ;
uniform int LoadedLow;
uniform int LoadedHigh;
uniform vec3 SkyTint;

bool loaded(vec2 pos) {
    ivec2 c = clamp(ivec2(floor(pos / 16.)), ivec2(0), ivec2(7));
    int i = c.x + 8*c.y;
    return (((i < 32 ? LoadedLow : LoadedHigh) >> (i & 31)) & 1) != 0;
}

out vec4 fragColor;

void main() {
    float range = length(cameraXZ);
    if(range < LodRange.x || range >= LodRange.y) discard;
    // Walls exactly on a chunk boundary must yield to either loaded neighbor.
    if((LoadedLow | LoadedHigh) != 0 && (loaded(localXZ-.01) || loaded(localXZ+.01))) discard;
    int kind = int(round((1. - vertexColor.a)*255.));
    vec3 rgb = vertexColor.rgb * SkyTint;
    if(kind != 0) {
        bool lava = kind == 2 || kind == 4;
        bool falling = kind >= 3;
        // Periodic at the 128-block region boundary and the 24000-tick clock wrap.
        float phase = falling ? localY*.125 + FluidTime*(lava ? .25 : .75)
                              : dot(localXZ,vec2(9.,5.)/128.) + FluidTime*.1;
        float wave = sin(6.2831853*phase) * cos(6.2831853*(phase*.5 + localXZ.x/16.));
        if(lava) {
            rgb = vertexColor.rgb * vec3(1.,1.+.22*wave,1.+.35*wave);
        } else {
            rgb *= 1.+.065*wave;
            rgb += SkyTint * vec3(.12,.16,.19) * smoothstep(.68,1.,wave);
        }
    }
    fragColor = linear_fog(vec4(rgb, 1.) * ColorModulator, vertexDistance, LodRange.y*.65, LodRange.y, FogColor);
}
