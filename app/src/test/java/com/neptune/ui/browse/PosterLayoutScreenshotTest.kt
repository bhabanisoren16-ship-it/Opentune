package com.neptune.ui.browse

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.neptune.data.model.ArtistPage
import com.neptune.data.model.Song
import com.neptune.data.settings.AppSettings
import com.neptune.data.settings.GlassStyle
import com.neptune.data.settings.PageLayout
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws the Poster layout's album and artist headers to build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class PosterLayoutScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun poster() {
        AppSettings.init(ApplicationProvider.getApplicationContext())
        AppSettings.updateUi { it.copy(reduceBlur = true, glassStyle = GlassStyle.LIQUID, pageLayout = PageLayout.POSTER, artistSignatures = false) }
    }

    private val actions = SongActions(null, false, { _, _, _, _ -> }, {}, {})
    private val songs = List(9) { Song("id$it", "Song $it", "Barasuara", null, durationText = "4:40") }
    private val page = Color(0xFF2D3540)

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            MaterialTheme(darkColorScheme(background = page, surface = page, onSurface = Color(0xFFECEFF3), onSurfaceVariant = Color(0xFFB4BCC6))) {
                androidx.compose.material3.Surface(color = page, contentColor = Color(0xFFECEFF3)) {
                    Box(Modifier.fillMaxSize().background(page)) { content() }
                }
            }
        }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        File(File("build/screenshots").apply { mkdirs() }, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun album() = shoot("poster-album") {
        Column(Modifier.fillMaxWidth()) {
            CollectionHero(
                title = "Jalaran Sadrah",
                subtitle = "Barasuara",
                explicit = false,
                meta = playlistMeta(songs),
                thumbnailUrl = null,
                fallbackCover = { Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF9FB3C4), Color(0xFF55606C))))) },
                kind = "Album",
                buttons = { ListPlayRow(enabled = true, saved = false, onPlay = {}, onShuffle = {}, onSmartShuffle = {}, onSave = {}, modifier = Modifier.fillMaxWidth()) },
            )
        }
    }

    @Test fun artist() = shoot("poster-artist") {
        ArtistHero(
            browseId = "UC1",
            page = ArtistPage(songs, null, emptyList(), name = "Barasuara"),
            photo = null,
            listState = rememberLazyListState(),
            actions = actions,
        )
    }

    @Test fun pagePieces() = shoot("poster-page") {
        Column(Modifier.fillMaxWidth()) {
            com.neptune.ui.components.PageHeader("Downloads", onBack = {})
            com.neptune.ui.components.SectionHeader("Recently played", subtitle = "From the last week")
            com.neptune.ui.components.MenuRow(androidx.compose.ui.graphics.vector.ImageVector.vectorResource(com.neptune.ui.theme.AppIcons.PlaylistPlay), "Play next") {}
            com.neptune.ui.components.MenuRow(androidx.compose.ui.graphics.vector.ImageVector.vectorResource(com.neptune.ui.theme.AppIcons.QueueMusic), "Add to queue") {}
            com.neptune.ui.components.SectionHeader("Your playlists")
        }
    }

    @Test fun songMenu() {
        val song = Song("abc", "Antea", "Barasuara", null, albumId = "MPRE1", artistId = "UC1")
        compose.setContent {
            MaterialTheme(darkColorScheme(background = page, surface = page, surfaceContainerHigh = Color(0xFF39424D), onSurface = Color(0xFFECEFF3), onSurfaceVariant = Color(0xFFB4BCC6))) {
                androidx.compose.material3.Surface(color = page, contentColor = Color(0xFFECEFF3)) {
                    androidx.compose.runtime.CompositionLocalProvider(com.neptune.ui.components.LocalSongMenu provides com.neptune.ui.components.SongMenuActions({}, {}, {}, {}, {})) {
                        com.neptune.ui.components.SongMenuSheet(song, onDismiss = {}, startExpanded = true)
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        val back = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(back.width, back.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        back.draw(canvas)
        val sheet = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
        canvas.save()
        canvas.translate(0f, (back.height - sheet.height).toFloat())
        sheet.draw(canvas)
        canvas.restore()
        File(File("build/screenshots").apply { mkdirs() }, "poster-song-menu.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun everydayPieces() = shoot("poster-pieces") {
        Column(Modifier.fillMaxWidth()) {
            com.neptune.ui.components.GroupLabel("Playback")
            com.neptune.ui.components.GroupCard {
                com.neptune.ui.components.ToggleRow("Gapless playback", true, {}, summary = "No silence between songs",
                    icon = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(com.neptune.ui.theme.AppIcons.QueueMusic))
                com.neptune.ui.components.RowDivider()
                com.neptune.ui.components.NavRow("Quality on Wi-Fi", {}, value = "Lossless",
                    icon = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(com.neptune.ui.theme.AppIcons.HighQuality))
            }
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 16.dp))
            com.neptune.ui.components.PillSegmented(listOf("Songs", "Albums", "Artists"), "Albums", { it }, {}, Modifier.padding(horizontal = 16.dp))
            songs.take(3).forEach { com.neptune.ui.components.SongListItem(it, onClick = {}, onPlayNext = {}) }
            androidx.compose.foundation.layout.Row {
                com.neptune.ui.components.ItemCard("Jai Mata", "2026", null, com.neptune.data.model.BrowseType.ALBUM, {})
                com.neptune.ui.components.ItemCard("Gehra Hua Afro Mix", "2026", null, com.neptune.data.model.BrowseType.ALBUM, {})
            }
        }
    }
}

