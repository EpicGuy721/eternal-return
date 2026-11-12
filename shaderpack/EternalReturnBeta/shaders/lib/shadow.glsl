// Sun shadows: the shadow map is squeezed towards the player so near shadows get more texels.

vec3 distortShadow(vec3 p) {
	float f = length(p.xy) + 0.1;
	return vec3(p.xy / f, p.z * 0.5);
}

#ifdef SHADOW_SAMPLING
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
uniform sampler2DShadow shadowtex1;
uniform vec3 shadowLightPosition;
uniform float sunAngle;
uniform float rainStrength;

const vec2 POISSON[12] = vec2[](
	vec2(-0.326, -0.406), vec2(-0.840, -0.074), vec2(-0.696, 0.457), vec2(-0.203, 0.621),
	vec2(0.962, -0.195), vec2(0.473, -0.480), vec2(0.519, 0.767), vec2(0.185, -0.893),
	vec2(0.507, 0.064), vec2(0.896, 0.412), vec2(-0.322, -0.933), vec2(-0.792, -0.598));

// How strongly shadows show now: full by day, faint by moonlight, none in rain or at sunrise and sunset.
float shadowStrengthNow() {
	float day = smoothstep(0.0, 0.04, sunAngle) * smoothstep(0.5, 0.46, sunAngle);
	float night = smoothstep(0.5, 0.54, sunAngle) * smoothstep(1.0, 0.96, sunAngle);
	return SHADOW_STRENGTH * (day + 0.35 * night) * (1.0 - rainStrength);
}

// 1.0 lit, 0.0 in shadow. playerPos is relative to the camera, n the world normal (zero for plants).
float shadowLit(vec3 playerPos, vec3 n, vec3 lightDirWorld) {
	float dist = length(playerPos);
	if (dist > shadowDistance) return 1.0;
	if (dot(n, n) > 0.1 && dot(n, lightDirWorld) <= 0.0) return 0.0;
	vec3 offsetN = dot(n, n) > 0.1 ? n : lightDirWorld;
	vec3 p = playerPos + offsetN * (0.04 + dist * 0.0025);
	vec4 sp = shadowProjection * (shadowModelView * vec4(p, 1.0));
	sp.xyz = distortShadow(sp.xyz) * 0.5 + 0.5;
	if (any(lessThan(sp.xyz, vec3(0.0))) || any(greaterThan(sp.xyz, vec3(1.0)))) return 1.0;
	float r = SHADOW_SOFTNESS / float(shadowMapResolution);
	float sum = 0.0;
	for (int i = 0; i < 12; i++) {
		sum += texture(shadowtex1, vec3(sp.xy + POISSON[i] * r, sp.z - 0.0001));
	}
	float lit = sum / 12.0;
	return mix(lit, 1.0, smoothstep(shadowDistance * 0.8, shadowDistance, dist));
}
#endif
