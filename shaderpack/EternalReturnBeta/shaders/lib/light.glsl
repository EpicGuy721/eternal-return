// Beta lighting: Nostalgic Tweaks 2.0's old lightmap (LightTextureHelper) with round-robin relight on.
// Round-robin relight darkens sky light in the world itself at night, so the table needs no time of day.

uniform bool hasCeiling;
uniform bool hasSkylight;
uniform float nightVision;
uniform sampler2D lightmap;

float betaCurve(float level, float k) {
	float x = 1.0 - level / 15.0;
	return (1.0 - x) / (x * k + 1.0) * 0.95 + 0.05;
}

float blockK(float l) {
	if (l <= 4.0) return 3.0;
	if (l >= 14.0) return 1.8;
	if (l >= 13.0) return 2.7;
	if (l >= 12.0) return 3.0;
	return 3.4;
}

float skyK(float l) {
	return l >= 14.0 ? 0.0 : 2.6;
}

float blockBrightness(float l) {
	return betaCurve(l, blockK(l));
}

float skyBrightness(float l) {
	return betaCurve(l, skyK(l));
}

// Light coordinates (0 to 1, (level * 16 + 8) / 256) to a level 0 to 15, kept fractional for moving light.
float lightLevel(float coord) {
	return clamp(coord * 16.0 - 0.5, 0.0, 15.0);
}

float smoothTable(float level, bool sky) {
	float a = floor(level);
	float b = min(a + 1.0, 15.0);
	float va = sky ? skyBrightness(a) : blockBrightness(a);
	float vb = sky ? skyBrightness(b) : blockBrightness(b);
	return mix(va, vb, level - a);
}

// skyFactor scales the sky part (shadows); 1.0 when lit.
vec3 worldLight(vec2 lm, float skyFactor) {
#ifdef BETA_LIGHTING
	float blockB = smoothTable(lightLevel(lm.x), false);
	float skyB = smoothTable(lightLevel(lm.y), true) * skyFactor;
	if (hasCeiling) {
		skyB = 0.05 + skyB * 0.75;
	} else if (!hasSkylight) {
		skyB = 0.22 + skyB * 0.75;
	}
	float v = max(blockB, skyB);
	if (nightVision > 0.0) {
		float s = nightVision * 0.7;
		v += (1.0 - v - 0.5) * (s * v) + 0.5 * nightVision;
	}
	return vec3(clamp(v, 0.025, 1.0));
#else
	vec3 l = texture(lightmap, lm).rgb;
	return mix(l * skyFactor, l, 1.0 - lm.y);
#endif
}

// Vanilla's two fixed lights for entities and block entities, in world space.
float entityShade(vec3 n) {
	const vec3 L0 = normalize(vec3(0.2, 1.0, -0.7));
	const vec3 L1 = normalize(vec3(-0.2, 1.0, 0.7));
	return min(1.0, 0.4 + 0.6 * (max(dot(n, L0), 0.0) + max(dot(n, L1), 0.0)));
}
