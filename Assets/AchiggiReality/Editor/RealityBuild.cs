using System;
using System.IO;
using System.Linq;
using Meta.XR.MRUtilityKit;
using UnityEditor;
using UnityEditor.SceneManagement;
using UnityEditor.Build;
using UnityEditor.Build.Reporting;
using UnityEngine;
using UnityEngine.Rendering;

namespace AchiggiReality.Editor {
 public static class RealityBuild {
  [MenuItem("Achiggi/Build Quest APK")]
  public static void Build() {
   var scenePath=AssetDatabase.FindAssets("t:Scene").Select(AssetDatabase.GUIDToAssetPath)
    .FirstOrDefault(p=>Path.GetFileNameWithoutExtension(p)=="MRUKBase");
   if(string.IsNullOrEmpty(scenePath)) throw new Exception("Meta MRUKBase scene missing.");
   var scene=EditorSceneManager.OpenScene(scenePath);
   var mesh=UnityEngine.Object.FindFirstObjectByType<EffectMesh>();
   var camera=UnityEngine.Object.FindFirstObjectByType<OVRCameraRig>();
   if(!mesh || !camera) throw new Exception("Expected Meta rig and EffectMesh.");
   foreach(var behaviour in UnityEngine.Object.FindObjectsByType<MonoBehaviour>(FindObjectsInactive.Include,FindObjectsSortMode.None))
    if(behaviour && (behaviour.GetType().Name=="WorldLockTint" || behaviour.GetType().Name=="SceneDebugger")) behaviour.enabled=false;
   var controller=new GameObject("Achiggi Reality").AddComponent<RealityController>();
   controller.effectMesh=mesh;
   controller.head=camera.centerEyeAnchor;
   controller.surfaceShader=Shader.Find("Achiggi/RealitySurface");
   if(!controller.surfaceShader) throw new Exception("Missing RealitySurface shader.");
   // Preserve the upstream XR loader, real-device scene settings and passthrough rig.
   const string outputScene="Assets/AchiggiReality/Reality.unity";
   EditorSceneManager.SaveScene(scene,outputScene);
   EditorBuildSettings.scenes=new[]{new EditorBuildSettingsScene(outputScene,true)};
   var config=OVRProjectConfig.CachedProjectConfig;
   config.insightPassthroughSupport=OVRProjectConfig.FeatureSupport.Required;
   config.anchorSupport=OVRProjectConfig.AnchorSupport.Enabled;
   config.sceneSupport=OVRProjectConfig.FeatureSupport.Required;
   EditorUtility.SetDirty(config);
   PlayerSettings.productName="Achiggi Reality";
   PlayerSettings.companyName="Achiggi";
   PlayerSettings.bundleVersion="0.2.0";
   PlayerSettings.Android.bundleVersionCode=2;
   PlayerSettings.SetApplicationIdentifier(NamedBuildTarget.Android,"com.achiggi.reality");
   PlayerSettings.SetScriptingBackend(NamedBuildTarget.Android,ScriptingImplementation.IL2CPP);
   PlayerSettings.Android.targetArchitectures=AndroidArchitecture.ARM64;
   PlayerSettings.Android.useCustomKeystore=false;
   PlayerSettings.SetUseDefaultGraphicsAPIs(BuildTarget.Android,false);
   PlayerSettings.SetGraphicsAPIs(BuildTarget.Android,new[]{GraphicsDeviceType.Vulkan});
   EditorUserBuildSettings.buildAppBundle=false;
   AssetDatabase.SaveAssets();
   // GameCI mounts the build directory under the repository root.
   var args=Environment.GetCommandLineArgs();
   int pathArg=Array.IndexOf(args,"-customBuildPath");
   string output=pathArg>=0 && pathArg+1<args.Length?args[pathArg+1]:"Build/Android/Achiggi-Reality.apk";
   if(!output.EndsWith(".apk",StringComparison.OrdinalIgnoreCase)) output=Path.Combine(output,"Achiggi-Reality.apk");
   Directory.CreateDirectory(Path.GetDirectoryName(Path.GetFullPath(output)));
   var report=BuildPipeline.BuildPlayer(new BuildPlayerOptions{
    scenes=new[]{outputScene},target=BuildTarget.Android,locationPathName=output,options=BuildOptions.None});
   if(report.summary.result!=BuildResult.Succeeded)throw new Exception("APK build failed: "+report.summary.result);
   Debug.Log("APK: "+output);
  }
 }
}
