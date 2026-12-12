package com.github.alfu32.sketch.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material as GdxMaterial
import com.badlogic.gdx.graphics.g3d.Renderable
import com.badlogic.gdx.graphics.g3d.RenderableProvider
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.utils.Array
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.Pool
import com.github.alfu32.sketch.model.DraftFaceStore
import com.github.alfu32.sketch.model.GroupScene
import com.github.alfu32.sketch.model.Material
import com.github.alfu32.sketch.model.MaterialCatalog
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Draws the faces of the root scene that use a material with a texture. These faces are left out of
 * the plain face mesh (see [owns]) and drawn here with UV coordinates instead, so there is no
 * z-fighting and the same environment (lights, shadows) applies.
 *
 * UV mapping follows Meshcraft's meaning of the material fields: the texture repeats every
 * `textureScaleU` x `textureScaleV` model units along the face plane's axes, starting at
 * `textureOffsetU/V`; `textureTint` blends the material color over the image (0 = image as is).
 * The plane's V axis is the projection of world up, and U is V x normal, so coplanar triangles
 * tile continuously.
 */
class TexturedFaceLayer(
    private val scene: GroupScene,
    private val catalog: MaterialCatalog,
    private val searchDirs: () -> List<File>
) : RenderableProvider, Disposable {
    private class Batch(val mesh: Mesh, val vertexCount: Int, val front: GdxMaterial, val back: GdxMaterial)
    private class LoadedTexture(val file: File, val modified: Long, val texture: Texture)

    private val batches = mutableListOf<Batch>()
    private val owned = hashSetOf<String>()
    private val textures = hashMapOf<String, LoadedTexture>()
    private val reportedMissing = hashSetOf<String>()

    /** Called once per missing texture file with a message for the status line. */
    var onProblem: ((String) -> Unit)? = null

    fun owns(triangle: DraftFaceStore.Triangle): Boolean = triangle.id in owned

    /** The loaded texture of [material], or null when it has none or the file cannot be read. */
    fun textureFor(material: Material): Texture? {
        val path = material.texturePath?.takeIf { it.isNotBlank() } ?: return null
        val file = resolve(path)
        if (file == null) {
            if (reportedMissing.add(path)) onProblem?.invoke("Texture not found: $path")
            return null
        }
        val cached = textures[file.absolutePath]
        if (cached != null && cached.modified == file.lastModified()) return cached.texture
        cached?.texture?.dispose()
        return try {
            val texture = Texture(com.badlogic.gdx.Gdx.files.absolute(file.absolutePath), true).apply {
                setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
                setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat)
            }
            textures[file.absolutePath] = LoadedTexture(file, file.lastModified(), texture)
            reportedMissing.remove(path)
            texture
        } catch (t: Throwable) {
            if (reportedMissing.add(path)) onProblem?.invoke("Texture could not be loaded: $path (${t.message})")
            null
        }
    }

    private fun resolve(path: String): File? {
        val direct = File(path)
        if (direct.isAbsolute) return direct.takeIf { it.isFile }
        return (searchDirs() + File("")).map { File(it, path) }.firstOrNull { it.isFile }
    }

    /** Rebuilds the meshes. Selected triangles stay in the plain mesh so their highlight shows. */
    fun rebuild(isSelected: (DraftFaceStore.Triangle) -> Boolean) {
        clearBatches()
        val textured = catalog.materials().filter { it.hasTexture() }.associateBy { it.id }
        if (textured.isEmpty()) return
        val root = scene.root
        val protoId = root.prototype.id
        val perMaterial = linkedMapOf<String, MutableList<DraftFaceStore.Triangle>>()
        root.faceStore.getTriangles().forEach { tri ->
            val id = catalog.faceMaterialId(protoId, tri.id) ?: return@forEach
            if (id !in textured || isSelected(tri)) return@forEach
            perMaterial.getOrPut(id) { mutableListOf() }.add(tri)
        }
        perMaterial.forEach { (id, triangles) ->
            val material = textured.getValue(id)
            val texture = textureFor(material)
            if (texture == null) return@forEach
            val vertices = FloatArray(triangles.size * 3 * FLOATS_PER_VERTEX)
            val tint = material.textureTint.coerceIn(0f, 1f)
            val base = material.color()
            val color = Color(1f + (base.r - 1f) * tint, 1f + (base.g - 1f) * tint, 1f + (base.b - 1f) * tint, base.a)
            var i = 0
            triangles.forEach { tri ->
                i = writeTriangle(vertices, i, tri, material, color)
                owned.add(tri.id)
            }
            val mesh = Mesh(
                true, triangles.size * 3, 0,
                VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
                VertexAttribute(VertexAttributes.Usage.Normal, 3, "a_normal"),
                VertexAttribute(VertexAttributes.Usage.ColorUnpacked, 4, "a_color"),
                VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0")
            )
            mesh.setVertices(vertices, 0, i)
            batches += Batch(
                mesh, triangles.size * 3,
                GdxMaterial(
                    TextureAttribute.createDiffuse(texture),
                    ColorAttribute.createDiffuse(Color.WHITE),
                    BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 1f),
                    IntAttribute(IntAttribute.CullFace, GL20.GL_BACK)
                ),
                GdxMaterial(
                    TextureAttribute.createDiffuse(texture),
                    ColorAttribute.createDiffuse(Color(0.8f, 0.83f, 0.93f, 1f)),
                    BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, 1f),
                    IntAttribute(IntAttribute.CullFace, GL20.GL_FRONT)
                )
            )
        }
    }

    private fun writeTriangle(out: FloatArray, start: Int, tri: DraftFaceStore.Triangle, m: Material, color: Color): Int {
        val ux = tri.b.x - tri.a.x; val uy = tri.b.y - tri.a.y; val uz = tri.b.z - tri.a.z
        val vx = tri.c.x - tri.a.x; val vy = tri.c.y - tri.a.y; val vz = tri.c.z - tri.a.z
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz)
        if (len > 1e-8f) { nx /= len; ny /= len; nz /= len } else { nx = 0f; ny = 1f; nz = 0f }
        // V axis: world up projected on the face plane (or -Z for floors and ceilings); U = V x N.
        var ax: Float; var ay: Float; var az: Float
        if (abs(ny) > 0.999f) {
            ax = 0f; ay = 0f; az = -1f
        } else {
            val d = ny
            ax = -nx * d; ay = 1f - ny * d; az = -nz * d
            val l = sqrt(ax * ax + ay * ay + az * az)
            ax /= l; ay /= l; az /= l
        }
        val bx = ay * nz - az * ny
        val by = az * nx - ax * nz
        val bz = ax * ny - ay * nx
        val su = if (m.textureScaleU > 0f) m.textureScaleU else 1f
        val sv = if (m.textureScaleV > 0f) m.textureScaleV else 1f
        var i = start
        listOf(tri.a, tri.b, tri.c).forEach { p ->
            val u = (p.x * bx + p.y * by + p.z * bz - m.textureOffsetU) / su
            val v = (p.x * ax + p.y * ay + p.z * az - m.textureOffsetV) / sv
            out[i++] = p.x; out[i++] = p.y; out[i++] = p.z
            out[i++] = nx; out[i++] = ny; out[i++] = nz
            out[i++] = color.r; out[i++] = color.g; out[i++] = color.b; out[i++] = color.a
            out[i++] = u; out[i++] = v
        }
        return i
    }

    override fun getRenderables(renderables: Array<Renderable>, pool: Pool<Renderable>) {
        batches.forEach { batch ->
            listOf(batch.back, batch.front).forEach { material ->
                val renderable = pool.obtain()
                renderable.material = material
                renderable.meshPart.mesh = batch.mesh
                renderable.meshPart.offset = 0
                renderable.meshPart.size = batch.vertexCount
                renderable.meshPart.primitiveType = GL20.GL_TRIANGLES
                renderable.worldTransform.idt()
                renderables.add(renderable)
            }
        }
    }

    private fun clearBatches() {
        batches.forEach { it.mesh.dispose() }
        batches.clear()
        owned.clear()
    }

    override fun dispose() {
        clearBatches()
        textures.values.forEach { it.texture.dispose() }
        textures.clear()
    }

    private companion object {
        const val FLOATS_PER_VERTEX = 12
    }
}
