#version 150

in vec3 vDir;
in vec2 vUV;
out vec4 fragColor;

uniform vec4 A;     // x: время, y: облачность, z: масштаб облаков, w: вытянутость
uniform vec4 B;     // xyz: направление света, w: радиус светила
uniform vec4 C;     // x: ночь, y: дождь, z: мягкость, w: вспышка молнии
uniform vec4 D;     // x: прозрачность, y: качество 0..2, z,w: смещение облаков ветром
uniform vec4 E;     // x: флаги режима, y: флаги прошлого режима, z: вес режима, w: плотность звёзд
uniform vec4 F;     // x: вид светила, y: вид светила прошлого режима, z: предпросмотр, w: видимость луны
uniform vec4 Fwd;   // направление камеры предпросмотра, w: тангенс половины угла
uniform vec4 Moon;  // xyz: направление луны
uniform vec4 Bolt;  // x: азимут молнии, y: зерно
uniform vec4 Hor;
uniform vec4 Mid;
uniform vec4 Zen;
uniform vec4 Cl;
uniform vec4 Cs;
uniform vec4 SunC;
uniform vec4 StarC;

const int STARS_DAY = 1;
const int AURORA = 2;
const int NEBULA = 4;
const int PLANET = 8;
const int LIGHTNING = 16;
const int SHIMMER = 32;
const int HAZE = 64;
const int MILKY = 128;
const int SHOOT = 256;
const int RING = 512;
const int EMBER = 2048;
const int GLITTER = 4096;
const int RETROGRID = 8192;

const float PI = 3.14159265;

// ---------------------------------------------------------------- шум

float ss(float a, float b, float x) {
    float t = clamp((x - a) / (b - a), 0.0, 1.0);
    return t * t * (3.0 - 2.0 * t);
}

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float hash31(vec3 p3) {
    p3 = fract(p3 * 0.1031);
    p3 += dot(p3, p3.zyx + 31.32);
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float vnoise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float n000 = hash31(i);
    float n100 = hash31(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash31(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash31(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash31(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash31(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash31(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash31(i + vec3(1.0, 1.0, 1.0));
    return mix(mix(mix(n000, n100, f.x), mix(n010, n110, f.x), f.y),
               mix(mix(n001, n101, f.x), mix(n011, n111, f.x), f.y), f.z);
}

const mat2 R2 = mat2(0.80, 0.60, -0.60, 0.80);

float fbm2(vec2 p, int oct) {
    float a = 0.5;
    float s = 0.0;
    float n = 0.0;
    for (int i = 0; i < 6; i++) {
        if (i >= oct) break;
        s += a * vnoise2(p);
        n += a;
        p = R2 * p * 2.03 + vec2(17.3, 9.1);
        a *= 0.5;
    }
    return s / n;
}

float fbm3(vec3 p, int oct) {
    float a = 0.5;
    float s = 0.0;
    float n = 0.0;
    for (int i = 0; i < 5; i++) {
        if (i >= oct) break;
        s += a * vnoise3(p);
        n += a;
        p = p * 2.07 + vec3(11.7, 5.3, 8.9);
        a *= 0.5;
    }
    return s / n;
}

float fxw(int bit) {
    int fc = int(E.x + 0.5);
    int fp = int(E.y + 0.5);
    float w = 0.0;
    if ((fc & bit) != 0) w += E.z;
    if ((fp & bit) != 0) w += 1.0 - E.z;
    return w;
}

float shoulder1(float c) {
    if (c <= 0.82) return c;
    return 0.82 + 0.18 * (1.0 - exp(-(c - 0.82) / 0.18));
}

vec3 shoulder(vec3 c) {
    return vec3(shoulder1(c.r), shoulder1(c.g), shoulder1(c.b));
}

vec3 tangentU(vec3 s) {
    vec3 up = abs(s.y) > 0.95 ? vec3(1.0, 0.0, 0.0) : vec3(0.0, 1.0, 0.0);
    return normalize(cross(up, s));
}

// ---------------------------------------------------------------- светила

// Возвращает rgb (добавляется к небу) и маску диска (в w) для вида светила kind
vec4 sunKindLayer(vec3 d, vec3 s, int kind, float r) {
    float cd = clamp(dot(d, s), -1.0, 1.0);
    float ang = acos(cd);
    vec3 tu = tangentU(s);
    vec3 tv = cross(s, tu);
    vec3 pr = d - s * cd;
    vec2 lp = vec2(dot(pr, tu), dot(pr, tv));
    vec3 col = vec3(0.0);
    float mask = 0.0;
    if (kind == 1) {
        float disc = ss(r, r * 0.9, ang);
        float core = exp(-ang * ang / (r * r * 5.0));
        float corona = exp(-ang * 7.0 / max(r * 8.0, 0.01));
        col = SunC.rgb * (core * 0.9 + corona * 0.45) + vec3(1.0, 0.98, 0.9) * disc * 1.6;
        mask = disc;
    } else if (kind == 2) {
        float disc = ss(r * 0.96, r * 0.9, ang);
        float rim = exp(-pow(max(ang - r * 0.9, 0.0) / (r * 0.35), 2.0));
        float th = atan(lp.y, lp.x);
        float rays = 0.55 + 0.45 * vnoise2(vec2(th * 5.0, ang * 14.0 + A.x * 0.2));
        float corona = exp(-max(ang - r, 0.0) / (r * 1.5)) * rays;
        float diamond = exp(-pow(length(lp - vec2(r * 0.95, 0.0)) / (r * 0.35), 2.0));
        col = SunC.rgb * (rim * 0.9 + corona * 0.85) + vec3(1.0, 0.95, 0.8) * diamond * 2.0;
        col *= (1.0 - disc);
        mask = disc;
    } else if (kind == 3) {
        float disc = ss(r, r * 0.97, ang);
        float k = clamp(lp.y / r * 0.5 + 0.5, 0.0, 1.0);
        vec3 grad = mix(vec3(1.0, 0.18, 0.55), vec3(1.0, 0.85, 0.25), k);
        float yy = lp.y / r;
        float stripe = 1.0;
        if (yy < 0.15) {
            float f = fract((yy + 1.0) * 7.0);
            float th = clamp((0.15 - yy) * 0.5, 0.0, 0.7);
            stripe = ss(th, th + 0.04, f);
        }
        float glow = exp(-ang * ang / (r * r * 3.5));
        col = grad * disc * stripe * 1.2 + vec3(1.0, 0.25, 0.6) * glow * 0.55;
        mask = disc * stripe;
    } else if (kind == 4) {
        float disc = ss(r, r * 0.9, ang);
        float core = exp(-ang * ang / (r * r * 5.0));
        float corona = exp(-ang * 6.0 / max(r * 8.0, 0.01));
        col = SunC.rgb * (core * 0.9 + corona * 0.4) + vec3(1.0, 0.95, 0.8) * disc * 1.5;
        mask = disc;
        vec2 q2 = lp - vec2(r * 3.4, r * 1.6);
        float l2 = length(q2);
        float r2 = r * 0.5;
        float d2 = ss(r2, r2 * 0.88, l2);
        col += vec3(0.55, 0.78, 1.0) * (exp(-l2 * l2 / (r2 * r2 * 8.0)) * 0.7 + d2 * 1.5);
        mask = max(mask, d2);
    } else if (kind == 5) {
        float disc = ss(r, r * 0.94, ang);
        vec2 q = lp / r;
        float z = sqrt(max(1.0 - dot(q, q), 0.0));
        vec3 n = vec3(q, z);
        float lit = clamp(dot(n, normalize(vec3(-0.55, 0.35, 0.75))) * 0.5 + 0.55, 0.0, 1.0);
        float mare = ss(0.35, 0.65, fbm2(q * 2.2 + 3.1, 4));
        float crat = ss(0.42, 0.18, length(fract(q * 3.3 + 0.37 * floor(q * 3.3)) - 0.5)) * hash21(floor(q * 3.3)) * 0.18;
        float tex = 1.0 - 0.34 * mare - crat;
        vec3 surf = vec3(0.86, 0.9, 1.0) * tex * lit;
        float halo = exp(-ang * ang / (r * r * 14.0));
        col = surf * disc * 1.15 + SunC.rgb * halo * 0.55;
        mask = disc;
    } else if (kind == 6) {
        float glow = exp(-ang * ang / (r * r * 4.0));
        float wide = exp(-ang * 3.0);
        float th = atan(lp.y, lp.x);
        float rays = 0.6 + 0.4 * vnoise2(vec2(th * 4.0 + A.x * 0.05, 2.0));
        col = SunC.rgb * (glow * 0.5 + wide * 0.12 * rays);
        mask = ss(r * 0.5, 0.0, ang) * 0.5;
    }
    return vec4(col, mask);
}

// шарообразная планета: возвращает rgb и маску (в w)
vec4 planetBody(vec3 d, vec3 c, float r, int kind, vec3 L, float t) {
    float cd = dot(d, c);
    if (cd < 0.9) return vec4(0.0);
    float ang = acos(clamp(cd, -1.0, 1.0));
    vec3 tu = tangentU(c);
    vec3 tv = cross(c, tu);
    vec3 pr = d - c * cd;
    vec2 q = vec2(dot(pr, tu), dot(pr, tv)) / r;
    float disc = ss(1.0, 0.94, length(q));
    vec3 col = vec3(0.0);
    if (disc > 0.0) {
        float z = sqrt(max(1.0 - dot(q, q), 0.0));
        vec3 n = vec3(q, z);
        vec3 ll = normalize(vec3(-0.6, 0.45, 0.65));
        float lit = clamp(dot(n, ll), 0.0, 1.0);
        if (kind == 0) {
            float band = q.y * 7.0 + 1.4 * vnoise2(vec2(q.x * 3.0 + t * 0.02, q.y * 5.0));
            float b = 0.5 + 0.5 * sin(band);
            vec3 c1 = vec3(0.96, 0.8, 0.55);
            vec3 c2 = vec3(0.7, 0.45, 0.28);
            col = mix(c1, c2, b) * (0.12 + lit * 1.0);
        } else {
            float oc = fbm2(q * 3.0 + vec2(t * 0.01, 0.0) + 7.0, 4);
            vec3 sea = vec3(0.1, 0.35, 0.75);
            vec3 land = vec3(0.35, 0.65, 0.4);
            vec3 sf = mix(sea, land, ss(0.5, 0.6, oc));
            float cloud = ss(0.55, 0.75, fbm2(q * 4.0 + vec2(t * 0.03, 2.0), 4));
            sf = mix(sf, vec3(1.0), cloud * 0.8);
            col = sf * (0.1 + lit * 1.0);
        }
        float atm = pow(1.0 - z, 3.0) * 0.6;
        col += vec3(0.5, 0.7, 1.0) * atm * (0.3 + lit);
    }
    return vec4(col, disc);
}

vec4 ringLayer(vec3 d, vec3 c, float r, float front) {
    float cd = dot(d, c);
    if (cd < 0.9) return vec4(0.0);
    vec3 tu = tangentU(c);
    vec3 tv = cross(c, tu);
    vec3 pr = d - c * cd;
    vec2 q = vec2(dot(pr, tu), dot(pr, tv)) / r;
    float tilt = 0.38;
    float ca = cos(0.45);
    float sa = sin(0.45);
    vec2 rq = vec2(q.x * ca + q.y * sa, -q.x * sa + q.y * ca);
    rq.y /= tilt;
    float rr = length(rq);
    float band = ss(1.35, 1.45, rr) * ss(2.35, 2.2, rr);
    float gap = 1.0 - ss(0.02, 0.0, abs(rr - 1.85)) * 0.8;
    float stripes = 0.65 + 0.35 * sin(rr * 40.0);
    float isFront = rq.y < 0.0 ? 1.0 : 0.0;
    float sel = front > 0.5 ? isFront : 1.0 - isFront;
    float a = band * gap * stripes * sel;
    return vec4(vec3(0.92, 0.78, 0.58) * (0.6 + 0.4 * stripes), a * 0.9);
}

// ---------------------------------------------------------------- звёзды и космос

vec3 starField(vec3 d, float dens, float t) {
    vec3 p = d * 64.0;
    vec3 id = floor(p);
    vec3 f = fract(p) - 0.5;
    float h = hash31(id);
    float thr = 1.0 - (0.025 + 0.13 * dens);
    if (h < thr) return vec3(0.0);
    vec3 off = (vec3(hash31(id + 1.7), hash31(id + 5.3), hash31(id + 9.1)) - 0.5) * 0.6;
    float dist = length(f - off);
    float px = length(fwidth(p));
    float k = (h - thr) / (1.0 - thr);
    float sz = 0.06 + 0.12 * k * k;
    float rr = max(sz, px * 0.9);
    float s = ss(rr, 0.0, dist) * min(1.0, sz / rr * 1.4 + 0.15);
    float tw = 0.65 + 0.35 * sin(t * (1.0 + 3.0 * hash31(id + 3.3)) + h * 40.0);
    float temp = hash31(id + 7.7);
    vec3 tint = mix(StarC.rgb, mix(vec3(1.0, 0.8, 0.6), vec3(0.7, 0.8, 1.0), temp), 0.45);
    return tint * s * tw * (0.8 + 1.3 * k);
}

vec3 nebula(vec3 d, float t) {
    vec3 p = d * 2.1 + vec3(t * 0.004, 0.0, t * 0.003);
    vec3 w = vec3(fbm3(p + 3.1, 3), fbm3(p + 7.7, 3), fbm3(p + 11.3, 3));
    float n1 = fbm3(p * 1.3 + (w - 0.5) * 1.6, 5);
    float n2 = fbm3(p * 2.2 - (w - 0.5) * 1.2 + 4.0, 4);
    float m = ss(0.38, 0.85, n1);
    vec3 c1 = mix(vec3(0.55, 0.08, 0.65), vec3(0.12, 0.35, 0.95), ss(0.3, 0.7, n2));
    vec3 c2 = vec3(1.0, 0.45, 0.2) * pow(ss(0.5, 0.9, n2), 2.0);
    return (c1 * m * 0.85 + c2 * m * 0.6) * (0.5 + 0.8 * n1);
}

vec3 milky(vec3 d) {
    vec3 n0 = normalize(vec3(0.35, 0.8, 0.45));
    float dist = dot(d, n0);
    float band = exp(-dist * dist / 0.045);
    float cloud = fbm3(d * 3.5 + 2.0, 4);
    float dust = ss(0.45, 0.7, fbm3(d * 6.0 + 9.0, 3));
    float v = band * (0.25 + 0.9 * cloud) * (1.0 - dust * 0.65);
    vec3 col = mix(vec3(0.55, 0.5, 0.75), vec3(0.95, 0.75, 0.6), ss(0.3, 0.8, cloud));
    return col * v * 0.55;
}

vec3 aurora(vec3 d, float t) {
    if (d.y < 0.02) return vec3(0.0);
    vec3 acc = vec3(0.0);
    for (int i = 0; i < 7; i++) {
        float h = 0.35 + float(i) * 0.12;
        vec2 pos = d.xz * (h / d.y);
        vec2 q = pos * 0.30;
        float warp = vnoise2(q * 0.6 + vec2(t * 0.04, 4.0));
        float ridge = 1.0 - abs(2.0 * vnoise2(vec2(q.x + warp * 1.8, q.y * 0.35 + t * 0.03 + float(i) * 3.1)) - 1.0);
        float band = pow(ridge, 7.0);
        float rays = 0.55 + 0.45 * vnoise2(vec2(pos.x * 2.6 + float(i), t * 0.35));
        float hk = float(i) / 6.0;
        vec3 c = mix(vec3(0.15, 1.0, 0.45), vec3(0.2, 0.75, 0.95), ss(0.2, 0.6, hk));
        c = mix(c, vec3(0.7, 0.25, 0.95), ss(0.65, 1.0, hk));
        float fade = ss(0.02, 0.3, d.y) / (1.0 + length(pos) * 0.035);
        acc += c * band * rays * fade * 0.55;
    }
    return acc;
}

vec3 shooting(vec3 d, float t) {
    float slot = floor(t / 6.0);
    float ph = fract(t / 6.0);
    float h = hash21(vec2(slot, 7.0));
    if (h < 0.55 || ph > 0.2) return vec3(0.0);
    float k = ph / 0.2;
    vec3 a = normalize(vec3(hash21(vec2(slot, 1.0)) - 0.5, 0.35 + 0.4 * hash21(vec2(slot, 2.0)), hash21(vec2(slot, 3.0)) - 0.5));
    vec3 dir = normalize(vec3(hash21(vec2(slot, 4.0)) - 0.5, -0.25, hash21(vec2(slot, 5.0)) - 0.5));
    vec3 head = normalize(a + dir * k * 0.45);
    vec3 tail = normalize(a + dir * max(k - 0.25, 0.0) * 0.45);
    vec3 e = head - tail;
    float l2 = max(dot(e, e), 1e-6);
    float u = clamp(dot(d - tail, e) / l2, 0.0, 1.0);
    float dist = length(d - tail - e * u);
    float fade = (1.0 - k) * u;
    return vec3(0.9, 0.95, 1.0) * exp(-dist * dist / 0.000006) * fade * 1.4;
}

// ---------------------------------------------------------------- облака

vec4 cumulus(vec3 d, vec3 L, float sunVis, vec3 hazeCol, float flash) {
    float up = d.y;
    if (up < 0.008) return vec4(0.0);
    float per = 1.0 / (up + 0.16);
    vec2 p = d.xz * per * A.z * 0.6;
    p.x /= max(A.w, 0.2);
    p += vec2(D.z, D.w);
    float tt = A.x * 0.015;
    vec2 w = vec2(vnoise2(p * 0.55 + vec2(tt, 3.7)), vnoise2(p * 0.55 + vec2(9.2, -tt)));
    p += (w - 0.5) * 0.55;
    int oct = D.y < 0.5 ? 4 : (D.y < 1.5 ? 5 : 6);
    if (up < 0.12) oct = max(oct - 1, 4);
    float cover = clamp(A.y + C.y * 0.45, 0.0, 1.0);
    float thr = mix(0.72, 0.40, cover);
    float wid = 0.10 + 0.10 * C.z;
    float n = fbm2(p, oct);
    float det = fbm2(p * 3.3 + vec2(5.2, 1.7), 3);
    n += (det - 0.5) * 0.24;
    float dens = ss(thr, thr + wid, n);
    if (dens < 0.004) return vec4(0.0);
    int steps = D.y < 0.5 ? 2 : (D.y < 1.5 ? 2 : 3);
    vec2 ls = L.xz / max(L.y, 0.2) * 0.11;
    float acc = 0.0;
    for (int i = 1; i < 5; i++) {
        if (i > steps) break;
        acc += ss(thr, thr + wid, fbm2(p + ls * float(i), oct - 2) + (det - 0.5) * 0.12);
    }
    float occl = acc / float(steps);
    float light = exp(-occl * 2.6);
    float body = ss(0.35, 1.0, dens);
    light *= mix(1.0, 0.7, body);
    float lv = clamp(light * sunVis, 0.0, 1.0);
    vec3 lit = Cl.rgb * (0.55 + 0.45 * SunC.rgb);
    vec3 col = mix(Cs.rgb, lit, lv * 0.92);
    float fwd = pow(max(dot(d, L), 0.0), 6.0);
    col += SunC.rgb * fwd * (1.0 - dens * 0.55) * light * sunVis * 0.85;
    float edge = (1.0 - dens) * ss(0.0, 0.5, dens);
    col += lit * edge * 0.25 * lv;
    col += vec3(0.62, 0.72, 1.0) * flash * (0.35 + 0.65 * (1.0 - light)) * (0.4 + dens);
    float fade = ss(0.008, 0.22, up);
    col = mix(hazeCol, col, 0.3 + 0.7 * fade);
    float alpha = ss(0.0, 0.5, dens) * fade * ss(0.0, 0.07, cover);
    return vec4(col, alpha);
}

vec4 cirrus(vec3 d, vec3 L, float sunVis) {
    float up = d.y;
    if (up < 0.02) return vec4(0.0);
    float per = 1.0 / (up + 0.4);
    vec2 p = d.xz * per * A.z * 0.5 + vec2(D.z, D.w) * 1.7;
    p = vec2(p.x * 0.5, p.y * 2.2);
    float tt = A.x * 0.01;
    float w = vnoise2(p * 0.8 + vec2(tt, 5.0));
    float n = fbm2(p * 1.4 + w * 1.5, 4);
    float cover = clamp(A.y + C.y * 0.3, 0.0, 1.0);
    float a = ss(0.56, 0.9, n) * (0.15 + 0.4 * cover);
    float fade = ss(0.02, 0.3, up);
    float fwd = pow(max(dot(d, L), 0.0), 8.0);
    vec3 col = mix(Cs.rgb, Cl.rgb, 0.75 * sunVis + 0.15) + SunC.rgb * fwd * 0.5 * sunVis;
    return vec4(col, a * fade);
}

// ---------------------------------------------------------------- основная картина

void main() {
    vec3 d;
    if (F.z > 0.5) {
        vec3 f = normalize(Fwd.xyz);
        vec3 r = normalize(cross(f, vec3(0.0, 1.0, 0.0)));
        vec3 u = cross(r, f);
        vec2 q = (vUV - 0.5) * 2.0;
        d = normalize(f + r * q.x * Fwd.w - u * q.y * Fwd.w);
    } else {
        d = normalize(vDir);
    }
    float t = A.x;
    vec3 L = normalize(B.xyz);
    float haze = fxw(HAZE);
    float el0 = d.y;
    if (haze > 0.0) {
        d.y += 0.006 * haze * sin(d.x * 90.0 + t * 2.5) * exp(-max(el0, 0.0) * 9.0);
        d = normalize(d);
    }
    float el = d.y;
    float night = C.x;
    float sunVis = ss(-0.12, 0.2, L.y);
    float moonVis = F.w;

    // --- градиент неба
    float g = pow(clamp(el, 0.0, 1.0), 0.55);
    vec3 sky = mix(Hor.rgb, Mid.rgb, ss(0.0, 0.5, g));
    sky = mix(sky, Zen.rgb, ss(0.38, 1.0, g));
    if (el < 0.0) sky = mix(Hor.rgb, Hor.rgb * 0.55, ss(0.0, -0.35, el));
    float cdS = max(dot(d, L), 0.0);
    float glowAmt = F.x > 0.5 ? 1.0 : 0.35;
    vec3 sunGlow = SunC.rgb * (pow(cdS, 16.0) * 0.2 + pow(cdS, 3.0) * 0.07 * (1.0 - ss(0.0, 0.7, g)) + pow(cdS, 60.0) * 0.18);
    sky += sunGlow * glowAmt * sunVis;
    sky = mix(sky, Hor.rgb * 1.08, exp(-max(el, 0.0) * 6.0) * 0.5 * haze);

    // --- космос за облаками
    float vis = clamp(night, 0.0, 1.0);
    float starsDay = fxw(STARS_DAY);
    float starVis = max(vis, starsDay * 0.9);
    vec3 space = vec3(0.0);
    if (starVis > 0.02 && el > -0.05) {
        space += starField(d, E.w, t) * starVis;
        if (fxw(NEBULA) > 0.0) space += nebula(d, t) * fxw(NEBULA) * starVis;
        if (fxw(MILKY) > 0.0) space += milky(d) * fxw(MILKY) * starVis;
    }
    float aur = fxw(AURORA);
    if (aur > 0.0) space += aurora(d, t) * aur;
    float shootW = fxw(SHOOT);
    if (shootW > 0.0 && el > 0.0) space += shooting(d, t) * shootW * max(vis, 0.6);
    float cloudSkip = ss(0.0, 0.06, el);
    sky += space * cloudSkip;

    // --- светила
    float wCur = E.z;
    float wPrev = 1.0 - E.z;
    vec3 bodyAdd = vec3(0.0);
    float bodyMask = 0.0;
    int kc = int(F.x + 0.5);
    int kp = int(F.y + 0.5);
    float rS = max(B.w, 0.02);
    if (kc > 0 && wCur > 0.001) {
        vec4 s0 = sunKindLayer(d, L, kc, rS);
        bodyAdd += s0.rgb * wCur * sunVis;
        bodyMask = max(bodyMask, s0.w * wCur * sunVis);
    }
    if (kp > 0 && wPrev > 0.001 && kp != kc) {
        vec4 s1 = sunKindLayer(d, L, kp, rS);
        bodyAdd += s1.rgb * wPrev * sunVis;
        bodyMask = max(bodyMask, s1.w * wPrev * sunVis);
    }
    if (moonVis > 0.01) {
        vec3 M = normalize(Moon.xyz);
        vec4 m0 = sunKindLayer(d, M, 5, 0.055);
        bodyAdd += m0.rgb * moonVis;
        bodyMask = max(bodyMask, m0.w * moonVis);
    }
    float pl = fxw(PLANET);
    if (pl > 0.001) {
        float rg = fxw(RING);
        if (rg > 0.001) {
            vec3 pc = normalize(vec3(-0.55, 0.42, 0.72));
            vec4 rb = ringLayer(d, pc, 0.115, 0.0);
            sky = mix(sky, rb.rgb, rb.a * pl);
            vec4 pb = planetBody(d, pc, 0.115, 0, L, t);
            sky = mix(sky, pb.rgb, pb.w * pl);
            vec4 rf = ringLayer(d, pc, 0.115, 1.0);
            sky = mix(sky, rf.rgb, rf.a * pl);
        } else {
            vec3 pc = normalize(vec3(0.15, 0.5, -0.85));
            vec4 pb = planetBody(d, pc, 0.07, 1, L, t);
            sky = mix(sky, pb.rgb, pb.w * pl);
        }
    }
    sky = sky * (1.0 - clamp(bodyMask, 0.0, 1.0)) + bodyAdd;

    // --- сетка неон-ретро под горизонтом и тёплое свечение лавы
    float grid = fxw(RETROGRID);
    if (grid > 0.001 && el < 0.0) {
        vec2 pg = d.xz / max(-el, 0.01);
        vec2 gl = abs(fract(pg * 0.35 + vec2(0.0, t * 0.5)) - 0.5);
        float line = max(ss(0.46, 0.5, gl.x), ss(0.46, 0.5, gl.y));
        float far = exp(-length(pg) * 0.03);
        sky += mix(vec3(1.0, 0.2, 0.7), vec3(0.2, 0.8, 1.0), 0.5 + 0.5 * sin(pg.x * 0.05)) * line * far * 0.9 * grid;
    }
    float ember = fxw(EMBER);
    if (ember > 0.001) {
        float az = atan(d.z, d.x);
        float lava = exp(-max(el, 0.0) * 5.0) * (0.55 + 0.45 * vnoise2(vec2(az * 3.0, t * 0.7)));
        sky += vec3(1.0, 0.32, 0.06) * lava * 0.55 * ember;
        for (int i = 0; i < 2; i++) {
            float sc = 14.0 + float(i) * 9.0;
            vec2 pp = vec2(az * sc, el * sc * 0.7 - t * (0.35 + float(i) * 0.2));
            vec2 id = floor(pp);
            vec2 fp = fract(pp) - 0.5;
            float h = hash21(id + float(i) * 31.0);
            vec2 off = (vec2(hash21(id + 1.3), hash21(id + 2.9)) - 0.5) * 0.5;
            float dist = length(fp - off);
            float on = step(0.82, h) * ss(0.0, 0.2, el) * ss(0.9, 0.3, el);
            float flick = 0.6 + 0.4 * sin(t * 4.0 + h * 50.0);
            sky += vec3(1.0, 0.55, 0.15) * ss(0.11, 0.0, dist) * on * flick * ember * 1.3;
        }
    }

    // --- облака
    vec3 hazeCol = mix(Hor.rgb, Mid.rgb, 0.15);
    float flash = C.w;
    vec4 ci = el > 0.02 ? cirrus(d, L, sunVis) : vec4(0.0);
    vec3 col = mix(sky, ci.rgb, ci.a * 0.9);
    vec4 cu = el > 0.008 ? cumulus(d, L, sunVis, hazeCol, flash) : vec4(0.0);
    float shim = fxw(SHIMMER);
    if (shim > 0.001) {
        float hs = 0.5 + 0.5 * sin(vnoise2(d.xz * 3.0 / (d.y + 0.2)) * 8.0 + t * 0.4);
        cu.rgb = mix(cu.rgb, vec3(cu.g, cu.b, cu.r) * 1.05, hs * 0.55 * shim);
    }
    col = mix(col, cu.rgb, cu.a);

    // --- молния и вспышка
    float lg = fxw(LIGHTNING);
    if (lg > 0.001 && flash > 0.001) {
        col += vec3(0.5, 0.55, 0.75) * flash * 0.22 * lg * (0.4 + 0.6 * ss(0.0, 0.5, el));
        float az = atan(d.z, d.x);
        float da = az - Bolt.x;
        da = da - 2.0 * PI * floor((da + PI) / (2.0 * PI));
        float e = clamp(el, 0.0, 1.0);
        float off = (vnoise2(vec2(e * 9.0, Bolt.y)) - 0.5) * 0.3 + (vnoise2(vec2(e * 31.0, Bolt.y + 4.0)) - 0.5) * 0.06;
        float dist = abs(da * sqrt(max(1.0 - el * el, 0.0)) - off * (1.0 - e * 0.4));
        float core = exp(-dist * dist / 0.00012) * step(0.0, el) * ss(0.85, 0.5, el);
        float glow = exp(-dist * dist / 0.006) * 0.35 * step(0.0, el);
        float off2 = (vnoise2(vec2(e * 15.0, Bolt.y + 9.0)) - 0.5) * 0.4;
        float dist2 = abs(da * sqrt(max(1.0 - el * el, 0.0)) - off - off2 * ss(0.35, 0.6, e));
        float br = exp(-dist2 * dist2 / 0.00006) * ss(0.35, 0.4, e) * ss(0.75, 0.45, e) * 0.7;
        col += vec3(0.85, 0.9, 1.0) * (core + br) * flash * 1.8 * lg + vec3(0.55, 0.65, 1.0) * glow * flash * lg;
    }

    // --- блёстки
    float gl2 = fxw(GLITTER);
    if (gl2 > 0.001 && el > 0.0) {
        vec2 gp = vec2(atan(d.z, d.x) * 60.0, el * 60.0);
        vec2 gi = floor(gp);
        vec2 gf = fract(gp) - 0.5;
        float gh = hash21(gi);
        float on = step(0.93, gh) * (0.5 + 0.5 * sin(t * 2.0 + gh * 90.0));
        vec3 gc = 0.6 + 0.4 * cos(6.2831 * (gh * 3.0 + vec3(0.0, 0.33, 0.67)));
        col += gc * ss(0.22, 0.0, length(gf)) * on * gl2 * 0.7 * (1.0 - cu.a);
    }

    col = shoulder(max(col, vec3(0.0)));
    col += (hash21(gl_FragCoord.xy) - 0.5) / 255.0;
    fragColor = vec4(col, D.x);
}
