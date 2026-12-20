package com.wattsup.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.wattsup.app.ui.theme.WattsTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class ProfilePhotoCropDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cropDialogShowsBothActionButtons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "crop_source.png")
        val bitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.RED)
        FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

        composeRule.setContent {
            WattsTheme(darkTheme = true) {
                ProfilePhotoCropDialog(
                    source = Uri.fromFile(file).toString(),
                    onDismiss = {},
                    onCropped = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("cancel").assertIsDisplayed()
        composeRule.onNodeWithText("use photo").assertIsDisplayed()
    }
}
