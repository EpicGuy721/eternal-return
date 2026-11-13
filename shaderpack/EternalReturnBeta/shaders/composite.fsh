#version 330 compatibility

// Water reflections, clouds, then outlines: lines only where the shape ends (silhouettes, corners, steps), found
// from depth and normals, so blocks joined into a flat wall or floor show no lines between them.

/*
const int colortex2Format = RGBA8;
const int colortex3Format = RG8;
const vec4 colortex2ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const vec4 colortex3ClearColor = vec4(0.0, 0.0, 0.0, 0.0);
const bool colortex2Clear = true;
const bool colortex3Clear = true;
const bool colortex0MipmapEnabled = true;
*/

#include "/lib/settings.glsl"
#include "/lib/sky.glsl"

uniform sampler2D colortex0;
uniform sampler2D colortex2;
uniform sampler2D colortex3;
uniform sampler2D depthtex0;
uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform mat4 gbufferModelViewInverse;
uniform vec3 cameraPosition;
uniform float viewWidth;
uniform float viewHeight;
uniform float near;
uniform float far;
uniform int isEyeInWater;

uniform float frameTimeCounter;
uniform float sunAngle;
uniform float rainStrength;
#ifdef PACK_CLOUDS
uniform sampler2D cloudtex;
#endif

in vec2 texcoord;

/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 color;

vec3 viewPosAt(vec2 uv, float depth) {
	vec4 p = gbufferProjectionInverse * vec4(vec3(uv, depth) * 2.0 - 1.0, 1.0);
	return p.xyz / p.w;
}

// 1 / view distance: changes linearly across the screen on any flat surface.
float invDepth(vec2 uv) {
	float d = texture(depthtex0, uv).r;
	return 1.0 / max(-viewPosAt(uv, d).z, 1e-4);
}

vec3 normalAt(vec2 uv) {
	return texture(colortex2, uv).rgb * 2.0 - 1.0;
}

#ifdef WATER_REFLECTIONS
vec3 reflection(vec3 viewPos, vec3 viewNormal, vec3 fallback, out float hit, out float hidden) {
	vec3 dir = normalize(reflect(normalize(viewPos), viewNormal));
	hit = 0.0;
	// Whether the ray is behind something on screen when it gives up: what it would reflect there is hidden.
	hidden = 0.0;
	vec3 stepVec = dir * (0.4 + length(viewPos) * 0.05);
	vec3 pos = viewPos + viewNormal * 0.05;
	for (int i = 0; i < SSR_STEPS; i++) {
		pos += stepVec;
		vec4 clip = gbufferProjection * vec4(pos, 1.0);
		vec3 screen = clip.xyz / clip.w * 0.5 + 0.5;
		if (clip.w <= 0.0 || any(lessThan(screen.xy, vec2(0.0))) || any(greaterThan(screen.xy, vec2(1.0)))) break;
		float sceneDepth = texture(depthtex0, screen.xy).r;
		if (sceneDepth >= 1.0) {
			// Sky on screen here (also through gaps in leaves): the ray is in the open again.
			hidden = 0.0;
			stepVec *= 1.25;
			continue;
		}
		float sceneZ = viewPosAt(screen.xy, sceneDepth).z;
		float diff = sceneZ - pos.z;
		float thickness = max(length(stepVec) * 1.5, 0.5);
		// Behind something on screen, or back in front of everything.
		hidden = diff >= thickness ? 1.0 : (diff < 0.0 ? 0.0 : hidden);
		if (diff > 0.0 && diff < thickness) {
			// Refine between the last two points.
			vec3 a = pos - stepVec;
			vec3 b = pos;
			for (int j = 0; j < 5; j++) {
				vec3 m = (a + b) * 0.5;
				vec4 mc = gbufferProjection * vec4(m, 1.0);
				vec3 ms = mc.xyz / mc.w * 0.5 + 0.5;
				if (viewPosAt(ms.xy, texture(depthtex0, ms.xy).r).z > m.z) b = m; else a = m;
			}
			vec4 bc = gbufferProjection * vec4(b, 1.0);
			vec2 uv = bc.xy / bc.w * 0.5 + 0.5;
			// The refined point must lie on the surface found, not behind it: a ray passing behind leaves or a trunk
			// would otherwise pick up their colour and smear it down the water.
			float hitDepth = texture(depthtex0, uv).r;
			if (hitDepth >= 1.0 || abs(viewPosAt(uv, hitDepth).z - b.z) > 0.25 + 0.02 * abs(b.z)) {
				hidden = 1.0;
				pos = b;
				continue;
			}
			vec2 edge = smoothstep(vec2(0.0), vec2(0.08), uv) * smoothstep(vec2(1.0), vec2(0.92), uv);
			hit = edge.x * edge.y;
			// A slightly blurred sample: single pixels of cutout leaves would flicker between leaf and hole as the
			// camera moves.
			return mix(fallback, textureLod(colortex0, uv, 1.5).rgb, hit);
		}
		stepVec *= 1.12;
	}
	return fallback;
}
#endif

#ifdef PACK_CLOUDS
// Beta's fast clouds: a flat layer at CLOUD_HEIGHT, one cloud texture pixel per 12 blocks, drifting east.
vec3 clouds(vec3 rgb, vec3 viewPos, float depth) {
	vec3 dir = normalize(mat3(gbufferModelViewInverse) * viewPos);
	if (abs(dir.y) < 1e-4) return rgb;
	float t = (CLOUD_HEIGHT + 0.33 - cameraPosition.y) / dir.y;
	if (t <= 0.0) return rgb;
	if (depth < 1.0 && t > length(viewPos)) return rgb;
	vec2 xz = cameraPosition.xz + dir.xz * t;
	xz.x += frameTimeCounter * 20.0 * 0.03;
	ivec2 cell = ivec2(floor(xz / 12.0)) & 255;
	vec4 c = texelFetch(cloudtex, cell, 0);
	if (c.a < 0.5) return rgb;
	float f = clamp(cos((sunAngle - 0.25) * 6.2831853) * 2.0 + 0.5, 0.0, 1.0);
	vec3 cloud = vec3(f * 0.9 + 0.1, f * 0.9 + 0.1, f * 0.85 + 0.15) * c.rgb;
	cloud *= 1.0 - rainStrength * 0.5;
	// Bottoms seen from below are a little darker, as beta's flat clouds were.
	if (dir.y > 0.0) cloud *= 0.9;
	float alpha = 0.8 * (1.0 - smoothstep(far * 1.2, far * 3.2, t));
	cloud = mix(cloud, fogColor, smoothstep(0.0, far * 3.2, t) * 0.7);
	return mix(rgb, cloud, alpha);
}
#endif

void main() {
	color = texture(colortex0, texcoord);
	vec4 data = texture(colortex2, texcoord);
	float material = data.a;
	float depth = texture(depthtex0, texcoord).r;
	vec3 viewPos = viewPosAt(texcoord, depth);
	vec3 worldN = data.rgb * 2.0 - 1.0;

#ifdef WATER_REFLECTIONS
	if (material > 0.9 && isEyeInWater == 0 && depth < 1.0) {
		vec3 viewN = normalize(mat3(gbufferModelView) * worldN);
		vec2 lm = texture(colortex3, texcoord).rg;
		float skyVis = smoothstep(0.3, 0.95, lm.g);
		vec3 dir = normalize(reflect(normalize(viewPos), viewN));
		vec3 fallback = skyColorFor(dir) * skyVis + color.rgb * 0.6 * (1.0 - skyVis);
		float hit;
		float hidden;
		vec3 refl = reflection(viewPos, viewN, fallback, hit, hidden);
		float cosTheta = clamp(dot(-normalize(viewPos), viewN), 0.0, 1.0);
		float fresnel = 0.04 + 0.96 * pow(1.0 - cosTheta, 5.0);
		// Where the ray went behind something (leaves, a trunk) and found nothing, what it would reflect isn't on
		// screen: the water shows plainly there rather than a patch of sky cut out of the reflected hill.
		float amount = mix(1.0, hit, hidden);
		color.rgb = mix(color.rgb, refl, clamp(0.12 + fresnel * 1.5, 0.0, 1.0) * REFLECTION_STRENGTH * amount);
#ifdef DEBUG_SSR
		color.rgb = vec3(hit, fresnel, skyVis);
#endif
	}
#endif

#ifdef PACK_CLOUDS
	vec3 beforeClouds = color.rgb;
	if (abs(material - MAT_HAND) > 0.05) color.rgb = clouds(color.rgb, viewPos, depth);
	bool cloudCovered = color.rgb != beforeClouds;
#else
	bool cloudCovered = false;
#endif

#if DEBUG_VIEW == 2
	return;
#endif

#ifdef OUTLINES
	// Held items are skipped: the depth there can be the world's behind the hand, which drew its outlines over the item.
	if (material > 0.01 && abs(material - MAT_HAND) > 0.05 && !cloudCovered) {
		bool skip = false;
#ifndef OUTLINE_FOLIAGE
		skip = abs(material - MAT_FOLIAGE) < 0.05;
#endif
		float edge = 0.0;
		if (!skip) {
			vec2 px = OUTLINE_WIDTH / vec2(viewWidth, viewHeight);
			float w0 = invDepth(texcoord);
			float wl = invDepth(texcoord - vec2(px.x, 0.0));
			float wr = invDepth(texcoord + vec2(px.x, 0.0));
			float wd = invDepth(texcoord - vec2(0.0, px.y));
			float wu = invDepth(texcoord + vec2(0.0, px.y));
			// Only the nearer side of a depth step draws the line, so lines stay thin.
			float lap = -min(wl + wr - 2.0 * w0, wd + wu - 2.0 * w0) / w0;
			edge = smoothstep(0.03, 0.08, lap);
			// A corner draws on one side only (against the right and upper neighbours), so its line is one pixel wide.
			vec3 n0 = worldN;
			vec4 right = texture(colortex2, texcoord + vec2(px.x, 0.0));
			vec4 up = texture(colortex2, texcoord + vec2(0.0, px.y));
			float nd = min(abs(right.a - MAT_HAND) < 0.05 ? 1.0 : dot(n0, right.rgb * 2.0 - 1.0),
					abs(up.a - MAT_HAND) < 0.05 ? 1.0 : dot(n0, up.rgb * 2.0 - 1.0));
			edge = max(edge, smoothstep(0.85, 0.6, nd));
		}
		// Fade out where a block gets only a few pixels tall on screen: there a one-block step would be nearly all line,
		// and lines would merge and blink as the camera moves. Also thin out into the fog.
		float blockPx = gbufferProjection[1][1] * viewHeight * 0.5 / max(-viewPos.z, 0.05);
		edge *= smoothstep(OUTLINE_MIN_SIZE * 0.5, OUTLINE_MIN_SIZE, blockPx);
		edge *= 1.0 - smoothstep(far * 0.45, far * 0.9, length(viewPos));
		color.rgb *= 1.0 - OUTLINE_STRENGTH * edge;
	}
#endif
#if DEBUG_VIEW == 1
	// What the pack thinks each pixel is: held item red, plant green, block grey, water blue, mob or item yellow.
	vec3 m = vec3(0.0);
	if (abs(material - MAT_HAND) < 0.05) m = vec3(1.0, 0.0, 0.0);
	else if (abs(material - MAT_OTHER) < 0.05) m = vec3(1.0, 1.0, 0.0);
	else if (abs(material - MAT_FOLIAGE) < 0.05) m = vec3(0.0, 1.0, 0.0);
	else if (abs(material - MAT_SOLID) < 0.05) m = vec3(0.5);
	else if (material > 0.9) m = vec3(0.0, 0.3, 1.0);
	color.rgb = mix(color.rgb, m, 0.6);
#endif
}
