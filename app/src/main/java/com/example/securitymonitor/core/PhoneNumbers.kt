package com.example.securitymonitor.core

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil

object PhoneNumbers {
    private val phones by lazy { PhoneNumberUtil.getInstance() }
    private val format = Regex("""\+?[0-9][0-9 ().\-]*""")

    fun normalize(value: String): String? {
        val input = value.trim()
        if (!format.matches(input)) return null
        val parsed = try {
            phones.parse(input, "PE")
        } catch (_: NumberParseException) {
            return null
        }
        if (!phones.isValidNumber(parsed)) return null
        return phones.format(parsed, PhoneNumberUtil.PhoneNumberFormat.E164)
    }
}
