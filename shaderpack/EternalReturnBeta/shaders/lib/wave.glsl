// Wavy foliage: offsets in blocks for a vertex of a block with the given id.
// midY is at_midBlock.y / 64 (the block's centre minus the vertex): negative for a vertex in the top half.

vec3 waveOffset(int id, vec3 world, float midY, float sky, float time, float rain) {
	vec3 o = vec3(0.0);
#ifdef WAVY_FOLIAGE
	float amp;
	if (id == ID_LEAVES || id == ID_HANGING) {
		amp = 0.035;
	} else if (id == ID_PLANT) {
		if (midY > 0.0) return o;
		amp = 0.09;
	} else if (id == ID_PLANT_UPPER) {
		amp = midY > 0.0 ? 0.09 : 0.16;
	} else {
		return o;
	}
	amp *= WAVE_STRENGTH * smoothstep(0.25, 0.85, sky) * (1.0 + rain);
	float t = time * WAVE_SPEED;
	float phase = world.x * 0.55 + world.z * 0.35;
	o.x = sin(t * 1.7 + phase) + 0.4 * sin(t * 3.1 + world.z * 0.9);
	o.z = cos(t * 1.3 + world.z * 0.5 + world.x * 0.2) * 0.7;
	if (id == ID_LEAVES || id == ID_HANGING) {
		o.y = sin(t * 2.1 + world.x * 0.8 + world.y * 0.6) * 0.4;
	}
	o *= amp;
#endif
	return o;
}
