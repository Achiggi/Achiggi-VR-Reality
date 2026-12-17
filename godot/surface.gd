extends StaticBody3D

const GRID = 16
const SURFACE_SHADER = preload("res://surface.gdshader")
const PLANES = ["FLOOR", "WALL_FACE", "CEILING"]
const FURNITURE = ["TABLE", "COUCH", "BED", "STORAGE", "SEAT", "OTHER"]
var category := ""
var uuid := ""
var mesh_view: MeshInstance3D
var mat: ShaderMaterial
var image: Image
var texture: ImageTexture
var axis_a := 0
var axis_b := 1
var bounds := AABB()
var count := 0
var valid_count := 0
var is_plane := false
var valid := PackedByteArray()
var seen := PackedByteArray()
var style := -1

func setup_scene(entity):
	uuid = str(entity.uuid)
	var labels: PackedStringArray = entity.get_semantic_labels()
	for label in labels:
		var s := label.to_upper()
		if s in PLANES or s in FURNITURE:
			category = s
			break
	# All mapped objects can block gaze rays, but only known safe semantic surfaces are decorated.
	if "GLOBAL_MESH" in labels:
		return
	var col = entity.create_collision_shape()
	if col:
		add_child(col)
		collision_layer = 1
	if category.is_empty():
		return
	mesh_view = entity.create_mesh_instance()
	if not mesh_view or not mesh_view.mesh:
		return
	add_child(mesh_view)
	mesh_view.hide()
	is_plane = category in PLANES
	bounds = mesh_view.mesh.get_aabb()
	var size := bounds.size
	if size.x <= size.y and size.x <= size.z:
		axis_a = 1
		axis_b = 2
	elif size.y <= size.z:
		axis_a = 0
		axis_b = 2
	var axes := Vector2i(axis_a, axis_b)
	image = Image.create(GRID, GRID, false, Image.FORMAT_RGBA8)
	image.fill(Color.BLACK)
	valid.resize(GRID * GRID)
	seen.resize(GRID * GRID)
	if is_plane:
		for y in range(GRID):
			for x in range(GRID):
				var i := y*GRID+x
				var p := Vector2((x+0.5)/GRID,(y+0.5)/GRID)
				if _inside_mesh(p):
					valid[i] = 1
					valid_count += 1
				else:
					image.set_pixel(x,y,Color.WHITE)
	texture = ImageTexture.create_from_image(image)
	mat = ShaderMaterial.new()
	mat.shader = SURFACE_SHADER
	mat.set_shader_parameter("review",texture)
	mat.set_shader_parameter("axes",axes)
	mat.set_shader_parameter("bounds_min",bounds.position)
	mat.set_shader_parameter("bounds_size",bounds.size)
	mat.set_shader_parameter("furniture",not is_plane)
	mat.set_shader_parameter("cells",float(GRID))
	mesh_view.material_override = mat
	add_to_group("reality_surfaces")

func _uv(p: Vector3) -> Vector2:
	return Vector2((p[axis_a]-bounds.position[axis_a])/maxf(bounds.size[axis_a],0.001),(p[axis_b]-bounds.position[axis_b])/maxf(bounds.size[axis_b],0.001))

func _inside_mesh(p: Vector2) -> bool:
	# Project each triangle to the scan plane; cells in holes are not counted.
	var faces: PackedVector3Array = mesh_view.mesh.get_faces()
	for i in range(0, faces.size(), 3):
		if _point_in_triangle(p,_uv(faces[i]),_uv(faces[i+1]),_uv(faces[i+2])):
			return true
	return false

func _point_in_triangle(p: Vector2, a: Vector2, b: Vector2, c: Vector2) -> bool:
	if absf((b-a).cross(c-a)) < 0.00000001:
		return false
	var x := (b-a).cross(p-a)
	var y := (c-b).cross(p-b)
	var z := (a-c).cross(p-c)
	return (x>=-0.000001 and y>=-0.000001 and z>=-0.000001) or (x<=0.000001 and y<=0.000001 and z<=0.000001)

func review_point(point: Vector3) -> bool:
	if not is_plane or not mesh_view or not mat:
		return false
	var uv := _uv(mesh_view.to_local(point))
	var x := clampi(int(uv.x*GRID),0,GRID-1)
	var y := clampi(int(uv.y*GRID),0,GRID-1)
	var changed := false
	for yy in range(maxi(y-1,0),mini(y+2,GRID)):
		for xx in range(maxi(x-1,0),mini(x+2,GRID)):
			var i := yy*GRID+xx
			if valid[i] and not seen[i]:
				seen[i]=1
				count+=1
				image.set_pixel(xx,yy,Color.WHITE)
				changed=true
	if changed:
		texture.update(image)
	return changed

func display_mode(mode: int, selected: bool) -> void:
	if not mesh_view or not mat:
		return
	mesh_view.visible = (mode==0 and is_plane) or (mode==1 and style>=0)
	mat.set_shader_parameter("design_mode",mode==1)
	mat.set_shader_parameter("style",style)
	mat.set_shader_parameter("selected",selected)
