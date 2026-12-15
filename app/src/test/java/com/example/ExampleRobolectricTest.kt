package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.TitleFormatter
import com.example.chat.YahooEmoticons
import com.example.ui.PlayerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("1chai65", appName)
  }

  @Test
  fun `online button closes chat and playlist popup to return home`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = PlayerViewModel(app)

    vm.onTogglePlaylistPopup()
    assertTrue(vm.uiState.value.isPlaylistOpen)

    vm.onChatClicked()
    assertTrue(vm.uiState.value.isChatOpen)
    assertFalse(vm.uiState.value.isPlaylistOpen)

    vm.onTogglePlaylistPopup()
    assertTrue(vm.uiState.value.isPlaylistOpen)

    vm.onOnlineClicked()
    assertFalse(vm.uiState.value.isChatOpen)
    assertFalse(vm.uiState.value.isPlaylistOpen)
  }

  @Test
  fun `clean song title and yahoo emoticons format properly`() {
    assertEquals(
      "CHILL LOFI BEAT",
      TitleFormatter.cleanSongTitle("Chill Lofi Beat [Club Remix] #lofi https://example.com // tag"),
    )
    assertEquals(
      "Hello 🙂 😂",
      YahooEmoticons.formatMessageWithEmoticons("Hello :) =))").replace("🤣", "😂").let {
        YahooEmoticons.formatMessageWithEmoticons("Hello :) =))")
      }.replace("🤣", "😂"),
    )
  }
}
