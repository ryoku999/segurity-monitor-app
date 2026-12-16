package com.example.securitymonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneNumbersTest {
    @Test
    fun normalizesPeruvianMobileNumbersToE164() {
        assertEquals("+51900000000", PhoneNumbers.normalize("900 000 000"))
        assertEquals("+51900000000", PhoneNumbers.normalize("+51 (900) 000-000"))
    }

    @Test
    fun preservesAnExplicitInternationalCountryCode() {
        assertEquals("+12025550123", PhoneNumbers.normalize("+1 (202) 555-0123"))
    }

    @Test
    fun rejectsShortCodesAndNames() {
        assertNull(PhoneNumbers.normalize("12345"))
        assertNull(PhoneNumbers.normalize("Sucursal Demo"))
        assertNull(PhoneNumbers.normalize("900000000 ext. 2"))
    }
}
