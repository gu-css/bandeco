package br.unicamp.bandeco.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Armazena apenas o RA e o hash SHA-512 em Base64 (`rapassword3`) em
 * [EncryptedSharedPreferences] com chave-mestra no Android Keystore.
 *
 * A senha em texto claro nunca é persistida. O primeiro acesso cria o arquivo
 * criptografado (chame fora da thread principal).
 */
class CredencialStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        fun criarChave(strongBox: Boolean): MasterKey =
            MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .apply { if (strongBox) setRequestStrongBoxBacked(true) }
                .build()

        fun criarPrefs(chave: MasterKey): SharedPreferences =
            EncryptedSharedPreferences.create(
                appContext,
                ARQUIVO,
                chave,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )

        // StrongBox pode criar a chave e falhar ao usar em alguns aparelhos; cai para TEE padrão.
        runCatching { criarPrefs(criarChave(strongBox = true)) }
            .getOrElse { criarPrefs(criarChave(strongBox = false)) }
    }

    /** Persiste o par RA + hash SHA-512 Base64. */
    fun salvar(ra: String, hash: String) {
        prefs.edit()
            .putString(KEY_RA, ra)
            .putString(KEY_HASH, hash)
            .apply()
    }

    /** Devolve `RA to hash`, ou `null` se não houver credencial salva. */
    fun ler(): Pair<String, String>? {
        val ra = prefs.getString(KEY_RA, null)
        val hash = prefs.getString(KEY_HASH, null)
        return if (ra.isNullOrBlank() || hash.isNullOrBlank()) null else ra to hash
    }

    /** Remove a credencial salva. */
    fun limpar() {
        prefs.edit().clear().apply()
    }

    fun temCredencial(): Boolean = ler() != null

    private companion object {
        const val ARQUIVO = "bandeco_credenciais"
        const val KEY_RA = "ra"
        const val KEY_HASH = "hash_senha"
    }
}
