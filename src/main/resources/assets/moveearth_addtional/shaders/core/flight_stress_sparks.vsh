#version 150

in vec3 Position;
in vec2 UV0;
in vec4 Color;
in ivec2 UV2;

uniform mat4 SparkView;
uniform mat4 SparkProjection;

out vec2 sparkPosition;
flat out vec4 sparkParams;

float hash(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453123);
}

vec3 trajectory(vec3 velocity, float age) {
    return velocity * (1.0 - exp(-1.65 * age)) / 1.65 - vec3(0.0, 6.2 * age * age, 0.0);
}

void main() {
    float elapsed = float(UV2.x) * .001;
    int ray = UV2.y & 63;
    float strength = float((UV2.y >> 6) & 3);
    float seed = float(UV2.y >> 8);
    vec3 normal = normalize(Color.rgb * 2.0 - 1.0);
    vec3 origin = Position + normal * .035;
    if (ray == 63) {
        sparkPosition = UV0 * 2.0 - 1.0;
        sparkParams = vec4(0.0, .25, Color.a * (1.0-smoothstep(.01,.16,elapsed)), 1.0);
        vec4 center = SparkView * vec4(origin, 1.0);
        center.xy += sparkPosition * vec2(1.05);
        gl_Position = SparkProjection * center;
        return;
    }

    float id = seed * 43.0 + float(ray) * 6.97;
    float age = elapsed - hash(id + 7.0) * mix(.092, .06, strength * .5);
    float lifetime = mix(.23 + .024 * strength, .36 + .155 * strength, hash(id + 1.0));
    if (age <= 0.0 || age >= lifetime) {
        sparkPosition = vec2(0.0);
        sparkParams = vec4(0.0);
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        return;
    }

    vec3 tangent = normalize(cross(normal, abs(normal.y) > .88 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0)));
    vec3 bitangent = cross(normal, tangent);
    float angle = hash(id + 2.0) * 6.2831853;
    vec3 lateral = cos(angle) * tangent + sin(angle) * bitangent;
    vec3 direction = normalize(lateral + normal * mix(.2, 1.55, hash(id + 8.0)));
    if (strength > 1.5) {
        direction = normalize(lateral + normal * mix(.12, 1.24, hash(id + 8.0)));
    }
    float speed = mix(2.1 + 1.4 * strength, 5.8 + 4.7 * strength, hash(id + 3.0));
    vec3 velocity = direction * speed;
    origin += lateral * mix(.02, .12, hash(id + 19.0));

    float tailAge = max(0.0, age - mix(.023, .067 + .014 * strength, hash(id + 4.0)));
    vec3 head = (SparkView * vec4(origin + trajectory(velocity, age), 1.0)).xyz;
    vec3 tail = (SparkView * vec4(origin + trajectory(velocity, tailAge), 1.0)).xyz;
    vec2 segment = head.xy - tail.xy;
    float span = length(segment);
    vec2 axis = span > .001 ? segment / span : vec2(1.0, 0.0);
    vec2 side = vec2(-axis.y, axis.x);
    float width = mix(.016, .028, hash(id + 12.0)) * (1.0 + strength * .25);
    float padding = width * 3.6;
    float along = mix(-padding, span + padding, UV0.x);
    float across = mix(-padding, padding, UV0.y);
    vec2 point = tail.xy + axis * along + side * across;
    float z = mix(tail.z, head.z, clamp(along / max(span, .001), 0.0, 1.0));
    gl_Position = SparkProjection * vec4(point, z, 1.0);
    sparkPosition = vec2(along, across);
    float fade = 1.0 - smoothstep(.35, 1.0, age / lifetime);
    sparkParams = vec4(span, width, Color.a * fade * (.65 + strength * .13), 0.0);
}
