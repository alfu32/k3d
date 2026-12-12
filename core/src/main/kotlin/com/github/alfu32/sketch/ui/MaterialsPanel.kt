package com.github.alfu32.sketch.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.github.alfu32.sketch.model.Material
import com.github.alfu32.sketch.model.MaterialCatalog
import com.github.alfu32.sketch.model.MaterialLibrary
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisCheckBox
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisSelectBox
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextButton
import com.kotcrab.vis.ui.widget.VisTextField
import com.kotcrab.vis.ui.widget.VisWindow
import com.kotcrab.vis.ui.widget.color.ColorPicker
import com.kotcrab.vis.ui.widget.color.ColorPickerAdapter
import java.io.File

/**
 * Materials panel like Meshcraft's: a **Model** tab with the document's materials and a **Library**
 * tab with ready-made ones. Click selects, double-click edits (Model) or adds (Library).
 */
class MaterialsPanel(private val hostStage: Stage, private val host: Host) : VisWindow("Materials") {
    interface Host {
        val catalog: MaterialCatalog
        fun selectionSummary(): String
        fun applyToSelection(material: Material)
        fun materialEdited(material: Material)
        fun catalogChanged()
        fun pickTextureFile(): File?
        fun textureOf(material: Material): com.badlogic.gdx.graphics.Texture?
    }

    private enum class Tab { MODEL, LIBRARY }

    private var tab = Tab.MODEL
    private var selectedId: String? = null
    private val tiles = VisTable()
    private val scroll = VisScrollPane(tiles)
    private val status = VisLabel("")
    private val modelTab = VisTextButton("Model", "toggle")
    private val libraryTab = VisTextButton("Library", "toggle")
    private val buttons = VisTable()
    private var lastStamp: Any? = Any()
    private var lastSelectionText = ""
    private var editor: VisWindow? = null
    private val tileActors = linkedMapOf<String, VisTable>()

    init {
        isResizable = true
        isMovable = true
        addCloseButton()
        setSize(400f, 520f)
        defaults().pad(3f)
        modelTab.addListener(tabListener(Tab.MODEL))
        libraryTab.addListener(tabListener(Tab.LIBRARY))
        val tabs = VisTable()
        tabs.add(modelTab).growX().uniformX()
        tabs.add(libraryTab).growX().uniformX()
        add(tabs).growX().row()
        scroll.setFadeScrollBars(false)
        scroll.setScrollingDisabled(true, false)
        add(scroll).grow().row()
        status.setWrap(true)
        add(status).growX().row()
        add(buttons).growX().row()
        rebuild()
    }

    private fun tabListener(target: Tab) = object : ClickListener() {
        override fun clicked(event: InputEvent?, x: Float, y: Float) {
            tab = target
            selectedId = null
            rebuild()
        }
    }

    fun toggle() {
        if (parent != null && isVisible) {
            remove()
            return
        }
        show()
    }

    fun show() {
        if (parent == null) hostStage.addActor(this)
        isVisible = true
        if (x == 0f && y == 0f) setPosition(hostStage.width - width - 24f, (hostStage.height - height) / 2f)
        rebuild()
        toFront()
    }

    override fun act(delta: Float) {
        super.act(delta)
        if (parent == null) return
        val stamp = host.catalog.stamp()
        val selection = host.selectionSummary()
        if (stamp !== lastStamp || selection != lastSelectionText) rebuild()
    }

    private fun rebuild() {
        lastStamp = host.catalog.stamp()
        lastSelectionText = host.selectionSummary()
        modelTab.isChecked = tab == Tab.MODEL
        libraryTab.isChecked = tab == Tab.LIBRARY
        tiles.clearChildren()
        tileActors.clear()
        tiles.defaults().pad(3f).top().left()
        val columns = 4
        val inModel = host.catalog.materials()
        val inModelIds = inModel.map { it.id }.toSet()
        if (tab == Tab.MODEL) {
            addGrid(null, inModel, inModelIds, columns)
        } else {
            MaterialLibrary.sections.forEach { section -> addGrid(section.title, section.materials, inModelIds, columns) }
            tiles.add(VisLabel(
                "Shader materials (grass, foliage, brick, tiles, stone, glass, metal) arrive with shader support (issue #6).",
                "small"
            ).apply { setWrap(true); color = Color.LIGHT_GRAY }).colspan(columns).growX().pad(8f, 4f, 4f, 4f).row()
        }
        tiles.add().grow()
        refreshFooter()
    }

    private fun refreshFooter() {
        rebuildButtons()
        status.setText(
            "Current selection: ${host.selectionSummary()}" +
                (selectedId?.let { "   |   Material: ${nameOf(it)}" } ?: "")
        )
    }

    /** Highlights a tile without rebuilding the grid, so a second click still counts as a double-click. */
    private fun select(id: String) {
        selectedId = id
        tileActors.forEach { (tileId, tile) -> tile.background = tileBackground(tileId == id) }
        refreshFooter()
    }

    private fun tileBackground(selected: Boolean) = VisUI.getSkin().newDrawable(
        "white", if (selected) Color(0.25f, 0.45f, 0.8f, 0.8f) else Color(1f, 1f, 1f, 0.06f)
    )

    private fun nameOf(id: String): String =
        host.catalog.get(id)?.name ?: MaterialLibrary.find(id)?.name ?: id

    private fun addGrid(title: String?, materials: List<Material>, inModelIds: Set<String>, columns: Int) {
        if (title != null) {
            tiles.add(VisLabel(title.uppercase()).apply { color = Color(0.7f, 0.82f, 0.95f, 1f) })
                .colspan(columns).left().padTop(6f).row()
        }
        materials.forEachIndexed { index, material ->
            tiles.add(tileFor(material, tab == Tab.LIBRARY && material.id in inModelIds)).size(88f, 92f)
            if ((index + 1) % columns == 0) tiles.row()
        }
        if (materials.size % columns != 0) tiles.row()
    }

    private fun tileFor(material: Material, inModel: Boolean): Actor {
        val skin = VisUI.getSkin()
        val tile = VisTable()
        tile.background = tileBackground(material.id == selectedId)
        tileActors[material.id] = tile
        tile.touchable = Touchable.enabled
        val opaque = material.color().apply { a = 1f }
        val picture = host.textureOf(material)
        val swatch = Image(
            if (picture != null) com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable(com.badlogic.gdx.graphics.g2d.TextureRegion(picture))
            else skin.newDrawable("white", opaque)
        ).apply { setScaling(Scaling.fill) }
        val frame = VisTable()
        frame.background = skin.newDrawable("white", 0f, 0f, 0f, 0.6f)
        frame.add(swatch).size(52f).pad(2f)
        tile.add(frame).padTop(4f).row()
        val label = VisLabel((if (inModel) "✓ " else "") + material.name, "small").apply {
            setEllipsis(true)
            setAlignment(Align.center)
        }
        tile.add(label).width(80f).padBottom(3f)
        tile.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                select(material.id)
                if (tapCount >= 2) {
                    if (tab == Tab.MODEL) openEditor(material, isNew = false) else addToModel(material)
                }
            }
        })
        return tile
    }

    private fun rebuildButtons() {
        buttons.clearChildren()
        buttons.defaults().pad(2f).growX()
        fun button(text: String, enabled: Boolean = true, action: () -> Unit) {
            val b = VisTextButton(text)
            b.isDisabled = !enabled
            b.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) {
                    if (!b.isDisabled) action()
                }
            })
            buttons.add(b)
        }
        val chosen = selectedId?.let { id ->
            if (tab == Tab.MODEL) host.catalog.get(id) else MaterialLibrary.find(id)
        }
        if (tab == Tab.MODEL) {
            button("New Material") { openEditor(null, isNew = true) }
            button("Edit", chosen != null) { chosen?.let { openEditor(it, isNew = false) } }
            buttons.row()
            button("Delete Unused") {
                val removed = host.catalog.deleteUnused()
                if (removed > 0) host.catalogChanged()
                rebuild()
                status.setText(if (removed > 0) "Removed $removed unused material(s)." else "No unused materials.")
            }
            button("Apply to Selection", chosen != null) { chosen?.let { host.applyToSelection(it) } }
        } else {
            button("Add to Model", chosen != null) { chosen?.let { addToModel(it) } }
            button("Apply to Selection", chosen != null) {
                chosen?.let { library ->
                    val inModel = host.catalog.get(library.id) ?: addToModel(library)
                    host.applyToSelection(inModel)
                }
            }
        }
    }

    private fun addToModel(library: Material): Material {
        val existing = host.catalog.get(library.id)
        if (existing != null) {
            selectedId = existing.id
            rebuild()
            return existing
        }
        val copy = library.copy()
        host.catalog.put(copy)
        host.catalogChanged()
        selectedId = copy.id
        rebuild()
        return copy
    }

    // ---- editor -----------------------------------------------------------------------------

    private fun openEditor(original: Material?, isNew: Boolean) {
        editor?.remove()
        val draft = original?.copy() ?: Material("", "New material", 200, 200, 200)
        val window = VisWindow(if (isNew) "New Material" else "Edit Material")
        window.isModal = true
        window.isResizable = false
        window.addCloseButton()
        val form = VisTable()
        form.defaults().pad(3f).left()

        val name = VisTextField(draft.name)
        form.add(VisLabel("Name")); form.add(name).growX().minWidth(220f).row()

        val colorSwatch = Image(VisUI.getSkin().newDrawable("white", draft.color().apply { a = 1f }))
        val colorButton = VisTable().apply {
            background = VisUI.getSkin().newDrawable("white", 0f, 0f, 0f, 0.7f)
            add(colorSwatch).size(48f, 22f).pad(2f)
            touchable = Touchable.enabled
        }
        val alphaField = VisTextField(draft.alpha.toString())
        colorButton.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                val picker = ColorPicker("Material Color")
                picker.setListener(object : ColorPickerAdapter() {
                    override fun finished(newColor: Color?) {
                        if (newColor != null) {
                            draft.setColor(Color(newColor.r, newColor.g, newColor.b, draft.alpha / 255f))
                            colorSwatch.drawable = VisUI.getSkin().newDrawable("white", Color(newColor.r, newColor.g, newColor.b, 1f))
                        }
                    }
                })
                picker.color = Color(draft.red / 255f, draft.green / 255f, draft.blue / 255f, 1f)
                hostStage.addActor(picker)
                picker.centerWindow()
                picker.fadeIn()
            }
        })
        val colorRow = VisTable()
        colorRow.add(colorButton)
        colorRow.add(VisLabel("Opacity 0-255")).padLeft(10f)
        colorRow.add(alphaField).width(52f).padLeft(4f)
        form.add(VisLabel("Color")); form.add(colorRow).left().row()

        val shading = VisSelectBox<String>().apply {
            setItems("unlit", "flat", "gouraud", "phong")
            selected = if (draft.shadingType in items) draft.shadingType else "phong"
        }
        form.add(VisLabel("Shading")); form.add(shading).left().row()

        fun numberField(value: Float) = VisTextField(trim(value)).apply { setAlignment(Align.right) }
        val texturePath = VisTextField(draft.texturePath ?: "").apply { messageText = "Image file (optional)" }
        val pathRow = VisTable()
        pathRow.add(texturePath).growX().minWidth(180f)
        val browse = VisTextButton("Browse…")
        browse.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                host.pickTextureFile()?.let { texturePath.text = it.absolutePath }
            }
        })
        pathRow.add(browse).padLeft(4f)
        form.add(VisLabel("Texture")); form.add(pathRow).growX().row()

        val scaleU = numberField(draft.textureScaleU)
        val scaleV = numberField(draft.textureScaleV)
        val offU = numberField(draft.textureOffsetU)
        val offV = numberField(draft.textureOffsetV)
        val tint = numberField(draft.textureTint)
        fun pair(label: String, a: VisTextField, b: VisTextField) {
            val row = VisTable()
            row.add(VisLabel("U")); row.add(a).width(70f).padLeft(3f)
            row.add(VisLabel("V")).padLeft(10f); row.add(b).width(70f).padLeft(3f)
            form.add(VisLabel(label)); form.add(row).left().row()
        }
        pair("Tile size (model units)", scaleU, scaleV)
        pair("Offset (model units)", offU, offV)
        form.add(VisLabel("Tint 0-1")); form.add(tint).width(70f).left().row()

        val pbr = VisCheckBox("PBR", draft.roughness != null || draft.metallic != null)
        val roughness = numberField(draft.roughness ?: 0.6f)
        val metallic = numberField(draft.metallic ?: 0f)
        val pbrRow = VisTable()
        pbrRow.add(pbr)
        pbrRow.add(VisLabel("Roughness")).padLeft(10f); pbrRow.add(roughness).width(60f).padLeft(3f)
        pbrRow.add(VisLabel("Metallic")).padLeft(10f); pbrRow.add(metallic).width(60f).padLeft(3f)
        form.add(VisLabel("Surface")); form.add(pbrRow).left().row()

        if (draft.isProcedural) {
            form.add(VisLabel("This is a shader material; its shader settings are kept but not shown yet (issue #6).")
                .apply { setWrap(true); color = Color(0.95f, 0.8f, 0.3f, 1f) }).colspan(2).growX().row()
        }
        val message = VisLabel("").apply { color = Color(1f, 0.45f, 0.35f, 1f); setWrap(true) }
        form.add(message).colspan(2).growX().row()

        val save = VisTextButton("Save")
        val cancel = VisTextButton("Cancel")
        cancel.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) = window.fadeOut()
        })
        save.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                fun num(field: VisTextField, label: String): Float? =
                    field.text.trim().toFloatOrNull()?.takeIf { it.isFinite() }
                        ?: run { message.setText("$label must be a number."); null }
                val title = name.text.trim()
                if (title.isEmpty()) { message.setText("Give the material a name."); return }
                val su = num(scaleU, "Tile size U") ?: return
                val sv = num(scaleV, "Tile size V") ?: return
                if (su <= 0f || sv <= 0f) { message.setText("Tile sizes must be greater than zero."); return }
                val ou = num(offU, "Offset U") ?: return
                val ov = num(offV, "Offset V") ?: return
                val tn = num(tint, "Tint") ?: return
                if (tn !in 0f..1f) { message.setText("Tint must be between 0 and 1."); return }
                val rough = num(roughness, "Roughness") ?: return
                val metal = num(metallic, "Metallic") ?: return
                if (pbr.isChecked && (rough !in 0f..1f || metal !in 0f..1f)) {
                    message.setText("Roughness and metallic must be between 0 and 1."); return
                }
                val alpha = alphaField.text.trim().toIntOrNull()
                if (alpha == null || alpha !in 0..255) { message.setText("Opacity must be 0 to 255."); return }
                val result = draft.copy(id = original?.id ?: host.catalog.uniqueId(title), name = title)
                result.alpha = alpha
                result.shadingType = shading.selected
                result.texturePath = texturePath.text.trim().ifEmpty { null }
                result.textureScaleU = su; result.textureScaleV = sv
                result.textureOffsetU = ou; result.textureOffsetV = ov
                result.textureTint = tn
                result.roughness = if (pbr.isChecked) rough else null
                result.metallic = if (pbr.isChecked) metal else null
                if (host.catalog.put(result)) {
                    host.materialEdited(result)
                    host.catalogChanged()
                }
                selectedId = result.id
                window.fadeOut()
                rebuild()
            }
        })
        val bar = VisTable()
        bar.add(cancel).padRight(6f); bar.add(save)
        window.add(form).grow().pad(8f).row()
        window.add(bar).right().pad(8f)
        window.pack()
        window.centerWindow()
        hostStage.addActor(window)
        editor = window
    }

    private fun trim(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString()
}
