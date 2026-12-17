shader_type spatial;
render_mode unshaded, cull_disabled, depth_draw_never, blend_mix, shadows_disabled;
uniform sampler2D review : filter_nearest, repeat_disable;
uniform ivec2 axes = ivec2(0,1);
uniform vec3 bounds_min;
uniform vec3 bounds_size = vec3(1.0);
uniform bool furniture = false;
uniform bool design_mode = false;
uniform bool selected = false;
uniform int style = -1;
uniform float cells = 16.0;
varying vec3 local_pos;
void vertex() {local_pos=VERTEX;}
float hash3(vec3 p) {return fract(sin(dot(p,vec3(127.1,311.7,74.7)))*43758.5453);}
void fragment() {
	vec3 pos = local_pos;
	vec3 normalized_pos = (pos-bounds_min)/max(bounds_size,vec3(0.001));
	vec2 uv = clamp(vec2(normalized_pos[axes.x],normalized_pos[axes.y]),vec2(0.0),vec2(0.99999));
	if (!design_mode) {
		vec2 f=fract(uv*cells);
		float edge=min(min(f.x,1.0-f.x),min(f.y,1.0-f.y));
		float line=1.0-smoothstep(0.025,0.075,edge);
		float mask=1.0-texture(review,uv).r;
		ALBEDO=vec3(0.10,0.74,1.0);
		ALPHA=mask*line*0.68;
	} else {
		float grain=hash3(floor(pos*140.0));
		float wave=0.5+0.5*sin(pos.x*35.0+pos.z*18.0+sin(pos.y*5.0));
		float wood=0.5+0.5*sin(pos.x*105.0+sin(pos.z*5.0)*2.0+sin(pos.y*8.0));
		float vein=pow(0.5+0.5*sin(pos.x*15.0+pos.y*13.0+pos.z*16.0+2.0*sin(pos.z*5.0)),18.0);
		vec3 color=vec3(0.68,0.48,0.29);
		if(style==0){color=mix(vec3(0.56,0.42,0.23),vec3(0.96,0.87,0.65),grain*0.7+wave*0.3);}
		if(style==1){color=mix(vec3(0.21,0.095,0.045),vec3(0.64,0.35,0.17),wood);}
		if(style==2){color=mix(vec3(0.12,0.19,0.26),vec3(0.41,0.60,0.70),0.7+grain*0.25);}
		if(style==3){color=mix(vec3(0.88,0.9,0.91),vec3(0.28,0.32,0.38),vein*0.75);}
		if(style==4){color=vec3(0.26,0.51,0.36)*(0.9+0.1*grain);}
		ALBEDO=mix(color,vec3(0.3,1.0,0.84),selected?0.12:0.0);
		ALPHA=furniture?0.20:0.48;
	}
}
