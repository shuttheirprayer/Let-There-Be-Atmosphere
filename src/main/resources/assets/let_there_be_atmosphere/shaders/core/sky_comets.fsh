#version 150

uniform sampler2D TailSampler;
uniform sampler2D HeadSampler;
uniform float Pixel;

in vec2 texCoord;
in vec4 vertexColor;
flat in int head;

out vec4 fragColor;

void main() {
    vec2 uv = texCoord;
    if (Pixel > 0.0) {
        vec2 shift = (floor(gl_FragCoord.xy / Pixel) + 0.5) * Pixel - gl_FragCoord.xy;
        uv += dFdx(texCoord) * shift.x + dFdy(texCoord) * shift.y;
    }
    vec4 color = (head == 1 ? texture(HeadSampler, uv) : texture(TailSampler, uv)) * vertexColor;
    if (Pixel > 0.0) color.a = floor(color.a * 4.0 + 0.5) * 0.25;
    if (color.a < 0.1) {
        discard;
    }
    fragColor = color;
}
