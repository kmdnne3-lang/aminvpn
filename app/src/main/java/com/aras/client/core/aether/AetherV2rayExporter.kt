package com.aras.client.core.aether

import android.content.Context
import com.aras.client.AppConfig
import com.aras.client.dto.AetherEndpoint
import com.aras.client.dto.entities.ProfileItem
import com.aras.client.enums.AetherProtocol
import com.aras.client.util.LogUtil
import com.aras.client.util.Utils
import java.io.File
import java.util.Base64

/**
 * The WARP key the aether core holds, exported the way v2rayN and v2rayNG take it.
 *
 * Aether's tunnel to WARP is the core's own (MASQUE, or WireGuard with its scanning
 * and obfuscation), and no other client speaks it. But the registration under the
 * tunnel is Cloudflare's own: every identity file the core writes beside its config
 * path keeps a full WARP device — a WireGuard key, the peer's key, the three
 * reserved bytes of the client id, the tunnel addresses and the last endpoint the
 * core reached. A plain WireGuard client reads that registration directly.
 *
 * The link this builds is the standard `wireguard://` one, which v2rayN, v2rayNG,
 * Hiddify and NekoBox all import. It carries no Psiphon or Tor hop and no MASQUE —
 * those exist only inside this app — so the exported config is WARP alone.
 */
object AetherV2rayExporter {

    /** The address a WireGuard client dials when nothing better is known — an address, not a hostname an export could dead-lock on. */
    internal const val DEFAULT_ENDPOINT = "162.159.192.1:2408"

    /** Small packets survive mobile networks best; 1280 is WARP's own choice. */
    const val EXPORT_MTU = "1280"

    private val fieldRegex = Regex("""^(\w+)\s*=\s*"([^"]*)"$""")

    /** The key the core registered, read from the identity file of [protocol]. */
    data class Credentials(
        val privateKey: String,
        val peerPublicKey: String,
        val reserved: List<Int>,
        val ipv4: String,
        val ipv6: String,
        val assignedEndpoint: String,
    )

    /** The identity file [protocol]'s tunnel keeps its registration in. */
    internal fun identityFileFor(protocol: AetherProtocol): String = when (protocol) {
        AetherProtocol.MASQUE, AetherProtocol.MIM -> AetherIdentityManager.MASQUE_FILE
        else -> AetherIdentityManager.WIREGUARD_FILE
    }

    /** The registration [protocol]'s tunnel uses, or the one the base file keeps. */
    fun readCredentials(context: Context, protocol: AetherProtocol): Credentials? {
        val work = AetherIdentityManager.workDir(context)
        return readCredentials(File(work, identityFileFor(protocol)))
            ?: readCredentials(File(work, AetherIdentityManager.BASE_FILE))
    }

    internal fun readCredentials(file: File): Credentials? {
        if (!file.isFile) return null
        return runCatching {
            val values = HashMap<String, String>()
            // TOML has no way back to the root table: once a [block] header is seen,
            // every key after it belongs to that block, so the scan stops there. Only
            // a top-level key is this device's own — a key of the same name inside a
            // block must never overwrite it.
            var inBlock = false
            file.forEachLine { line ->
                if (line.isBlank()) return@forEachLine
                if (line.startsWith("[")) {
                    inBlock = true
                    return@forEachLine
                }
                if (inBlock || line.first().isWhitespace()) return@forEachLine
                val match = fieldRegex.find(line) ?: return@forEachLine
                values[match.groupValues[1]] = match.groupValues[2]
            }
            val privateKey = values["wg_private_key"]?.takeIf { it.isNotBlank() } ?: return null
            val peerPublicKey = values["wg_peer_public_key"]?.takeIf { it.isNotBlank() } ?: return null
            Credentials(
                privateKey = privateKey,
                peerPublicKey = peerPublicKey,
                reserved = reservedOf(values["client_id"]),
                ipv4 = values["ipv4"].orEmpty(),
                ipv6 = values["ipv6"].orEmpty(),
                assignedEndpoint = values["assigned_endpoint"].orEmpty(),
            )
        }.getOrNull()
    }

    /** The three reserved bytes, as v2rayN's decimal list; zeros when the file names none. */
    private fun reservedOf(clientId: String?): List<Int> {
        val bytes = clientId?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }
            ?: return listOf(0, 0, 0)
        return List(3) { bytes.getOrNull(it)?.toInt()?.and(0xFF) ?: 0 }
    }

    /** The endpoint the profile names, else the one the core last reached, else WARP's own. */
    internal fun endpointOf(credentials: Credentials, profile: ProfileItem): AetherEndpoint =
        AetherEndpoint.of(profile.server, profile.serverPort)
            ?: AetherEndpoint.parse(credentials.assignedEndpoint)
            ?: AetherEndpoint.parse(DEFAULT_ENDPOINT)
            ?: error("no endpoint to dial")

    /** The `wireguard://` link, built the way this app's own WireGuard links are built. */
    internal fun uriOf(credentials: Credentials, endpoint: AetherEndpoint, remarks: String): String {
        val address = listOf(credentials.ipv4, credentials.ipv6)
            .filter { it.isNotBlank() }
            .joinToString(",")
        val query = linkedMapOf(
            "publickey" to credentials.peerPublicKey,
            "address" to address,
            "reserved" to credentials.reserved.joinToString(","),
            "mtu" to EXPORT_MTU,
        )
        val queryText = query.entries
            .joinToString("&") { "${it.key}=${Utils.encodeURIComponent(it.value)}" }
        return "${AppConfig.WIREGUARD}${Utils.encodeURIComponent(credentials.privateKey)}" +
            "@${dialHostOf(endpoint)}?$queryText#${Utils.encodeURIComponent(remarks)}"
    }

    /**
     * The host:port an exported config dials. An IP literal dials as it is; a
     * hostname is resolved right now, on the export's own thread, so the buyer's
     * client never has to resolve the tunnel's own gateway — Xray resolves the
     * endpoint through its DNS app, and when that DNS is routed through the tunnel
     * itself the two dead-lock and the config connects to nothing.
     */
    internal fun dialHostOf(endpoint: AetherEndpoint): String {
        val host = endpoint.host
        val isIpLiteral = host.contains(':') ||
            (host.split('.').size == 4 && host.all { it.isDigit() || it == '.' })
        if (isIpLiteral) return endpoint.toString()
        val resolved = runCatching {
            java.net.InetAddress.getByName(host).hostAddress
        }.getOrNull() ?: return endpoint.toString()
        return "$resolved:${endpoint.port}"
    }

    /**
     * The full Xray-core JSON, the shape v2rayN itself writes for a WireGuard
     * server: a `wireguard` outbound carrying this device's own key, its tunnel
     * addresses, the reserved bytes of the client id, MTU 1280 and the endpoint —
     * the very same IP settings the Aether tunnel runs with. SOCKS and HTTP
     * inbounds on the ports v2rayN and v2rayNG default to, a freedom outbound for
     * direct traffic, and the private range routed around the tunnel.
     */
    internal fun xrayConfigOf(credentials: Credentials, endpoint: AetherEndpoint): String {
        val address = listOf(credentials.ipv4, credentials.ipv6)
            .filter { it.isNotBlank() }
            .joinToString(", ") { "\"$it\"" }
        val reserved = credentials.reserved.joinToString(",")
        // The peer endpoint is the same host:port the WireGuard link dials,
        // resolved to an address so the core never has to look it up.
        val endpointText = dialHostOf(endpoint)
        return """{
  "log": {"loglevel": "warning"},
  "dns": {"servers": ["1.1.1.1", "1.0.0.1"]},
  "inbounds": [
    {"tag": "socks", "port": 10808, "listen": "127.0.0.1", "protocol": "socks",
     "settings": {"auth": "noauth", "udp": true}, "sniffing": {"enabled": true, "destOverride": ["http", "tls"]}},
    {"tag": "http", "port": 10809, "listen": "127.0.0.1", "protocol": "http",
     "settings": {"allowTransparent": false}}
  ],
  "outbounds": [
    {"tag": "proxy", "protocol": "wireguard",
     "settings": {
       "secretKey": "${credentials.privateKey}",
       "address": [$address],
       "peers": [{"publicKey": "${credentials.peerPublicKey}", "endpoint": "$endpointText"}],
       "reserved": [$reserved],
       "mtu": $EXPORT_MTU
    }},
    {"tag": "direct", "protocol": "freedom"},
    {"tag": "block", "protocol": "blackhole", "settings": {"response": {"type": "http"}}}
  ],
  "routing": {
    "domainStrategy": "AsIs",
    "rules": [{"type": "field", "outboundTag": "block", "ip": ["10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "169.254.0.0/16", "100.64.0.0/10", "fe80::/10", "fc00::/7"]}]
  }
}"""
    }

    /**
     * The official WireGuard `conf`: an [Interface] with this device's key and
     * tunnel addresses, a [Peer] dialing the endpoint. This is what the WireGuard
     * app takes from a file or a QR code.
     */
    internal fun wireguardConfOf(credentials: Credentials, endpoint: AetherEndpoint): String {
        val address = listOf(credentials.ipv4, credentials.ipv6)
            .filter { it.isNotBlank() }
            .joinToString(", ")
        return "[Interface]\n" +
            "PrivateKey = ${credentials.privateKey}\n" +
            "Address = $address\n" +
            "DNS = 1.1.1.1, 1.0.0.1\n" +
            "MTU = $EXPORT_MTU\n" +
            "\n" +
            "[Peer]\n" +
            "PublicKey = ${credentials.peerPublicKey}\n" +
            "AllowedIPs = 0.0.0.0/0, ::/0\n" +
            "Endpoint = ${dialHostOf(endpoint)}\n" +
            "PersistentKeepalive = 25\n"
    }

    /**
     * The link for [profile], or null when the app holds no WARP key for it yet —
     * the core registers one the first time the profile connects.
     */
    fun buildWireguardUri(context: Context, profile: ProfileItem): String? =
        exportOf(context, profile) { c, e, p -> uriOf(c, e, p.remarks) }

    /** The full Xray JSON for [profile], or null when no WARP key is held yet. */
    fun buildXrayConfig(context: Context, profile: ProfileItem): String? =
        exportOf(context, profile) { c, e, _ -> xrayConfigOf(c, e) }

    /** The official WireGuard conf for [profile], or null when no WARP key is held yet. */
    fun buildWireguardConf(context: Context, profile: ProfileItem): String? =
        exportOf(context, profile) { c, e, _ -> wireguardConfOf(c, e) }

    /** [build] over the profile's WARP registration, or null when none is held. */
    private inline fun exportOf(
        context: Context,
        profile: ProfileItem,
        build: (Credentials, AetherEndpoint, ProfileItem) -> String,
    ): String? {
        if (profile.configType.isCarrierOnly) {
            // Psiphon and Tor alone keep no WARP registration to export.
            return null
        }
        val protocol = AetherProtocol.fromString(profile.aetherProtocol)
        val credentials = readCredentials(context, protocol) ?: return null
        return build(credentials, endpointOf(credentials, profile), profile)
    }

    /**
     * The export [build] makes for [profile], registering a first WARP key when
     * the app has none.
     *
     * A one-shot core registers beside the running one — a port of its own, and the
     * session's tunnel is never touched — so calling this while connected only adds
     * the key, which every other profile then shares. The key the previous exports
     * carry stays registered at Cloudflare and keeps working.
     *
     * Registration can take up to two minutes; [onRegistering] says when it begins.
     */
    private inline fun buildOrRegister(
        context: Context,
        profile: ProfileItem,
        noinline onOutput: (String) -> Unit,
        noinline onRegistering: () -> Unit = {},
        build: (Context, ProfileItem) -> String?,
    ): String? {
        build(context, profile)?.let { return it }
        if (profile.configType.isCarrierOnly) return null
        LogUtil.i(AppConfig.TAG, "AetherV2ray: no WARP key yet; registering one")
        onRegistering()
        AetherIdentityManager.renew(context, profile, onOutput)
        return build(context, profile)
    }

    /** The `wireguard://` link, registering a first key when none is held. */
    fun buildWireguardUriOrRegister(
        context: Context,
        profile: ProfileItem,
        onOutput: (String) -> Unit,
        onRegistering: () -> Unit = {},
    ): String? = buildOrRegister(context, profile, onOutput, onRegistering) { c, p ->
        buildWireguardUri(c, p)
    }

    /** The full Xray JSON, registering a first key when none is held. */
    fun buildXrayConfigOrRegister(
        context: Context,
        profile: ProfileItem,
        onOutput: (String) -> Unit,
        onRegistering: () -> Unit = {},
    ): String? = buildOrRegister(context, profile, onOutput, onRegistering) { c, p ->
        buildXrayConfig(c, p)
    }

    /** The official WireGuard conf, registering a first key when none is held. */
    fun buildWireguardConfOrRegister(
        context: Context,
        profile: ProfileItem,
        onOutput: (String) -> Unit,
        onRegistering: () -> Unit = {},
    ): String? = buildOrRegister(context, profile, onOutput, onRegistering) { c, p ->
        buildWireguardConf(c, p)
    }
}
