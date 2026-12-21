package code.name.monkey.retromusic.extensions

import code.name.monkey.retromusic.model.Song
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongMatchesQueryTest {
    private val song = Song(
        id = 1,
        title = "Paranoid Android",
        trackNumber = 2,
        year = 1997,
        duration = 383_000,
        data = "/music/file.mp3",
        dateModified = 0,
        albumId = 1,
        albumName = "OK Computer",
        artistId = 1,
        artistName = "Radiohead",
        composer = null,
        albumArtist = null
    )

    @Test
    fun matchesPartOfTitleArtistOrAlbum() {
        assertTrue(song.matchesQuery("Andro"))
        assertTrue(song.matchesQuery("Radio"))
        assertTrue(song.matchesQuery("Computer"))
    }

    @Test
    fun ignoresCase() {
        assertTrue(song.matchesQuery("pARANOID"))
        assertTrue(song.matchesQuery("RADIOHEAD"))
        assertTrue(song.matchesQuery("ok comp"))
    }

    @Test
    fun doesNotMatchOtherTextOrFields() {
        assertFalse(song.matchesQuery("Karma Police"))
        assertFalse(song.matchesQuery("file.mp3"))
    }
}
