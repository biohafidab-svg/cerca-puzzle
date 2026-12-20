package com.cercapuzzle.app

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom

object Crypto {
    val P: BigInteger = BigInteger("FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEFFFFFC2F", 16)
    val GX: BigInteger = BigInteger("79BE667EF9DCBBAC55A06295CE870B07029BFCDB2DCE28D959F2815B16F81798", 16)
    val GY: BigInteger = BigInteger("483ADA7726A3C4655DA4FBFC0E1108A8FD17B448A68554199C47D08FFB10D4B8", 16)
    private val TWO = BigInteger.valueOf(2)
    private val THREE = BigInteger.valueOf(3)
    private val FIFTY8 = BigInteger.valueOf(58)
    private const val A58 = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private val rng = SecureRandom()

    class Pt(val x: BigInteger, val y: BigInteger)
    val G = Pt(GX, GY)

    fun add(a: Pt?, b: Pt?): Pt? {
        if (a == null) return b
        if (b == null) return a
        if (a.x == b.x && (a.y + b.y).mod(P).signum() == 0) return null
        val l: BigInteger = if (a.x == b.x && a.y == b.y) {
            (THREE * a.x * a.x) * (TWO * a.y).modInverse(P)
        } else {
            (b.y - a.y) * (b.x - a.x).mod(P).modInverse(P)
        }
        val lm = l.mod(P)
        val x3 = (lm * lm - a.x - b.x).mod(P)
        val y3 = (lm * (a.x - x3) - a.y).mod(P)
        return Pt(x3, y3)
    }

    fun mul(k: BigInteger): Pt {
        var r: Pt? = null
        var a: Pt? = G
        var kk = k
        while (kk.signum() > 0) {
            if (kk.testBit(0)) r = add(r, a)
            a = add(a, a)
            kk = kk.shiftRight(1)
        }
        return r!!
    }

    private fun to32(n: BigInteger): ByteArray {
        val b = n.toByteArray()
        val out = ByteArray(32)
        if (b.size >= 32) System.arraycopy(b, b.size - 32, out, 0, 32)
        else System.arraycopy(b, 0, out, 32 - b.size, b.size)
        return out
    }

    fun addressFromPoint(pt: Pt): String {
        val pub = ByteArray(33)
        pub[0] = if (pt.y.testBit(0)) 3 else 2
        System.arraycopy(to32(pt.x), 0, pub, 1, 32)
        val sha = MessageDigest.getInstance("SHA-256")
        val h160 = Ripemd160.hash(sha.digest(pub))
        val payload = ByteArray(21)
        payload[0] = 0
        System.arraycopy(h160, 0, payload, 1, 20)
        val chk = sha.digest(sha.digest(payload))
        val full = ByteArray(25)
        System.arraycopy(payload, 0, full, 0, 21)
        System.arraycopy(chk, 0, full, 21, 4)
        return base58(full)
    }

    fun address(k: BigInteger): String = addressFromPoint(mul(k))

    fun base58(input: ByteArray): String {
        var n = BigInteger(1, input)
        val sb = StringBuilder()
        while (n.signum() > 0) {
            val qr = n.divideAndRemainder(FIFTY8)
            sb.append(A58[qr[1].toInt()])
            n = qr[0]
        }
        for (b in input) { if (b.toInt() == 0) sb.append('1') else break }
        return sb.reverse().toString()
    }

    fun randomInRange(lo: BigInteger, hi: BigInteger): BigInteger {
        val span = hi - lo + BigInteger.ONE
        if (span.signum() <= 0) return lo
        val bits = span.bitLength()
        var r: BigInteger
        do { r = BigInteger(bits, rng) } while (r >= span)
        return lo + r
    }
}
