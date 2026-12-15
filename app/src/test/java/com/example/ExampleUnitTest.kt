package com.example

import com.example.audio.TitleFormatter
import com.example.chat.YahooEmoticons
import org.junit.Assert.assertEquals
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun cleanSongTitle_stripsNoiseAndUppercases() {
    assertEquals(
      "CHILL LOFI BEAT",
      TitleFormatter.cleanSongTitle("Chill Lofi Beat [Club Remix] #lofi https://example.com // tag"),
    )
    assertEquals("03:45", TitleFormatter.formatMs(225_000L))
    assertEquals("--:--", TitleFormatter.formatMs(0L))
  }

  @Test
  fun yahooEmoticons_convertsCodesToEmojis() {
    assertEquals(
      "Hello 🙂 🤣",
      YahooEmoticons.formatMessageWithEmoticons("Hello :) =))"),
    )
  }
}
