package com.moveventory.app

import com.moveventory.app.data.AttachmentCipher
import org.junit.Test
import org.junit.Assert.*

class AttachmentCipherInstrumentedTest {
    @Test fun authenticatedCipherRoundTripsBoundarySizesWithoutDatabaseOrFiles() {
        val alias="moveventory-cipher-test-"+java.util.UUID.randomUUID()
        val cipher=AttachmentCipher(keyAlias=alias)
        try {
            for(size in listOf(1024,65536,1048576,AttachmentCipher.MAX_FILE_BYTES)) {
                val bytes=ByteArray(size) { (it%251).toByte() }
                val encrypted=cipher.encrypt(bytes)
                try { assertArrayEquals("Cipher round-trip size $size",bytes,cipher.decrypt(encrypted)) }
                catch(error:Exception) { throw AssertionError("Cipher round-trip failed at $size bytes",error) }
            }
        } finally { java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(alias) } }
    }
}
