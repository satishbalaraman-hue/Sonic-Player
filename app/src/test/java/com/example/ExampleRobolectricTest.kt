package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.viewmodel.MusicViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Sonic Player", appName)
  }

  @Test
  fun `test viewModel creation`() {
    val context = ApplicationProvider.getApplicationContext<Application>()
    val viewModel = MusicViewModel(context)
    println("DEBUG_LOG: MusicViewModel instantiated successfully!")
  }

  @Test
  fun `test font files integrity`() {
    val fontDir = java.io.File("src/main/res/font")
    if (!fontDir.exists()) {
      val appFontDir = java.io.File("app/src/main/res/font")
      if (appFontDir.exists()) {
        checkFontsInDir(appFontDir)
      } else {
        println("DEBUG_LOG: Font directory not found")
      }
    } else {
      checkFontsInDir(fontDir)
    }
  }

  @Test
  fun `test load font in compose`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val resolver = createFontFamilyResolver(context)
    val fontFamily = FontFamily(
        Font(resId = R.font.google_sans_regular, weight = FontWeight.Normal),
        Font(resId = R.font.google_sans_light, weight = FontWeight.Light),
        Font(resId = R.font.google_sans_medium, weight = FontWeight.Medium),
        Font(resId = R.font.google_sans_bold, weight = FontWeight.Bold)
    )
    val typeface = resolver.resolve(fontFamily).value
    assertNotNull(typeface)
    println("DEBUG_LOG: Loaded font successfully under Robolectric: $typeface")
  }

  private fun checkFontsInDir(dir: java.io.File) {
    val files = dir.listFiles() ?: emptyArray()
    println("DEBUG_LOG: Found ${files.size} font files in ${dir.absolutePath}")
    for (file in files) {
      if (file.isFile) {
        val bytes = try {
          java.io.FileInputStream(file).use { fis ->
            val buf = ByteArray(16)
            val read = fis.read(buf)
            buf.take(read)
          }
        } catch (e: Exception) {
          emptyList<Byte>()
        }
        val headerHex = bytes.joinToString("") { String.format("%02X", it) }
        val headerText = String(bytes.toByteArray(), Charsets.UTF_8).replace("\n", " ").replace("\r", "")
        println("DEBUG_LOG: File ${file.name}, size: ${file.length()} bytes, header hex: $headerHex, header text: $headerText")
      }
    }
  }

  @Test
  fun `test mainActivity launch`() {
    try {
      val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
      val activity = controller.get()
      assertNotNull(activity)
      println("DEBUG_LOG: MainActivity launched successfully!")
    } catch (e: Throwable) {
      e.printStackTrace()
      throw e
    }
  }
}
