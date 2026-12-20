#version 330
uniform sampler2D InputTex;
uniform vec4 Params;
out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(InputTex, 0));
    vec2 uv = gl_FragCoord.xy / size;
    vec2 p = uv * 2.0 - 1.0;
    float r = length(p);
    float s = Params.x;
    float t = Params.y;
    float pressure = smoothstep(0.20, 1.0, s);
    float edge = smoothstep(0.23, 1.12, r);
    vec2 motion = vec2(sin(43.0*t) + 0.55*sin(77.0*t), cos(51.0*t) + 0.45*cos(31.0*t));
    vec2 at = uv + motion * pressure * Params.z * 0.0012 * size.y / size;
    vec2 shift = p * edge * pressure * Params.w * 0.006;
    vec3 scene = texture(InputTex, at).rgb;
    float gray = dot(scene, vec3(0.2126, 0.7152, 0.0722));
    scene = mix(scene, vec3(gray), pressure * (0.16 + 0.55 * edge));
    if (Params.w > 0.0 && pressure > 0.0) {
        vec3 split = vec3(texture(InputTex, at - shift).r, scene.g, texture(InputTex, at + shift).b);
        scene = mix(scene, split, 0.83 * edge * pressure * Params.w);
    }
    float tunnel = smoothstep(0.82 - 0.56 * s, 1.38 - 0.31 * s, r);
    scene *= mix(vec3(1.0), vec3(0.73, 0.88, 1.0), edge * s);
    fragColor = vec4(mix(scene, vec3(0.006, 0.009, 0.015), tunnel * s * 0.96), 1.0);
}
