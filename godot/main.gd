extends Node3D
const SURFACE = preload("res://surface.tscn")
const THEMES = ["Sand","Holz","Ocean","Marmor","Wald"]
const SAVE = "user://reality_designs.cfg"
@onready var head: XRCamera3D = $Origin/Head
@onready var left: XRController3D = $Origin/Left
@onready var right: XRController3D = $Origin/Right
var xr: XRInterface
var manager: Node
var hud: Label3D
var mode := 2
var focused := false
var mr_ready := false
var next_review := 0.0
var selected: Node3D
var design := ConfigFile.new()
var notice := "Warte auf Raumdaten ..."
var capturing := false
var env: Environment
var selection_mark: MeshInstance3D

func _ready():
	design.load(SAVE)
	xr=XRServer.find_interface("OpenXR")
	if not xr or not xr.is_initialized() or not ClassDB.class_exists("OpenXRFbSceneManager"):
		_show_fallback()
		return
	get_viewport().use_xr = true
	get_viewport().transparent_bg = true
	DisplayServer.window_set_vsync_mode(DisplayServer.VSYNC_DISABLED)
	env=Environment.new()
	env.background_mode=Environment.BG_COLOR
	env.background_color=Color(0,0,0,0)
	var we:=WorldEnvironment.new()
	we.environment=env
	add_child(we)
	hud=Label3D.new()
	hud.font_size=42
	hud.pixel_size=0.00135
	hud.outline_size=9
	hud.modulate=Color(0.86,1.0,0.98)
	hud.position=Vector3(0,-0.27,-1.05)
	hud.no_depth_test=true
	head.add_child(hud)
	hud.text="ACHIGGI REALITY\nStarte Mixed Reality ..."
	left.button_pressed.connect(_left_button)
	right.button_pressed.connect(_right_button)
	xr.session_begun.connect(_session_begun)
	xr.session_focussed.connect(_focus_on)
	xr.session_visible.connect(_focus_off)
	xr.session_stopping.connect(_focus_off)
	xr.pose_recentered.connect(_focus_off)
	manager = ClassDB.instantiate("OpenXRFbSceneManager")
	manager.set("auto_create",true)
	manager.set("default_scene",SURFACE)
	manager.connect("openxr_fb_scene_data_missing",_missing)
	manager.connect("openxr_fb_scene_capture_completed",_capture_completed)
	manager.connect("openxr_fb_scene_anchor_created",_anchor_created)
	$Origin.add_child(manager)

func _session_begun():
	if XRInterface.XR_ENV_BLEND_MODE_ALPHA_BLEND in xr.get_supported_environment_blend_modes():
		xr.environment_blend_mode=XRInterface.XR_ENV_BLEND_MODE_ALPHA_BLEND
		mr_ready=true
		mode=0
		notice="Umschauen zum Raum-Check"
	else:
		mr_ready=false
		notice="Passthrough nicht verfügbar. App beenden."
	_apply_mode()

func _focus_on():
	focused=true
	_apply_mode()

func _focus_off():
	focused=false
	mode=2
	_apply_mode()

func _missing():
	notice="Keine Raumdaten. Drücke Y zum Scannen."

func _capture():
	if not manager or not mr_ready or capturing:
		return
	mode=2
	_apply_mode()
	capturing=manager.call("request_scene_capture")
	notice="Meta Space Setup ..." if capturing else "Raumscan konnte nicht gestartet werden."

func _capture_completed(success: bool):
	capturing=false
	selected=null
	if success:
		manager.call("remove_scene_anchors")
		manager.call("create_scene_anchors")
		mode=0
		notice="Raum neu geladen"
	else:
		notice="Raumscan abgebrochen. Y: erneut starten."
	_apply_mode()

func _anchor_created(node, _entity):
	if is_instance_valid(node) and node.is_in_group("reality_surfaces"):
		node.style=int(design.get_value("surfaces",node.uuid,-1))
		node.style=clampi(node.style,-1,THEMES.size()-1)
		node.display_mode(mode if focused and mr_ready else 2,false)

func _ray(from: Vector3, dir: Vector3) -> Dictionary:
	var query := PhysicsRayQueryParameters3D.create(from,from+dir*6.0,1)
	query.hit_back_faces=true
	return get_world_3d().direct_space_state.intersect_ray(query)

func _physics_process(delta: float):
	if not is_instance_valid(hud):
		return
	var active := focused and mr_ready and not capturing
	if active and mode==0:
		next_review-=delta
		if next_review<=0:
			next_review=0.13
			var basis:=head.global_basis
			for y in range(-2,3):
				for x in range(-3,4):
					var direction:=(-basis.z+basis.x*x*0.16+basis.y*y*0.16).normalized()
					var hit:=_ray(head.global_position,direction)
					if not hit.is_empty() and hit.collider.has_method("review_point"):
						hit.collider.review_point(hit.position)
	var total:=0
	var seen:=0
	for s in get_tree().get_nodes_in_group("reality_surfaces"):
		total+=s.valid_count
		seen+=s.count
	var pct:=int(round(100.0*seen/maxi(total,1)))
	if not mr_ready:
		hud.text="ACHIGGI REALITY\n"+notice
	elif capturing or total==0:
		hud.text="ACHIGGI REALITY\n"+notice+"\nY  Raum scannen"
	elif mode==2:
		hud.text="REALITÄT · Original\nB  Vorschau anzeigen   Y  Raum scannen"
	elif mode==0:
		hud.text="RAUM-CHECK  %d%%\n%d / %d Felder · Umschauen\nA  Design öffnen   B  Original   Y  Scan"%[pct,seen,total]
	else:
		var label: String="Fläche auswählen"
		if is_instance_valid(selected):
			label=selected.category+" · "+(THEMES[selected.style] if selected.style>=0 else "Original")
		hud.text="DESIGN STUDIO\n"+label+"\nTrigger  Material wechseln   X  alle Flächen\nA  Raster   B  Original   Y  Scan"

func _apply_mode():
	var safe_mode:=mode if focused and mr_ready and not capturing else 2
	for s in get_tree().get_nodes_in_group("reality_surfaces"):
		s.display_mode(safe_mode,s==selected)

func _right_button(action: String):
	if not focused or not mr_ready or capturing:
		return
	match action:
		"by_button":
			mode=0 if mode==2 else 2
			_apply_mode()
		"ax_button":
			mode=1 if mode!=1 else 0
			_apply_mode()
		"trigger_click":
			if mode!=1:
				return
			var hit:=_ray(right.global_position,-right.global_basis.z)
			if not hit.is_empty() and hit.collider.is_in_group("reality_surfaces"):
				selected=hit.collider
				selected.style=(selected.style+2)%(THEMES.size()+1)-1
				design.set_value("surfaces",selected.uuid,selected.style)
				design.save(SAVE)
				_apply_mode()

func _left_button(action: String):
	if not focused or not mr_ready:
		return
	match action:
		"by_button","menu_button":
			_capture()
		"ax_button":
			if mode==1:
				var all_style:=0
				if is_instance_valid(selected):
					all_style=(selected.style+2)%(THEMES.size()+1)-1
				else:
					all_style=(int(design.get_value("room","style",-1))+2)%(THEMES.size()+1)-1
				design.set_value("room","style",all_style)
				for s in get_tree().get_nodes_in_group("reality_surfaces"):
					s.style=all_style
					design.set_value("surfaces",s.uuid,all_style)
				design.save(SAVE)
				selected=null
				_apply_mode()

func _notification(what: int):
	if what==NOTIFICATION_APPLICATION_PAUSED or what==NOTIFICATION_APPLICATION_FOCUS_OUT:
		_focus_off()

func _show_fallback():
	var layer:=CanvasLayer.new()
	add_child(layer)
	var bg:=ColorRect.new()
	bg.color=Color("#101825")
	bg.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	layer.add_child(bg)
	var center:=CenterContainer.new()
	center.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	layer.add_child(center)
	var box:=VBoxContainer.new()
	box.add_theme_constant_override("separation",18)
	center.add_child(box)
	for line in ["ACHIGGI REALITY","Quest 3 / Quest 3S erforderlich","Mixed Reality benötigt OpenXR und Meta-Raumdaten.\nAuf einem Smartphone ist kein echter Raumscan verfügbar."]:
		var title:=Label.new()
		title.text=line
		title.horizontal_alignment=HORIZONTAL_ALIGNMENT_CENTER
		title.add_theme_font_size_override("font_size",32 if box.get_child_count()==0 else 20)
		box.add_child(title)
	var button:=Button.new()
	button.text="Beenden"
	button.pressed.connect(func():get_tree().quit())
	box.add_child(button)
