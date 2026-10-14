package io.github.lumkit.tweak.common.feature

import io.github.lumkit.tweak.common.shell.ReusableShells

enum class SavedWifiSecurity {
    Open,
    Wep,
    Wpa,
    Wpa3,
    Enterprise,
    Owe,
}

data class SavedWifi(
    val ssid: String,
    val password: String?,
    val security: SavedWifiSecurity,
)

internal val WIFI_CONFIG_PATHS = listOf(
    "/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml",
    "/data/misc/wifi/WifiConfigStore.xml",
    "/data/misc/wifi/wpa_supplicant.conf",
)

private const val STORE_BEGIN = "WIFI_STORE_BEGIN"
private const val STORE_END = "WIFI_STORE_END"

internal fun savedWifiReadScript(): String = buildString {
    appendLine("found=0")
    WIFI_CONFIG_PATHS.forEach { path ->
        val quoted = shellQuote(path)
        appendLine("if [ -r $quoted ]; then")
        appendLine("echo $STORE_BEGIN")
        appendLine("cat $quoted")
        appendLine("echo")
        appendLine("echo $STORE_END")
        appendLine("found=1")
        appendLine("fi")
    }
    appendLine("if [ \"\$found\" -eq 0 ]; then echo WIFI_STORE_MISSING; fi")
}

suspend fun loadSavedWifiNetworks(): List<SavedWifi> =
    parseSavedWifiDump(ReusableShells.execSync(savedWifiReadScript()))

internal fun parseSavedWifiDump(dump: String): List<SavedWifi> {
    val sections = mutableListOf<String>()
    var cursor = 0
    while (cursor < dump.length) {
        val begin = dump.indexOf(STORE_BEGIN, cursor)
        if (begin < 0) break
        val contentStart = begin + STORE_BEGIN.length
        val end = dump.indexOf(STORE_END, contentStart)
        if (end < 0) break
        sections += dump.substring(contentStart, end)
        cursor = end + STORE_END.length
    }
    return sections.flatMap { section ->
        when {
            section.contains("<Network") -> parseWifiConfigStore(section)
            section.contains("network=") -> parseWpaSupplicant(section)
            else -> emptyList()
        }
    }.distinctBy { Triple(it.ssid, it.password, it.security) }
}

internal fun parseWifiConfigStore(xml: String): List<SavedWifi> {
    val networks = mutableListOf<SavedWifi>()
    var cursor = 0
    while (cursor < xml.length) {
        val start = xml.indexOf("<Network>", cursor)
        if (start < 0) break
        val end = xml.indexOf("</Network>", start)
        if (end < 0) break
        parseWifiNetwork(xml.substring(start, end))?.let(networks::add)
        cursor = end + "</Network>".length
    }
    return networks
}

internal fun parseWpaSupplicant(text: String): List<SavedWifi> {
    val block = Regex("(?s)network\\s*=\\s*\\{([^}]*)}")
    return block.findAll(text).mapNotNull { match ->
        val body = match.groupValues[1]
        val ssid = wpaField(body, "ssid")?.let(::decodeWpaQuotedOrRaw)?.takeIf { it.isNotEmpty() }
            ?: return@mapNotNull null
        val psk = wpaField(body, "psk")?.let(::decodeWpaQuotedOrRaw)?.takeIf { it.isNotEmpty() }
        val wep = (0..3).firstNotNullOfOrNull { index ->
            wpaField(body, "wep_key$index")?.let(::decodeWpaQuotedOrRaw)?.takeIf { it.isNotEmpty() }
        }
        val keyMgmt = wpaField(body, "key_mgmt").orEmpty()
        val security = when {
            keyMgmt.contains("SAE") -> SavedWifiSecurity.Wpa3
            keyMgmt.contains("EAP") || keyMgmt.contains("IEEE8021X") -> SavedWifiSecurity.Enterprise
            keyMgmt.contains("WPA") || keyMgmt.contains("WAPI") -> SavedWifiSecurity.Wpa
            keyMgmt.contains("OWE") -> SavedWifiSecurity.Owe
            wep != null -> SavedWifiSecurity.Wep
            else -> SavedWifiSecurity.Open
        }
        SavedWifi(
            ssid = ssid,
            password = psk ?: wep,
            security = security,
        )
    }.toList()
}

private fun parseWifiNetwork(block: String): SavedWifi? {
    val ssid = xmlString(block, "SSID")?.takeIf { it.isNotEmpty() } ?: return null
    val psk = xmlString(block, "PreSharedKey")
    val enterprise = xmlString(block, "Password")
    val wep = wepKey(block)
    val security = wifiSecurity(xmlStringRaw(block, "AllowedKeyMgmt"), wep != null)
    val password = psk ?: enterprise ?: wep
    return SavedWifi(ssid = ssid, password = password, security = security)
}

internal fun wifiSecurity(keyMgmtHex: String?, hasWep: Boolean): SavedWifiSecurity {
    val bits = keyMgmtBits(keyMgmtHex)
    val sae = bits.hasBit(8) || bits.hasBit(17)
    val eap = bits.hasBit(2) || bits.hasBit(3) || bits.hasBit(7) || bits.hasBit(10) || bits.hasBit(12) || bits.hasBit(14)
    val wpa = bits.hasBit(1) || bits.hasBit(4) || bits.hasBit(6) || bits.hasBit(11) || bits.hasBit(13)
    val owe = bits.hasBit(9)
    return when {
        sae -> SavedWifiSecurity.Wpa3
        eap -> SavedWifiSecurity.Enterprise
        wpa -> SavedWifiSecurity.Wpa
        owe -> SavedWifiSecurity.Owe
        hasWep -> SavedWifiSecurity.Wep
        else -> SavedWifiSecurity.Open
    }
}

internal fun keyMgmtBits(hex: String?): Long {
    val clean = hex?.trim().orEmpty()
    if (clean.isEmpty() || clean.any { it !in '0'..'9' && it !in 'a'..'f' && it !in 'A'..'F' }) {
        return 0L
    }
    val padded = if (clean.length % 2 == 1) "0$clean" else clean
    var bits = 0L
    var shift = 0
    var index = 0
    while (index + 1 < padded.length && shift <= 56) {
        val byte = padded.substring(index, index + 2).toInt(16)
        bits = bits or (byte.toLong() shl shift)
        shift += 8
        index += 2
    }
    return bits
}

private fun Long.hasBit(index: Int): Boolean = this and (1L shl index) != 0L

private fun xmlString(block: String, name: String): String? =
    xmlStringRaw(block, name)?.let(::unescapeWifiXml)?.let(::stripWifiQuotes)?.takeIf { it.isNotEmpty() }

private fun xmlStringRaw(block: String, name: String): String? =
    Regex("""<string name="$name">([^<]*)</string>""").find(block)?.groupValues?.get(1)

private fun wepKey(block: String): String? {
    val marker = """<string-array name="WEPKeys""""
    val start = block.indexOf(marker)
    if (start < 0) return null
    val end = block.indexOf("</string-array>", start).let { if (it < 0) block.length else it }
    return Regex("""value="([^"]*)"""")
        .findAll(block.substring(start, end))
        .map { unescapeWifiXml(it.groupValues[1]).let(::stripWifiQuotes) }
        .firstOrNull { it.isNotEmpty() }
}

internal fun unescapeWifiXml(value: String): String {
    val out = StringBuilder(value.length)
    var index = 0
    while (index < value.length) {
        if (value[index] != '&') {
            out.append(value[index])
            index++
            continue
        }
        val semi = value.indexOf(';', index)
        if (semi < 0) {
            out.append(value[index])
            index++
            continue
        }
        val entity = value.substring(index, semi + 1)
        val mapped = when (entity) {
            "&quot;" -> "\""
            "&amp;" -> "&"
            "&lt;" -> "<"
            "&gt;" -> ">"
            "&apos;" -> "'"
            else -> xmlNumericEntity(entity)
        }
        if (mapped == null) {
            out.append(value[index])
            index++
        } else {
            out.append(mapped)
            index = semi + 1
        }
    }
    return out.toString()
}

private fun xmlNumericEntity(entity: String): String? {
    if (!entity.startsWith("&#") || !entity.endsWith(";")) return null
    val body = entity.removePrefix("&#").removeSuffix(";")
    val code = if (body.startsWith("x") || body.startsWith("X")) {
        body.drop(1).toIntOrNull(16)
    } else {
        body.toIntOrNull()
    } ?: return null
    return code.toChar().toString()
}

internal fun stripWifiQuotes(value: String): String =
    if (value.length >= 2 && value.first() == '"' && value.last() == '"') {
        value.substring(1, value.lastIndex)
    } else {
        value
    }

private fun wpaField(body: String, name: String): String? =
    Regex("""(?m)^\s*$name\s*=\s*(.+?)\s*$""").find(body)?.groupValues?.get(1)

private fun decodeWpaQuotedOrRaw(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.length >= 2 && trimmed.first() == '"' && trimmed.last() == '"') {
        return trimmed.substring(1, trimmed.lastIndex)
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }
    return trimmed
}
