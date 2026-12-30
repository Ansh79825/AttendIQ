package com.attendiq.core.data

import com.attendiq.core.data.firebase.FirebaseConfigGuard
import com.attendiq.core.data.firebase.NoteFileUtils
import com.attendiq.core.data.firebase.NoteVisibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteFileUtilsTest {

    @Test
    fun supportedFileTypes_allowsDocsPdfsImages() {
        assertTrue(NoteFileUtils.isSupportedFile("unit1.pdf", "application/pdf"))
        assertTrue(NoteFileUtils.isSupportedFile("board.jpg", "image/jpeg"))
        assertTrue(NoteFileUtils.isSupportedFile("slides.pptx", "application/vnd.openxmlformats-officedocument.presentationml.presentation"))
        assertTrue(NoteFileUtils.isSupportedFile("assignment.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"))
        assertFalse(NoteFileUtils.isSupportedFile("script.apk", "application/vnd.android.package-archive"))
        assertFalse(NoteFileUtils.isSupportedFile("malware.exe", "application/x-msdownload"))
    }

    @Test
    fun fileSizeLimit_enforcesTenMbCap() {
        assertTrue(NoteFileUtils.isWithinSizeLimit(1024L))
        assertTrue(NoteFileUtils.isWithinSizeLimit(FirebaseConfigGuard.DEFAULT_MAX_FILE_BYTES))
        assertFalse(NoteFileUtils.isWithinSizeLimit(0L))
        assertFalse(NoteFileUtils.isWithinSizeLimit(FirebaseConfigGuard.DEFAULT_MAX_FILE_BYTES + 1L))
    }

    @Test
    fun storagePath_separatesCommunityAndPrivateNotes() {
        val pub = NoteFileUtils.buildStoragePath(NoteVisibility.COMMUNITY, "uid123", "n456", "Software Testing Unit 1.pdf")
        val priv = NoteFileUtils.buildStoragePath(NoteVisibility.PRIVATE, "uid123", "n456", "secret notes?.pdf")
        assertEquals("community_notes/uid123/n456/Software_Testing_Unit_1.pdf", pub)
        assertEquals("private_notes/uid123/n456/secret_notes_.pdf", priv)
    }

    @Test
    fun sha256Hash_isDeterministicAnd64HexChars() {
        val a = NoteFileUtils.sha256Hex("Bunkify DTU Notes".toByteArray())
        val b = NoteFileUtils.sha256Hex("Bunkify DTU Notes".toByteArray())
        val c = NoteFileUtils.sha256Hex("Different Content".toByteArray())
        assertEquals(64, a.length)
        assertEquals(a, b)
        assertFalse(a == c)
    }
}
