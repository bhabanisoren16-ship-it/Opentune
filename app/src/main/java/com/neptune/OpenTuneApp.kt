package com.neptune

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.neptune.data.Http
import com.neptune.data.MusicRepository
import com.neptune.data.subsonic.Subsonic
import com.neptune.ui.ScreenCache
import okio.Path.Companion.toOkioPath

class NepTuneApp : Application(), SingletonImageLoader.Factory {
    /**
     * Artwork on the app's shared HTTP client (warm connections to Google's
     * image hosts), a fifth of memory for decoded images and 100 MB on disk,
     * with a short cross-fade as each one lands.
     */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                // The same picture asked for several times at once is downloaded once.
                add(com.neptune.ui.components.OneFetchPerImage())
                // A station's small favicon becomes a square cover rather than a stretched blur.
                add(com.neptune.ui.components.StationLogos())
                add(OkHttpNetworkFetcherFactory(callFactory = { Http.client }))
                add(coil3.svg.SvgDecoder.Factory())
                add(coil3.map.Mapper<String, String> { data, _ -> com.neptune.data.library.LibraryArtwork.local(data) })
                // A cover on your own server is stored without credentials; sign it here.
                add(coil3.map.Mapper<String, String> { data, _ -> if (Subsonic.isCoverRef(data)) Subsonic.resolveCover(data) else null })
            }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.2).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve("image_cache").toOkioPath())
                    .maxSizeBytes(100L * 1024 * 1024)
                    .build()
            }
            .crossfade(200)
            .build()

    override fun onCreate() {
        super.onCreate()
        // First, so a crash anywhere after this is kept for Export diagnostics.
        com.neptune.data.CrashLog.install(this)
        // The listener's country for YouTube's suggestions, also when the app starts from
        // Android Auto or the widget and the activity (which sets it again) never opens.
        com.neptune.data.innertube.Innertube.regionOverride = com.neptune.data.UserCountry.quick(this)
        // The home-screen widget follows the shared player service.
        com.neptune.data.AppHooks.onPlayerChanged = { context, player ->
            com.neptune.widget.NowPlayingWidget.refresh(context, player)
            com.neptune.lyrics.LyricsOutside.onPlayer(player)
        }
        // The notification's covers through the app's image cache, shared with the player's.
        com.neptune.playback.PlaybackHooks.sessionArtwork = { SessionArtwork(it) }
        com.neptune.data.AppHooks.onPlayerStopped = { context ->
            com.neptune.widget.NowPlayingWidget.stopped(context)
            com.neptune.lyrics.LyricsOutside.onPlayer(null)
        }
        java.util.Locale.setDefault(com.neptune.ui.theme.AppLanguages.wrap(this).resources.configuration.locales[0])
        // The words on every screen, in the chosen language (the phone's own when none is chosen).
        com.neptune.i18n.Tr.use(this, com.neptune.ui.theme.AppLanguages.selected(this).tag)
        // Telegram as a music source runs on TDLib, which only the phone app carries, and only a
        // build with the library in it (see third_party/tdlib): without it Telegram shows as unavailable.
        if (com.neptune.telegram.TdlibPresence.packaged(this)) {
            com.neptune.data.telegram.Telegram.clientFactory = { com.neptune.telegram.TdlTelegramClient() }
        }
        com.neptune.data.Core.init(this)
        // Tips at first use: which were seen, and none while the welcome is up.
        com.neptune.data.tips.Tips.init(this)
        com.neptune.data.tips.Tips.welcoming = {
            com.neptune.data.settings.AppSettings.ui.value.welcome == com.neptune.data.settings.WelcomeState.DUE
        }
        // Settings › Equalizer › Each output its own: follows the output from now on.
        com.neptune.playback.OutputEqualizer.start(this)
        // A launcher icon that's no longer offered (Kitty, Chef, Ember) becomes Classic.
        com.neptune.ui.settings.retireAppIcons(this)
        // The icon's long-press shortcuts, published again only for a new version or language.
        com.neptune.ui.LauncherShortcuts.update(this)
        // The "What's this song?" widget's tap: the card over other apps, or the app, as allowed now.
        com.neptune.widget.RecognizeWidget.refresh(this)
        // Lyrics on widgets and floating over other apps; each does nothing until turned on.
        com.neptune.lyrics.FloatingLyrics.install(this)
        com.neptune.lyrics.LyricsOutside.install(this, com.neptune.widget.WidgetLyrics, com.neptune.lyrics.FloatingLyrics)
        // Spotify's personal song radio, when Spotify is connected; the cookie stays with the WebView.
        com.neptune.data.spotify.SpotifyWebPlayer.account = {
            if (com.neptune.ui.spotify.SpotifyConnection.connected.value) com.neptune.ui.spotify.SpotifyConnection.cookie() else null
        }
        // Last session's Home, shown at once and refreshed in the background.
        // Kept under the country and language it was made for: opened somewhere else, Home is fetched afresh.
        MusicRepository.init(this)?.let { saved ->
            ScreenCache.put(com.neptune.ui.home.homeCacheKey(locale = MusicRepository.savedHomeLocale ?: MusicRepository.homeLocale()), saved, at = MusicRepository.homeSavedAt)
        }
        // After history, library, downloads and account: they tell an existing user from a new one.
        com.neptune.data.Welcome.settle(this)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        // The phone's language changed: follow it, when the app is set to.
        com.neptune.i18n.Tr.use(this, com.neptune.ui.theme.AppLanguages.selected(this).tag)
        com.neptune.ui.LauncherShortcuts.update(this)
    }
}
