package com.sosmesh.app

import com.sosmesh.app.util.ContactError
import com.sosmesh.app.util.ContactValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContactValidatorTest {

    @Test fun blankNameIsRejected() {
        assertEquals(ContactError.NAME_EMPTY, ContactValidator.validateName(""))
        assertEquals(ContactError.NAME_EMPTY, ContactValidator.validateName("   "))
        assertNull(ContactValidator.validateName("Mum"))
    }

    @Test fun emptyPhoneIsRejected() {
        assertEquals(ContactError.PHONE_EMPTY, ContactValidator.validatePhone("  "))
    }

    @Test fun commonPhoneFormatsAreAccepted() {
        listOf("9876543210", "+91 98765 43210", "(020) 7946-0958", "+14155552671").forEach {
            assertNull("should accept $it", ContactValidator.validatePhone(it))
        }
    }

    @Test fun lettersSymbolsAndMisplacedPlusAreRejected() {
        listOf("98765abc10", "12*34#5678", "98765+43210", "++919876543210").forEach {
            assertEquals("should reject $it", ContactError.PHONE_INVALID, ContactValidator.validatePhone(it))
        }
    }

    @Test fun tooFewOrTooManyDigitsAreRejected() {
        assertEquals(ContactError.PHONE_INVALID, ContactValidator.validatePhone("1234"))
        assertEquals(ContactError.PHONE_INVALID, ContactValidator.validatePhone("1234567890123456"))
    }

    @Test fun normalizeKeepsLeadingPlusAndDigitsOnly() {
        assertEquals("+919876543210", ContactValidator.normalizePhone(" +91 98765-43210 "))
        assertEquals("02079460958", ContactValidator.normalizePhone("(020) 7946 0958"))
    }
}
