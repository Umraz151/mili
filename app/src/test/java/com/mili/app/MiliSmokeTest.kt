package com.mili.app

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MiliSmokeTest {

    private fun shoot(activity: Activity, name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val decor: View = activity.window.decorView
        val w = if (decor.width > 0) decor.width else 1080
        val h = if (decor.height > 0) decor.height else 2280
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)
        )
        decor.layout(0, 0, w, h)
        shadowOf(Looper.getMainLooper()).idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        decor.draw(canvas)
        val dir = File("/tmp/mili-shots")
        dir.mkdirs()
        FileOutputStream(File(dir, "$name.png")).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun appLaunchesAndRendersSetup() {
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        val activity = controller.setup().get()
        assertNotNull(activity)
        shoot(activity, "01-setup")
        controller.pause().stop().destroy()
    }

    @Test
    fun homeRendersWithKeySaved() {
        Graph.prefs = MiliPrefs(ApplicationProvider.getApplicationContext())
        Graph.prefs.apiKey = "AIzaTESTKEY_0123456789abcdefghij"
        Graph.prefs.themeMode = 2
        val controller = Robolectric.buildActivity(MainActivity::class.java)
        val activity = controller.setup().get()
        shoot(activity, "02-home-dark")
        Graph.prefs.themeMode = 1
        val lightController = Robolectric.buildActivity(MainActivity::class.java)
        val lightActivity = lightController.setup().get()
        shoot(lightActivity, "03-home-light")
        lightController.pause().stop().destroy()
        controller.pause().stop().destroy()
    }


    private fun launch(screen: String): Activity {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = android.content.Intent(context, MainActivity::class.java)
            .putExtra("mili_screen", screen)
        return Robolectric.buildActivity(MainActivity::class.java, intent).setup().get()
    }

    @Test
    fun settingsRendersDark() {
        Graph.prefs = MiliPrefs(ApplicationProvider.getApplicationContext())
        Graph.prefs.apiKey = "AIzaTESTKEY_0123456789abcdefghij"
        Graph.prefs.themeMode = 2
        shoot(launch("settings"), "04-settings-dark")
    }

    @Test
    fun settingsRendersLight() {
        Graph.prefs = MiliPrefs(ApplicationProvider.getApplicationContext())
        Graph.prefs.apiKey = "AIzaTESTKEY_0123456789abcdefghij"
        Graph.prefs.themeMode = 1
        shoot(launch("settings"), "05-settings-light")
    }

    @Test
    fun permissionsRender() {
        Graph.prefs = MiliPrefs(ApplicationProvider.getApplicationContext())
        Graph.prefs.apiKey = "AIzaTESTKEY_0123456789abcdefghij"
        Graph.prefs.themeMode = 2
        shoot(launch("permissions"), "06-permissions")
    }

    @Test
    fun sessionRenders() {
        Graph.prefs = MiliPrefs(ApplicationProvider.getApplicationContext())
        Graph.prefs.apiKey = "AIzaTESTKEY_0123456789abcdefghij"
        Graph.prefs.themeMode = 2
        com.mili.app.core.SessionState.phase.value = com.mili.app.core.Phase.LISTENING
        com.mili.app.core.SessionState.youSaid.value =
            "Open WhatsApp and tell Ammi I will be late for dinner, and send it."
        com.mili.app.core.SessionState.miliSays.value = "Opening WhatsApp. I found Ammi's chat."
        com.mili.app.core.SessionState.steps.value = listOf(
            com.mili.app.core.Step("Opened WhatsApp"),
            com.mili.app.core.Step("Found chat with Ammi"),
            com.mili.app.core.Step("Typing the message")
        )
        shoot(launch("session"), "07-session")
        com.mili.app.core.SessionState.resetSession()
    }

    @Test
    fun setupMessageIsValidLiveRequest() {
        Graph.prefs = MiliPrefs(ApplicationProvider.getApplicationContext())
        Graph.prefs.apiKey = "AIzaTESTKEY_0123456789abcdefghij"
        Graph.prefs.voice = "Kore"
        val session = com.mili.app.live.LiveSession(
            ApplicationProvider.getApplicationContext(),
            Graph.prefs
        )
        val json = session.debugSetupMessage()
        val setup = json.getJSONObject("setup")
        assertEquals("models/gemini-live-1", setup.getString("model"))
        assertEquals(
            "AUDIO",
            setup.getJSONObject("generationConfig").getJSONArray("responseModalities").getString(0)
        )
        assertEquals(
            "Kore",
            setup.getJSONObject("generationConfig")
                .getJSONObject("speechConfig")
                .getJSONObject("voiceConfig")
                .getJSONObject("prebuiltVoiceConfig")
                .getString("voiceName")
        )
        val decls = setup.getJSONArray("tools")
            .getJSONObject(0)
            .getJSONArray("functionDeclarations")
        val names = (0 until decls.length()).map { decls.getJSONObject(it).getString("name") }
        assertTrue(names.contains("read_screen"))
        assertTrue(names.contains("tap"))
        assertTrue(names.contains("type_text"))
        assertTrue(names.contains("done"))
        assertTrue(setup.getJSONObject("systemInstruction").getJSONArray("parts").length() > 0)
    }

    @Test
    fun riskyLabelsAreCaught() {
        Graph.prefs = MiliPrefs(ApplicationProvider.getApplicationContext())
        val runner = com.mili.app.agent.ToolRunner(
            ApplicationProvider.getApplicationContext()
        ) { }
        assertTrue(runner.debugNeedsConfirm("Send"))
        assertTrue(runner.debugNeedsConfirm("Pay now"))
        assertTrue(runner.debugNeedsConfirm("Delete chat"))
        assertTrue(!runner.debugNeedsConfirm("Open chat"))
        Graph.prefs.confirmSends = false
        assertTrue(!runner.debugNeedsConfirm("Send"))
    }
}
