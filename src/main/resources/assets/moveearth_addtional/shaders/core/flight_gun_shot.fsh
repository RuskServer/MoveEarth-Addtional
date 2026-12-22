#version 150
#moj_import <moveearth_addtional:flight_optics.glsl>

in vec2 shape;
flat in vec4 params;
out vec4 fragColor;

float hash(vec2 cell) {
    return fract(sin(dot(cell, vec2(127.1, 311.7))) * 43758.5453);
}

float noise(vec2 point) {
    vec2 cell = floor(point);
    vec2 fraction = fract(point);
    vec2 blend = fraction * fraction * (3.0 - 2.0 * fraction);
    return mix(mix(hash(cell), hash(cell + vec2(1, 0)), blend.x),
               mix(hash(cell + vec2(0, 1)), hash(cell + vec2(1, 1)), blend.x), blend.y);
}

vec4 smoke(vec2 point, float age, float phase) {
    if (dot(point, point) > 1.0) discard;
    float curl = phase + age * 2.7 * (1.0 - dot(point, point));
    vec2 spun = mat2(cos(curl), -sin(curl), sin(curl), cos(curl)) * point;
    vec2 samplePoint = spun * 3.7 + phase * 4.0 + vec2(age * 1.6, -age * 2.0);
    float folds = noise(samplePoint) * 0.72 + noise(samplePoint * 2.6) * 0.28;
    float edge = length(point) + (folds - 0.5) * 0.56;
    float density = floor(5.0*(1.0-smoothstep(.42,.96,edge))+.5)/5.;
    float light = clamp(0.28 + 0.28 * point.y + 0.36 * folds, 0.0, 1.0);
    vec3 soot = mix(vec3(0.047, 0.052, 0.061), vec3(0.29, 0.30, 0.32), light);
    float flash = exp(-age * 7.4) * sqrt(density) * (.67 + .55 * folds);
    vec3 color = soot + vec3(1.25, .14 + .16*flash, .016) * flash;
    float opacity = density * (0.74 - 0.23 * age) * (1.0 - smoothstep(0.28, 1.0, age));
    if (opacity < 0.006) discard;
    return vec4(color, opacity);
}

vec4 impactFlash(vec2 point, float age, float phase) {
    float angle = atan(point.y, point.x + 0.0001);
    float radius = length(point);
    float rough = noise(point * 6.0 + phase);
    float lobe = 0.66 + 0.19 * sin(angle * 5.0 + phase) + 0.13 * sin(angle * 9.0 - phase);
    float core = 1.0 - smoothstep(0.08, 0.33 + rough * 0.16, radius);
    float halo = (1.0 - smoothstep(0.18, lobe, radius + 0.16 * (rough - 0.5))) * 0.85;
    halo += exp(-6.0 * radius * radius) * (1.0 - smoothstep(0.58, 1.0, radius)) * 0.46;
    float energy = min(1.0, core + halo) * pow(1.0 - age, 2.1);
    if (energy < 0.006) discard;
    return vec4(mix(vec3(1.0, 0.31, 0.06), vec3(1.0, 0.98, 0.86), max(core, energy)), energy);
}

vec4 impactDust(vec2 point, float age, float phase, bool dark) {
    float radius = length(point);
    if (radius > 1.0) discard;
    vec2 samplePoint = point * 4.5 + vec2(phase, -phase) + vec2(.65 * age, -1.8 * age);
    float folds = 0.67 * noise(samplePoint) + 0.33 * noise(samplePoint * 2.6);
    float edge = radius + 0.52 * (folds - 0.5);
    float density = 1.0 - smoothstep(0.20, 0.96, edge);
    float light = clamp(0.32 + 0.43 * folds - 0.20 * point.y, 0.0, 1.0);
    vec3 grit = dark ? mix(vec3(0.13, 0.12, 0.11), vec3(0.35, 0.32, 0.27), light)
                     : mix(vec3(0.34, 0.30, 0.24), vec3(0.73, 0.66, 0.54), light);
    grit += vec3(.92, .19, .035) * exp(-age * 9.0) * density;
    float alpha = density * (dark ? 0.76 : 0.63) * (1.0 - smoothstep(0.18, 1.0, age));
    if (alpha < 0.006) discard;
    return vec4(grit, alpha);
}

vec4 impactMark(vec2 point, float fade, float phase, float light) {
    float angle = atan(point.y, point.x + 0.0001);
    float irregularity = 0.025 * sin(angle * 7.0 + phase) + 0.018 * sin(angle * 13.0 - phase);
    float radius = length(point) / (1.0 + irregularity);
    if (radius > 1.0) discard;
    float grain = noise(floor(point * 27.0) + phase);
    float cavity = 1.0 - smoothstep(0.53, 0.65, radius);
    float rim = (1.0 - smoothstep(0.018, 0.115, abs(radius - 0.65))) * (0.60 + 0.40 * grain);
    float soot = (1.0 - smoothstep(0.60, 0.98, radius)) * 0.40;
    float facingLight = 0.5 + 0.5 * cos(angle - 0.68);
    vec3 hollow = mix(vec3(0.055, 0.048, 0.040), vec3(0.26, 0.23, 0.18),
                      smoothstep(0.12, 0.64, radius) * (0.42 + 0.38 * facingLight));
    vec3 chipped = mix(vec3(0.34, 0.30, 0.25), vec3(0.69, 0.63, 0.52), 0.25 + 0.45 * grain + 0.22 * (1.0 - facingLight));
    vec3 color = mix(vec3(0.09, 0.081, 0.070), hollow, cavity);
    color = mix(color, chipped, rim);
    float opacity = max(0.87 * cavity, max(soot, 0.85 * rim)) * (1.0 - fade);
    if (opacity < 0.006) discard;
    return vec4(color * light, opacity);
}

void main() {
    float age = params.x;
    float kind = params.y;
    float phase = params.z * 6.28318;
    vec2 point = shape * 2.0 - 1.0;
    if (kind > 9.5) {
        float ring = 1.0 - smoothstep(0.012, 0.085, abs(length(flightPixels(point, 36.)) - 0.85));
        fragColor = vec4(vec3(1., .68, .36) * ring * .47 * (1.-age)*(1.-age), 1.);
        return;
    }
    if (kind > 8.5) {
        fragColor = vec4(flightStar(point,vec3(1.,.38,.075),1.-age*age),1.);
        return;
    }
    if (kind != 6.0 && kind != 2.0)
        point = flightPixels(point,kind==3.0 || kind==5.0 || kind==8.0 ? 10. : 20.);
    if (kind > 7.5) {
        fragColor = impactDust(point, age, phase, true);
        return;
    }
    if (kind > 6.5) {
        fragColor = impactFlash(point, age, phase);
        return;
    }
    if (kind > 5.5) {
        fragColor = impactMark(point, age, phase, params.w);
        return;
    }
    if (kind > 4.5) {
        fragColor = impactDust(point, age, phase, false);
        return;
    }
    if (kind > 3.5) {
        // Hot gases flare out once and disappear as the smoke takes over.
        float radius = length(point);
        float angle = atan(point.y, point.x + 0.0001);
        float edge = radius + (noise(point * 4.3 + phase) - 0.5) * 0.29;
        float tongues = 0.55 + 0.45 * pow(abs(sin(angle * 4.0 + phase)), 3.0);
        float heat = (1.0 - smoothstep(0.17, 0.94, edge)) * tongues * pow(1.0 - age, 2.45);
        if (heat < 0.008) discard;
        fragColor = vec4(mix(vec3(1.0, 0.19, 0.025), vec3(1.0, 0.82, 0.42), heat), heat * 0.82);
        return;
    }
    if (kind > 2.5) {
        fragColor = smoke(point, age, phase);
        return;
    }
    float core;
    float glow;
    if (kind < 0.5) {
        // Bright central flash, surrounded by short uneven lobes.
        float radius = length(point);
        float angle = atan(point.y, point.x + 0.0001);
        float lobe = 0.55 + 0.32 * pow(abs(cos(angle * 3.0 + phase)), 12.0)
                     + 0.13 * pow(abs(sin(angle * 5.0 - phase)), 8.0);
        core = exp(-radius * radius * 67.0);
        glow = pow(1.0 - smoothstep(0.07, lobe, radius), 1.8) * 0.64;
        // Analytic bloom on the flash quad, without a framebuffer copy or blur pass.
        glow += exp(-radius * radius * 7.0) * (1.0 - smoothstep(0.62, 1.0, radius)) * 0.60;
    } else if (kind < 1.5) {
        // The forward jet widens just past the muzzle and tapers at its tip.
        float x = (point.x+1.)*.5;
        float envelope = smoothstep(0.0, 0.24, x) * (1.0 - smoothstep(0.26, 1.0, x));
        float width = (0.13 + 0.7 * envelope) * (1.0 - 0.26 * age);
        float y = abs(point.y) / width;
        core = exp(-y * y * 18.0) * pow(envelope, 0.66);
        glow = exp(-y * y * 4.0) * envelope * 0.8;
    } else {
        // A white-hot head, a defined center line and a soft amber wake.
        float x = shape.x;
        float envelope = pow(smoothstep(0.0, 0.92, x), 0.6) * (1.0 - smoothstep(0.94, 1.0, x));
        float y = abs(point.y) / mix(0.45, 1.0, x);
        core = exp(-y * y * 55.0) * envelope;
        glow = exp(-y * y * 6.0) * envelope * 0.60;
    }
    vec3 color = mix(vec3(1.0, 0.37, 0.07), vec3(1.0, 0.97, 0.84), smoothstep(0.03, 0.7, core));
    float alpha = min(1.0, core + glow) * pow(1.0 - age, kind < 1.5 ? 3.4 : 1.1);
    if (alpha < 0.006) discard;
    fragColor = vec4(color, alpha);
}
