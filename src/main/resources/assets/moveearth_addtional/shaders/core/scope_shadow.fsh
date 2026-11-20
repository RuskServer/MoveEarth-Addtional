#version 150

// Riflescope shadow and lens-edge colour fringe, drawn only over the eyepiece: stencilled by the caller, or,
// where no stencil survives (a shader pack), cut to the lens circle here with CircleMask.
// Positions are framebuffer pixels, origin bottom left, like gl_FragCoord.

uniform sampler2D Scene;
uniform vec2 ScreenSize;
uniform vec2 LensCenter;
uniform float LensRadius;
uniform vec2 ClearCenter;
uniform float ClearRadius;
uniform float Softness;
uniform float Darkness;
uniform float Aberration;
uniform float CircleMask;

out vec4 fragColor;

void main() {
    vec2 pixel = gl_FragCoord.xy;
    if (CircleMask > 0.5 && distance(pixel, LensCenter) > LensRadius) discard;
    vec2 uv = pixel / ScreenSize;

    // Colour fringe: red and blue drift apart towards the rim, untouched in the middle.
    vec2 fromCentre = (pixel - LensCenter) / max(LensRadius, 1.0);
    float rim = smoothstep(0.55, 1.0, length(fromCentre));
    vec2 shift = fromCentre * rim * rim * Aberration * LensRadius * 0.012 / ScreenSize;
    vec3 colour = vec3(
        texture(Scene, uv + shift).r,
        texture(Scene, uv).g,
        texture(Scene, uv - shift).b);

    // Shadow: everything outside the clear disc goes dark, with a soft edge.
    float d = distance(pixel, ClearCenter);
    float shadow = smoothstep(ClearRadius - Softness, ClearRadius + Softness * 0.5, d) * Darkness;

    fragColor = vec4(colour * (1.0 - shadow), 1.0);
}
