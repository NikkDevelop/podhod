package dev.nikk.podhod

import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.nikk.podhod.data.UpdateClient
import dev.nikk.podhod.data.UpdateException
import dev.nikk.podhod.data.UpdateInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import org.junit.runner.RunWith

/**
 * Подпись манифеста: клиент обязан отклонить версию, подпись которой не сходится
 * с офлайн-ключом, даже если sha256 в файле выглядит правильным.
 */
@RunWith(AndroidJUnit4::class)
class UpdateSignatureTest {

    private lateinit var keys: KeyPair
    private val sha = "a".repeat(64)

    private val info = UpdateInfo(
        versionCode = 7,
        versionName = "0.7",
        apkUrl = "/android/podhod.apk",
        sha256 = sha,
        size = 123456,
        notes = "тест",
        date = "01.01.2026",
        minSdk = 26
    )

    @Before
    fun start() {
        val generator = KeyPairGenerator.getInstance("EC")
        generator.initialize(ECGenParameterSpec("secp256r1"))
        keys = generator.generateKeyPair()
    }

    @Test
    fun canonicalIsStable() {
        assertEquals(
            "7\n0.7\n/android/podhod.apk\n$sha\n123456\n01.01.2026\n26",
            UpdateClient.canonical(info)
        )
    }

    @Test
    fun signedManifestAccepted() {
        UpdateClient.verifyManifest(info.copy(signature = sign(sha)), publicKeyPem())
    }

    @Test
    fun tamperedShaRejected() {
        val good = sign(sha)
        val tampered = info.copy(sha256 = "b".repeat(64), signature = good)
        expectReject(tampered)
    }

    @Test
    fun missingSignatureRejected() {
        expectReject(info.copy(signature = ""))
    }

    @Test
    fun otherKeyRejected() {
        val other = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        expectReject(info.copy(signature = sign(sha, other)))
    }

    @Test
    fun brokenSignatureRejected() {
        expectReject(info.copy(signature = "не base64"))
    }

    private fun expectReject(candidate: UpdateInfo) {
        try {
            UpdateClient.verifyManifest(candidate, publicKeyPem())
            fail("Подпись должна была не сойтись")
        } catch (expected: UpdateException) {
            assertTrue(expected.message!!.isNotBlank())
        }
    }

    private fun sign(sha256: String, pair: KeyPair = keys): String {
        val signer = Signature.getInstance("SHA256withECDSA")
        signer.initSign(pair.private)
        signer.update(UpdateClient.canonical(info.copy(sha256 = sha256)).toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(signer.sign())
    }

    private fun publicKeyPem(): ByteArray {
        val encoded = Base64.getEncoder().encodeToString(keys.getPublic().encoded)
        return ("-----BEGIN PUBLIC KEY-----\n" + encoded + "\n-----END PUBLIC KEY-----\n").toByteArray()
    }
}
