// Shared vertex stage for the world programs. The including file defines one of:
// TERRAIN, WATER, ENTITY, TEXTURED, BASIC, EMISSIVE, CLOUDS, WEATHER, SKY_TEXTURED.

#include "/lib/settings.glsl"
#include "/lib/wave.glsl"

in vec4 mc_Entity;
in vec4 at_midBlock;

uniform mat4 gbufferModelView;
uniform mat4 gbufferModelViewInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;
uniform float rainStrength;

out vec2 texcoord;
out vec2 lmcoord;
out vec4 glcolor;
out vec3 playerPos;
out vec3 worldNormal;
out vec3 viewNormal;
flat out int blockId;

void main() {
	texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
	lmcoord = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
	glcolor = gl_Color;
	vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
	playerPos = (gbufferModelViewInverse * viewPos).xyz;
	blockId = 0;
#if defined TERRAIN || defined WATER
	blockId = int(mc_Entity.x + 0.5);
#endif
#ifdef TERRAIN
	vec3 offset = waveOffset(blockId, playerPos + cameraPosition, at_midBlock.y / 64.0, lmcoord.y, frameTimeCounter, rainStrength);
	if (offset != vec3(0.0)) {
		playerPos += offset;
		viewPos = gbufferModelView * vec4(playerPos, 1.0);
	}
#endif
	gl_Position = gl_ProjectionMatrix * viewPos;
	viewNormal = normalize(gl_NormalMatrix * gl_Normal);
	worldNormal = normalize(mat3(gbufferModelViewInverse) * viewNormal);
}
