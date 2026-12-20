#version 150

uniform float VortexTime;
in vec2 plumeUv;
in vec4 plumeParams;
out vec4 fragColor;

void main() {
    vec2 p = (plumeUv - .5) * 2.0;
    float r = length(p);
    float angle = atan(p.y, p.x);
    vec2 disc = vec2(.96*p.x + .28*p.y, -.28*p.x + .96*p.y);
    float orbit = length(vec2(disc.x, disc.y * 2.85));
    float swirl = .55 + .26*sin(atan(disc.y*2.85,disc.x)*5.0 + 15.0*orbit - VortexTime*2.4)
                      + .19*sin(angle*11.0 + orbit*29.0 + VortexTime);
    float disk = exp(-pow((orbit-.59)/.18,2.0))*swirl*(.65+.35*smoothstep(-.8,.8,disc.x));
    float rim = exp(-abs(r-.33)*49.0);
    float lens = exp(-abs(r-.35)*13.0)*(.4+.6*sin(angle-VortexTime*.7)*sin(angle-VortexTime*.7));
    float shadow = 1.0-smoothstep(.305,.325,r);
    vec3 glow = vec3(.95,.112,.052)*lens*.4 + vec3(.98,.071,.051)*disk*1.7
              + vec3(1.0,.29,.25)*rim;
    float alpha = clamp(disk*.78 + lens*.32 + rim + shadow,0.0,1.0);
    if (alpha < .012) discard;
    fragColor = vec4(mix(glow/max(alpha,.08),vec3(.012,.004,.005),shadow),
                     alpha * plumeParams.a);
}
