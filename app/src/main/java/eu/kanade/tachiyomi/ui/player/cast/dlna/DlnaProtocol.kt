package eu.kanade.tachiyomi.ui.player.cast.dlna

import java.io.StringReader
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.xml.sax.InputSource

// ANZ -->
internal fun privateIp(text: String): Inet4Address? {
    val parts = text.split('.')
    if (parts.size != 4 || parts.any { it.toIntOrNull() !in 0..255 || it.toInt().toString() != it }) return null
    val ip = InetAddress.getByAddress(parts.map { it.toInt().toByte() }.toByteArray()) as Inet4Address
    return ip.takeIf { it.isSiteLocalAddress }
}

internal data class Lan(val address: Inet4Address, val prefix: Int) {
    fun accepts(ip: Inet4Address): Boolean {
        if (ip == address || !ip.isSiteLocalAddress || prefix !in 8..30) return false
        fun bits(a: Inet4Address) = a.address.fold(0) { n, b -> (n shl 8) or (b.toInt() and 255) }
        val mask = -1 shl (32 - prefix)
        val host = bits(ip) and mask.inv()
        return host != 0 && host != mask.inv() && ((bits(address) xor bits(ip)) and mask) == 0
    }
}

internal fun localNetworks() = NetworkInterface.getNetworkInterfaces().toList()
    .filter { it.isUp && !it.isLoopback && !it.isPointToPoint }
    .flatMap { it.interfaceAddresses }
    .mapNotNull { item ->
        val ip = item.address as? Inet4Address ?: return@mapNotNull null
        if (ip.isSiteLocalAddress) Lan(ip, item.networkPrefixLength.toInt()) else null
    }

internal fun parseXml(raw: String): Element {
    require(!raw.contains("<!DOCTYPE", true) && !raw.contains("<!ENTITY", true))
    return DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
    }.newDocumentBuilder().parse(InputSource(StringReader(raw))).documentElement
}

internal fun Element.nodes(tag: String): List<Element> {
    val found = getElementsByTagNameNS("*", tag)
    return List(found.length) { found.item(it) as Element }
}

internal fun Element.field(tag: String) = nodes(tag).firstOrNull()?.textContent?.trim().orEmpty()

internal fun xml(value: String) = value.replace("&", "&amp;").replace("<", "&lt;")
    .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

internal fun timeCode(seconds: Int) =
    String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)

internal fun parseTime(value: String): Int? {
    val parts = value.substringBefore('.').split(':')
    if (parts.size != 3) return null
    val h = parts[0].toIntOrNull() ?: return null
    val m = parts[1].toIntOrNull() ?: return null
    val s = parts[2].toIntOrNull() ?: return null
    return if (h in 0..999 && m in 0..59 && s in 0..59) h * 3600 + m * 60 + s else null
}

internal fun byteRange(value: String, size: Long): LongRange? {
    val match = Regex("""bytes=(\d*)-(\d*)""", RegexOption.IGNORE_CASE).matchEntire(value.trim()) ?: return null
    if (size <= 0) return null
    val (start, end) = match.destructured
    if (start.isEmpty()) {
        val count = end.toLongOrNull()?.takeIf { it > 0 } ?: return null
        return (size - count).coerceAtLeast(0)..size - 1
    }
    val first = start.toLongOrNull() ?: return null
    val last = if (end.isEmpty()) size - 1 else (end.toLongOrNull() ?: return null).coerceAtMost(size - 1)
    return if (first <= last) first..last else null
}

internal const val FEATURES = "DLNA.ORG_OP=01;DLNA.ORG_CI=0;DLNA.ORG_FLAGS=01700000000000000000000000000000"

internal fun metadata(title: String, url: String, mime: String, duration: Int, sub: String?): String {
    val length = if (duration > 0) " duration=\"${timeCode(duration)}.000\"" else ""
    val caption = sub?.let { """<sec:CaptionInfoEx sec:type="srt">${xml(it)}</sec:CaptionInfoEx>""" }.orEmpty()
    return """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/" xmlns:sec="http://www.sec.co.kr/"><item id="1" parentID="0" restricted="1"><dc:title>${xml(title)}</dc:title><upnp:class>object.item.videoItem</upnp:class><res protocolInfo="http-get:*:$mime:$FEATURES"$length>${xml(url)}</res>$caption</item></DIDL-Lite>"""
}
// ANZ <--
