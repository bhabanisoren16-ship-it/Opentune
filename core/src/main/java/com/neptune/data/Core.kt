package com.neptune.data

import android.app.Application
import com.neptune.data.account.AccountStore
import com.neptune.data.autoeq.AutoEq
import com.neptune.data.covers.AlbumCovers
import com.neptune.data.download.Downloads
import com.neptune.data.history.History
import com.neptune.data.innertube.InnerTubeXResolver
import com.neptune.data.innertube.UpgradedTracks
import com.neptune.data.lastfm.LastFm
import com.neptune.data.library.LibraryStore
import com.neptune.data.listenbrainz.ListenBrainz
import com.neptune.data.settings.AppSettings
import com.neptune.data.subsonic.Subsonic
import com.neptune.playback.QueueStore

/** Starts the shared services, in the order they depend on each other. */
object Core {
    /**
     * [phone] is false on the TV and the watch, which leave out what only the phone does:
     * new-release alerts, update checks and usage counts. Every form that can play lossless
     * keeps the audio add-on catalog fresh (see [usesAudioAddons]); a watch has no add-ons.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun init(app: Application, phone: Boolean = true, form: String = if (phone) "phone" else "tv") {
        // Media3's warnings and errors (a failed load, a decoder that won't
        // start) into the app's own log as well as logcat, for "Copy log".
        androidx.media3.common.util.Log.setLogger(object : androidx.media3.common.util.Log.Logger {
            private val system = androidx.media3.common.util.Log.Logger.DEFAULT
            override fun d(tag: String, message: String, throwable: Throwable?) = system.d(tag, message, throwable)
            override fun i(tag: String, message: String, throwable: Throwable?) = system.i(tag, message, throwable)
            override fun w(tag: String, message: String, throwable: Throwable?) {
                AppLog.add('W', tag, message, throwable)
                system.w(tag, message, throwable)
            }
            override fun e(tag: String, message: String, throwable: Throwable?) {
                AppLog.add('E', tag, message, throwable)
                system.e(tag, message, throwable)
            }
        })
        AppSettings.init(app)
        DataPolicy.init(app)
        com.neptune.data.lyrics.LyricsTranslator.init(app)
        com.neptune.data.config.RemoteConfig.init(app)
        com.neptune.data.addons.AddonStore.init(app)
        com.neptune.data.addons.AddonOutput.init(app)
        com.neptune.data.addons.AddonStore.onChanged = com.neptune.data.lossless.ExternalStreams::retryLookups
        // Lossless comes from the audio add-ons on the TV as well as on the phone: both keep
        // the catalog fresh, so the TV is not left with none. A watch has no add-ons.
        if (usesAudioAddons(form)) com.neptune.data.addons.AddonRefreshWorker.schedule(app)
        History.init(app)
        com.neptune.data.history.ListenedCollections.init(app)
        com.neptune.data.covers.ArtistPhotos.init(app)
        com.neptune.data.metadata.ArtistGenres.init(app)
        com.neptune.data.history.MixSnapshots.init(app)
        com.neptune.data.reco.HomeEngagement.init(app)
        LoudnessStore.init(app)
        UpgradedTracks.init(app)
        QueueStore.init(app)
        com.neptune.data.together.Together.init(app)
        com.neptune.data.connect.Connect.init(app, form)
        LastFm.init(app)
        Subsonic.init(app)
        // Only where the app set a Telegram client (the phone); a no-op elsewhere.
        com.neptune.data.telegram.Telegram.init(app)
        ListenBrainz.init(app)
        com.neptune.data.discord.DiscordRpc.init(app)
        com.neptune.cast.MaServer.init(app)
        com.neptune.cast.RecentCasts.init(app)
        com.neptune.data.config.HomeDismissals.init(app)
        com.neptune.data.reco.TasteModel.init(app)
        com.neptune.data.reco.ListeningHabits.init(app)
        com.neptune.data.reco.SongTraitStore.init(app)
        com.neptune.data.reco.PlaylistListens.init(app)
        com.neptune.data.audiobooks.Audiobooks.init(app)
        com.neptune.data.radio.Radio.init(app)
        if (phone) {
            com.neptune.data.releases.NewReleases.init(app)
            com.neptune.data.UpdateCheck.init(app)
            com.neptune.data.UpdateLock.init(app)
            com.neptune.data.UpdateCheck.schedule(app)
            com.neptune.data.Usage.init(app)
        }
        // Spotify sign-in is gone; drop any tokens an earlier version kept.
        app.deleteSharedPreferences("spotify")
        // The waveform seek bar is gone; drop the waveforms an earlier version saved.
        java.io.File(app.filesDir, "waveforms").takeIf { it.exists() }?.let { dir -> Thread { dir.deleteRecursively() }.start() }
        com.neptune.data.podcasts.Podcasts.init(app)
        com.neptune.data.library.ResumePoints.init(app)
        com.neptune.data.innertube.VideoAvailability.init(app)
        AlbumCovers.init(app)
        com.neptune.data.spotify.SpotifyWebPlayer.init(app)
        com.neptune.data.spotify.SpotifySync.init(app)
        AutoEq.init(app)
        // Not on a watch: nothing there reads the kept covers, and at every start it went through the
        // whole library's (a hash and a file each) and fetched the missing ones at full size.
        if (form != "watch") com.neptune.data.library.LibraryArtwork.init(app)
        LibraryStore.init(app)
        Downloads.init(app)
        com.neptune.data.lyrics.LyricsDisk.init(app)
        com.neptune.data.lossless.SaavnMatches.init(app)
        com.neptune.playback.PreloadPlanner.init(app)
        if (phone) com.neptune.data.download.SmartDownloads.init(app)
        com.neptune.data.download.DownloadedLists.init(app)
        AccountStore.init(app, KeystoreSealer("opentune.account.session"))
        com.neptune.data.library.LibraryCache.init(app)
        // After library and account: it sends playlist changes still waiting, when signed in.
        com.neptune.data.library.PlaylistSync.init(app)
        // On a watch a little after it opens: the whole liked list, page by page, took the CPU from its first screens.
        com.neptune.data.library.LikedSync.init(startAfterMs = if (form == "watch") 20_000 else 0)
        // After the account and the followed artists: it keeps them in step with YouTube Music's subscriptions.
        if (phone) com.neptune.data.releases.ArtistSync.init(app)
        InnerTubeXResolver.init(app)
    }

    /**
     * Whether this form reads the audio add-on catalog: every form that can stream lossless.
     * The watch has no add-ons, so it is the one left out.
     */
    internal fun usesAudioAddons(form: String): Boolean = form != "watch"

    /**
     * Saves at once what's still waiting for its save (each store waits a moment
     * after a change, so a run of changes is written once): the app is leaving
     * the screen or the player is closing, and the process may go any moment.
     */
    fun flush() {
        LibraryStore.flush()
        History.flush()
        com.neptune.data.history.ListenedCollections.flush()
        Downloads.flush()
        com.neptune.data.telegram.Telegram.flush()
        com.neptune.data.settings.AppSettings.flush()
    }
}
