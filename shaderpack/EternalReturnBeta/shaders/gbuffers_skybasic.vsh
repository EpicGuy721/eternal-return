#version 330 compatibility

out vec4 glcolor;
out float starData;

void main() {
	gl_Position = ftransform();
	glcolor = gl_Color;
	// Stars are drawn white-ish grey with the same colour on every channel.
	starData = float(gl_Color.r == gl_Color.g && gl_Color.g == gl_Color.b && gl_Color.r > 0.0);
}
