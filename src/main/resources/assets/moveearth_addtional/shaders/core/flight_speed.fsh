#version 330
uniform sampler2D InputTex;
// Edge separation in 1080p pixels, burn envelope, seconds, reserved
uniform vec4 Params;
out vec4 fragColor;

void main() {
    vec2 size = vec2(textureSize(InputTex, 0));
    vec2 uv = gl_FragCoord.xy / size;
    vec2 p = uv * 2.0 - 1.0;
    float edge = smoothstep(0.38, 1.06, length(p));
    vec3 scene = texture(InputTex, uv).rgb;
    if (edge > 0.0) {
        vec2 ray = normalize(p * size);
        vec2 shift = ray * edge * Params.x * (size.y / 1080.0) / size;
        vec2 margin = 0.5 / size;
        vec3 a = texture(InputTex, clamp(uv-shift, margin, 1.0-margin)).rgb;
        vec3 b = texture(InputTex, clamp(uv+shift, margin, 1.0-margin)).rgb;
        scene = mix(vec3(a.r,scene.g,b.b), (a+b+scene)/3.0, edge*.28);
        scene += (scene-.5)*(.12*Params.y*edge);

        // Quantize the streaks only, leaving the world and the reticle sharp.
        if (Params.x > .65 && edge > .1) {
            vec2 q = (floor(gl_FragCoord.xy/2.0)*2.0+1.0-size*.5)/size.y;
            float lane = atan(q.y,q.x)*64.0;
            float seed = fract(sin(floor(lane)*13.13)*4375.7);
            float phase = fract(Params.z*(1.2+seed*1.8)+seed*37.0);
            float streak = step(.80,seed)*step(.82,fract(lane))
                         * step(abs(length(q)-(.18+phase*.92)),.012+.05*seed);
            scene += vec3(streak*edge*smoothstep(.65,3.5,Params.x)*.34);
        }
    }
    fragColor = vec4(scene,1.0);
}
