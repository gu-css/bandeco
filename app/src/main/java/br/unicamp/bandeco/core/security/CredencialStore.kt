package br.unicamp.bandeco.core.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Armazena apenas o RA e o hash SHA-512 em Base64 (`rapassword3`) criptografados
 * com AES-256-GCM usando chave gerada e mantida no Android Keystore nativo.
 *
 * A senha em texto claro nunca é persistida.
 */
class CredencialStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(ARQUIVO, Context.MODE_PRIVATE)

    /** Persiste o par RA + hash SHA-512 Base64 criptografado de forma síncrona. */
    @Synchronized
    fun salvar(ra: String, hash: String) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, obterOuCriarChave())
        val payload = "$ra\n$hash".toByteArray(Charsets.UTF_8)
        val cifrado = cipher.doFinal(payload)
        val ok = prefs.edit()
            .putString(KEY_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(KEY_DATA, Base64.encodeToString(cifrado, Base64.NO_WRAP))
            .commit()
        if (!ok) {
            error("Falha ao gravar credencial criptografada em disco")
        }
    }

    /** Devolve `RA to hash`, ou `null` (limpando dados órfãos se a descriptografia falhar). */
    @Synchronized
    fun ler(): Pair<String, String>? {
        val ivB64 = prefs.getString(KEY_IV, null) ?: return null
        val dataB64 = prefs.getString(KEY_DATA, null) ?: return null
        val resultado = runCatching {
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cifrado = Base64.decode(dataB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, obterOuCriarChave(), GCMParameterSpec(GCM_TAG_BITS, iv))
            val texto = cipher.doFinal(cifrado).toString(Charsets.UTF_8)
            val sep = texto.indexOf('\n')
            if (sep <= 0 || sep >= texto.lastIndex) return@runCatching null
            val ra = texto.substring(0, sep)
            val hash = texto.substring(sep + 1)
            if (ra.isBlank() || hash.isBlank()) null else ra to hash
        }.getOrNull()
        if (resultado == null) {
            limpar()
        }
        return resultado
    }

    /** Remove a credencial salva de forma síncrona. */
    @Synchronized
    fun limpar() {
        prefs.edit().clear().commit()
    }

    @Synchronized
    fun temCredencial(): Boolean = ler() != null

    @Synchronized
    private fun obterOuCriarChave(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "bandeco_ra_aes_gcm"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val ARQUIVO = "bandeco_credenciais_v2"
        const val KEY_IV = "iv"
        const val KEY_DATA = "payload"
    }
}
