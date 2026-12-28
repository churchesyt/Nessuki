// Copyright (c) 2017-2019 Advanced Micro Devices, Inc. All rights reserved.
// -------
// Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation
// files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy,
// modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the
// Software is furnished to do so, subject to the following conditions:
// -------
// The above copyright notice and this permission notice shall be included in all copies or substantial portions of the
// Software.
// -------
// THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE
// WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT.  IN NO EVENT SHALL THE AUTHORS OR
// COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE,
// ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
// Adapted from GPUOpen-Effects/FidelityFX-CAS, ffx_cas.h, no-scaling green-channel path.
//!HOOK MAIN
//!BIND HOOKED
//!DESC FidelityFX CAS (gentle)
vec4 hook() {
    vec4 center = HOOKED_tex(HOOKED_pos);
    vec3 b = HOOKED_texOff(vec2(0.0,-1.0)).rgb;
    vec3 d = HOOKED_texOff(vec2(-1.0,0.0)).rgb;
    vec3 f = HOOKED_texOff(vec2(1.0,0.0)).rgb;
    vec3 h = HOOKED_texOff(vec2(0.0,1.0)).rgb;
    float lo = min(center.g, min(min(b.g, d.g), min(f.g, h.g)));
    float hi = max(center.g, max(max(b.g, d.g), max(f.g, h.g)));
    float gain = sqrt(clamp(min(lo, 1.0 - hi) / max(hi, 0.0001), 0.0, 1.0));
    float weight = -gain / mix(8.0, 5.0, 0.2);
    vec3 rgb = (center.rgb + weight * (b + d + f + h)) / (1.0 + 4.0 * weight);
    return vec4(clamp(rgb, 0.0, 1.0), center.a);
}
