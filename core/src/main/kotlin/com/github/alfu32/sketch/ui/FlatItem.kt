package com.github.alfu32.sketch.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.utils.Scaling
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.Tooltip
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisTable

/**
 * Chrome-less clickable item for the docked top bar: just an icon (and/or text) that highlights on
 * hover and tints while active, matching the rows of the left [ToolPanel].
 */
class FlatItem(
    icon: Drawable?,
    text: String?,
    tooltip: String?,
    iconSize: Float,
    private val isActive: () -> Boolean = { false },
    private val onClick: () -> Unit
) : VisTable() {
    private val hover = VisUI.getSkin().newDrawable("white", 1f, 1f, 1f, 0.14f)
    private val active = VisUI.getSkin().newDrawable("white", 0.75f, 0.2f, 0.2f, 0.55f)
    private val listener = object : ClickListener() {
        override fun clicked(event: InputEvent?, x: Float, y: Float) {
            onClick()
        }
    }

    init {
        touchable = Touchable.enabled
        icon?.let { add(Image(it).apply { setScaling(Scaling.fit) }).size(iconSize).pad(3f) }
        text?.let { add(VisLabel(it)).pad(3f, if (icon == null) 8f else 2f, 3f, 8f) }
        addListener(listener)
        tooltip?.let { Tooltip.Builder(it).target(this).build() }
    }

    override fun act(delta: Float) {
        super.act(delta)
        background = when {
            isActive() -> active
            listener.isOver -> hover
            else -> null
        }
    }

    companion object {
        val DIM = Color(0.75f, 0.8f, 0.9f, 1f)
    }
}
