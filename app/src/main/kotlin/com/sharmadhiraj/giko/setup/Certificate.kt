package com.sharmadhiraj.giko.setup

import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.KeyPair
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate

/** Wireless debugging identifies a computer by a certificate. This makes a self-signed one. */
fun selfSignedCertificate(keys: KeyPair, name: String): X509Certificate {
    val algorithm = sequence(SHA256_WITH_RSA + der(NULL))
    val owner = sequence(der(SET, sequence(COMMON_NAME + der(UTF8_TEXT, name.toByteArray()))))
    val validity = sequence(der(UTC_TIME, "200101000000Z".toByteArray()) + der(UTC_TIME, "491231235959Z".toByteArray()))
    val content = sequence(
        der(VERSION, der(INTEGER, byteArrayOf(2))) + der(INTEGER, BigInteger.ONE.toByteArray()) + algorithm +
            owner + validity + owner + keys.public.encoded,
    )
    val signature = Signature.getInstance("SHA256withRSA").run {
        initSign(keys.private)
        update(content)
        sign()
    }
    val certificate = sequence(content + algorithm + der(BIT_STRING, byteArrayOf(0) + signature))
    return CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(certificate)) as X509Certificate
}

private const val INTEGER = 0x02
private const val BIT_STRING = 0x03
private const val NULL = 0x05
private const val UTF8_TEXT = 0x0c
private const val UTC_TIME = 0x17
private const val SEQUENCE = 0x30
private const val SET = 0x31
private const val VERSION = 0xa0
private val SHA256_WITH_RSA = byteArrayOf(0x06, 0x09, 0x2a, 0x86.toByte(), 0x48, 0x86.toByte(), 0xf7.toByte(), 0x0d, 0x01, 0x01, 0x0b)
private val COMMON_NAME = byteArrayOf(0x06, 0x03, 0x55, 0x04, 0x03)

private fun sequence(content: ByteArray) = der(SEQUENCE, content)

private fun der(tag: Int, content: ByteArray = ByteArray(0)): ByteArray {
    val size = content.size
    val length = when {
        size < 0x80 -> byteArrayOf(size.toByte())
        size < 0x100 -> byteArrayOf(0x81.toByte(), size.toByte())
        else -> byteArrayOf(0x82.toByte(), (size shr 8).toByte(), size.toByte())
    }
    return byteArrayOf(tag.toByte()) + length + content
}
