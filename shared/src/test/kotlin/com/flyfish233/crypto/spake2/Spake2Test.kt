package com.flyfish233.crypto.spake2

import java.math.BigInteger
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Spake2Test {
    private val client = "adb pair client\u0000".toByteArray()
    private val server = "adb pair server\u0000".toByteArray()

    /** The coordinates that BoringSSL writes beside the encoded points. */
    @Test fun theMaskPointsAreBoringssls() {
        assertEquals(
            BigInteger("31406539342727633121250288103050113562375374900226415211311216773867585644232") to
                BigInteger("21177308356423958466833845032658859666296341766942662650232962324899758529114"),
            Spake2Context.M.affine(),
        )
        assertEquals(
            BigInteger("49918732221787544735331783592030787422991506689877079631459872391322455579424") to
                BigInteger("54629554431565467720832445949441049581317094546788069926228343916274969994000"),
            Spake2Context.N.affine(),
        )
    }

    /** RFC 8032, 7.1, test 1: the public key is the clamped hash of the secret one times the base point. */
    @Test fun scalarMultiplicationIsRfc8032s() {
        fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val h = java.security.MessageDigest.getInstance("SHA-512").digest(hex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")).copyOf(32)
        h[0] = (h[0].toInt() and 0xF8).toByte()
        h[31] = (h[31].toInt() and 0x7F or 0x40).toByte()
        assertArrayEquals(hex("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a"), (Ed25519.BASE * Ed25519.littleEndian(h)).encode())
        assertArrayEquals(Ed25519.IDENTITY.encode(), (Ed25519.BASE * Ed25519.ORDER).encode())
    }

    @Test fun theSameCodeGivesTheSameKeyAndAnotherDoesNot() {
        fun keys(a: String, b: String): Pair<ByteArray, ByteArray> {
            val alice = Spake2Context(Spake2Role.Alice, client, server)
            val bob = Spake2Context(Spake2Role.Bob, server, client)
            val toBob = alice.generateMessage(a.toByteArray())
            val toAlice = bob.generateMessage(b.toByteArray())
            return alice.processMessage(toAlice)!! to bob.processMessage(toBob)!!
        }
        val (a, b) = keys("643102", "643102")
        assertEquals(64, a.size)
        assertArrayEquals(a, b)
        val (c, d) = keys("643102", "643103")
        assertFalse(c.contentEquals(d))
    }

    @Test fun badMessagesAndLowBits() {
        val s = Spake2Context(Spake2Role.Alice, client, server).apply { generateMessage("1".toByteArray()) }
        assertNull(s.processMessage(null))
        assertNull(s.processMessage(ByteArray(31)))
        assertNull("y = 2 is not on the curve", s.processMessage(ByteArray(32).also { it[0] = 2 }))
        for (n in 0L..16) {
            val k = Spake2Context.clearLowBits(BigInteger.valueOf(n))
            assertTrue(k.mod(BigInteger.valueOf(8)).signum() == 0 && k.mod(Ed25519.ORDER) == BigInteger.valueOf(n))
        }
    }
}
