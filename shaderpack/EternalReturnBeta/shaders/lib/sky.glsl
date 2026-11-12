// Sky colour seen in a view-space direction: the sky colour overhead fading to the fog colour at the horizon,
// as vanilla's sky shader does.

uniform vec3 skyColor;
uniform vec3 fogColor;
uniform mat4 gbufferModelView;

vec3 skyColorFor(vec3 viewDir) {
	float up = dot(viewDir, gbufferModelView[1].xyz);
	float horizon = 0.06 / (max(up, 0.0) * max(up, 0.0) + 0.06);
	return mix(skyColor, fogColor, horizon);
}
