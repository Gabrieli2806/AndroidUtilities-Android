// The package and the names are the ones Kadb calls. Its own dependency for this, spake2-java, is GPL-3.0, so
// app/build.gradle.kts leaves it out and this takes its place. Written from BoringSSL's description of the protocol
// (crypto/curve25519/spake25519.cc, Apache 2.0), which is what adbd runs; nothing here comes from spake2-java.
package com.flyfish233.crypto.spake2

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

enum class Spake2Role { Alice, Bob }

/**
 * One SPAKE2 exchange over edwards25519: both sides know the pairing code, and end with the same 64-byte key without
 * the code or anything to guess it from crossing the network. One use: [generateMessage], then [processMessage].
 *
 * BigInteger does not run in constant time. The code lives for one pairing, while its window is open on the other
 * device, so there is nothing to time twice.
 */
class Spake2Context(private val role: Spake2Role, private val myName: ByteArray, private val theirName: ByteArray) {
    private var privateKey = BigInteger.ZERO
    private var passwordScalar = BigInteger.ZERO
    private var passwordHash = ByteArray(0)
    private var myMessage: ByteArray? = null

    /** The 32-byte message for the other side. */
    fun generateMessage(password: ByteArray): ByteArray {
        check(myMessage == null) { "One message per context." }
        val random = ByteArray(64).also(SecureRandom()::nextBytes)
        // Times the cofactor, so that a point of small order from the other side comes to nothing.
        privateKey = Ed25519.littleEndian(random).mod(Ed25519.ORDER).shiftLeft(3)
        passwordHash = MessageDigest.getInstance("SHA-512").digest(password)
        passwordScalar = clearLowBits(Ed25519.littleEndian(passwordHash).mod(Ed25519.ORDER))
        val mask = (if (role == Spake2Role.Alice) M else N) * passwordScalar
        return (Ed25519.BASE * privateKey + mask).encode().also { myMessage = it }
    }

    /** The shared 64-byte key, or null when [message] is not a point. Different codes give different keys. */
    fun processMessage(message: ByteArray?): ByteArray? {
        val mine = checkNotNull(myMessage) { "generateMessage comes first." }
        val theirs = message?.takeIf { it.size == 32 }?.let(Ed25519::decode) ?: return null
        val mask = (if (role == Spake2Role.Alice) N else M) * passwordScalar
        val shared = ((theirs + -mask) * privateKey).encode()
        val sha = MessageDigest.getInstance("SHA-512")
        fun add(b: ByteArray) {
            for (i in 0 until 8) sha.update((b.size.toLong() ushr (8 * i)).toByte())
            sha.update(b)
        }
        // Both sides hash the same thing: Alice's name and message always go first.
        val alice = role == Spake2Role.Alice
        add(if (alice) myName else theirName)
        add(if (alice) theirName else myName)
        add(if (alice) mine else message)
        add(if (alice) message else mine)
        add(shared)
        add(passwordHash)
        return sha.digest()
    }

    fun destroy() {
        privateKey = BigInteger.ZERO
        passwordScalar = BigInteger.ZERO
        passwordHash.fill(0)
    }

    internal companion object {
        val M = Ed25519.decode(hex("5ada7e4bf6ddd9adb6626d32131c6b5c51a1e347a3478f53cfcf441b88eed12e"))!!
        val N = Ed25519.decode(hex("10e3df0ae37d8e7a99b5fe74b44672103dbddcbd06af680d71329a11693bc778"))!!

        /** Adds multiples of the (odd) group order until the scalar is a multiple of eight, as BoringSSL does. */
        fun clearLowBits(scalar: BigInteger): BigInteger =
            (0..2).fold(scalar) { s, bit -> if (s.testBit(bit)) s + Ed25519.ORDER.shiftLeft(bit) else s }

        private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}

/** The curve -x² + y² = 1 + dx²y² over 2²⁵⁵ - 19 (RFC 8032). */
internal object Ed25519 {
    private val TWO = BigInteger.valueOf(2)
    val P: BigInteger = TWO.pow(255) - BigInteger.valueOf(19)
    val ORDER: BigInteger = TWO.pow(252) + BigInteger("27742317777372353535851937790883648493")
    private val D = (BigInteger.valueOf(-121665) * BigInteger.valueOf(121666).modInverse(P)).mod(P)
    private val SQRT_M1 = TWO.modPow((P - BigInteger.ONE) / BigInteger.valueOf(4), P)
    val IDENTITY = Point(BigInteger.ZERO, BigInteger.ONE, BigInteger.ONE, BigInteger.ZERO)
    val BASE = decode(ByteArray(32) { if (it == 0) 0x58 else 0x66 })!!

    /** Extended coordinates: x = X/Z, y = Y/Z, xy = T/Z. */
    class Point(private val x: BigInteger, private val y: BigInteger, private val z: BigInteger, private val t: BigInteger) {
        operator fun plus(o: Point): Point {
            val a = (y - x) * (o.y - o.x) % P
            val b = (y + x) * (o.y + o.x) % P
            val c = t * TWO * D % P * o.t % P
            val d = z * TWO * o.z % P
            val e = b - a
            val f = d - c
            val g = d + c
            val h = b + a
            return Point((e * f).mod(P), (g * h).mod(P), (f * g).mod(P), (e * h).mod(P))
        }

        operator fun unaryMinus() = Point(x.negate().mod(P), y, z, t.negate().mod(P))

        operator fun times(k: BigInteger): Point {
            var r = IDENTITY
            for (i in k.bitLength() - 1 downTo 0) {
                r += r
                if (k.testBit(i)) r += this
            }
            return r
        }

        fun affine(): Pair<BigInteger, BigInteger> {
            val i = z.modInverse(P)
            return (x * i).mod(P) to (y * i).mod(P)
        }

        fun encode(): ByteArray {
            val (ax, ay) = affine()
            val big = (if (ax.testBit(0)) ay.setBit(255) else ay).toByteArray()
            return ByteArray(32) { i -> big.getOrElse(big.size - 1 - i) { 0 } }
        }
    }

    /** The point in 32 bytes, or null when they are not one. */
    fun decode(b: ByteArray): Point? {
        val n = littleEndian(b)
        val y = n.clearBit(255).mod(P)
        val yy = y * y
        val u = (yy - BigInteger.ONE).mod(P)
        val v = (D * yy + BigInteger.ONE).mod(P)
        // x = sqrt(u/v): RFC 8032, 5.1.3.
        var x = (u * v.modPow(BigInteger.valueOf(3), P)).mod(P) * (u * v.modPow(BigInteger.valueOf(7), P)).modPow((P - BigInteger.valueOf(5)) / BigInteger.valueOf(8), P) % P
        val check = (v * x * x).mod(P)
        if (check != u) {
            if (check != u.negate().mod(P)) return null
            x = x * SQRT_M1 % P
        }
        if (x.signum() == 0 && n.testBit(255)) return null
        if (x.testBit(0) != n.testBit(255)) x = P - x
        return Point(x, y, BigInteger.ONE, (x * y).mod(P))
    }

    fun littleEndian(b: ByteArray) = BigInteger(1, b.reversedArray())
}
