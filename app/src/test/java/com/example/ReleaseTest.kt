package com.example

import com.example.update.Release
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ReleaseTest {
    private val hash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val release = Release(6, 3, hash)

    @Test
    fun onlyNewerVersionsBlockEntry() {
        assertTrue(release.required(5))
        assertFalse(release.required(6))
        assertFalse(release.required(7))
    }

    @Test
    fun rejectsInvalidMetadata() {
        assertTrue(runCatching { Release(0, 3, hash) }.isFailure)
        assertTrue(runCatching { Release(7, 0, hash) }.isFailure)
        assertTrue(runCatching { Release(7, 250000001, hash) }.isFailure)
        assertTrue(runCatching { Release(7, 3, "bad") }.isFailure)
    }

    @Test
    fun downloadMustMatchLengthAndDigest() {
        val temp = File.createTempFile("update", ".part")
        try {
            for (bad in listOf("ab", "abd", "abcd")) {
                assertTrue(
                    runCatching { release.copyVerified(bad.byteInputStream(), temp) {} }.isFailure
                )
            }
            var progress = 0
            release.copyVerified("abc".byteInputStream(), temp) { progress = it }
            assertEquals(100, progress)
            assertEquals("abc", temp.readText())
        } finally {
            temp.delete()
        }
    }
}
