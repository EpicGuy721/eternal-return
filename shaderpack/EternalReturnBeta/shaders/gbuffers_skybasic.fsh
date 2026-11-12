#version 330 compatibility

#include "/lib/sky.glsl"

uniform float viewWidth;
uniform float viewHeight;
uniform mat4 gbufferProjectionInverse;

in vec4 glcolor;
in float starData;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 color;

void main() {
	if (starData > 0.5) {
		color = glcolor;
	} else {
		vec4 pos = vec4(gl_FragCoord.xy / vec2(viewWidth, viewHeight) * 2.0 - 1.0, 1.0, 1.0);
		pos = gbufferProjectionInverse * pos;
		color = vec4(skyColorFor(normalize(pos.xyz)), 1.0);
	}
}
