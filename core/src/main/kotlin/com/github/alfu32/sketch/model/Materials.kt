package com.github.alfu32.sketch.model

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import com.badlogic.gdx.utils.JsonWriter
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A Meshcraft-compatible material. The catalog lives in the document extras as
 * `meshcraftMaterials`; faces and segments reference it with `meshcraftMaterialId`.
 * Fields this build does not edit (procedural programs, unknown members) stay in [raw] and are
 * written back unchanged.
 */
class Material(
    val id: String,
    var name: String,
    var red: Int = 255,
    var green: Int = 255,
    var blue: Int = 255,
    var alpha: Int = 255,
    var shadingType: String = "phong",
    var texturePath: String? = null,
    var textureScaleU: Float = 1f,
    var textureScaleV: Float = 1f,
    var textureOffsetU: Float = 0f,
    var textureOffsetV: Float = 0f,
    var textureTint: Float = 0f,
    var roughness: Float? = null,
    var metallic: Float? = null,
    internal var raw: JsonValue? = null
) {
    /** Shader materials (grass, brick, glass...) need the shader support tracked in issue #6. */
    val isProcedural: Boolean get() = raw?.has("procedural") == true

    fun color(): Color = Color(red / 255f, green / 255f, blue / 255f, alpha / 255f)

    fun setColor(color: Color) {
        red = (color.r * 255f).roundToInt().coerceIn(0, 255)
        green = (color.g * 255f).roundToInt().coerceIn(0, 255)
        blue = (color.b * 255f).roundToInt().coerceIn(0, 255)
        alpha = (color.a * 255f).roundToInt().coerceIn(0, 255)
    }

    fun hasTexture(): Boolean = !texturePath.isNullOrBlank()

    fun copy(id: String = this.id, name: String = this.name): Material = Material(
        id, name, red, green, blue, alpha, shadingType, texturePath, textureScaleU, textureScaleV,
        textureOffsetU, textureOffsetV, textureTint, roughness, metallic, raw?.let { MaterialJson.deepCopy(it) }
    )

    /** True when the visible properties match, ignoring [raw]. */
    fun sameLook(other: Material): Boolean =
        name == other.name && red == other.red && green == other.green && blue == other.blue &&
            alpha == other.alpha && shadingType == other.shadingType && texturePath == other.texturePath &&
            same(textureScaleU, other.textureScaleU) && same(textureScaleV, other.textureScaleV) &&
            same(textureOffsetU, other.textureOffsetU) && same(textureOffsetV, other.textureOffsetV) &&
            same(textureTint, other.textureTint) && pbrKey() == other.pbrKey()

    private fun same(a: Float, b: Float) = abs(a - b) < 1e-6f

    private fun pbrKey(): Pair<Float, Float>? =
        if (roughness == null && metallic == null) null else Pair(roughness ?: 0.6f, metallic ?: 0f)
}

object MaterialJson {
    private val reader = JsonReader()

    /** A float as the shortest decimal that reads back to it, so files do not fill with 0.699999988. */
    fun num(value: Float): Double = value.toString().toDouble()

    fun deepCopy(value: JsonValue): JsonValue =
        reader.parse(value.toJson(JsonWriter.OutputType.json))

    fun read(json: JsonValue): Material? {
        val id = json.getString("id", "").takeIf { it.isNotBlank() } ?: return null
        val color = json.get("color")
        val pbr = json.get("pbr")
        val path = json.get("texturePath")?.takeIf { it.isString }?.asString()?.takeIf { it.isNotBlank() }
        return Material(
            id = id,
            name = json.getString("name", id),
            red = color?.getInt("red", 255) ?: 255,
            green = color?.getInt("green", 255) ?: 255,
            blue = color?.getInt("blue", 255) ?: 255,
            alpha = color?.getInt("alpha", 255) ?: 255,
            shadingType = json.getString("shadingType", "phong"),
            texturePath = path,
            textureScaleU = json.getFloat("textureScaleU", 1f),
            textureScaleV = json.getFloat("textureScaleV", 1f),
            textureOffsetU = json.getFloat("textureOffsetU", 0f),
            textureOffsetV = json.getFloat("textureOffsetV", 0f),
            textureTint = json.getFloat("textureTint", 0f),
            roughness = pbr?.getFloat("roughness", 0.6f),
            metallic = pbr?.getFloat("metallic", 0f),
            raw = deepCopy(json)
        )
    }

    fun write(material: Material): JsonValue {
        val node = material.raw?.let { deepCopy(it) } ?: JsonValue(JsonValue.ValueType.`object`)
        fun put(name: String, value: JsonValue) {
            node.remove(name)
            node.addChild(name, value)
        }
        put("id", JsonValue(material.id))
        put("name", JsonValue(material.name))
        put("color", JsonValue(JsonValue.ValueType.`object`).also { color ->
            color.addChild("red", JsonValue(material.red.toLong()))
            color.addChild("green", JsonValue(material.green.toLong()))
            color.addChild("blue", JsonValue(material.blue.toLong()))
            color.addChild("alpha", JsonValue(material.alpha.toLong()))
        })
        put("shadingType", JsonValue(material.shadingType))
        put("texturePath", material.texturePath?.let { JsonValue(it) } ?: JsonValue(JsonValue.ValueType.nullValue))
        put("textureScaleU", JsonValue(MaterialJson.num(material.textureScaleU)))
        put("textureScaleV", JsonValue(MaterialJson.num(material.textureScaleV)))
        // Meshcraft omits these when zero; keep files identical to what it would write.
        listOf(
            "textureOffsetU" to material.textureOffsetU,
            "textureOffsetV" to material.textureOffsetV,
            "textureTint" to material.textureTint
        ).forEach { (name, value) ->
            node.remove(name)
            if (value != 0f) node.addChild(name, JsonValue(num(value)))
        }
        node.remove("pbr")
        if (material.roughness != null || material.metallic != null) {
            node.addChild("pbr", JsonValue(JsonValue.ValueType.`object`).also { pbr ->
                pbr.addChild("roughness", JsonValue(num(material.roughness ?: 0.6f)))
                pbr.addChild("metallic", JsonValue(num(material.metallic ?: 0f)))
            })
        }
        return node
    }
}

/** Reads and edits the material catalog and the face/segment bindings stored in the scene extras. */
class MaterialCatalog(private val scene: GroupScene) {
    companion object {
        const val CATALOG_KEY = "meshcraftMaterials"
        const val PALETTE_KEY = "meshcraftPaletteVersion"
        const val MATERIAL_ID_KEY = "meshcraftMaterialId"
        const val LIBRARY_PREFIX = "library."

        private val palette: List<Pair<String, Long>> = listOf(
            "ansi-black" to 0x000000ffL, "ansi-red" to 0x800000ffL, "ansi-green" to 0x008000ffL,
            "ansi-yellow" to 0x808000ffL, "ansi-blue" to 0x000080ffL, "ansi-magenta" to 0x800080ffL,
            "ansi-cyan" to 0x008080ffL, "ansi-grey" to 0xc0c0c0ffL, "ansi-dark-grey" to 0x808080ffL,
            "ansi-bright-red" to 0xff0000ffL, "ansi-bright-green" to 0x00ff00ffL,
            "ansi-bright-yellow" to 0xffff00ffL, "ansi-bright-blue" to 0x0000ffffL,
            "ansi-bright-magenta" to 0xff00ffffL, "ansi-bright-cyan" to 0x00ffffffL,
            "ansi-white" to 0xffffffffL, "smoke-white" to 0xedededffL,
            "smoke-grey" to 0xd6d6d6ffL, "side-grey" to 0xe0e0e0ffL, "glass" to 0xb8d6f266L
        )

        fun defaultPalette(): List<Material> = palette.map { (id, rgba) ->
            Material(id, id, ((rgba shr 24) and 0xff).toInt(), ((rgba shr 16) and 0xff).toInt(), ((rgba shr 8) and 0xff).toInt(), (rgba and 0xff).toInt())
        }
    }

    /** Changes whenever the catalog is replaced (edit, undo, load), so views can refresh cheaply. */
    fun stamp(): Any? = scene.extensions.value(SceneExtensions.DOC, CATALOG_KEY)

    fun materials(): List<Material> {
        val array = scene.extensions.value(SceneExtensions.DOC, CATALOG_KEY)
        val result = mutableListOf<Material>()
        if (array != null && array.isArray) {
            array.forEach { item -> MaterialJson.read(item)?.let { result += it } }
        } else {
            result += Material("default", "Default")
        }
        if (scene.extensions.value(SceneExtensions.DOC, PALETTE_KEY) == null) {
            defaultPalette().forEach { entry -> if (result.none { it.id == entry.id }) result += entry }
        }
        return result
    }

    fun get(id: String?): Material? = id?.let { wanted -> materials().firstOrNull { it.id == wanted } }

    private fun store(list: List<Material>) {
        val array = JsonValue(JsonValue.ValueType.array)
        list.forEach { array.addChild(MaterialJson.write(it)) }
        scene.extensions.put(SceneExtensions.DOC, CATALOG_KEY, array)
        scene.extensions.put(SceneExtensions.DOC, PALETTE_KEY, JsonValue(1L))
    }

    /** Adds or replaces the material with the same id. Returns true when something changed. */
    fun put(material: Material): Boolean {
        val list = materials().toMutableList()
        val index = list.indexOfFirst { it.id == material.id }
        if (index >= 0) {
            if (list[index].sameLook(material)) return false
            list[index] = material
        } else {
            list += material
        }
        store(list)
        return true
    }

    fun uniqueId(base: String): String {
        val taken = materials().map { it.id }.toSet()
        val slug = base.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "material" }
        if (slug !in taken) return slug
        var n = 2
        while ("$slug-$n" in taken) n++
        return "$slug-$n"
    }

    fun usedIds(): Set<String> {
        val used = hashSetOf<String>()
        scene.allPrototypes().forEach { proto ->
            proto.faceStore.getTriangles().forEach { boundId(proto.id, it.id, true)?.let(used::add) }
            proto.lineStore.getSegments().forEach { boundId(proto.id, it.id, false)?.let(used::add) }
        }
        materials().forEach { m ->
            m.raw?.get("procedural")?.getString("baseMaterial", null)?.let(used::add)
        }
        return used
    }

    /** Removes catalog materials nothing refers to, keeping the Meshcraft default palette. */
    fun deleteUnused(): Int {
        val used = usedIds()
        val keep = palette.map { it.first }.toSet() + "default"
        val list = materials()
        val kept = list.filter { it.id in used || it.id in keep }
        if (kept.size == list.size) return 0
        store(kept)
        return list.size - kept.size
    }

    fun delete(id: String): Boolean {
        val list = materials()
        val kept = list.filter { it.id != id }
        if (kept.size == list.size) return false
        store(kept)
        return true
    }

    private fun boundId(protoId: String, id: String, face: Boolean): String? {
        val scope = if (face) SceneExtensions.face(protoId, id) else SceneExtensions.segment(protoId, id)
        return scene.extensions.value(scope, MATERIAL_ID_KEY)?.takeIf { it.isString }?.asString()
    }

    fun faceMaterialId(protoId: String, faceId: String): String? = boundId(protoId, faceId, true)

    /**
     * Binds the selected edges and faces of the active group to [material] and gives the faces its
     * color. Returns the number of elements changed.
     */
    fun applyToSelection(material: Material): Int {
        val group = scene.activeGroup()
        val color = material.color()
        var count = 0
        val protoId = group.prototype.id
        val bindIds = group.faceStoreOverride == null && group.lineStoreOverride == null
        val faces = group.faceStore.getSelected().toList()
        val edges = group.lineStore.getSelected().toList()
        if (bindIds) {
            faces.forEach { scene.extensions.put(SceneExtensions.face(protoId, it.id), MATERIAL_ID_KEY, JsonValue(material.id)) }
            edges.forEach { scene.extensions.put(SceneExtensions.segment(protoId, it.id), MATERIAL_ID_KEY, JsonValue(material.id)) }
        }
        count += edges.size
        if (faces.isNotEmpty()) count += group.faceStore.paintSelected(color)
        return count
    }

    /** Repaints every face bound to [material], after the material's color was edited. */
    fun recolorBoundFaces(material: Material): Int {
        val color = material.color()
        var count = 0
        scene.allPrototypes().forEach { proto ->
            val bound = proto.faceStore.getTriangles().filter { boundId(proto.id, it.id, true) == material.id }
            if (bound.isEmpty()) return@forEach
            proto.faceStore.withChangeSuppressed { bound.forEach { proto.faceStore.paintTriangle(it, color) } }
            proto.faceStore.notifyBulkLoadComplete()
            count += bound.size
        }
        return count
    }
}

/** The ready-made materials that ship with the app (the plain colors of Meshcraft's library). */
object MaterialLibrary {
    class Section(val id: String, val title: String, val materials: List<Material>)

    private val hues = listOf(
        Triple("red", "Red", 0f), Triple("orange", "Orange", 30f), Triple("yellow", "Yellow", 60f),
        Triple("green", "Green", 120f), Triple("cyan", "Cyan", 180f), Triple("blue", "Blue", 240f),
        Triple("magenta", "Magenta", 300f), Triple("fuchsia", "Fuchsia", 330f)
    )

    /** HSL to 8-bit RGB, as in Meshcraft; hue in degrees, saturation and lightness 0..1. */
    fun hsl(hue: Float, saturation: Float, lightness: Float): IntArray {
        val c = (1f - abs(2f * lightness - 1f)) * saturation
        val h = ((hue % 360f) + 360f) % 360f / 60f
        val x = c * (1f - abs(h % 2f - 1f))
        val (r, g, b) = when (h.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = lightness - c / 2f
        fun byte(v: Float) = ((v + m) * 255f).roundToInt().coerceIn(0, 255)
        return intArrayOf(byte(r), byte(g), byte(b))
    }

    val sections: List<Section> by lazy {
        val colors = mutableListOf<Material>()
        hues.forEach { (id, name, hue) ->
            listOf(25, 50, 75).forEach { l ->
                val (r, g, b) = hsl(hue, 1f, l / 100f).toList()
                colors += Material("${MaterialCatalog.LIBRARY_PREFIX}color.$id-$l", "$name $l%", r, g, b)
            }
        }
        for (step in 0..10) {
            val l = step * 10
            val v = (l / 100f * 255f).roundToInt()
            colors += Material("${MaterialCatalog.LIBRARY_PREFIX}color.grey-$l", "Grey $l%", v, v, v)
        }
        listOf(Section("colors", "Plain colors", colors))
    }

    fun find(id: String): Material? = sections.flatMap { it.materials }.firstOrNull { it.id == id }
}
