package com.github.alfu32.sketch.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.utils.Align
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextField

/** One command or tool shown as a row in the [ToolPanel]. */
class ToolPanelEntry(
    val label: String,
    val icon: Drawable?,
    val isActive: () -> Boolean,
    val onClick: () -> Unit
)

class ToolPanelGroup(val id: String, val title: String, val entries: List<ToolPanelEntry>)

/**
 * Left-hand, scrollable and searchable list of tools and commands, grouped like the former
 * floating toolbars. Typing in the search box filters rows by name (a group title match shows
 * the whole group); groups can be collapsed by clicking their header.
 */
class ToolPanel(
    private val groups: List<ToolPanelGroup>,
    private val iconSize: Float = 24f
) : VisTable() {
    private val search = VisTextField().apply { messageText = "Search tools…" }
    private val list = VisTable()
    private val scroll = VisScrollPane(list)
    private val collapsed = mutableSetOf<String>()
    private val hiddenGroups = mutableSetOf<String>()
    private val rows = mutableListOf<Pair<ToolPanelEntry, Table>>()
    private val activeBackground: Drawable
    private val hoverBackground: Drawable
    private var lastQuery = "\u0000"

    init {
        val skin = VisUI.getSkin()
        background = skin.newDrawable("white", 0.1f, 0.13f, 0.17f, 0.96f)
        activeBackground = skin.newDrawable("white", 0.75f, 0.2f, 0.2f, 0.55f)
        hoverBackground = skin.newDrawable("white", 1f, 1f, 1f, 0.12f)
        scroll.setFadeScrollBars(false)
        scroll.setScrollingDisabled(true, false)
        defaults().pad(2f)
        // Mouse-wheel scrolling needs scroll focus, which scene2d only grants on request.
        addListener(object : com.badlogic.gdx.scenes.scene2d.InputListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: com.badlogic.gdx.scenes.scene2d.Actor?) {
                if (pointer == -1) stage?.scrollFocus = scroll
            }

            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: com.badlogic.gdx.scenes.scene2d.Actor?) {
                if (pointer == -1 && stage?.scrollFocus === scroll) stage?.scrollFocus = null
            }
        })
        add(search).growX().pad(6f).row()
        add(scroll).grow().row()
        list.defaults().left().top()
        rebuild()
    }

    fun setGroupVisible(groupId: String, visible: Boolean) {
        val changed = if (visible) hiddenGroups.remove(groupId) else hiddenGroups.add(groupId)
        if (changed) rebuild()
    }

    fun isGroupVisible(groupId: String): Boolean = groupId !in hiddenGroups

    override fun act(delta: Float) {
        super.act(delta)
        if (search.text != lastQuery) rebuild()
        rows.forEach { (entry, row) ->
            if (entry.isActive()) {
                row.background = activeBackground
            } else if (row.userObject == HOVER) {
                row.background = hoverBackground
            } else {
                row.background = null
            }
        }
    }

    private fun rebuild() {
        lastQuery = search.text
        val query = lastQuery.trim().lowercase()
        list.clearChildren()
        rows.clear()
        groups.forEach { group ->
            if (group.id in hiddenGroups) return@forEach
            val groupMatches = query.isNotEmpty() && group.title.lowercase().contains(query)
            val matching = if (query.isEmpty() || groupMatches) {
                group.entries
            } else {
                group.entries.filter { it.label.lowercase().contains(query) }
            }
            if (matching.isEmpty()) return@forEach
            val open = query.isNotEmpty() || group.id !in collapsed
            list.add(headerFor(group, open)).growX().padTop(4f).row()
            if (open) matching.forEach { entry -> list.add(rowFor(entry)).growX().row() }
        }
        if (rows.isEmpty() && query.isNotEmpty()) {
            list.add(VisLabel("No match for \"$lastQuery\"").apply { color = Color.LIGHT_GRAY }).pad(8f).row()
        }
        list.add().grow()
        scroll.layout()
    }

    private fun headerFor(group: ToolPanelGroup, open: Boolean): Table {
        val header = VisTable()
        header.background = VisUI.getSkin().newDrawable("white", 1f, 1f, 1f, 0.07f)
        header.add(VisLabel(if (open) "v" else ">").apply { color = Color.LIGHT_GRAY }).width(16f).padLeft(4f)
        header.add(VisLabel(group.title.uppercase()).apply { color = Color(0.7f, 0.82f, 0.95f, 1f) })
            .left().expandX().padRight(6f).padTop(3f).padBottom(3f)
        header.touchable = Touchable.enabled
        header.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                if (!collapsed.remove(group.id)) collapsed.add(group.id)
                rebuild()
            }
        })
        return header
    }

    private fun rowFor(entry: ToolPanelEntry): Table {
        val row = VisTable()
        row.touchable = Touchable.enabled
        entry.icon?.let { drawable ->
            row.add(Image(drawable).apply { setScaling(com.badlogic.gdx.utils.Scaling.fit) })
                .size(iconSize).pad(2f, 6f, 2f, 6f)
        } ?: row.add().size(iconSize).pad(2f, 6f, 2f, 6f)
        row.add(VisLabel(entry.label).apply { setEllipsis(true); setAlignment(Align.left) })
            .left().expandX().fillX().minWidth(0f).padRight(6f)
        row.addListener(object : ClickListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: com.badlogic.gdx.scenes.scene2d.Actor?) {
                if (pointer == -1) row.userObject = HOVER
            }

            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: com.badlogic.gdx.scenes.scene2d.Actor?) {
                if (pointer == -1) row.userObject = null
            }

            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                entry.onClick()
            }
        })
        rows += entry to row
        return row
    }

    companion object {
        /** Panel width for a given icon size, so labels keep room when icons grow. */
        fun widthFor(iconSize: Float): Float = 198f + iconSize
        private val HOVER = Any()
    }
}
