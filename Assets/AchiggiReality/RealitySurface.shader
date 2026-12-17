Shader "Achiggi/RealitySurface" {
Properties {
_Mask ("Reviewed cells", 2D) = "black" {}
_Cells ("Grid resolution", Float) = 24
_Editing ("Design mode", Float) = 0
_Style ("Style", Float) = 0
_Kind ("Surface type", Float) = 0
}
SubShader {
Tags {"Queue"="Transparent" "RenderType"="Transparent"}
Pass {
Cull Off ZWrite Off Blend SrcAlpha OneMinusSrcAlpha
CGPROGRAM
#pragma vertex vert
#pragma fragment frag
#pragma multi_compile_instancing
#include "UnityCG.cginc"
sampler2D _Mask;
float _Cells,_Editing,_Style,_Kind;
struct appdata {float4 vertex:POSITION; float2 uv:TEXCOORD0; UNITY_VERTEX_INPUT_INSTANCE_ID};
struct v2f {float4 pos:SV_POSITION; float2 uv:TEXCOORD0; float3 world:TEXCOORD1; UNITY_VERTEX_OUTPUT_STEREO};
v2f vert(appdata v) {v2f o; UNITY_SETUP_INSTANCE_ID(v); UNITY_INITIALIZE_OUTPUT(v2f,o); UNITY_INITIALIZE_VERTEX_OUTPUT_STEREO(o); o.pos=UnityObjectToClipPos(v.vertex); o.uv=v.uv; o.world=mul(unity_ObjectToWorld,v.vertex).xyz; return o;}
fixed4 frag(v2f i):SV_Target {
UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(i);
if(_Editing<0.5) {
float2 g=frac(i.uv*_Cells); float2 d=min(g,1-g);
float grid=1-smoothstep(.02,.07,min(d.x,d.y));
float seen=tex2D(_Mask,i.uv).r;
return fixed4(.04,.65,1, (1-seen)*grid*.72);
}
float n=frac(sin(dot(floor(i.world*150),float3(12.9898,78.233,37.719)))*43758.5453);
float3 sand=lerp(float3(.65,.48,.28),float3(.95,.83,.57),n);
float grain=.5+.5*sin(i.world.x*100+sin(i.world.z*4)*2);
float3 wood=lerp(float3(.25,.12,.06),float3(.65,.4,.18),grain);
float3 col=_Style<.5?sand:(_Style<1.5?wood:float3(.32,.44,.55));
if(_Kind>.5) col=_Style<.5?float3(.83,.78,.65):(_Style<1.5?float3(.69,.59,.47):float3(.45,.64,.78));
return fixed4(col,.48);
}
ENDCG
}
}
}