package app.watchd.core.data.credits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CompanyKeyTest {
    @Test
    fun legalSuffixesAndPunctuationDoNotMatter() {
        assertEquals(companyKey("Mappa"), companyKey("MAPPA Co., Ltd."))
        assertEquals(companyKey("Kyoto Animation"), companyKey("Kyoto Animation Inc."))
        assertEquals(companyKey("A-1 Pictures"), companyKey("A1 Pictures"))
    }

    @Test
    fun differentNamesStayDifferent() {
        assertNotEquals(companyKey("Studio MAPPA"), companyKey("MAPPA"))
        assertNotEquals(companyKey("Toho Animation"), companyKey("Toho"))
    }

    @Test
    fun aNameThatIsOnlyASuffixIsKept() {
        assertEquals("inc", companyKey("Inc."))
    }
}
