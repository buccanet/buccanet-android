package chat.buccanet.android

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import chat.buccanet.android.ui.conversation.TextLimit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The composer's limit on a field the keyboard types into: a key at the limit does nothing, and a paste past it is
 * cut there with the notice.
 */
@RunWith(AndroidJUnit4::class)
class TextLimitUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aKeyAtTheLimitDoesNothingAndAPastePastItIsCut() {
        val state = TextFieldState()
        var cuts = 0
        val limit = TextLimit(10) { cuts += 1 }
        compose.setContent { BasicTextField(state, Modifier.testTag("field"), inputTransformation = limit) }
        val field = compose.onNodeWithTag("field")
        field.performTextInput("abcdefg")
        field.performTextInput("hij😀k")
        compose.runOnIdle {
            assertEquals("abcdefghij", state.text.toString())
            assertEquals(1, cuts)
        }
        field.performTextInput("x")
        compose.runOnIdle {
            assertEquals("abcdefghij", state.text.toString())
            assertEquals("a key at the limit tells nothing", 1, cuts)
        }
    }
}
