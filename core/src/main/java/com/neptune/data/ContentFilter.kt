package com.neptune.data

import com.neptune.data.model.ArtistPage
import com.neptune.data.model.HomeShelf
import com.neptune.data.model.SearchResult
import com.neptune.data.model.Song
import com.neptune.data.settings.AppSettings

/**
 * "Hide explicit content": songs, albums and cards YouTube Music badges "E"
 * are left out of Home, search, album and artist pages, and out of what
 * autoplay and radio queue. Only what's marked is caught, so a track the
 * catalogue doesn't label still shows.
 */
object ContentFilter {
    val hideExplicit: Boolean get() = AppSettings.library.value.hideExplicit

    fun songs(list: List<Song>, hide: Boolean = hideExplicit): List<Song> {
        val mode = AppSettings.playback.value.aiShield
        return list.filter { song ->
            !(hide && song.isExplicit == true) &&
                    com.neptune.data.library.AiShield.shows(
                        com.neptune.data.library.AiShield.judge(
                            song.title, song.artist, markedByYouTube = song.videoId in com.neptune.data.library.AiShieldStore.marked.value,
                            hiddenChannels = com.neptune.data.library.AiShieldStore.hidden.value,
                            allowed = com.neptune.data.library.AiShieldStore.allowed.value,
                            videoId = song.videoId,
                        ), mode)
        }
    }

    fun shelves(list: List<HomeShelf>, hide: Boolean = hideExplicit): List<HomeShelf> =
        if (!hide) list else list.map { s -> s.copy(items = s.items.filterNot { it.explicit }) }.filter { it.items.isNotEmpty() }

    fun results(list: List<SearchResult>, hide: Boolean = hideExplicit): List<SearchResult> =
        if (!hide) list else list.filterNot {
            when (it) {
                is SearchResult.Track -> it.song.isExplicit == true
                is SearchResult.TopTrack -> it.song.isExplicit == true
                is SearchResult.Browse -> it.item.explicit
            }
        }

    fun artist(page: ArtistPage, hide: Boolean = hideExplicit): ArtistPage =
        if (!hide) page else page.copy(songs = songs(page.songs, true), sections = shelves(page.sections, true))
}
