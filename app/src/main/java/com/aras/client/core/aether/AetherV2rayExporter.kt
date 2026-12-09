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

    /** A WireGuard client dials WARP's own gateway when nothing better is known. */
    private const val DEFAULT_ENDPOINT = "engage.cloudflareclient.com:2408"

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
            "@${endpoint}?$queryText#${Utils.encodeURIComponent(remarks)}"
    }

    /**
     * The link for [profile], or null when the app holds no WARP key for it yet —
     * the core registers one the first time the profile connects.
     */
    fun buildWireguardUri(context: Context, profile: ProfileItem): String? {
        if (profile.configType.isCarrierOnly) {
            // Psiphon and Tor alone keep no WARP registration to export.
            return null
        }
        val protocol = AetherProtocol.fromString(profile.aetherProtocol)
        val credentials = readCredentials(context, protocol) ?: return null
        return uriOf(credentials, endpointOf(credentials, profile), profile.remarks)
    }

    /**
     * The link for [profile], registering a first WARP key when the app has none.
     *
     * A one-shot core registers beside the running one — a port of its own, and the
     * session's tunnel is never touched — so calling this while connected only adds
     * the key, which every other profile then shares. The key the previous exports
     * carry stays registered at Cloudflare and keeps working.
     *
     * Registration can take up to two minutes; [onRegistering] says when it begins.
     */
    fun buildWireguardUriOrRegister(
        context: Context,
        profile: ProfileItem,
        onOutput: (String) -> Unit,
        onRegistering: () -> Unit = {},
    ): String? {
        buildWireguardUri(context, profile)?.let { return it }
        if (profile.configType.isCarrierOnly) return null
        LogUtil.i(AppConfig.TAG, "AetherV2ray: no WARP key yet; registering one")
        onRegistering()
        AetherIdentityManager.renew(context, profile, onOutput)
        return buildWireguardUri(context, profile)
    }
}
