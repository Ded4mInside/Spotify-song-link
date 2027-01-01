package com.ded4minside.songlinker.data

import com.ded4minside.songlinker.domain.SongLink
import com.ded4minside.songlinker.domain.SpotifyTrack
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFailsWith

class EncodedSongLinkRepositoryTest {
    private class MemoryStorage : SongLinkTextStorage {
        var value: String? = null
        override suspend fun read(): String? = value
        override suspend fun write(value: String) {
            this.value = value
        }
    }

    private fun link(id: String, enabled: Boolean = true) = SongLink(
        id = id,
        primaryTrack = SpotifyTrack("p-$id", "spotify:track:p-$id", "Primary", listOf("Artist")),
        followUpTrack = SpotifyTrack("f-$id", "spotify:track:f-$id", "Follow-up", listOf("Artist")),
        enabled = enabled,
        createdAtEpochMillis = 100L,
        updatedAtEpochMillis = 100L
    )

    private fun <T> runSuspend(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(object : Continuation<T> {
            override val context = EmptyCoroutineContext
            override fun resumeWith(value: Result<T>) {
                result = value
            }
        })
        return checkNotNull(result).getOrThrow()
    }

    @Test
    fun createsUpdatesAndDeletesByStableId() {
        val storage = MemoryStorage()
        val repository = EncodedSongLinkRepository(storage)
        val original = link("pair-1")
        val changed = original.copy(enabled = false, updatedAtEpochMillis = 200L)

        runSuspend {
            repository.upsert(original)
            repository.upsert(changed)
            assertEquals(listOf(changed), repository.getAll())
            assertEquals(changed, repository.getById("pair-1"))
            repository.delete("pair-1")
            assertEquals(emptyList(), repository.getAll())
            assertNull(repository.getById("pair-1"))
        }
    }

    @Test
    fun rejectsDuplicateIdsOnImport() {
        val repository = EncodedSongLinkRepository(MemoryStorage())
        runSuspend {
            assertFailsWith<IllegalArgumentException> {
                repository.replaceAll(listOf(link("same"), link("same")))
            }
        }
    }

    @Test
    fun replaceAllReplacesTheWholeCollection() {
        val storage = MemoryStorage()
        val repository = EncodedSongLinkRepository(storage)
        runSuspend {
            repository.upsert(link("old"))
            repository.replaceAll(listOf(link("new-1"), link("new-2", enabled = false)))
            assertEquals(listOf(link("new-1"), link("new-2", enabled = false)), repository.getAll())
        }
    }

    @Test
    fun invalidRestoreLeavesExistingDataUntouched() {
        val storage = MemoryStorage()
        val repository = EncodedSongLinkRepository(storage)
        runSuspend {
            repository.upsert(link("keep"))
            val originalDocument = storage.value
            val invalid = link("bad").copy(
                followUpTrack = link("bad").primaryTrack
            )
            assertFailsWith<IllegalArgumentException> {
                repository.replaceAll(listOf(invalid))
            }
            assertEquals(originalDocument, storage.value)
            assertEquals(listOf(link("keep")), repository.getAll())
        }
    }

    @Test
    fun movesPersistAndEditsPreserveOrder() {
        val storage = MemoryStorage()
        val repository = EncodedSongLinkRepository(storage)
        runSuspend {
            repository.replaceAll(listOf(link("a"), link("b"), link("c")))
            repository.move("b", -1)
            assertEquals(listOf("b", "a", "c"), repository.getAll().map { it.id })
            repository.upsert(link("a", enabled = false))
            repository.move("b", -1)
            val reloaded = EncodedSongLinkRepository(storage).getAll()
            assertEquals(listOf("b", "a", "c"), reloaded.map { it.id })
            assertEquals(false, reloaded[1].enabled)
        }
    }

    @Test
    fun observesChangesMadeByAnotherRepository() {
        val storage = MemoryStorage()
        val editor = EncodedSongLinkRepository(storage)
        val monitor = EncodedSongLinkRepository(storage)
        runSuspend {
            editor.upsert(link("pair"))
            assertEquals(listOf(link("pair")), monitor.getAll())
            val disabled = link("pair", enabled = false)
            editor.upsert(disabled)
            assertEquals(listOf(disabled), monitor.getAll())
            editor.delete("pair")
            assertEquals(emptyList(), monitor.getAll())
        }
    }

    @Test
    fun reloadsDataFromTheStorageDocument() {
        val storage = MemoryStorage()
        runSuspend {
            EncodedSongLinkRepository(storage).upsert(link("persisted"))
            assertEquals(listOf(link("persisted")), EncodedSongLinkRepository(storage).getAll())
        }
    }
}
