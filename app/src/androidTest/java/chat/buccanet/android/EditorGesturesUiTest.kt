package chat.buccanet.android

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import chat.buccanet.android.media.decodeUpright
import chat.buccanet.android.media.edited
import chat.buccanet.android.ui.attach.Picked
import chat.buccanet.android.ui.attach.PickedKind
import chat.buccanet.android.ui.attach.PhotoEditor
import chat.buccanet.android.ui.attach.Tool
import chat.buccanet.android.ui.theme.BuccanetTheme
import chat.buccanet.android.ui.theme.Preset
import chat.buccanet.android.ui.viewer.ZoomState
import chat.buccanet.android.ui.viewer.zoomGestures
import chat.buccanet.android.ui.viewer.zoomed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The gestures adb cannot make under load, injected by Compose: a crop corner dragged in, a pen stroke drawn, a pinch
 * and a double tap on a photo. Each test checks what the gesture made: the crop rect, the exported photo, the scale.
 */
@RunWith(AndroidJUnit4::class)
class EditorGesturesUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    /** A white square photo on disk, which the editor opens through the content resolver as it opens a picked one. */
    private fun photo(): Uri {
        val bitmap = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val file = File(context.cacheDir, "editor-test.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    private fun waitFor(tag: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun draggingTheTopLeftCornerInCropsThePhoto() {
        val item = Picked(1, photo(), PickedKind.IMAGE)
        compose.setContent { BuccanetTheme(Preset.EVERYDAY) { PhotoEditor(item, Tool.CROP, onToolDone = {}) } }
        waitFor("crop-frame")
        compose.onNodeWithTag("crop-frame").performTouchInput {
            val fitted = minOf(width, height).toFloat()
            val corner = Offset((width - fitted) / 2f + 2f, (height - fitted) / 2f + 2f)
            down(corner)
            repeat(10) { step -> moveTo(corner + Offset(fitted * 0.03f * (step + 1), fitted * 0.03f * (step + 1))) }
            up()
        }
        compose.onNodeWithTag("tool-done").performClick()
        compose.waitForIdle()
        val crop = checkNotNull(item.crop) { "the crop is kept" }
        assertTrue("left ${crop.left}", crop.left in 0.2f..0.4f)
        assertTrue("top ${crop.top}", crop.top in 0.2f..0.4f)
        assertEquals(1f, crop.right, 0.01f)
        assertEquals(1f, crop.bottom, 0.01f)
    }

    @Test
    fun aPenStrokeChangesTheExportedPhoto() {
        val uri = photo()
        val item = Picked(2, uri, PickedKind.IMAGE)
        compose.setContent { BuccanetTheme(Preset.EVERYDAY) { PhotoEditor(item, Tool.DRAW, onToolDone = {}) } }
        waitFor("draw-canvas")
        compose.onNodeWithTag("draw-canvas").performTouchInput {
            down(Offset(width * 0.2f, height / 2f))
            repeat(12) { step -> moveTo(Offset(width * (0.2f + 0.05f * (step + 1)), height / 2f)) }
            up()
        }
        compose.onNodeWithTag("tool-done").performClick()
        compose.waitForIdle()
        assertNotNull("the stroke is kept as the photo's drawing", item.drawing)
        // Editing recycles the photo it starts from, so the comparison reads the photo a second time.
        val exported = decodeUpright(context.contentResolver, uri, 1440)!!.edited(item.edit())
        val original = decodeUpright(context.contentResolver, uri, 1440)!!
        assertFalse("the exported photo carries the stroke", exported.sameAs(original))
    }

    @Test
    fun aPinchZoomsInAndADoubleTapZoomsBackToFit() {
        val zoom = ZoomState()
        compose.setContent {
            val scope = rememberCoroutineScope()
            Box(Modifier.fillMaxSize().zoomGestures(zoom, scope).testTag("zoomable")) {
                Box(Modifier.fillMaxSize().zoomed(zoom))
            }
        }
        compose.onNodeWithTag("zoomable").performTouchInput {
            pinch(
                center - Offset(20f, 0f),
                center - Offset(200f, 0f),
                center + Offset(20f, 0f),
                center + Offset(200f, 0f),
            )
        }
        compose.waitForIdle()
        assertTrue("pinched to ${zoom.scale}", zoom.scale > 2f)
        compose.onNodeWithTag("zoomable").performTouchInput { doubleClick(center) }
        compose.waitUntil(5_000) { zoom.scale < 1.01f }
        assertEquals(1f, zoom.scale, 0.01f)
        compose.onNodeWithTag("zoomable").performTouchInput { doubleClick(center) }
        compose.waitUntil(5_000) { zoom.scale > 2f }
    }
}
