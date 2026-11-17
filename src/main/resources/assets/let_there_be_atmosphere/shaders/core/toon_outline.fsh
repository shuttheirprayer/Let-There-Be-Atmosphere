#version 150

uniform sampler2D TerrainSampler;
uniform sampler2D PlantSampler;
uniform sampler2D EntitySampler;
uniform vec4 Params;
uniform vec4 Fade;
uniform vec3 Ink;

in vec2 texCoord;

out vec4 fragColor;

float rawDepth(ivec2 at) {
    float mob = texelFetch(EntitySampler, at, 0).r;
    return mob < texelFetch(PlantSampler, at, 0).r ? mob : texelFetch(TerrainSampler, at, 0).r;
}

float viewDepth(ivec2 at) {
    float z = rawDepth(at) * 2.0 - 1.0;
    return 2.0 * Params.z * Params.w / (Params.w + Params.z - z * (Params.w - Params.z));
}

float crease(float a, float b, float c) {
    float ia = 1.0 / a, ib = 1.0 / b, ic = 1.0 / c;
    float bend = abs(ia + ib - 2.0 * ic);
    float slope = max(abs(ia - ic), abs(ib - ic));
    return step(0.5 * slope + ic * 0.004, bend);
}

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy);
    if (rawDepth(at) >= 1.0) {
        discard;
    }
    int s = int(Params.x);
    float d = viewDepth(at);
    float l = viewDepth(at - ivec2(s, 0));
    float r = viewDepth(at + ivec2(s, 0));
    float u = viewDepth(at + ivec2(0, s));
    float b = viewDepth(at - ivec2(0, s));
    float gap = max(1.1, d * 0.08);
    bool farL = l - d > gap, farR = r - d > gap, farU = u - d > gap, farB = b - d > gap;
    int o = s + int(Fade.w * 0.25 / d);
    if (o > s) {
        farL = farL && viewDepth(at - ivec2(o, 0)) - d > gap;
        farR = farR && viewDepth(at + ivec2(o, 0)) - d > gap;
        farU = farU && viewDepth(at + ivec2(0, o)) - d > gap;
        farB = farB && viewDepth(at - ivec2(0, o)) - d > gap;
    }
    float edge = (farL != farR) || (farU != farB) ? 1.0 : 0.0;
    float fold = max(crease(l, r, d), crease(u, b, d)) * Fade.z;
    float near = 1.0 - smoothstep(Fade.x, Fade.y, d);
    float k = max(edge, fold) * near * Params.y;
    if (k < 0.01) {
        discard;
    }
    fragColor = vec4(mix(vec3(1.0), Ink, k), 1.0);
}
