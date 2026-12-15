package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.Song
import org.json.JSONArray
import org.json.JSONObject

interface SoundCloudListener {
    fun onSoundsReady(songs: List<Song>)
    fun onSoundsMetadataUpdated(songs: List<Song>)
    fun onCurrentSoundMeta(index: Int, title: String, fullTitle: String, artist: String, durationMs: Long)
    fun onPlayProgress(relativePosition: Float, currentPositionMs: Long)
    fun onPlaybackStarted()
    fun onPlaybackPaused()
    fun onTrackFinished()
    fun onWidgetError(message: String)
}

class SoundCloudBridge(
    private val listener: SoundCloudListener,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var webView: WebView? = null
    private var isInitialized = false
    private var currentTrackIndex = 0

    @SuppressLint("SetJavaScriptEnabled")
    fun createOrGetWebView(context: Context): WebView {
        webView?.let { return it }

        val wv = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            addJavascriptInterface(JsBridge(), "AndroidSC")
            webViewClient = object : WebViewClient() {
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        mainHandler.post {
                            listener.onWidgetError("Không tải được danh sách SoundCloud.")
                        }
                    }
                }
            }
        }
        webView = wv
        if (!isInitialized) {
            isInitialized = true
            wv.loadDataWithBaseURL(
                "https://w.soundcloud.com",
                BRIDGE_HTML,
                "text/html",
                "UTF-8",
                null,
            )
        }
        return wv
    }

    fun play() = evalJs("window.__scPlay && window.__scPlay()")

    fun pause() = evalJs("window.__scPause && window.__scPause()")

    fun skip(index: Int) {
        currentTrackIndex = index
        evalJs("window.__scSkip && window.__scSkip($index)")
    }

    fun seekToRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0f, 1f)
        evalJs("window.__scSeekRatio && window.__scSeekRatio($clamped)")
    }

    fun seekBySeconds(deltaSeconds: Int) {
        evalJs("window.__scSeekDelta && window.__scSeekDelta(${deltaSeconds * 1000})")
    }

    private fun evalJs(script: String) {
        mainHandler.post {
            webView?.evaluateJavascript(script, null)
        }
    }

    fun destroy() {
        mainHandler.post {
            webView?.apply {
                stopLoading()
                removeJavascriptInterface("AndroidSC")
                destroy()
            }
            webView = null
            isInitialized = false
        }
    }

    private inner class JsBridge {
        @JavascriptInterface
        fun onReadySounds(json: String) {
            val parsed = parseSoundList(json)
            mainHandler.post {
                listener.onSoundsReady(parsed)
            }
        }

        @JavascriptInterface
        fun onSoundsUpdated(json: String) {
            val parsed = parseSoundList(json)
            mainHandler.post {
                listener.onSoundsMetadataUpdated(parsed)
            }
        }

        @JavascriptInterface
        fun onCurrentSound(json: String) {
            try {
                val obj = JSONObject(json)
                val rawTitle = obj.optString("title", "")
                if (rawTitle.isBlank()) return
                val userObj = obj.optJSONObject("user")
                val artist = userObj?.optString("username", "") ?: ""
                val durationMs = obj.optLong("duration", 0L)
                val cleaned = TitleFormatter.cleanSongTitle(rawTitle)
                mainHandler.post {
                    listener.onCurrentSoundMeta(
                        index = currentTrackIndex,
                        title = cleaned,
                        fullTitle = rawTitle,
                        artist = artist,
                        durationMs = durationMs,
                    )
                }
            } catch (_: Exception) {
            }
        }

        @JavascriptInterface
        fun onPlayProgress(relativePos: Double, currentPosMs: Double) {
            mainHandler.post {
                listener.onPlayProgress(
                    relativePosition = relativePos.toFloat().coerceIn(0f, 1f),
                    currentPositionMs = currentPosMs.toLong().coerceAtLeast(0L),
                )
            }
        }

        @JavascriptInterface
        fun onPlay() {
            mainHandler.post { listener.onPlaybackStarted() }
        }

        @JavascriptInterface
        fun onPause() {
            mainHandler.post { listener.onPlaybackPaused() }
        }

        @JavascriptInterface
        fun onFinish() {
            mainHandler.post { listener.onTrackFinished() }
        }

        @JavascriptInterface
        fun onError(msg: String) {
            mainHandler.post { listener.onWidgetError(msg) }
        }
    }

    private fun parseSoundList(json: String): List<Song> {
        val result = mutableListOf<Song>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val rawTitle = obj.optString("title", "")
                val hasTitle = rawTitle.isNotBlank()
                val userObj = obj.optJSONObject("user")
                val artist = userObj?.optString("username", "") ?: ""
                val durationMs = obj.optLong("duration", 0L)
                result.add(
                    Song(
                        id = "sc_$i",
                        title = if (hasTitle) TitleFormatter.cleanSongTitle(rawTitle) else "ĐANG TẢI TÊN BÀI ${i + 1}...",
                        fullTitle = if (hasTitle) rawTitle else "Bài hát ${i + 1}",
                        artist = artist,
                        durationText = TitleFormatter.formatMs(durationMs),
                        durationMs = durationMs,
                        isSoundCloud = true,
                        scIndex = i,
                        isLoadedMeta = hasTitle,
                    )
                )
            }
        } catch (_: Exception) {
        }
        return result
    }

    companion object {
        private val BRIDGE_HTML = """
            <!DOCTYPE html>
            <html>
            <head><meta charset="utf-8" /></head>
            <body style="margin:0;padding:0;background:transparent;">
              <iframe
                id="sc-widget"
                width="300"
                height="166"
                scrolling="no"
                frameborder="no"
                allow="autoplay"
                src="https://w.soundcloud.com/player/?url=https%3A%2F%2Fsoundcloud.com%2F1chai65%2Fsets%2Ftet-nhac%3Fsi%3Da85e5ae706b94eb8a31b3eda83d87038%26utm_source%3Dclipboard%26utm_medium%3Dtext%26utm_campaign%3Dsocial_sharing&auto_play=false&hide_related=true&show_comments=false&show_user=false&show_reposts=false&visual=false">
              </iframe>
              <script src="https://w.soundcloud.com/player/api.js"></script>
              <script>
                (function() {
                  if (typeof SC === 'undefined') {
                    AndroidSC.onError('Không kết nối được SoundCloud.');
                    return;
                  }
                  var widget = SC.Widget(document.getElementById('sc-widget'));
                  var syncTimer = null;

                  function mapSounds(sounds) {
                    return (sounds || []).map(function(s) {
                      return {
                        title: s && s.title ? s.title : '',
                        duration: s && s.duration ? s.duration : 0,
                        user: { username: s && s.user && s.user.username ? s.user.username : '' }
                      };
                    });
                  }

                  function startMetaSync() {
                    var tries = 0;
                    if (syncTimer) clearInterval(syncTimer);
                    syncTimer = setInterval(function() {
                      tries++;
                      widget.getSounds(function(sounds) {
                        var mapped = mapSounds(sounds);
                        AndroidSC.onSoundsUpdated(JSON.stringify(mapped));
                        var allLoaded = mapped.length > 0 && mapped.every(function(x) { return !!x.title; });
                        if (allLoaded || tries >= 12) clearInterval(syncTimer);
                      });
                    }, 2200);
                  }

                  widget.bind(SC.Widget.Events.READY, function() {
                    widget.getSounds(function(sounds) {
                      if (sounds && sounds.length > 0) {
                        AndroidSC.onReadySounds(JSON.stringify(mapSounds(sounds)));
                        startMetaSync();
                      } else {
                        widget.getCurrentSound(function(s) {
                          if (!s) {
                            AndroidSC.onError('Không tải được danh sách SoundCloud.');
                            return;
                          }
                          AndroidSC.onReadySounds(JSON.stringify(mapSounds([s])));
                        });
                      }
                    });
                  });

                  widget.bind(SC.Widget.Events.PLAY_PROGRESS, function(data) {
                    var rel = data && typeof data.relativePosition === 'number' ? data.relativePosition : 0;
                    var cur = data && typeof data.currentPosition === 'number' ? data.currentPosition : 0;
                    AndroidSC.onPlayProgress(rel, cur);
                  });

                  widget.bind(SC.Widget.Events.PLAY, function() {
                    AndroidSC.onPlay();
                    widget.getCurrentSound(function(sound) {
                      if (sound) {
                        AndroidSC.onCurrentSound(JSON.stringify({
                          title: sound.title || '',
                          duration: sound.duration || 0,
                          user: { username: sound.user && sound.user.username ? sound.user.username : '' }
                        }));
                      }
                    });
                    widget.getSounds(function(sounds) {
                      if (sounds) AndroidSC.onSoundsUpdated(JSON.stringify(mapSounds(sounds)));
                    });
                  });

                  widget.bind(SC.Widget.Events.PAUSE, function() {
                    AndroidSC.onPause();
                  });

                  widget.bind(SC.Widget.Events.FINISH, function() {
                    AndroidSC.onFinish();
                  });

                  widget.bind(SC.Widget.Events.ERROR, function() {
                    AndroidSC.onError('Lỗi phát nhạc SoundCloud.');
                  });

                  window.__scPlay = function() { widget.play(); };
                  window.__scPause = function() { widget.pause(); };
                  window.__scSkip = function(idx) { widget.skip(idx); };
                  window.__scSeekRatio = function(r) {
                    widget.getDuration(function(dur) {
                      if (dur) widget.seekTo(dur * r);
                    });
                  };
                  window.__scSeekDelta = function(msDelta) {
                    widget.getPosition(function(pos) {
                      widget.seekTo(Math.max(0, (pos || 0) + msDelta));
                    });
                  };
                })();
              </script>
            </body>
            </html>
        """.trimIndent()
    }
}
