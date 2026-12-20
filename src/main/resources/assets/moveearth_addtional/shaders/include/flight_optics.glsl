// Unit billboard. The rays retreat first; the five pixel rings persist a little longer.
// RGB is the additive contribution. The caller applies range and visibility.
vec3 flightStar(vec2 uv, vec3 tint, float energy) {
    vec2 p = abs(round(uv * 32.0) / 32.0);
    float x = max(p.x,p.y), y = min(p.x,p.y);
    float radius = length(p);
    float reach = .28 + .69 * smoothstep(.065,.95,energy);
    float shape = x + 2.7*y + 23.0*x*y;
    float diagonal = x*2.74 + (x-y)*(6.0+12.0*x);
    float edge = 1.0-smoothstep(reach-.11,reach+.05,min(shape,diagonal));
    float core = 1.0-smoothstep(.07,.63*reach+.08,shape);
    float rings = 0.0;
    for(int j=0;j<5;j++) rings += step(radius,.182+.138*float(j))*(.136-.014*float(j));
    vec3 bloom = tint*(rings+.28*exp(-radius*5.0))*smoothstep(0.0,.61,energy);
    vec3 star = mix(tint*1.45,vec3(2.0),core)*edge*(1.0-smoothstep(.09,reach,x))*smoothstep(.09,.73,energy);
    return bloom + star;
}
vec2 flightPixels(vec2 p, float density) {
    return (floor(p*density)+.5)/density;
}
