#version 150
#moj_import <moveearth_addtional:flight_optics.glsl>

in vec2 sparkPosition;
flat in vec4 sparkParams;
out vec4 fragColor;

void main() {
    float span = sparkParams.x;
    float width = sparkParams.y;
    float opacity = sparkParams.z;
    if (opacity <= .005) discard;
    if (sparkParams.w > .5) {
        fragColor = vec4(flightStar(sparkPosition, vec3(1.,.38,.075), opacity),1.);
        return;
    }

    float nearest = clamp(sparkPosition.x, 0.0, span);
    float direction = nearest / max(span, .001);
    float distance = length(sparkPosition - vec2(nearest, 0.0)) / width;
    float taper = .23 + floor(direction*4.)*.19;
    float core = (1.0 - smoothstep(taper * .72, taper * 1.13, distance)) * mix(.33, 1.0, direction);
    float halo = exp(-distance * distance * .21) * mix(.23, .57, direction);
    vec2 fromHead = (sparkPosition - vec2(span, 0.0)) / width;
    float head = exp(-dot(fromHead, fromHead) * .86);
    float alpha = opacity * max(core, max(halo, head));
    if (alpha < .012) discard;
    vec3 trail = mix(vec3(1.0, .19, .02), vec3(1.0, .56, .12), direction);
    vec3 color = mix(trail, vec3(1.0, .95, .78), max(head, core * direction));
    fragColor = vec4(color, alpha);
}
