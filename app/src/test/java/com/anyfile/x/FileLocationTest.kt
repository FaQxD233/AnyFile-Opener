package com.anyfile.x

import com.anyfile.x.files.FileLocation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FileLocationTest {

    @Test
    fun keepsPathsOfOtherApps() {
        val privatePath = "/data/data/com.example.chat/files/3d/36/report.pptx"
        assertEquals(privatePath, FileLocation.descriptorPath(privatePath))
        val sharedPath = "/storage/emulated/0/Android/data/com.example.chat/received/report.pdf"
        assertEquals(sharedPath, FileLocation.descriptorPath(sharedPath))
    }

    @Test
    fun rewritesSystemMountsOfSharedStorage() {
        assertEquals(
            "/storage/emulated/0/DCIM/a.jpg",
            FileLocation.descriptorPath("/mnt/user/0/emulated/0/DCIM/a.jpg")
        )
        assertEquals(
            "/storage/1234-5678/Music/b.mp3",
            FileLocation.descriptorPath("/mnt/user/10/1234-5678/Music/b.mp3")
        )
        assertEquals(
            "/storage/emulated/10/Download/c.pdf",
            FileLocation.descriptorPath("/data/media/10/Download/c.pdf")
        )
    }

    @Test
    fun rejectsDescriptorsWithoutAFile() {
        assertNull(FileLocation.descriptorPath("pipe:[12345]"))
        assertNull(FileLocation.descriptorPath("/mnt/appfuse/10123_2/5"))
        assertNull(FileLocation.descriptorPath("/memfd:copy (deleted)"))
        assertNull(FileLocation.descriptorPath("/data/data/com.example.chat/cache/a.bin (deleted)"))
    }
}
