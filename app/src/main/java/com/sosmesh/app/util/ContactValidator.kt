package com.sosmesh.app.util

// Why an enum and not a text message: this file has no idea about screens or languages.
// The View decides how to word each error. (Keeps rules separate from presentation.)
enum class ContactError { NAME_EMPTY, PHONE_EMPTY, PHONE_INVALID, PHONE_DUPLICATE }

// One job: the rules for what counts as a valid trusted contact. Pure Kotlin, so it is trivial to unit-test.
object ContactValidator {

    // E.164 (the international phone standard) allows at most 15 digits.
    private const val MIN_DIGITS = 5
    private const val MAX_DIGITS = 15

    // Optional leading "+", then digits and common separators people type: space, dash, brackets.
    private val allowedShape = Regex("""^\+?[0-9 ()\-]+$""")

    fun validateName(name: String): ContactError? =
        if (name.isBlank()) ContactError.NAME_EMPTY else null

    fun validatePhone(phone: String): ContactError? {
        val trimmed = phone.trim()
        if (trimmed.isEmpty()) return ContactError.PHONE_EMPTY
        if (!allowedShape.matches(trimmed)) return ContactError.PHONE_INVALID
        val digits = trimmed.count { it.isDigit() }
        return if (digits in MIN_DIGITS..MAX_DIGITS) null else ContactError.PHONE_INVALID
    }

    // Store numbers in one clean form ("+919876543210"). Why: SmsManager wants a plain number,
    // and "98765 43210" vs "9876543210" must count as the SAME person when we check for duplicates.
    fun normalizePhone(phone: String): String {
        val trimmed = phone.trim()
        val plus = if (trimmed.startsWith("+")) "+" else ""
        return plus + trimmed.filter { it.isDigit() }
    }
}
