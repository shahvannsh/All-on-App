package com.allonapp.planner

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Passphrase encryption for backup files: PBKDF2-HMAC-SHA256 key, AES-256-GCM. Pure JVM so it can be unit tested. */
object BackupCrypto {
    private const val ITER = 150_000
    private val b64e = Base64.getEncoder()
    private val b64d = Base64.getDecoder()

    fun isEncrypted(json: String): Boolean = runCatching { JSONObject(json).has("enc") }.getOrDefault(false)

    private fun derive(pass: String, salt: ByteArray, iter: Int): SecretKeySpec {
        val spec = PBEKeySpec(pass.toCharArray(), salt, iter, 256)
        return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    }

    fun encrypt(plain: String, pass: String): String {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, derive(pass, salt, ITER), GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return JSONObject()
            .put("enc", 1).put("iter", ITER)
            .put("salt", b64e.encodeToString(salt)).put("iv", b64e.encodeToString(iv)).put("ct", b64e.encodeToString(ct))
            .toString()
    }

    /** Throws IllegalArgumentException("Wrong passphrase or damaged file") if the passphrase is wrong. */
    fun decrypt(envelope: String, pass: String): String {
        val o = JSONObject(envelope)
        require(o.optInt("enc", 0) == 1) { "Not an encrypted backup" }
        val iter = o.optInt("iter", ITER).coerceIn(10_000, 1_000_000)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, derive(pass, b64d.decode(o.getString("salt")), iter), GCMParameterSpec(128, b64d.decode(o.getString("iv"))))
        return try {
            String(cipher.doFinal(b64d.decode(o.getString("ct"))), Charsets.UTF_8)
        } catch (e: javax.crypto.AEADBadTagException) {
            throw IllegalArgumentException("Wrong passphrase or damaged file")
        }
    }

    /** Encrypts with the saved passphrase if one is set; otherwise returns the plain backup. */
    fun protect(context: Context, plain: String): String {
        val pass = PassStore.load(context) ?: return plain
        return encrypt(plain, pass)
    }

    /** Decrypts an encrypted backup with the saved passphrase; plain backups pass through. */
    fun unprotect(context: Context, json: String): String {
        if (!isEncrypted(json)) return json
        val pass = PassStore.load(context) ?: throw IllegalArgumentException("This backup is encrypted. Set the same passphrase in Settings first")
        return decrypt(json, pass)
    }
}

/** Keeps the passphrase on this device, wrapped by an Android Keystore key. Never part of a backup file. */
object PassStore {
    private const val ALIAS = "autopilot_backup_pass"
    private const val PREF = "backup_pass_enc"
    /** Excluded from Android backups; a value saved by an older build in autopilot_prefs moves here on first use. */
    private fun prefs(c: Context): android.content.SharedPreferences {
        val app = c.applicationContext
        val secrets = app.getSharedPreferences("autopilot_secrets", Context.MODE_PRIVATE)
        val old = app.getSharedPreferences("autopilot_prefs", Context.MODE_PRIVATE)
        old.getString(PREF, null)?.let { secrets.edit().putString(PREF, it).apply(); old.edit().remove(PREF).apply() }
        return secrets
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return kg.generateKey()
    }

    fun isSet(c: Context): Boolean = prefs(c).contains(PREF)

    fun save(c: Context, pass: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ct = cipher.doFinal(pass.toByteArray(Charsets.UTF_8))
        val e = Base64.getEncoder()
        prefs(c).edit().putString(PREF, e.encodeToString(cipher.iv) + ":" + e.encodeToString(ct)).apply()
    }

    fun clear(c: Context) { prefs(c).edit().remove(PREF).apply() }

    fun load(c: Context): String? {
        val raw = prefs(c).getString(PREF, null) ?: return null
        return runCatching {
            val (iv, ct) = raw.split(":")
            val d = Base64.getDecoder()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, d.decode(iv)))
            String(cipher.doFinal(d.decode(ct)), Charsets.UTF_8)
        }.getOrNull()
    }
}
