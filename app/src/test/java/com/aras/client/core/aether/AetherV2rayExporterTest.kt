package com.aras.client.core.aether

import com.aras.client.dto.entities.ProfileItem
import com.aras.client.enums.AetherProtocol
import com.aras.client.fmt.WireguardFmt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * The v2ray export: the WARP registration the core holds, read out of its identity
 * file and written as the `wireguard://` link v2rayN and v2rayNG import.
 *
 * The link is judged the way a buyer's client judges it — it is parsed back with
 * this app's own [WireguardFmt], which reads the same format — and the identity
 * file's nested blocks are judged the way the core writes them.
 */
class AetherV2rayExporterTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val privateKey = "8GYMxCC+QxurPSDGDrTnm2HmDROdYL5ZjYD3mBrnpEQ="
    private val peerKey = "bmXOC+F1FxEMF9dyiK2H5/1SUtzH0JuVo51h2wPfgyo="
    private val clientId = "T2Zp" // base64 of the three bytes 79,102,105

    private val identityToml = """
        device_id = "f2b3a1c4-0000-4000-8000-000000000001"
        access_token = "token"
        cert_pem = "-----BEGIN CERTIFICATE-----\nline\n-----END CERTIFICATE-----\n"
        key_pem = "-----BEGIN PRIVATE KEY-----\nline\n-----END PRIVATE KEY-----\n"
        cert_issued_at = 1730000000
        ipv4 = "172.16.0.2/32"
        ipv6 = "2606:4700:110:8b36::/128"
        wg_private_key = "$privateKey"
        wg_peer_public_key = "$peerKey"
        client_id = "$clientId"
        organization = ""
        gateway_proxy = ""
        assigned_endpoint = "188.114.99.151:2408"

        [last_conn]
        # A key of the same name inside a block belongs to something else.
        wg_private_key = "must not leak into the export"
        assigned_endpoint = "1.2.3.4:9999"
    """.trimIndent()

    private fun writeIdentity(name: String, text: String): File =
        tmp.newFile(name).apply { writeText(text) }

    @Test
    fun `the identity file gives the export its keys`() {
        val file = writeIdentity(AetherIdentityManager.WIREGUARD_FILE, identityToml)
        val creds = AetherV2rayExporter.readCredentials(file)!!

        assertEquals(privateKey, creds.privateKey)
        assertEquals(peerKey, creds.peerPublicKey)
        assertEquals(listOf(79, 102, 105), creds.reserved)
        assertEquals("172.16.0.2/32", creds.ipv4)
        assertEquals("2606:4700:110:8b36::/128", creds.ipv6)
        assertEquals("188.114.99.151:2408", creds.assignedEndpoint)
    }

    @Test
    fun `a file without a key is no credential`() {
        assertNull(
            AetherV2rayExporter.readCredentials(
                writeIdentity(AetherIdentityManager.WIREGUARD_FILE, "device_id = \"x\"\n"),
            )
        )
        assertNull(AetherV2rayExporter.readCredentials(tmp.newFile("empty.toml")))
        assertNull(AetherV2rayExporter.readCredentials(File(tmp.root, "missing.toml")))
    }

    @Test
    fun `a missing client id exports as zeros`() {
        val text = identityToml.replace("client_id = \"$clientId\"\n", "")
        val creds = AetherV2rayExporter.readCredentials(
            writeIdentity(AetherIdentityManager.WIREGUARD_FILE, text)
        )!!
        assertEquals(listOf(0, 0, 0), creds.reserved)
    }

    @Test
    fun `the link imports whole in this app and in v2rayN's shape`() {
        val creds = AetherV2rayExporter.Credentials(
            privateKey, peerKey, listOf(79, 102, 105),
            "172.16.0.2/32", "2606:4700:110:8b36::/128",
            "188.114.99.151:2408",
        )
        val endpoint = AetherV2rayExporter.endpointOf(
            creds, ProfileItem.create(com.aras.client.enums.EConfigType.AETHER)
        )
        val uri = AetherV2rayExporter.uriOf(creds, endpoint, "office warp")

        assertTrue(uri.startsWith("wireguard://"))
        val parsed = WireguardFmt.parse(uri)!!
        assertEquals(privateKey, parsed.secretKey)
        assertEquals(peerKey, parsed.publicKey)
        assertEquals("188.114.99.151", parsed.server)
        assertEquals("2408", parsed.serverPort)
        assertEquals("172.16.0.2/32,2606:4700:110:8b36::/128", parsed.localAddress)
        assertEquals("79,102,105", parsed.reserved)
        assertEquals(1280, parsed.mtu)
        assertEquals("office warp", parsed.remarks)
    }

    @Test
    fun `the profile's own endpoint wins over the last one the core reached`() {
        val creds = AetherV2rayExporter.Credentials(
            privateKey, peerKey, listOf(0, 0, 0), "172.16.0.2/32", "", "188.114.99.151:2408",
        )
        val profile = ProfileItem.create(com.aras.client.enums.EConfigType.AETHER).apply {
            server = "162.159.192.5"
            serverPort = "500"
        }
        val endpoint = AetherV2rayExporter.endpointOf(creds, profile)
        assertEquals("162.159.192.5:500", endpoint.toString())
    }

    @Test
    fun `without a profile endpoint the last one the core reached is dialled`() {
        val creds = AetherV2rayExporter.Credentials(
            privateKey, peerKey, listOf(0, 0, 0), "172.16.0.2/32", "", "188.114.99.151:2408",
        )
        val endpoint = AetherV2rayExporter.endpointOf(
            creds, ProfileItem.create(com.aras.client.enums.EConfigType.AETHER)
        )
        assertEquals("188.114.99.151:2408", endpoint.toString())
    }

    @Test
    fun `each protocol exports the identity file its tunnel writes`() {
        assertEquals(
            AetherIdentityManager.WIREGUARD_FILE,
            AetherV2rayExporter.identityFileFor(AetherProtocol.WIREGUARD),
        )
        assertEquals(
            AetherIdentityManager.WIREGUARD_FILE,
            AetherV2rayExporter.identityFileFor(AetherProtocol.GOOL),
        )
        assertEquals(
            AetherIdentityManager.MASQUE_FILE,
            AetherV2rayExporter.identityFileFor(AetherProtocol.MASQUE),
        )
        assertEquals(
            AetherIdentityManager.MASQUE_FILE,
            AetherV2rayExporter.identityFileFor(AetherProtocol.MIM),
        )
    }
}
