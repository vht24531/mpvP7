//!HOOK MAIN
//!BIND HOOKED
//!DESC Pad7 adaptive detail v2
//!WHEN OUTPUT.w HOOKED.w >
// Pre-scale, luma-only detail boost. Reduce gain in noise and at hard edges.
float pad7Y(vec3 c) { return dot(c, vec3(0.2126,0.7152,0.0722)); }
vec4 pad7Read(vec2 offsetPx) {
    vec2 uv = HOOKED_pos + HOOKED_pt * offsetPx;
    return HOOKED_mul * textureLod(HOOKED_raw, uv, 0.0);
}
vec4 hook() {
    vec4 c = pad7Read(vec2(0.0));
    float y = pad7Y(c.rgb);
    float a = pad7Y(pad7Read(vec2(-1.0,0.0)).rgb);
    float b = pad7Y(pad7Read(vec2( 1.0,0.0)).rgb);
    float d = pad7Y(pad7Read(vec2(0.0,-1.0)).rgb);
    float e = pad7Y(pad7Read(vec2(0.0, 1.0)).rgb);
    float lo = min(y,min(min(a,b),min(d,e)));
    float hi = max(y,max(max(a,b),max(d,e)));
    float span = hi-lo;
    float gain = (HOOKED_size.x <= 1280.0 && HOOKED_size.y <= 720.0) ? 0.42 : 0.20;
    gain *= smoothstep(0.012,0.055,span)*(1.0-smoothstep(0.20,0.48,span));
    float diff = gain*(y-0.25*(a+b+d+e));
    float limit = min(0.017,0.09*span);
    diff = clamp(diff,max(lo-y,-limit),min(hi-y,limit));
    return vec4(c.rgb+vec3(diff),c.a);
}
