#version 150
#moj_import <moveearth_addtional:flight_optics.glsl>

uniform float ExhaustTime;
in vec2 plumeUv;
in vec4 plumeParams;
in vec3 localRay;
flat in float jetLength;
out vec4 fragColor;

const vec3 Cool = vec3(0.19, 0.47, 0.78);
const vec3 Warm = vec3(0.69, 0.94, 1.0);
const float Tau = 6.283185307;

float hash(vec2 cell) {
    return fract(sin(dot(cell, vec2(127.1, 311.7))) * 43758.5453);
}

float turbulence(vec2 point) {
    vec2 cell = floor(point);
    vec2 f = smoothstep(vec2(0.0), vec2(1.0), fract(point));
    return mix(mix(hash(cell), hash(cell + vec2(1.0, 0.0)), f.x),
               mix(hash(cell + vec2(0.0, 1.0)), hash(cell + vec2(1.0, 1.0)), f.x), f.y);
}

// Intersect a unit-radius cylinder and its two end planes. The perpendicular
// distance avoids subtracting nearly equal squared distances at long range.
bool chord(vec3 eye, vec3 ray, out vec3 samplePoint, out float span) {
    float lo = 0.0, hi = 1e6;
    float side = length(ray.xy);
    if (side > 1e-6) {
        vec2 d = ray.xy / side;
        float offset = eye.y*d.x;
        if (abs(offset) >= 1.0) return false;
        float halfWidth = sqrt(1.0-offset*offset);
        float center = -eye.y*d.y;
        lo = max(lo, (center-halfWidth)/side);
        hi = min(hi, (center+halfWidth)/side);
    } else if (abs(eye.y) >= 1.0) return false;
    if (abs(ray.z) > 1e-6) {
        float a = -eye.z/ray.z, b = (jetLength-eye.z)/ray.z;
        lo = max(lo,min(a,b));
        hi = min(hi,max(a,b));
    } else if (eye.z < 0.0 || eye.z > jetLength) return false;
    if (hi <= lo) return false;
    span = hi-lo;
    // Clipping the ray at the nozzle can put the midpoint in the faint outer
    // halo even if it crosses the core. Bias toward the axis for oblique rays.
    float middle = lo + 0.5*span;
    float closest = -eye.y*ray.y / max(side*side,1e-8);
    float along = mix(middle, clamp(closest,lo+0.13*span,hi-0.13*span),
                      smoothstep(0.02,0.48,side*span));
    samplePoint = eye + ray*along;
    return true;
}

void main() {
    if (jetLength == 0.0 && plumeUv.x >= 63.5) {
        vec2 cell = floor(vec2((plumeUv.x-64.)*20.,plumeUv.y*14.-ExhaustTime*13.));
        float noise = hash(cell);
        float edge = abs(floor(plumeUv.y*16.)/16.-.54 + .15*(noise-.5));
        float rim = 1.-smoothstep(.02,.14,edge);
        float mist = (1.-smoothstep(.08,.46,edge))*(.18+.34*noise);
        fragColor = vec4(plumeParams.rgb*(rim+mist),plumeParams.a);
        return;
    }
    // Detached hulls: a pixelated stagnation glow and a wind-aligned plasma sheet.
    if (jetLength == 0.0 && plumeUv.x >= 55.5) {
        bool tail = plumeUv.x >= 59.5;
        vec2 uv = vec2(plumeUv.x - (tail ? 60. : 56.), plumeUv.y);
        vec2 p = flightPixels(uv * 2. - 1., 9.);
        float t = tail ? floor(uv.x * 24.) / 24. : 0.;
        float pulse = turbulence(vec2(t * 6. - ExhaustTime * 12., plumeParams.g * 29.));
        float r = tail ? abs(p.y) + t * (.5 + .55 * pulse) : length(p);
        float glow = 1. - smoothstep(.04, 1., r);
        float core = (1. - smoothstep(.15,.68,r)) * (1. - t) * plumeParams.r;
        vec3 tint = mix(vec3(1.,.095,.009), vec3(1.,.54,.06), smoothstep(.05,.5,core));
        tint += vec3(.48,.54,.93) * smoothstep(.52,.9,core);
        fragColor = vec4(tint, plumeParams.a * glow * (1.-t) * (tail ? .85 : .98));
        return;
    }
    // Additive boost ribbon. Keep a thin hot core inside a broad colored halo.
    if (jetLength == 0.0 && plumeUv.x >= 51.5) {
        float d = abs(plumeUv.y * 2.0 - 1.0);
        float core = 1.0 - smoothstep(.04, .23, d);
        float halo = (1.0-d)*(1.0-d);
        fragColor = vec4(plumeParams.rgb * (.84*halo + .42*core) + vec3(.52*core), plumeParams.a);
        return;
    }
    // Separate UV band for camera-facing nozzle sprites, outside the dust bands.
    if (jetLength == 0.0 && plumeUv.x >= 47.5) {
        vec2 p = vec2(plumeUv.x-48.,plumeUv.y)*2.-1.;
        fragColor = vec4(flightStar(p,plumeParams.rgb,plumeParams.a),1.);
        return;
    }
    // Dust uses an ordinary RGBA tint and UV bands above the jet's [0,1] range.
    if (jetLength == 0.0 && plumeUv.x > 1.5) {
        if (plumeUv.x > 39.0) {
            fragColor = vec4(plumeParams.rgb * 0.56, plumeParams.a);
            return;
        }
        float seed = floor(plumeUv.x * 0.5);
        vec2 uv = vec2(plumeUv.x - 2.0 * seed, plumeUv.y) * 2.0 - 1.0;
        uv=flightPixels(uv,8.);
        float mask = 1.0 - dot(uv,uv);
        if (mask <= 0.0) discard;
        vec2 p = uv * 2.3 + vec2(seed * 12.31, seed * 7.4);
        float n = turbulence(p) * 0.66 + turbulence(p*2.6) * 0.34;
        float density = smoothstep(0.0, 0.78, mask - 0.36 + (n-0.35)*0.94);
        float light = 0.95 - 0.31 * uv.y - 0.12 * uv.x + 0.27*(n-0.5);
        fragColor = vec4(plumeParams.rgb * light, density * plumeParams.a);
        return;
    }
    int tag = int(round(plumeParams.b * 255.0));
    if (tag == 202 || tag == 203) {
        float r = plumeUv.y;
        float angle = Tau * (plumeUv.x + plumeParams.g);
        vec2 dir = vec2(cos(angle),sin(angle));
        float noise = turbulence(dir * 5.0 + vec2(r*3.5-ExhaustTime*5.0,0.0));
        float rays = turbulence(dir*15.0 + vec2(r*1.6-ExhaustTime*2.0,0.0));
        float core = 1.0-smoothstep(0.18,0.93,r);
        float fringe = 1.0-smoothstep(0.46,2.6,r+(noise-0.5)*0.55);
        float glow = core + fringe*(0.24+0.46*noise+0.30*rays);
        if (tag==203) {
            fragColor = vec4(mix(vec3(0.62,0.69,0.78),Warm,core),
                             plumeParams.a*min(0.78,glow*0.68));
        } else {
            fragColor = vec4(mix(vec3(0.03,0.36,1.0),Warm,core),plumeParams.a*glow);
        }
        return;
    }
    float power = plumeParams.r;
    float time = ExhaustTime;
    float phase = plumeParams.g * Tau;
    int mode = int(round(plumeParams.b * 5.0));
    int exhaust = mode % 3;
    bool rocket = exhaust == 1;
    bool steam = exhaust == 2;
    // Length carries most of the power cue. Fade the core only near shutdown.
    float visible = plumeParams.a * (rocket ? 0.20 + 0.80 * sqrt(power)
        : (0.75 + 0.25 * sqrt(power)) * smoothstep(0.01,0.065,power));
    vec3 cool = rocket ? vec3(0.9, 0.25, 0.045) : steam ? vec3(0.69, 0.73, 0.76) : Cool;
    vec3 warm = rocket ? vec3(1.0, 0.92, 0.64) : steam ? vec3(0.94, 0.96, 0.98) : Warm;
    if (mode >= 3) {

        float radius = length(plumeUv * 2.0 - 1.0);
        float glow = 1.0 - smoothstep(0.0, 0.94, radius);
        float pulse = rocket ? 0.94 + 0.06 * sin(time * Tau * 4.0 + phase) : 1.0;
        fragColor = vec4(mix(cool, warm, glow), visible * pulse * glow * 0.59);
        return;
    }

    float t = plumeUv.y;
    float across = plumeUv.x * 2.0 - 1.0;
    if (!rocket) {
        vec3 point;
        float span;
        if (!chord(vec3(0.0,plumeUv), normalize(localRay), point, span)) discard;
        t = clamp(point.z / jetLength, 0.0, 1.0);
        // Suppress camera-oriented stripes when looking along the axis.
        across = mix(length(point.xy),point.x,smoothstep(0.0,0.35,length(normalize(localRay).xy)));
        t = (floor(t*48.)+.5)/49.;
        point.xy = flightPixels(point.xy,14.);
        across = round(across*14.)/14.;
        bool ground = tag==1 || tag==103;
        float widen = smoothstep(0.0,0.29,t);
        float contraction = smoothstep(0.29,0.92,t);
        float fan = ground ? smoothstep(0.80,1.0,t) : 0.0;
        float width = 0.57 + 0.135*widen - (ground || steam ? .18 : .54)*contraction + 0.37*fan;
        // Electric geometry spans the wider halo. Keep its core at the steam width.
        float radial = length(point.xy) / width;
        float r = steam ? radial : radial * (1.40 / 1.20);
        // Fast edge motion, stationary center. The free jet alone tapers to a point.
        float flow = turbulence(vec2(across*7.5+phase,t*8.0-time*8.0))-0.5;
        float streak = turbulence(vec2(across*23.0+phase,t*2.1-time*4.2))-0.5;
        float edge = r + (flow*0.19+streak*0.09)*(0.2+0.8*t);
        float fade = ground ? 1.0-smoothstep(0.83,1.0,t) : 1.0-smoothstep(0.55,1.0,t+flow*0.052);
        // One optical path per pixel, including rays through either open end.
        float depth = span / min(2.0, jetLength);
        float opacity = visible * fade;
        if (steam) {
            float mist = 1.0-smoothstep(0.32,1.05+0.42*t,edge);
            float shade = clamp(1.04-0.24*t-0.16*r+0.10*streak+0.12*flow*t,0.4,1.0);
            fragColor = vec4(warm*(round(shade*7.)/7.),1.0-exp(-3.8*depth*opacity*(round(mist*5.)/5.)*(1.0-smoothstep(0.86,1.0,length(point.xy)))));
        } else {
            float core = 1.0-smoothstep(0.12,0.79-0.16*t,r+0.055*streak);
            float shell = 1.0-smoothstep(0.55,1.04,edge);
            float haloEdge = radial + (edge-r);
            float halo = exp(-1.45*haloEdge*haloEdge)*(1.0-smoothstep(0.82,1.0,length(point.xy)));
            vec3 jet = vec3(.025,.48,.94)*round(shell*3.)/3. + vec3(.025,.22,.68)*halo
                     + vec3(.95,.96,1.)*(round(core*3.)/3.)*(1.0-0.22*t+0.07*streak);
            fragColor = vec4(jet * (1.85*(1.0-exp(-2.0*depth))),opacity);
        }
        return;
    }
    t=(floor(t*48.)+.5)/49.;
    across=round(across*14.)/14.;
    float expansion = smoothstep(0.0, 0.35, t);
    float taper = pow(1.0 - smoothstep(0.36, 1.0, t), 0.64);
    float profile = mix(0.32, 0.93, expansion) * taper + 0.012;

    // Advect broad pockets through the plume and vary the edge gently as it disperses.
    float flow = turbulence(vec2(across * 2.1 + phase, t * 7.0 - time * 2.8));
    float width = profile * (1.0 + (flow - 0.5) * 0.09 * expansion);
    float radial = abs(across) / width;
    float diffuse = 1.0 - smoothstep(0.03, 1.0, radial);
    float heat = (1.0 - smoothstep(0.08, 0.81, radial)) * (1.0 - smoothstep(0.08, 0.78, t));
    float falloff = smoothstep(0.0, 0.032, t) * (1.0 - smoothstep(0.48, 0.94, t));
    vec3 tint = mix(cool, warm, round(heat*4.)/4.);
    float alpha = visible * falloff * (round(diffuse*5.)/5.) * (0.52 + 0.38 * heat) * (0.86 + 0.26 * flow);
    fragColor = vec4(tint, alpha * (steam ? 0.64 : 1.0));
}
