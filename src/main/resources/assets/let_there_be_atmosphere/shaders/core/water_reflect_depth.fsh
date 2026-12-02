#version 150
#extension GL_ARB_texture_gather : enable

uniform sampler2D TerrainSampler;

out vec4 fragColor;

void main() {
    ivec2 base = ivec2(gl_FragCoord.xy) * 2;
    ivec2 edge = textureSize(TerrainSampler, 0) - 1;
#ifdef GL_ARB_texture_gather
    if (base.x < edge.x && base.y < edge.y) {
        vec4 d = textureGather(TerrainSampler, (vec2(base) + 1.0) / vec2(edge + 1));
        fragColor = vec4(min(min(d.x, d.y), min(d.z, d.w)));
        return;
    }
#endif
    float nearest = 1.0;
    for (int i = 0; i < 4; i++) nearest = min(nearest, texelFetch(TerrainSampler, min(base + ivec2(i & 1, i >> 1), edge), 0).r);
    fragColor = vec4(nearest);
}
