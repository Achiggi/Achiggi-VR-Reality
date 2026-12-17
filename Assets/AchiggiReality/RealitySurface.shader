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
struct appdata {float4 vertex:POSITION; float3 normal:NORMAL; float2 uv:TEXCOORD0; UNITY_VERTEX_INPUT_INSTANCE_ID};
struct v2f {float4 pos:SV_POSITION; float2 uv:TEXCOORD0; float3 world:TEXCOORD1; float3 local:TEXCOORD2; float3 normal:TEXCOORD3; UNITY_VERTEX_OUTPUT_STEREO};
v2f vert(appdata v) {v2f o; UNITY_SETUP_INSTANCE_ID(v); UNITY_INITIALIZE_OUTPUT(v2f,o); UNITY_INITIALIZE_VERTEX_OUTPUT_STEREO(o); o.pos=UnityObjectToClipPos(v.vertex); o.uv=v.uv; o.local=v.vertex.xyz; o.normal=UnityObjectToWorldNormal(v.normal); o.world=mul(unity_ObjectToWorld,v.vertex).xyz; return o;}
fixed4 frag(v2f i):SV_Target {
UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(i);
if(_Editing<0.5) {
float2 g=frac(i.uv*_Cells); float2 d=min(g,1-g);
float grid=1-smoothstep(.02,.07,min(d.x,d.y));
float seen=tex2D(_Mask,i.uv).r;
return fixed4(.04,.65,1, (1-seen)*grid*.72);
}
float3 p=i.local;
float n=frac(sin(dot(floor(p*160),float3(12.9898,78.233,37.719)))*43758.5453);
float ripple=.5+.5*sin(p.x*52+sin(p.z*19)*1.5);
float3 sand=lerp(float3(.65,.48,.28),float3(.95,.83,.57),.65*n+.35*ripple);
float grain=.5+.5*sin(p.x*100+sin(p.z*4)*2+sin(p.y*8));
float3 wood=lerp(float3(.25,.12,.06),float3(.65,.4,.18),grain);
float seam=step(.018,min(frac(p.x*2),frac(p.z*2)));
wood*=lerp(.55,1,seam);
float veins=pow(.5+.5*sin(p.x*17+p.y*11+p.z*19+2*sin(p.z*6+p.y*3)),16);
float3 marble=lerp(float3(.85,.87,.88),float3(.24,.28,.32),veins*.7);
float3 col=_Style<.5?sand:(_Style<1.5?wood:(_Style<2.5?float3(.32,.44,.55):marble));
if(_Kind>.5 && _Kind<1.5) col=_Style<.5?float3(.83,.78,.65):(_Style<1.5?float3(.69,.59,.47):(_Style<2.5?float3(.45,.64,.78):marble));
float light=.8+.2*abs(dot(normalize(i.normal),normalize(float3(.35,.8,.2))));
col*=light;
return fixed4(col,_Kind>1.5?.24:.48);
}
ENDCG
}
}
}