#version 330 compatibility

#include "/lib/settings.glsl"
#include "/lib/wave.glsl"
#include "/lib/shadow.glsl"

in vec4 mc_Entity;
in vec4 at_midBlock;

uniform mat4 shadowModelView;
uniform mat4 shadowModelViewInverse;
uniform vec3 cameraPosition;
uniform float frameTimeCounter;
uniform float rainStrength;

out vec2 texcoord;
out vec4 glcolor;

void main() {
	texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
	glcolor = gl_Color;
	vec4 viewPos = gl_ModelViewMatrix * gl_Vertex;
	int id = int(mc_Entity.x + 0.5);
#ifndef LEAF_SHADOWS
	// Leaves already shade the ground below them in beta's way (they block sky light), so by default they cast no
	// sun shadow too, which drew a second, offset shadow beside that shade.
	if (id == ID_LEAVES) {
		gl_Position = vec4(-10.0);
		return;
	}
#endif
	if (id == ID_WATER) {
		gl_Position = vec4(-10.0);
		return;
	}
	vec3 playerPos = (shadowModelViewInverse * viewPos).xyz;
	vec2 lm = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
	vec3 offset = waveOffset(id, playerPos + cameraPosition, at_midBlock.y / 64.0, lm.y, frameTimeCounter, rainStrength);
	if (offset != vec3(0.0)) {
		viewPos = shadowModelView * vec4(playerPos + offset, 1.0);
	}
	vec4 clip = gl_ProjectionMatrix * viewPos;
	clip.xyz = distortShadow(clip.xyz);
	gl_Position = clip;
}
