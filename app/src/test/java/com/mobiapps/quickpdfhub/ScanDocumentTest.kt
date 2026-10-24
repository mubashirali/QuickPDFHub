package com.mobiapps.quickpdfhub

import com.mobiapps.quickpdfhub.domain.ScanDocument
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanDocumentTest {
    @Test
    fun baseName_hasTimestampedScanPrefix() {
        assertTrue(Regex("Scan_\\d{8}_\\d{6}").matches(ScanDocument.baseName(0L)))
    }
}
