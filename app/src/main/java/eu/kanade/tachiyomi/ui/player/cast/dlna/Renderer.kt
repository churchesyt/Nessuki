package eu.kanade.tachiyomi.ui.player.cast.dlna

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element

// ANZ -->
private val control = OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
    .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false)
    .callTimeout(4, TimeUnit.SECONDS).connectTimeout(1500, TimeUnit.MILLISECONDS).build()

internal fun HttpUrl.safeFor(ip: Inet4Address) =
    host == ip.hostAddress && scheme == "http" && username.isEmpty() && password.isEmpty()

private fun fetch(request: Request): Element = control.newCall(request).execute().use {
    check(it.isSuccessful)
    parseXml(it.sourceForXml())
}

private fun okhttp3.Response.sourceForXml(): String {
    val source = body.source()
    require(!source.request(262145))
    return source.readUtf8()
}

internal data class Service(val type: String, val endpoint: HttpUrl, val actions: Set<String>) {
    fun call(action: String, arguments: String = ""): Element {
        val id = if (type.contains("ConnectionManager")) "" else "<InstanceID>0</InstanceID>"
        val payload = """<?xml version="1.0" encoding="utf-8"?><s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/"><s:Body><u:$action xmlns:u="$type">$id$arguments</u:$action></s:Body></s:Envelope>"""
        return fetch(
            Request.Builder().url(endpoint).header("SOAPACTION", "\"$type#$action\"")
                .post(payload.toRequestBody("text/xml; charset=utf-8".toMediaType())).build(),
        )
    }
}

internal data class Renderer(
    val name: String,
    val ip: Inet4Address,
    val lan: Lan,
    val transport: Service,
    val volume: Service?,
    val formats: Set<String>,
) {
    val address get() = ip.hostAddress.orEmpty()
    fun load(url: String, didl: String) {
        transport.call("SetAVTransportURI", "<CurrentURI>${xml(url)}</CurrentURI><CurrentURIMetaData>${xml(didl)}</CurrentURIMetaData>")
    }
    fun play() = transport.call("Play", "<Speed>1</Speed>")
    fun seek(seconds: Int): Boolean {
        if ("Seek" !in transport.actions) return false
        return listOf("REL_TIME", "ABS_TIME").any { unit ->
            runCatching { transport.call("Seek", "<Unit>$unit</Unit><Target>${timeCode(seconds)}</Target>") }.isSuccess
        }
    }
}

private fun describe(base: HttpUrl, ip: Inet4Address, lan: Lan): Renderer? {
    require(base.safeFor(ip))
    val root = fetch(Request.Builder().url(base).build())
    val device = root.nodes("device").firstOrNull { it.field("deviceType").contains(":MediaRenderer:") } ?: return null
    val origin = root.field("URLBase").toHttpUrlOrNull()?.takeIf { it.safeFor(ip) } ?: base
    fun service(name: String): Service? {
        val pattern = Regex("urn:schemas-upnp-org:service:$name:[0-9]+")
        val node = device.nodes("service").firstOrNull { pattern.matches(it.field("serviceType")) } ?: return null
        fun resolve(tag: String) = node.field(tag).takeIf { it.isNotEmpty() }?.let(origin::resolve)?.takeIf { it.safeFor(ip) }
        val endpoint = resolve("controlURL") ?: return null
        val actions = resolve("SCPDURL")?.let { url ->
            runCatching { fetch(Request.Builder().url(url).build()).nodes("action").map { it.field("name") }.toSet() }.getOrNull()
        }.orEmpty()
        return Service(node.field("serviceType"), endpoint, actions)
    }
    val av = service("AVTransport") ?: return null
    if (!av.actions.containsAll(listOf("SetAVTransportURI", "Play", "Stop", "GetPositionInfo", "GetTransportInfo"))) return null
    val volume = service("RenderingControl")?.takeIf { it.actions.containsAll(listOf("SetVolume", "GetVolume")) }
    val sink = runCatching { service("ConnectionManager")?.call("GetProtocolInfo")?.field("Sink") }.getOrNull().orEmpty()
    val formats = sink.split(',').filter { it.startsWith("http-get:", true) }
        .mapNotNull { it.split(':').getOrNull(2)?.lowercase() }.toSet()
    return Renderer(device.field("friendlyName").take(70).ifBlank { "DLNA" }, ip, lan, av, volume, formats)
}

internal fun discover(manual: String?, found: (Renderer) -> Unit) {
    val target = manual?.let { requireNotNull(privateIp(it)) }
    val seen = mutableSetOf<String>()
    val locations = mutableMapOf<HttpUrl, Pair<Inet4Address, Lan>>()
    for (lan in localNetworks()) {
        if (target != null && !lan.accepts(target)) continue
        runCatching {
            DatagramSocket(InetSocketAddress(lan.address, 0)).use { socket ->
                socket.soTimeout = 350
                val dst = target ?: InetAddress.getByName("239.255.255.250")
                for (type in listOf("device:MediaRenderer:1", "service:AVTransport:1")) {
                    val data = ("M-SEARCH * HTTP/1.1\r\nHOST: ${dst.hostAddress}:1900\r\n" +
                        "MAN: \"ssdp:discover\"\r\nMX: 2\r\nST: urn:schemas-upnp-org:$type\r\n\r\n").toByteArray()
                    socket.send(DatagramPacket(data, data.size, dst, 1900))
                }
                val deadline = System.nanoTime() + 2800000000L
                val buffer = ByteArray(8192)
                while (System.nanoTime() < deadline && locations.size < 16) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                    } catch (_: SocketTimeoutException) {
                        continue
                    }
                    val ip = packet.address as? Inet4Address ?: continue
                    if (!lan.accepts(ip) || (target != null && ip != target)) continue
                    val location = String(buffer, 0, packet.length).lineSequence()
                        .firstOrNull { it.startsWith("location:", true) }?.substringAfter(':')?.trim()?.toHttpUrlOrNull()
                    if (location != null && location.safeFor(ip)) locations[location] = ip to lan
                }
            }
        }
        if (target != null) {
            for (path in listOf("9197/dmr", "7676/smp_7_")) {
                "http://$manual:$path".toHttpUrlOrNull()?.let { locations[it] = target to lan }
            }
        }
    }
    for ((base, pair) in locations) {
        val (ip, lan) = pair
        if (ip.hostAddress in seen) continue
        val renderer = runCatching { describe(base, ip, lan) }.getOrNull() ?: continue
        seen.add(renderer.address)
        found(renderer)
    }
}
// ANZ <--
