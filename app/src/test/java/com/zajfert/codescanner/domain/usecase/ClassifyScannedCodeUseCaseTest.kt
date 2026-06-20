package com.zajfert.codescanner.domain.usecase

import com.zajfert.codescanner.data.repository.ScanContentClassifierRepositoryImpl
import com.zajfert.codescanner.domain.model.ScanContentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassifyScannedCodeUseCaseTest {

    private val useCase = ClassifyScannedCodeUseCase(
        repository = ScanContentClassifierRepositoryImpl(),
    )

    @Test
    fun `classifies http links as web links`() {
        val result = useCase(
            rawValue = "https://zajfert.com",
            formatDisplayName = "QR Code",
        )

        assertEquals(ScanContentType.LINK, result.contentType)
        assertEquals("https://zajfert.com", result.webViewUrl)
    }

    @Test
    fun `adds https scheme when a domain is scanned`() {
        val result = useCase(
            rawValue = "zajfert.com/manuals",
            formatDisplayName = "QR Code",
        )

        assertEquals(ScanContentType.LINK, result.contentType)
        assertEquals("https://zajfert.com/manuals", result.webViewUrl)
    }

    @Test
    fun `keeps plain text as text content`() {
        val result = useCase(
            rawValue = "HELLO-1234",
            formatDisplayName = "Code 128",
        )

        assertEquals(ScanContentType.TEXT, result.contentType)
        assertNull(result.webViewUrl)
    }

    @Test
    fun `classifies mailto payload as e-mail`() {
        val result = useCase(
            rawValue = "mailto:hello@example.com?subject=Hi",
            formatDisplayName = "QR Code",
        )

        assertEquals(ScanContentType.EMAIL, result.contentType)
        assertEquals("E-mail", result.title)
        assertEquals("hello@example.com", result.fields.first().value)
    }

    @Test
    fun `classifies wifi payload as wifi`() {
        val result = useCase(
            rawValue = "WIFI:T:WPA;S:Office;P:secret123;;",
            formatDisplayName = "QR Code",
        )

        assertEquals(ScanContentType.WIFI, result.contentType)
        assertEquals("Wi-Fi", result.title)
        assertEquals("Office", result.fields.first().value)
        assertEquals("Join network", result.actions.first().label)
        assertEquals(true, result.actions.first().uri.startsWith("codescanner://wifi-connect"))
    }

    @Test
    fun `classifies sms payload with special action uri`() {
        val result = useCase(
            rawValue = "sms:+48123123123?body=Hello%20world",
            formatDisplayName = "QR Code",
        )

        assertEquals(ScanContentType.SMS, result.contentType)
        assertEquals("Send SMS", result.actions.first().label)
        assertEquals(true, result.actions.first().uri.startsWith("codescanner://sms-send"))
    }

    @Test
    fun `classifies vcard with add to contacts action`() {
        val result = useCase(
            rawValue = "BEGIN:VCARD\nFN:John Doe\nTEL:+48123123123\nEMAIL:john@example.com\nEND:VCARD",
            formatDisplayName = "QR Code",
        )

        assertEquals(ScanContentType.VCARD, result.contentType)
        assertEquals("Add to contacts", result.actions.first().label)
        assertEquals(true, result.actions.first().uri.startsWith("codescanner://add-contact"))
    }

    @Test
    fun `maps structured vcard fields for contact insert`() {
        val result = useCase(
            rawValue = "BEGIN:VCARD\nN:Doe;Jane;;;\nFN:Jane Doe\nORG:Acme Inc\nTITLE:Designer\nTEL;TYPE=HOME:+48111111111\nTEL;TYPE=FAX:+48222222222\nADR;TYPE=HOME:;;Main Street 1;Warsaw;Mazowieckie;00-001;Poland\nURL:https://example.com\nEND:VCARD",
            formatDisplayName = "QR Code",
        )

        val addContactAction = result.actions.first { it.label == "Add to contacts" }

        assertEquals(ScanContentType.VCARD, result.contentType)
        assertEquals(true, addContactAction.uri.contains("firstName=Jane"))
        assertEquals(true, addContactAction.uri.contains("lastName=Doe"))
        assertEquals(true, addContactAction.uri.contains("organization=Acme+Inc"))
        assertEquals(true, addContactAction.uri.contains("jobTitle=Designer"))
        assertEquals(true, addContactAction.uri.contains("homePhone=%2B48111111111"))
        assertEquals(true, addContactAction.uri.contains("faxPhone=%2B48222222222"))
        assertEquals(true, addContactAction.uri.contains("website=https%3A%2F%2Fexample.com"))
        assertEquals(true, result.fields.any { it.label == "First name" && it.value == "Jane" })
        assertEquals(true, result.fields.any { it.label == "Last name" && it.value == "Doe" })
        assertEquals(true, result.fields.any { it.label == "Fax" && it.value == "+48222222222" })
        assertEquals(true, result.fields.any { it.label == "Street" && it.value == "Main Street 1" })
    }

    @Test
    fun `classifies instagram links as social media`() {
        val result = useCase(
            rawValue = "https://instagram.com/zajfert",
            formatDisplayName = "QR Code",
        )

        assertEquals(ScanContentType.SOCIAL_MEDIA, result.contentType)
        assertEquals("https://instagram.com/zajfert", result.webViewUrl)
    }
}


