#version 150

uniform sampler2D Sampler0;
// P.xy: смещение за время выдержки (в долях экрана), P.z: зум от центра (движение вперёд), P.w: число выборок
uniform vec4 P;

in vec2 vUV;
out vec4 fragColor;

void main() {
    int n = int(P.w);
    vec2 c = vUV - vec2(0.5);
    // Зум сильнее на краях и совсем нулевой у центра: взгляд в точку остаётся чётким
    vec2 zoomDir = c * P.z;
    // Лёгкое смещение шага по пикселю убирает полосы («бандинг»)
    float j = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453) - 0.5;
    vec3 sum = vec3(0.0);
    float wsum = 0.0;
    for (int i = 0; i < 32; i++) {
        if (i >= n) break;
        float t = (float(i) + 0.5 + j * 0.8) / float(n) - 0.5;
        vec2 uv = vUV + P.xy * t + zoomDir * t;
        uv = clamp(uv, vec2(0.0005), vec2(0.9995));
        // Колокол: центр выдержки весомее, края мягче, поэтому нет «ступенек» и призраков
        float w = 1.0 - 1.4 * t * t;
        sum += texture(Sampler0, uv).rgb * w;
        wsum += w;
    }
    fragColor = vec4(sum / max(wsum, 0.0001), 1.0);
}
