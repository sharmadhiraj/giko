package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.setup.selfSignedCertificate
import org.junit.Assert.assertEquals
import org.junit.Test
import java.security.KeyPairGenerator

class CertificateTest {
    @Test
    fun `is a valid certificate for its own key`() {
        val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val certificate = selfSignedCertificate(keys, "Giko")
        certificate.verify(keys.public)
        certificate.checkValidity()
        assertEquals("CN=Giko", certificate.subjectX500Principal.name)
        assertEquals(3, certificate.version)
    }
}
