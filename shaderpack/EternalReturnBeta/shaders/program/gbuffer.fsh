// Shared fragment stage for the world programs (see gbuffer.vsh).

#include "/lib/settings.glsl"
#include "/lib/light.glsl"
#if defined SHADOWS && !defined HAND && (defined TERRAIN || defined WATER || defined ENTITY)
#define SHADOW_SAMPLING
#include "/lib/shadow.glsl"
uniform mat4 gbufferModelViewInverse;
#endif

uniform sampler2D gtexture;
uniform vec3 fogColor;
uniform float fogStart;
uniform float fogEnd;
uniform int fogShape;
uniform float far;
uniform vec4 entityColor;
uniform float alphaTestRef;
uniform vec3 cameraPosition;
uniform vec3 eyePosition;
uniform bool firstPersonCamera;

in vec2 texcoord;
in vec2 lmcoord;
in vec4 glcolor;
in vec3 playerPos;
in vec3 worldNormal;
in vec3 viewNormal;
flat in int blockId;

#if defined WATER
/* RENDERTARGETS: 0,2,3 */
layout(location = 0) out vec4 color;
layout(location = 1) out vec4 data;
layout(location = 2) out vec4 lightData;
#elif defined SKY_TEXTURED || defined WEATHER
/* RENDERTARGETS: 0 */
layout(location = 0) out vec4 color;
#else
/* RENDERTARGETS: 0,2 */
layout(location = 0) out vec4 color;
layout(location = 1) out vec4 data;
#endif

float fogAmount() {
	// The game's fog shape: 0 sphere, 1 cylinder (terrain in vanilla; Nostalgic Tweaks may change it).
	float d = fogShape == 1 ? max(length(playerPos.xz), abs(playerPos.y)) : length(playerPos);
	float start = fogStart;
	float end = fogEnd;
	if (hasCeiling) {
		// The Nether's thick fog (vanilla's distances), which doesn't reach the pack's fog uniforms.
		start = far * 0.05;
		end = min(far, 192.0) * 0.5;
	}
	return clamp((d - start) / max(end - start, 0.001), 0.0, 1.0);
}

void main() {
#if defined BASIC || defined CLOUDS
	// Lines, and Sodium's clouds, have no texture.
	color = glcolor;
#else
	color = texture(gtexture, texcoord) * glcolor;
#endif
	if (color.a < 0.1) discard;

	float material = MAT_NONE;
	vec3 n = worldNormal;
#if defined TERRAIN || defined WATER
	bool foliage = blockId == ID_LEAVES || blockId == ID_PLANT || blockId == ID_PLANT_UPPER || blockId == ID_HANGING;
	material = foliage ? MAT_FOLIAGE : MAT_SOLID;
	if (blockId == ID_WATER) material = MAT_WATER;
#endif
#ifdef ENTITY
	material = MAT_OTHER;
#endif
#ifdef HAND
	material = MAT_HAND;
#endif

#if defined SKY_TEXTURED || defined EMISSIVE || defined CLOUDS
	// Sun, moon, glowing eyes, beacon beams and clouds keep their own brightness.
#else
	float skyFactor = 1.0;
#ifdef SHADOW_SAMPLING
	float strength = shadowStrengthNow();
	if (strength > 0.001 && lmcoord.y > 0.05) {
		vec3 lightDir = normalize(mat3(gbufferModelViewInverse) * shadowLightPosition);
#if defined TERRAIN || defined WATER
		vec3 sn = foliage ? vec3(0.0) : n;
#else
		vec3 sn = n;
#endif
		float lit = shadowLit(playerPos, sn, lightDir);
		skyFactor = 1.0 - strength * (1.0 - lit);
	}
#endif
	vec3 light = worldLight(lmcoord, skyFactor);
#if defined HAND
	// Held items: lit from fixed directions on screen, so they don't darken as the player looks down.
	light *= entityShade(viewNormal);
#elif defined ENTITY
	light *= entityShade(n);
#endif
#if defined TERRAIN || defined WATER
	// The player's own round shadow in first person, which the game only draws in third person (as for mobs: up to two
	// blocks below the feet, fainter the further down).
	if (firstPersonCamera && n.y > 0.5) {
		vec3 world = playerPos + cameraPosition;
		vec3 feet = eyePosition - vec3(0.0, 1.62, 0.0);
		float below = feet.y - world.y;
		float d = length(world.xz - feet.xz) / 0.5;
		if (below > -0.01 && below < 2.0 && d < 1.0) {
			float alpha = (1.0 - below / 2.0) * 0.5 * (1.0 - smoothstep(0.55, 1.0, d));
			light *= 1.0 - alpha;
		}
	}
#endif
	color.rgb *= light;
#endif

#ifdef ENTITY
	color.rgb = mix(color.rgb, entityColor.rgb, entityColor.a);
#endif

#if !defined SKY_TEXTURED && !defined CLOUDS
	color.rgb = mix(color.rgb, fogColor, fogAmount());
#endif

#if !defined SKY_TEXTURED && !defined WEATHER
	data = vec4(n * 0.5 + 0.5, material);
#endif
#ifdef WATER
	lightData = vec4(lmcoord, 0.0, 1.0);
#endif
}
