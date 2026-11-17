#version 150

uniform vec4 Clock;

in vec2 texCoord;

out vec4 fragColor;

const float K = 6.2831853 / 32.0;

vec2 jitter(vec2 cell) {
    uvec2 q = uvec2(ivec2(mod(cell, 16.0)) + 65536) * uvec2(1597334673u, 3812015801u);
    uint n = (q.x ^ q.y) * 1597334673u;
    return vec2(float(n >> 8u), float((n * 48271u) >> 8u)) / 16777216.0;
}

float seams(vec2 at, float t) {
    vec2 base = floor(at);
    vec2 inside = at - base;
    float first = 9.0, second = 9.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 g = vec2(x, y);
            vec2 h = jitter(base + g);
            vec2 o = 0.5 + 0.38 * sin(t * (0.5 + 0.3 * h.y) + 6.2831 * h);
            float d = length(g + o - inside);
            if (d < first) {
                second = first;
                first = d;
            } else if (d < second) {
                second = d;
            }
        }
    }
    return second - first;
}

void main() {
    float t = Clock.x;
    vec2 w = (floor(gl_FragCoord.xy) + 0.5) / 16.0;
    vec2 at = w * 0.5 + vec2(0.35 * sin(w.y * 5.0 * K + 1.3 + t * 0.35) + 0.2 * sin(w.x * 9.0 * K + w.y * 3.0 * K - t * 0.5),
                             0.35 * sin(w.x * 4.0 * K + 0.4 - t * 0.3) + 0.2 * sin(w.y * 10.0 * K - w.x * 3.0 * K + t * 0.45));
    float edge = seams(at, t);
    float width = 0.75 + 0.25 * sin(w.x * 4.0 * K + w.y * 6.0 * K + t * 0.2);
    float tier = edge < 0.065 * width ? 1.0 : edge < 0.12 * width ? 0.55 : edge < 0.17 * width ? 0.25 : 0.0;
    tier *= sin(w.x * 2.0 * K - w.y * 3.0 * K + t * 0.8) > -0.2 ? 1.0 : 0.55;
    fragColor = vec4(tier, 0.0, 0.0, 1.0);
}
