package com.example

import com.example.cases.FormSchemaParser
import com.example.localization.AcmsLanguage
import com.example.localization.FormText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormLocaleTest {
    @Test fun optionsKeepTheirWireValues() {
        val fields = FormSchemaParser.parse("""[{"key":"type","type":"select","label":"Type","options":["تمدید"],"optionLabels":{"تمدید":"Renewal"}}]""")
        val item = fields.single().options.single()
        assertEquals("تمدید", item.value)
        assertEquals("Renewal", item.label)
    }

    @Test fun everyFormMessageHasTextForAllLanguages() {
        AcmsLanguage.entries.forEach { lang ->
            FormText.entries.forEach { assertTrue(it.inLanguage(lang).isNotBlank()) }
        }
    }
}
