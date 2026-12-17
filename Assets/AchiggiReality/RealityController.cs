using System.Collections;
using System.Collections.Generic;
using Meta.XR.MRUtilityKit;
using UnityEngine;

namespace AchiggiReality {
public sealed class RealityController : MonoBehaviour {
 public EffectMesh effectMesh;
 public Transform head;
 public Shader surfaceShader;
 [Range(8,64)] public int resolution=24;
 class Surface {
  public Mesh mesh; public MeshCollider collider; public Renderer renderer;
  public Material material; public Texture2D mask;
  public bool[] valid,seen; public int total,count; public bool dirty;
 }
 readonly List<Surface> surfaces=new List<Surface>();
 readonly Dictionary<Collider,Surface> byCollider=new Dictionary<Collider,Surface>();
 MRUKRoom room; TextMesh status; int res,style; bool editing,clear=true; float nextScan;
 IEnumerator Start(){
  if(!head && Camera.main) head=Camera.main.transform;
  if(!effectMesh || !head || !surfaceShader){ Debug.LogError("Assign EffectMesh, head and shader."); yield break; }
  res=Mathf.Clamp(resolution,8,64);
  var hud=new GameObject("Achiggi status"); hud.transform.SetParent(head,false);
  hud.transform.localPosition=new Vector3(0,-.26f,1.15f);
  status=hud.AddComponent<TextMesh>(); status.anchor=TextAnchor.MiddleCenter;
  status.alignment=TextAlignment.Center; status.fontSize=48; status.characterSize=.015f;
  status.color=Color.white; status.text="ACHIGGI REALITY - loading room";
  while(MRUK.Instance==null || MRUK.Instance.GetCurrentRoom()==null || effectMesh.EffectMeshObjects.Count==0) yield return null;
  Rebuild();
 }
 void Rebuild(){
  DisposeSurfaces(); editing=false; clear=true;
  room=MRUK.Instance.GetCurrentRoom(); if(room==null)return;
  foreach(var pair in effectMesh.EffectMeshObjects){
   var anchor=pair.Key; var go=pair.Value.effectMeshGO;
   if(anchor.Room!=room || !go)continue;
   var renderer=go.GetComponent<Renderer>(); var filter=go.GetComponent<MeshFilter>();
   if(!renderer || !filter || !filter.sharedMesh)continue;
   var label=anchor.Label.ToString().ToUpperInvariant();
   int kind=label=="FLOOR"?0:label=="WALL_FACE"?1:-1;
   renderer.enabled=false;
   if(kind<0)continue;
   var mesh=Instantiate(filter.sharedMesh); var verts=mesh.vertices; var b=mesh.bounds;
   if(verts.Length==0){Destroy(mesh);continue;}
   int a=0,c=1;
   if(b.size.z<=b.size.x && b.size.z<=b.size.y){a=0;c=1;}
   else if(b.size.y<=b.size.x){a=0;c=2;}else{a=1;c=2;}
   var uv=new Vector2[verts.Length];
   for(int i=0;i<uv.Length;i++)uv[i]=new Vector2(Mathf.InverseLerp(b.min[a],b.max[a],verts[i][a]),Mathf.InverseLerp(b.min[c],b.max[c],verts[i][c]));
   mesh.uv=uv;
   var child=new GameObject("Reality surface"); child.transform.SetParent(go.transform,false);
   child.AddComponent<MeshFilter>().sharedMesh=mesh;
   var r=child.AddComponent<MeshRenderer>(); r.enabled=false;
   var col=child.AddComponent<MeshCollider>(); col.sharedMesh=mesh;
   var tex=new Texture2D(res,res,TextureFormat.RGBA32,false,true);
   tex.filterMode=FilterMode.Point;tex.wrapMode=TextureWrapMode.Clamp;
   var mat=new Material(surfaceShader);mat.SetTexture("_Mask",tex);mat.SetFloat("_Cells",res);mat.SetFloat("_Kind",kind);r.sharedMaterial=mat;
   var s=new Surface{mesh=mesh,collider=col,renderer=r,material=mat,mask=tex,valid=new bool[res*res],seen=new bool[res*res]};
   var tris=mesh.triangles;
   for(int y=0;y<res;y++)for(int x=0;x<res;x++){
    var p=new Vector2((x+.5f)/res,(y+.5f)/res);
    for(int t=0;t<tris.Length;t+=3)if(Inside(p,uv[tris[t]],uv[tris[t+1]],uv[tris[t+2]])){s.valid[y*res+x]=true;s.total++;break;}
    tex.SetPixel(x,y,Color.black);
   }
   tex.Apply(false);
   if(s.total==0){child.SetActive(false);Destroy(child);Destroy(mesh);Destroy(mat);Destroy(tex);continue;}
   surfaces.Add(s);byCollider.Add(col,s);
  }
  clear=false;
 }
 static float Cross(Vector2 a,Vector2 b)=>a.x*b.y-a.y*b.x;
 static bool Inside(Vector2 p,Vector2 a,Vector2 b,Vector2 c){
  if(Mathf.Abs(Cross(b-a,c-a))<1e-8f)return false;
  float x=Cross(b-a,p-a),y=Cross(c-b,p-b),z=Cross(a-c,p-c);
  return (x>=-1e-6f&&y>=-1e-6f&&z>=-1e-6f)||(x<=1e-6f&&y<=1e-6f&&z<=1e-6f);
 }
 void Update(){
  if(!status || MRUK.Instance==null)return;
  bool locked=MRUK.Instance.IsWorldLockActive;
  if(!locked || MRUK.Instance.GetCurrentRoom()!=room){
   clear=true;Hide();status.text="Tracking changed. Y: reload";
   if(locked && OVRInput.GetDown(OVRInput.Button.Four))Rebuild();
   return;
  }
  if(OVRInput.GetDown(OVRInput.Button.Two))clear=!clear;
  if(OVRInput.GetDown(OVRInput.Button.Four))Rebuild();
  if(OVRInput.GetDown(OVRInput.Button.Three))style=(style+1)%3;
  int total=0,seen=0;
  foreach(var s in surfaces){total+=s.total;seen+=s.count;}
  if(!clear && OVRInput.GetDown(OVRInput.Button.One)&&total>0&&seen==total)editing=!editing;
  if(!editing&&!clear&&Time.unscaledTime>=nextScan){
   nextScan=Time.unscaledTime+.12f;
   for(int y=-2;y<=2;y++)for(int x=-3;x<=3;x++){
    var direction=(head.forward+head.right*x*.13f+head.up*y*.13f).normalized;
    var hits=Physics.RaycastAll(head.position,direction,5f,~0,QueryTriggerInteraction.Ignore);
    System.Array.Sort(hits,(a,b)=>a.distance.CompareTo(b.distance));
    foreach(var hit in hits){
     if(!byCollider.TryGetValue(hit.collider,out var s)){
      if(System.Array.Exists(hits,h=>byCollider.ContainsKey(h.collider)&&Mathf.Abs(h.distance-hit.distance)<.015f))continue;
      break;
     }
     var uv=hit.textureCoord;
     int ix=Mathf.Clamp((int)(uv.x*res),0,res-1),iy=Mathf.Clamp((int)(uv.y*res),0,res-1);
     int idx=iy*res+ix;
     if(s.valid[idx]&&!s.seen[idx]){s.seen[idx]=true;s.count++;seen++;s.mask.SetPixel(ix,iy,Color.white);s.dirty=true;}
     break;
    }
   }
  }
  foreach(var s in surfaces){
   if(s.dirty){s.mask.Apply(false);s.dirty=false;}
   if(s.renderer){s.renderer.enabled=!clear;s.material.SetFloat("_Editing",editing?1:0);s.material.SetFloat("_Style",style);}
  }
  status.text=clear?"PASSTHROUGH | B: resume":total==0?"No room surfaces. Check Space Setup.":editing?"ACHIGGI REALITY | X: design | B: original":$"ROOM REVIEW {100*seen/total}%\n{seen}/{total} cells | B: original";
 }
 void Hide(){foreach(var s in surfaces)if(s.renderer)s.renderer.enabled=false;}
 void DisposeSurfaces(){
  foreach(var s in surfaces){if(s.collider){s.collider.gameObject.SetActive(false);Destroy(s.collider.gameObject);}Destroy(s.mesh);Destroy(s.material);Destroy(s.mask);}
  surfaces.Clear();byCollider.Clear();
 }
 void OnApplicationPause(bool paused){if(paused){clear=true;Hide();}}
 void OnDestroy(){DisposeSurfaces();if(status)Destroy(status.gameObject);}
}
}
