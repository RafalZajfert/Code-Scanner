package com.zajfert.codescanner.data.repository

import com.zajfert.codescanner.domain.model.ScanAction
import com.zajfert.codescanner.domain.model.ScanClassification
import com.zajfert.codescanner.domain.model.ScanContentType
import com.zajfert.codescanner.domain.model.ScanField
import com.zajfert.codescanner.domain.repository.ScanContentClassifierRepository
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

class ScanContentClassifierRepositoryImpl : ScanContentClassifierRepository {

    override fun classify(rawValue: String): ScanClassification {
        val trimmedValue = rawValue.trim()
        if (trimmedValue.isBlank()) {
            return buildTextClassification(rawValue = rawValue)
        }

        parseWifi(trimmedValue)?.let { return it }
        parseVCard(trimmedValue)?.let { return it }
        parseEvent(trimmedValue)?.let { return it }
        parseEmail(trimmedValue)?.let { return it }
        parseSms(trimmedValue)?.let { return it }
        parseCall(trimmedValue)?.let { return it }
        parseWhatsApp(trimmedValue)?.let { return it }
        parseHttpUrl(trimmedValue)?.let { return it }
        parsePackageName(trimmedValue)?.let { return it }

        return if (looksLikeTwoDimensionalBarcode(trimmedValue)) {
            buildTwoDimensionalBarcodeClassification(trimmedValue)
        } else {
            buildTextClassification(trimmedValue)
        }
    }

    private fun parseHttpUrl(rawValue: String): ScanClassification? {
        val normalizedUrl = normalizeHttpUrl(rawValue) ?: return null
        val uri = URI(normalizedUrl)
        val host = uri.host.orEmpty()
        val lowerHost = host.lowercase()
        val type = when {
            lowerHost.contains("facebook.") || lowerHost.contains("instagram.") || lowerHost.contains(
                "linkedin."
            ) || lowerHost.contains("x.com") || lowerHost.contains("twitter.") || lowerHost.contains(
                "tiktok."
            ) || lowerHost.contains("snapchat.") || lowerHost.contains("threads.") -> ScanContentType.SOCIAL_MEDIA

            normalizedUrl.endsWith(".pdf", ignoreCase = true) -> ScanContentType.PDF
            looksLikeImageUrl(normalizedUrl) -> ScanContentType.IMAGES
            looksLikeVideoUrl(normalizedUrl) -> ScanContentType.VIDEO
            else -> ScanContentType.LINK
        }

        val title = when (type) {
            ScanContentType.SOCIAL_MEDIA -> "Social Media"
            ScanContentType.PDF -> "PDF"
            ScanContentType.IMAGES -> "Images"
            ScanContentType.VIDEO -> "Video"
            else -> "Link"
        }

        return ScanClassification(
            type = type,
            title = title,
            description = "Open the scanned online resource or review its address.",
            fields = listOf(
                ScanField(label = "Host", value = host.ifBlank { normalizedUrl }),
                ScanField(label = "Address", value = normalizedUrl),
            ),
            actions = listOf(
                ScanAction(label = "Open in external browser", uri = normalizedUrl),
            ),
            webViewUrl = normalizedUrl,
        )
    }

    private fun parseEmail(rawValue: String): ScanClassification? {
        val candidate = when {
            rawValue.startsWith("mailto:", ignoreCase = true) -> rawValue
            emailPattern.matches(rawValue) -> "mailto:$rawValue"
            else -> return null
        }

        val uri = URI(candidate)
        val emailAddress = uri.schemeSpecificPart.substringBefore('?').removePrefix("//")
        val queryParameters = parseQuery(uri.rawQuery)
        val subject = queryParameters["subject"].orEmpty()
        val body = queryParameters["body"].orEmpty()

        return ScanClassification(
            type = ScanContentType.EMAIL,
            title = "E-mail",
            description = "Compose a message using the scanned recipient data.",
            fields = buildList {
                add(ScanField(label = "Recipient", value = emailAddress))
                if (subject.isNotBlank()) add(ScanField(label = "Subject", value = subject))
                if (body.isNotBlank()) add(ScanField(label = "Body", value = body))
            },
            actions = listOf(
                ScanAction(label = "Compose e-mail", uri = candidate),
            ),
        )
    }

    private fun parseCall(rawValue: String): ScanClassification? {
        val phoneNumber = when {
            rawValue.startsWith("tel:", ignoreCase = true) -> rawValue.removePrefix("tel:")
            else -> return null
        }.trim()

        return ScanClassification(
            type = ScanContentType.CALL,
            title = "Call",
            description = "Start a phone call with the scanned number.",
            fields = listOf(ScanField(label = "Phone", value = phoneNumber)),
            actions = listOf(ScanAction(label = "Call number", uri = "tel:$phoneNumber")),
        )
    }

    private fun parseSms(rawValue: String): ScanClassification? {
        val normalized = when {
            rawValue.startsWith("smsto:", ignoreCase = true) -> rawValue.replaceFirst(
                "smsto:", "sms:", ignoreCase = true
            )

            rawValue.startsWith("sms:", ignoreCase = true) -> rawValue
            else -> return null
        }

        val payload = normalized.removePrefix("sms:")
        val address = payload.substringBefore('?').substringBefore(':')
        val body = when {
            payload.contains('?') -> parseQuery(
                payload.substringAfter(
                    '?', missingDelimiterValue = ""
                )
            )["body"].orEmpty()

            payload.contains(':') -> payload.substringAfter(':', missingDelimiterValue = "")
            else -> ""
        }

        return ScanClassification(
            type = ScanContentType.SMS,
            title = "SMS",
            description = "Open the messaging app with the scanned recipient.",
            fields = buildList {
                add(ScanField(label = "Recipient", value = address))
                if (body.isNotBlank()) add(ScanField(label = "Message", value = body))
            },
            actions = listOf(
                ScanAction(
                    label = "Send SMS",
                    uri = buildSmsActionUri(
                        address = address,
                        body = body,
                    ),
                ),
            ),
        )
    }

    private fun parseWhatsApp(rawValue: String): ScanClassification? {
        val normalized = when {
            rawValue.startsWith("whatsapp://", ignoreCase = true) -> rawValue
            rawValue.startsWith(
                "https://wa.me/", ignoreCase = true
            ) || rawValue.startsWith("http://wa.me/", ignoreCase = true) -> rawValue

            rawValue.startsWith("https://api.whatsapp.com/", ignoreCase = true) -> rawValue
            else -> return null
        }

        return ScanClassification(
            type = ScanContentType.WHATSAPP,
            title = "WhatsApp",
            description = "Open the scanned WhatsApp conversation or deep link.",
            fields = listOf(ScanField(label = "Address", value = normalized)),
            actions = listOf(ScanAction(label = "Open WhatsApp", uri = normalized)),
            webViewUrl = normalized.takeIf { it.startsWith("http", ignoreCase = true) },
        )
    }

    private fun parseWifi(rawValue: String): ScanClassification? {
        if (!rawValue.startsWith("WIFI:", ignoreCase = true)) return null
        val content = rawValue.removePrefix("WIFI:")
        val entries = content.split(';').mapNotNull {
            val key = it.substringBefore(':', missingDelimiterValue = "").trim()
            val value = it.substringAfter(':', missingDelimiterValue = "").trim()
            if (key.isBlank()) null else key to value
        }.toMap()

        val ssid = entries["S"].orEmpty()
        val password = entries["P"].orEmpty()
        val encryption = entries["T"].ifNullOrBlank("Open")
        val hidden = entries["H"].ifNullOrBlank("false")

        return ScanClassification(
            type = ScanContentType.WIFI,
            title = "Wi-Fi",
            description = "Review the network credentials from the scanned code.",
            fields = listOf(
                ScanField(label = "SSID", value = ssid.ifBlank { "Unknown" }),
                ScanField(label = "Security", value = encryption),
                ScanField(label = "Password", value = password.ifBlank { "Not provided" }),
                ScanField(label = "Hidden", value = hidden),
            ),
            actions = listOf(
                ScanAction(
                    label = "Join network",
                    uri = buildWifiActionUri(
                        ssid = ssid,
                        password = password,
                        security = encryption,
                        hidden = hidden,
                    ),
                ),
            ),
        )
    }

    private fun parseVCard(rawValue: String): ScanClassification? {
        if (!rawValue.startsWith("BEGIN:VCARD", ignoreCase = true)) return null
        val parsedVCard = parseVCardPayload(rawValue.lines())

        val actions = buildList {
            parsedVCard.website?.let(::normalizeHttpUrl)?.let { url ->
                add(ScanAction(label = "Open link in external browser", uri = url))
            }
            add(
                ScanAction(
                    label = "Add to contacts",
                    uri = buildAddContactActionUri(
                        firstName = parsedVCard.firstName,
                        lastName = parsedVCard.lastName,
                        fullName = parsedVCard.fullName,
                        organization = parsedVCard.organization,
                        jobTitle = parsedVCard.jobTitle,
                        primaryPhone = parsedVCard.primaryPhone,
                        homePhone = parsedVCard.homePhone,
                        workPhone = parsedVCard.workPhone,
                        mobilePhone = parsedVCard.mobilePhone,
                        faxPhone = parsedVCard.faxPhone,
                        email = parsedVCard.email,
                        website = parsedVCard.website,
                        addressStreet = parsedVCard.address.street,
                        addressCity = parsedVCard.address.city,
                        addressRegion = parsedVCard.address.region,
                        addressPostalCode = parsedVCard.address.postalCode,
                        addressCountry = parsedVCard.address.country,
                    ),
                ),
            )
            parsedVCard.primaryPhone?.let { number ->
                add(ScanAction(label = "Call contact", uri = "tel:$number"))
            }
            parsedVCard.email?.let { address ->
                add(ScanAction(label = "Compose e-mail", uri = "mailto:$address"))
            }
        }

        return ScanClassification(
            type = ScanContentType.VCARD,
            title = "V-card",
            description = "Inspect the contact details encoded in the scanned card.",
            fields = buildList {
                add(ScanField(label = "Name", value = parsedVCard.fullName))
                if (parsedVCard.firstName.isNotBlank()) add(
                    ScanField(
                        label = "First name", value = parsedVCard.firstName
                    )
                )
                if (parsedVCard.lastName.isNotBlank()) add(
                    ScanField(
                        label = "Last name", value = parsedVCard.lastName
                    )
                )
                if (parsedVCard.organization.isNotBlank()) add(
                    ScanField(
                        label = "Organization", value = parsedVCard.organization
                    )
                )
                if (parsedVCard.jobTitle.isNotBlank()) add(
                    ScanField(
                        label = "Job title", value = parsedVCard.jobTitle
                    )
                )
                parsedVCard.homePhone?.let { add(ScanField(label = "Home number", value = it)) }
                parsedVCard.workPhone?.let { add(ScanField(label = "Work number", value = it)) }
                parsedVCard.mobilePhone?.let { add(ScanField(label = "Mobile", value = it)) }
                parsedVCard.faxPhone?.let { add(ScanField(label = "Fax", value = it)) }
                parsedVCard.email?.let { add(ScanField(label = "E-mail", value = it)) }
                parsedVCard.address.takeIf { it.isNotBlank() }?.let {
                    add(ScanField(label = "Street", value = it.street))
                    if (it.city.isNotBlank()) add(ScanField(label = "City", value = it.city))
                    if (it.region.isNotBlank()) add(ScanField(label = "Region", value = it.region))
                    if (it.postalCode.isNotBlank()) add(
                        ScanField(
                            label = "Postal code", value = it.postalCode
                        )
                    )
                    if (it.country.isNotBlank()) add(
                        ScanField(
                            label = "Country", value = it.country
                        )
                    )
                }
                parsedVCard.website?.let { add(ScanField(label = "Website", value = it)) }
            },
            actions = actions,
            webViewUrl = parsedVCard.website?.let(::normalizeHttpUrl),
        )
    }

    private fun parseEvent(rawValue: String): ScanClassification? {
        if (!rawValue.startsWith("BEGIN:VEVENT", ignoreCase = true)) return null
        val lines = rawValue.lines()
        val title = lines.firstValue(prefix = "SUMMARY:")?.substringAfter(':') ?: "Event"
        val location = lines.firstValue(prefix = "LOCATION:")?.substringAfter(':').orEmpty()
        val start = lines.firstValue(prefix = "DTSTART:")?.substringAfter(':').orEmpty()
        val end = lines.firstValue(prefix = "DTEND:")?.substringAfter(':').orEmpty()

        return ScanClassification(
            type = ScanContentType.EVENT,
            title = "Event",
            description = "Review the calendar event details from the scanned code.",
            fields = buildList {
                add(ScanField(label = "Title", value = title))
                if (location.isNotBlank()) add(ScanField(label = "Location", value = location))
                if (start.isNotBlank()) add(ScanField(label = "Start", value = start))
                if (end.isNotBlank()) add(ScanField(label = "End", value = end))
            },
        )
    }

    private fun parsePackageName(rawValue: String): ScanClassification? {
        if (!packageNamePattern.matches(rawValue)) return null
        val playStoreUrl = "https://play.google.com/store/apps/details?id=$rawValue"
        return ScanClassification(
            type = ScanContentType.APP,
            title = "App",
            description = "Open the scanned application package in the app store.",
            fields = listOf(ScanField(label = "Package", value = rawValue)),
            actions = listOf(ScanAction(label = "Open app page", uri = playStoreUrl)),
            webViewUrl = playStoreUrl,
        )
    }

    private fun buildTextClassification(rawValue: String): ScanClassification {
        return ScanClassification(
            type = ScanContentType.TEXT,
            title = "Text",
            description = "Plain text content detected in the scanned code.",
            fields = listOf(ScanField(label = "Content", value = rawValue)),
        )
    }

    private fun buildTwoDimensionalBarcodeClassification(rawValue: String): ScanClassification {
        return ScanClassification(
            type = ScanContentType.TWO_D_BARCODE,
            title = "2D Barcode",
            description = "Structured 2D barcode content detected but no richer parser matched it.",
            fields = listOf(ScanField(label = "Payload", value = rawValue)),
        )
    }

    private fun normalizeHttpUrl(rawValue: String): String? {
        val trimmedValue = rawValue.trim()
        if (trimmedValue.isBlank()) return null

        val candidate = if (trimmedValue.contains("://")) {
            trimmedValue
        } else {
            "https://$trimmedValue"
        }

        return runCatching {
            val uri = URI(candidate)
            val scheme = uri.scheme?.lowercase() ?: return null
            val host = uri.host?.lowercase() ?: return null
            if (scheme !in supportedSchemes) return null
            if (!host.matches(hostPattern)) return null

            URI(
                scheme,
                uri.userInfo,
                host,
                uri.port,
                uri.path,
                uri.query,
                uri.fragment,
            ).toString()
        }.getOrNull()
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split('&').mapNotNull { entry ->
            val key = entry.substringBefore('=', missingDelimiterValue = "")
            if (key.isBlank()) return@mapNotNull null
            val value = entry.substringAfter('=', missingDelimiterValue = "")
            decode(key) to decode(value)
        }.toMap()
    }

    private fun looksLikeImageUrl(url: String): Boolean {
        return imageExtensions.any { url.endsWith(it, ignoreCase = true) }
    }

    private fun looksLikeVideoUrl(url: String): Boolean {
        return videoExtensions.any {
            url.endsWith(
                it,
                ignoreCase = true
            )
        } || socialVideoHosts.any { host -> url.contains(host, ignoreCase = true) }
    }

    private fun looksLikeTwoDimensionalBarcode(rawValue: String): Boolean {
        return rawValue.contains('\n') || rawValue.contains(';') || rawValue.contains('|')
    }

    private fun decode(value: String): String {
        return URLDecoder.decode(value, "UTF-8")
    }

    private fun encode(value: String): String {
        return URLEncoder.encode(value, "UTF-8")
    }

    private fun buildWifiActionUri(
        ssid: String,
        password: String,
        security: String,
        hidden: String,
    ): String {
        return buildString {
            append("codescanner://wifi-connect")
            append("?ssid=")
            append(encode(ssid))
            append("&password=")
            append(encode(password))
            append("&security=")
            append(encode(security))
            append("&hidden=")
            append(encode(hidden))
        }
    }

    private fun buildSmsActionUri(
        address: String,
        body: String,
    ): String {
        return buildString {
            append("codescanner://sms-send")
            append("?address=")
            append(encode(address))
            append("&body=")
            append(encode(body))
        }
    }

    private fun buildAddContactActionUri(
        firstName: String,
        lastName: String,
        fullName: String,
        organization: String,
        jobTitle: String,
        primaryPhone: String?,
        homePhone: String?,
        workPhone: String?,
        mobilePhone: String?,
        faxPhone: String?,
        email: String?,
        website: String?,
        addressStreet: String,
        addressCity: String,
        addressRegion: String,
        addressPostalCode: String,
        addressCountry: String,
    ): String {
        return buildString {
            append("codescanner://add-contact")
            append("?firstName=")
            append(encode(firstName))
            append("&lastName=")
            append(encode(lastName))
            append("&fullName=")
            append(encode(fullName))
            append("&organization=")
            append(encode(organization))
            append("&jobTitle=")
            append(encode(jobTitle))
            append("&primaryPhone=")
            append(encode(primaryPhone.orEmpty()))
            append("&homePhone=")
            append(encode(homePhone.orEmpty()))
            append("&workPhone=")
            append(encode(workPhone.orEmpty()))
            append("&mobilePhone=")
            append(encode(mobilePhone.orEmpty()))
            append("&faxPhone=")
            append(encode(faxPhone.orEmpty()))
            append("&email=")
            append(encode(email.orEmpty()))
            append("&website=")
            append(encode(website.orEmpty()))
            append("&addressStreet=")
            append(encode(addressStreet))
            append("&addressCity=")
            append(encode(addressCity))
            append("&addressRegion=")
            append(encode(addressRegion))
            append("&addressPostalCode=")
            append(encode(addressPostalCode))
            append("&addressCountry=")
            append(encode(addressCountry))
        }
    }

    private fun parseVCardPayload(lines: List<String>): ParsedVCard {
        var fullName = ""
        var firstName = ""
        var lastName = ""
        var organization = ""
        var jobTitle = ""
        var email: String? = null
        var website: String? = null
        var primaryPhone: String? = null
        var homePhone: String? = null
        var workPhone: String? = null
        var mobilePhone: String? = null
        var faxPhone: String? = null
        var address = ParsedPostalAddress()

        lines.forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isBlank() || line.startsWith(
                    "BEGIN:", ignoreCase = true
                ) || line.startsWith("END:", ignoreCase = true)
            ) {
                return@forEach
            }

            val parsedLine = parseVCardLine(line) ?: return@forEach
            when (parsedLine.key) {
                "FN" -> fullName = parsedLine.value
                "N" -> {
                    val components = parsedLine.value.split(';')
                    lastName = components.getOrNull(0).orEmpty()
                    firstName = components.getOrNull(1).orEmpty()
                    if (fullName.isBlank()) {
                        fullName = listOf(firstName, lastName).filter { it.isNotBlank() }
                            .joinToString(separator = " ").ifBlank { "Contact" }
                    }
                }

                "ORG" -> organization = parsedLine.value.substringBefore(';')
                "TITLE" -> jobTitle = parsedLine.value
                "EMAIL" -> if (email.isNullOrBlank()) email = parsedLine.value
                "URL" -> if (website.isNullOrBlank() && normalizeHttpUrl(parsedLine.value) != null) website =
                    parsedLine.value

                "TEL" -> {
                    val phoneType = parsedLine.params
                    when {
                        phoneType.contains("FAX") -> if (faxPhone.isNullOrBlank()) faxPhone =
                            parsedLine.value

                        phoneType.contains("HOME") -> if (homePhone.isNullOrBlank()) homePhone =
                            parsedLine.value

                        phoneType.contains("CELL") || phoneType.contains("MOBILE") -> if (mobilePhone.isNullOrBlank()) mobilePhone =
                            parsedLine.value

                        phoneType.contains("WORK") -> if (workPhone.isNullOrBlank()) workPhone =
                            parsedLine.value

                        else -> if (primaryPhone.isNullOrBlank()) primaryPhone = parsedLine.value
                    }
                    if (primaryPhone.isNullOrBlank()) {
                        primaryPhone = parsedLine.value
                    }
                }

                "ADR" -> {
                    val components = parsedLine.value.split(';')
                    val extended = components.getOrNull(1).orEmpty()
                    val street = components.getOrNull(2).orEmpty()
                    address = ParsedPostalAddress(
                        street = listOf(extended, street).filter { it.isNotBlank() }
                            .joinToString(", "),
                        city = components.getOrNull(3).orEmpty(),
                        region = components.getOrNull(4).orEmpty(),
                        postalCode = components.getOrNull(5).orEmpty(),
                        country = components.getOrNull(6).orEmpty(),
                    )
                }
            }
        }

        if (fullName.isBlank()) {
            fullName =
                listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(separator = " ")
                    .ifBlank { organization.ifBlank { "Contact" } }
        }

        return ParsedVCard(
            fullName = fullName,
            firstName = firstName,
            lastName = lastName,
            organization = organization,
            jobTitle = jobTitle,
            primaryPhone = primaryPhone ?: mobilePhone ?: homePhone ?: workPhone,
            homePhone = homePhone,
            workPhone = workPhone,
            mobilePhone = mobilePhone,
            faxPhone = faxPhone,
            email = email,
            website = website,
            address = address,
        )
    }

    private fun parseVCardLine(line: String): ParsedVCardLine? {
        val separatorIndex = line.indexOf(':')
        if (separatorIndex <= 0) return null

        val keyPart = line.substring(0, separatorIndex)
        val value = decodeVCardValue(line.substring(separatorIndex + 1))
        val segments = keyPart.split(';')
        val key = segments.first().substringAfterLast('.').uppercase()
        val params = segments.drop(1).flatMap { segment ->
                segment.substringAfter('=', segment).split(',').map { it.uppercase() }
            }

        return ParsedVCardLine(
            key = key,
            params = params,
            value = value,
        )
    }

    private fun decodeVCardValue(value: String): String {
        return value.replace("\\n", "\n").replace("\\N", "\n").replace("\\;", ";")
            .replace("\\,", ",").replace("\\\\", "\\").trim()
    }

    private fun List<String>.firstValue(prefix: String): String? {
        return firstOrNull { it.startsWith(prefix, ignoreCase = true) }
    }

    private fun String?.ifNullOrBlank(defaultValue: String): String {
        return if (this.isNullOrBlank()) defaultValue else this
    }

    private companion object {
        val supportedSchemes = setOf("http", "https")
        val hostPattern = Regex(
            pattern = "^(localhost|(?=.{1,253}$)(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63})$",
            option = RegexOption.IGNORE_CASE,
        )
        val emailPattern =
            Regex("^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$", RegexOption.IGNORE_CASE)
        val packageNamePattern = Regex("^[a-zA-Z][a-zA-Z0-9_]*(?:\\.[a-zA-Z][a-zA-Z0-9_]*){1,}$")
        val imageExtensions = listOf(".png", ".jpg", ".jpeg", ".gif", ".webp", ".bmp", ".svg")
        val videoExtensions = listOf(".mp4", ".mov", ".avi", ".mkv", ".webm", ".m4v")
        val socialVideoHosts = listOf("youtube.com", "youtu.be", "vimeo.com")
    }
}

private data class ParsedVCard(
    val fullName: String,
    val firstName: String,
    val lastName: String,
    val organization: String,
    val jobTitle: String,
    val primaryPhone: String?,
    val homePhone: String?,
    val workPhone: String?,
    val mobilePhone: String?,
    val faxPhone: String?,
    val email: String?,
    val website: String?,
    val address: ParsedPostalAddress,
)

private data class ParsedPostalAddress(
    val street: String = "",
    val city: String = "",
    val region: String = "",
    val postalCode: String = "",
    val country: String = "",
) {
    fun isNotBlank(): Boolean {
        return listOf(street, city, region, postalCode, country).any { it.isNotBlank() }
    }
}

private data class ParsedVCardLine(
    val key: String,
    val params: List<String>,
    val value: String,
)


