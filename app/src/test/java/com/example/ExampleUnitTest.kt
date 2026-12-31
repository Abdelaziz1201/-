package com.example

import com.example.data.AdminConfig
import com.example.data.DriverApprovalStatus
import com.example.data.MoroccanPhoneHelper
import com.example.data.NadorLocations
import com.example.data.TaxiType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun moroccanPhoneHelper_validatesAndFormatsCorrectly() {
        assertTrue(MoroccanPhoneHelper.isValid("0612345678"))
        assertTrue(MoroccanPhoneHelper.isValid("+212612345678"))
        assertTrue(MoroccanPhoneHelper.isValid("00212 712-345678"))
        assertTrue(MoroccanPhoneHelper.isValid("0536601234"))
        assertFalse(MoroccanPhoneHelper.isValid("0112345678"))
        assertFalse(MoroccanPhoneHelper.isValid("061234"))
        assertEquals("+212612345678", MoroccanPhoneHelper.toE164("0612345678"))
        assertEquals("+212612345678", MoroccanPhoneHelper.toE164("+212 6 12 34 56 78"))
        assertTrue(MoroccanPhoneHelper.isValidE164("0612345678"))
    }

    @Test
    fun enums_safeValueOfHandlesUnknownValues() {
        assertEquals(TaxiType.PETIT, TaxiType.safeValueOf(null))
        assertEquals(TaxiType.PETIT, TaxiType.safeValueOf("UNKNOWN"))
        assertEquals(TaxiType.GRAND, TaxiType.safeValueOf("GRAND"))

        assertEquals(DriverApprovalStatus.PENDING, DriverApprovalStatus.safeValueOf(null))
        assertEquals(DriverApprovalStatus.APPROVED, DriverApprovalStatus.safeValueOf("APPROVED"))
    }

    @Test
    fun adminConfig_requiresVerifiedMatchingEmail() {
        assertTrue(AdminConfig.isAdmin("Abdelazizsekali93@gmail.com", isEmailVerified = true))
        assertFalse(AdminConfig.isAdmin("Abdelazizsekali93@gmail.com", isEmailVerified = false))
        assertFalse(AdminConfig.isAdmin("other@gmail.com", isEmailVerified = true))
    }

    @Test
    fun nadorLocations_fareAndZoneLogicStayWithinBounds() {
        assertEquals(9, NadorLocations.minFareDh(TaxiType.PETIT))
        assertEquals(10, NadorLocations.minFareDh(TaxiType.GRAND))
        assertTrue(NadorLocations.suggestedFareDh(2.0, TaxiType.PETIT, 1) >= 9)
        assertTrue(NadorLocations.suggestedFareDh(15.0, TaxiType.GRAND, 2) >= 10)
        assertEquals(TaxiType.GRAND, NadorLocations.suggestedTaxiType("CENTRE", "SELOUANE"))
        assertEquals(TaxiType.PETIT, NadorLocations.suggestedTaxiType("CENTRE", "CORNICHE"))
    }
}
