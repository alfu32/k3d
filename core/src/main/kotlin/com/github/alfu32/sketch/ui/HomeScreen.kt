package com.github.alfu32.sketch.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Scaling
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisTable

/** A document template on the Home screen. `unitSize` of `unitName` is shown per model unit. */
data class DocumentPreset(
    val id: String,
    val title: String,
    val detail: String,
    val icon: String,
    val unitName: String,
    val unitSize: Float
)

/** A bundled example project: `assets/samples/<id>.octd.gz` with a `<id>.png` thumbnail. */
data class SampleProject(val id: String, val title: String, val detail: String)

/**
 * Start page modelled on Meshcraft's Home screen: a sidebar with file commands, then New
 * (document presets), Open/Import, Recent projects and bundled Samples.
 */
class HomeScreen(private val stage: Stage, private val host: Host) {
    interface Host {
        val documentName: String
        val version: String
        fun icon(name: String): Drawable?
        fun recentFiles(): List<RecentFile>
        fun newDocument(preset: DocumentPreset)
        fun open()
        fun importMesh()
        fun save()
        fun saveAs()
        fun export()
        fun openRecent(path: String)
        fun openSample(sample: SampleProject)
        fun modelSettings()
        fun preferences()
    }

    data class RecentFile(val path: String, val name: String, val modifiedMillis: Long)

    private val root = VisTable()
    private val thumbnails = mutableMapOf<String, Texture>()
    private var shown = false
    private var builtForWidth = -1f
    private val cardBg: Drawable
    private val cardHoverBg: Drawable
    private val sidebarHoverBg: Drawable

    val isShown: Boolean get() = shown

    init {
        val skin = VisUI.getSkin()
        cardBg = skin.newDrawable("white", 0.14f, 0.17f, 0.22f, 1f)
        cardHoverBg = skin.newDrawable("white", 0.19f, 0.25f, 0.34f, 1f)
        sidebarHoverBg = skin.newDrawable("white", 1f, 1f, 1f, 0.14f)
    }

    fun show() {
        if (shown) return
        shown = true
        rebuild()
        stage.addActor(root)
        root.toFront()
        stage.keyboardFocus = root
    }

    fun hide() {
        if (!shown) return
        shown = false
        root.remove()
    }

    fun dispose() {
        hide()
        thumbnails.values.forEach { it.dispose() }
        thumbnails.clear()
    }

    private fun act() {
        // Stay above docked panels (they raise themselves), but never cover the compatibility notice.
        if (!shown) return
        val top = if (stage.actors.size > 0) stage.actors.peek() else null
        if (top != null && top !== root && top.name?.startsWith(CompatibilityNoticeDialog.ACTOR_PREFIX) != true) {
            root.toFront()
        }
        if (stage.viewport.worldWidth != builtForWidth) rebuild()
    }

    private fun rebuild() {
        val sw = stage.viewport.worldWidth.takeIf { it > 0f } ?: Gdx.graphics.width.toFloat()
        val sh = stage.viewport.worldHeight.takeIf { it > 0f } ?: Gdx.graphics.height.toFloat()
        builtForWidth = stage.viewport.worldWidth
        root.clear()
        root.listeners.clear()
        root.setFillParent(true)
        root.setSize(sw, sh)
        root.background = VisUI.getSkin().newDrawable("white", 0.08f, 0.1f, 0.13f, 1f)
        root.touchable = Touchable.enabled
        root.addListener(object : InputListener() {
            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) = true
            override fun keyDown(event: InputEvent?, keycode: Int): Boolean {
                if (keycode == Input.Keys.ESCAPE) {
                    hide()
                    return true
                }
                return false
            }
        })
        root.addActor(object : Actor() {
            override fun act(delta: Float) {
                super.act(delta)
                this@HomeScreen.act()
            }
        })

        val sidebarWidth = 240f.coerceAtMost(sw * 0.3f)
        root.add(buildSidebar()).width(sidebarWidth).growY().top()
        val content = buildContent(sw - sidebarWidth)
        val scroll = VisScrollPane(content).apply {
            setFadeScrollBars(false)
            setScrollingDisabled(true, false)
        }
        root.add(scroll).grow()
        stage.scrollFocus = scroll
    }

    // --- sidebar -------------------------------------------------------------------------------

    private fun buildSidebar(): Table {
        val bar = VisTable()
        bar.background = VisUI.getSkin().newDrawable("white", 0.1f, 0.29f, 0.52f, 1f)
        bar.defaults().growX().left()
        bar.add(sidebarItem("<  Back to ${host.documentName}", "Esc", Color.WHITE) { hide() }).padTop(12f).row()
        bar.add(sidebarItem("Start", "", Color.WHITE, selected = true) {}).padTop(10f).row()
        bar.add(sidebarItem("Open", "Ctrl+O") { runAndHide { host.open() } }).row()
        bar.add(sidebarItem("Import", "") { runAndHide { host.importMesh() } }).row()
        bar.add(separator()).padTop(8f).padBottom(8f).row()
        bar.add(sidebarItem("Save", "Ctrl+S") { runAndHide { host.save() } }).row()
        bar.add(sidebarItem("Save As", "") { runAndHide { host.saveAs() } }).row()
        bar.add(sidebarItem("Export", "") { runAndHide { host.export() } }).row()
        bar.add(separator()).padTop(8f).padBottom(8f).row()
        bar.add(sidebarItem("Model Settings", "") { runAndHide { host.modelSettings() } }).row()
        bar.add(sidebarItem("Preferences", "") { runAndHide { host.preferences() } }).row()
        bar.add(VisLabel("Octodraw ${host.version}").apply { color = Color(1f, 1f, 1f, 0.6f) }).pad(14f).left().row()
        bar.add().grow()
        return bar
    }

    private fun separator(): Actor =
        Image(VisUI.getSkin().newDrawable("white", 1f, 1f, 1f, 0.25f)).also { it.height = 1f }

    private fun sidebarItem(
        label: String,
        hint: String,
        color: Color = Color.WHITE,
        selected: Boolean = false,
        onClick: () -> Unit
    ): Table {
        val row = VisTable()
        if (selected) row.background = VisUI.getSkin().newDrawable("white", 1f, 1f, 1f, 0.2f)
        row.add(VisLabel(label).apply { this.color = color }).left().expandX().pad(8f, 12f, 8f, 4f)
        if (hint.isNotEmpty()) row.add(VisLabel(hint).apply { this.color = Color(1f, 1f, 1f, 0.6f) }).padRight(12f)
        row.touchable = Touchable.enabled
        row.addListener(object : ClickListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                if (pointer == -1 && !selected) row.background = sidebarHoverBg
            }

            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                if (pointer == -1 && !selected) row.background = null
            }

            override fun clicked(event: InputEvent?, x: Float, y: Float) = onClick()
        })
        return row
    }

    /** Runs a host command first; commands that open modal file dialogs must not run under a hidden screen. */
    private fun runAndHide(action: () -> Unit) {
        hide()
        action()
    }

    // --- content -------------------------------------------------------------------------------

    private fun buildContent(width: Float): Table {
        val content = VisTable()
        content.defaults().left()
        content.pad(30f, 36f, 30f, 36f)
        val usable = (width - 72f - 24f).coerceAtLeast(260f)

        content.add(VisLabel("Start").apply { setFontScale(1.6f) }).left().row()
        content.add(VisLabel("Create a project, open a recent file, or explore a sample.").apply {
            color = Color(1f, 1f, 1f, 0.7f)
        }).left().padBottom(18f).row()

        content.add(heading("New")).left().padBottom(8f).row()
        val newCards = DOCUMENT_PRESETS.map { preset ->
            card(host.icon(preset.icon), preset.title, preset.detail) { runAndHide { host.newDocument(preset) } }
        } + card(host.icon("file_open"), "Open...", "An Octodraw .octd or legacy .k3d project") {
            runAndHide { host.open() }
        } + card(host.icon("mesh"), "Import...", "A mesh model into the current project") {
            runAndHide { host.importMesh() }
        }
        content.add(grid(newCards, usable, 290f, 66f)).left().growX().row()

        content.add(heading("Recent")).left().padTop(24f).padBottom(8f).row()
        val recent = host.recentFiles()
        if (recent.isEmpty()) {
            content.add(VisLabel("Projects you open or save appear here.").apply {
                color = Color(1f, 1f, 1f, 0.6f)
            }).left().row()
        } else {
            recent.forEach { entry ->
                content.add(recentRow(entry)).growX().padBottom(4f).row()
            }
        }

        content.add(heading("Samples")).left().padTop(24f).padBottom(8f).row()
        val sampleCards = SAMPLE_PROJECTS.map { sample -> sampleCard(sample) }
        content.add(grid(sampleCards, usable, 230f, 0f)).left().growX().row()
        content.add().grow()
        return content
    }

    private fun heading(text: String) = VisLabel(text).apply { setFontScale(1.15f) }

    private fun grid(cards: List<Actor>, usableWidth: Float, cardWidth: Float, cardHeight: Float): Table {
        val gap = 12f
        val columns = ((usableWidth + gap) / (cardWidth + gap)).toInt().coerceAtLeast(1)
        val table = VisTable()
        table.left().top()
        table.defaults().left().top().pad(0f, 0f, gap, gap)
        cards.forEachIndexed { index, card ->
            val cell = table.add(card).width(cardWidth)
            if (cardHeight > 0f) cell.height(cardHeight)
            if ((index + 1) % columns == 0) table.row()
        }
        return table
    }

    private fun card(icon: Drawable?, title: String, detail: String, onClick: () -> Unit): Table {
        val card = VisTable()
        card.background = cardBg
        icon?.let {
            card.add(Image(it).apply { setScaling(Scaling.fit) }).size(32f).pad(12f)
        } ?: card.add().size(32f).pad(12f)
        val text = VisTable()
        text.defaults().left().growX()
        text.add(VisLabel(title).apply { setEllipsis(true) }).minWidth(0f).prefWidth(0f).row()
        text.add(VisLabel(detail).apply {
            setEllipsis(true)
            color = Color(1f, 1f, 1f, 0.6f)
        }).minWidth(0f).prefWidth(0f).row()
        card.add(text).growX().minWidth(0f).prefWidth(0f).padRight(10f)
        hoverClick(card, onClick)
        return card
    }

    private fun sampleCard(sample: SampleProject): Table {
        val card = VisTable()
        card.background = cardBg
        card.defaults().left().growX()
        thumbnail(sample.id)?.let { drawable ->
            card.add(Image(drawable).apply { setScaling(Scaling.fit) }).height(130f).pad(8f, 8f, 4f, 8f).row()
        }
        card.add(VisLabel(sample.title)).pad(2f, 8f, 0f, 8f).row()
        card.add(VisLabel(sample.detail).apply {
            setWrap(true)
            color = Color(1f, 1f, 1f, 0.6f)
        }).growX().pad(2f, 8f, 8f, 8f).row()
        hoverClick(card) { runAndHide { host.openSample(sample) } }
        return card
    }

    private fun recentRow(entry: RecentFile): Table {
        val row = VisTable()
        row.background = cardBg
        row.add(Image(host.icon("file_open")).apply { setScaling(Scaling.fit) }).size(24f).pad(10f)
        row.add(VisLabel(entry.name)).left().width(220f)
        row.add(VisLabel(entry.path).apply {
            setEllipsis(true)
            color = Color(1f, 1f, 1f, 0.6f)
        }).left().growX().minWidth(0f).padRight(10f)
        row.add(VisLabel(age(entry.modifiedMillis)).apply { color = Color(1f, 1f, 1f, 0.6f) }).right().padRight(12f)
        hoverClick(row) { runAndHide { host.openRecent(entry.path) } }
        return row
    }

    private fun hoverClick(target: Table, onClick: () -> Unit) {
        target.touchable = Touchable.enabled
        target.addListener(object : ClickListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                if (pointer == -1) target.background = cardHoverBg
            }

            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                if (pointer == -1) target.background = cardBg
            }

            override fun clicked(event: InputEvent?, x: Float, y: Float) = onClick()
        })
    }

    private fun thumbnail(id: String): Drawable? {
        thumbnails[id]?.let { return TextureRegionDrawable(com.badlogic.gdx.graphics.g2d.TextureRegion(it)) }
        return try {
            val texture = Texture(Gdx.files.internal("samples/$id.png"))
            texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            thumbnails[id] = texture
            TextureRegionDrawable(com.badlogic.gdx.graphics.g2d.TextureRegion(texture))
        } catch (_: Exception) {
            null
        }
    }

    private fun age(millis: Long): String {
        val seconds = ((System.currentTimeMillis() - millis) / 1000).coerceAtLeast(0)
        return when {
            seconds < 60 -> "Just now"
            seconds < 3600 -> "${seconds / 60} min ago"
            seconds < 86400 -> "${seconds / 3600} h ago"
            seconds < 86400 * 60 -> "${seconds / 86400} days ago"
            else -> "${seconds / (86400 * 30)} months ago"
        }
    }

    companion object {
        val DOCUMENT_PRESETS = listOf(
            DocumentPreset("urban_planning", "Urban Planning", "1 unit = 1 m", "arch_slab", "m", 1f),
            DocumentPreset("architecture_metric", "Architecture, Metric", "1 unit = 30 cm", "arch_wall", "cm", 30f),
            DocumentPreset("architecture_imperial", "Architecture, Imperial", "1 unit = 1 ft", "arch_wall", "ft", 1f),
            DocumentPreset("product_metric", "Product Design, Metric", "1 unit = 1 cm", "voxel_volume", "cm", 1f),
            DocumentPreset("product_imperial", "Product Design, Imperial", "1 unit = 1 in", "voxel_volume", "in", 1f)
        )

        /** Bundled in `assets/samples`; opening one works on a copy, so the sample itself never changes. */
        val SAMPLE_PROJECTS = listOf(
            SampleProject("instrument", "Instrument Controller", "Exploded assembly with cover, controls, PCB and fasteners"),
            SampleProject("kitchen", "Fitted Kitchen", "Cabinets, appliances and an island in a furnished room"),
            SampleProject("loft", "Double-Height Loft", "Mezzanine, stair and guardrail with furniture"),
            SampleProject("plantroom", "Twin-Pump Skid", "Piping, pumps, control cabinet and a service rail"),
            SampleProject("hvac", "HVAC Layout", "Plumbing and ventilation runs with annotated bends"),
            SampleProject("pavilion", "Pergola Pavilion", "Walls, glazing and a timber pergola"),
            SampleProject("building", "Stepped Building", "Floor plates with hotspots on a tower massing")
        )
    }
}
