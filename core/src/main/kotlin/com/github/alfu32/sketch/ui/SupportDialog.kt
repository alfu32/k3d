package com.github.alfu32.sketch.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.Touchable
import com.badlogic.gdx.scenes.scene2d.ui.Image
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Scaling
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextButton
import com.kotcrab.vis.ui.widget.VisWindow

/** "Buy me a coffee": the yellow top-bar button and the dialog with the QR code and the link. */
object Support {
    const val PAGE_URL = "https://buymeacoffee.com/alfu32"
    private const val QR_ASSET = "buymeacoffee-qr.png"
    private val YELLOW = Color.valueOf("ffdd00")

    /** Yellow button with a small cup, calling [onClick]. The cup texture is owned by the button's drawable. */
    fun buttonActor(onClick: () -> Unit): VisTable {
        val button = VisTable()
        button.background = VisUI.getSkin().newDrawable("white", YELLOW)
        button.touchable = Touchable.enabled
        button.add(Image(cupDrawable(), Scaling.fit)).size(18f).padLeft(8f).padRight(5f)
        button.add(VisLabel("Buy me a coffee").apply { color = Color(0.1f, 0.1f, 0.1f, 1f) }).padRight(10f).padTop(3f).padBottom(3f)
        button.addListener(object : ClickListener() {
            override fun clicked(event: InputEvent?, x: Float, y: Float) = onClick()
        })
        return button
    }

    fun openPage() {
        try {
            Gdx.net.openURI(PAGE_URL)
        } catch (_: Exception) {
            Gdx.app.clipboard.contents = PAGE_URL
        }
    }

    fun show(stage: Stage) {
        stage.actors.filterIsInstance<SupportWindow>().firstOrNull()?.let {
            it.toFront()
            return
        }
        val window = SupportWindow()
        stage.addActor(window)
        window.centerWindow()
        window.fadeIn()
    }

    private class SupportWindow : VisWindow("Buy Me a Coffee") {
        private val qr: Texture? = try {
            Texture(Gdx.files.internal(QR_ASSET), true).also {
                it.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear)
            }
        } catch (_: Exception) {
            null
        }

        init {
            isModal = true
            addCloseButton()
            closeOnEscape()
            defaults().pad(5f)
            add(VisLabel("If Octodraw is useful to you, you can support its development.").apply {
                setWrap(true)
                setAlignment(Align.center)
            }).width(320f).row()
            if (qr != null) {
                add(Image(TextureRegionDrawable(TextureRegion(qr)), Scaling.fit)).size(320f).row()
                add(VisLabel("Scan the code with your phone, or use the link:", "small").apply { color = Color.LIGHT_GRAY }).row()
            }
            val link = VisTextButton(PAGE_URL.removePrefix("https://"))
            link.color = YELLOW
            link.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) = openPage()
            })
            add(link).growX().row()
            val close = VisTextButton("Close")
            close.addListener(object : ClickListener() {
                override fun clicked(event: InputEvent?, x: Float, y: Float) = fadeOut()
            })
            add(close).growX().row()
            pack()
        }


        override fun remove(): Boolean {
            val removed = super.remove()
            if (removed) qr?.dispose()
            return removed
        }
    }

    private fun cupDrawable(): TextureRegionDrawable {
        val size = 64
        val pixmap = Pixmap(size, size, Pixmap.Format.RGBA8888)
        pixmap.setColor(0.98f, 0.98f, 1f, 1f)
        pixmap.fillRectangle(10, 22, 38, 30)
        pixmap.fillCircle(29, 52, 19)
        pixmap.setColor(0.1f, 0.1f, 0.1f, 1f)
        pixmap.fillRectangle(10, 22, 38, 3)
        pixmap.fillCircle(29, 24, 17)
        pixmap.setColor(0.42f, 0.24f, 0.14f, 1f)
        pixmap.fillCircle(29, 24, 15)
        pixmap.setColor(0.98f, 0.98f, 1f, 1f)
        pixmap.fillRectangle(46, 28, 10, 5)
        pixmap.fillRectangle(52, 28, 5, 18)
        pixmap.fillRectangle(44, 41, 13, 5)
        val texture = Texture(pixmap)
        texture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        pixmap.dispose()
        return TextureRegionDrawable(TextureRegion(texture))
    }
}
