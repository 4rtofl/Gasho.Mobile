// SPDX-FileCopyrightText: 2026 4rtofl
//
// SPDX-License-Identifier: MPL-2.0

package gasho.core.client

import android.security.keystore.KeyGenParameterSpec
import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Collections
import java.util.Date
import java.util.Enumeration
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

/**
 * Robolectric には Android Keystore が無いので、同じ名前（`AndroidKeyStore`）の JCA の provider をテストのあいだだけ足す。
 * 鍵は JVM の中に置く。[KeystoreRegistrationStore] のコード（鍵を探す・作る・AES/GCM で暗号化する）は、アプリと同じものが動く。
 * 鍵が端末の外に出ないことは、本物の Android Keystore でしか確かめられない（docs/decisions.md）。
 */
// Android の java.security.Provider には、版を数で受ける形しか無い（テストは android.jar でコンパイルする）。
@Suppress("DEPRECATION")
class FakeAndroidKeyStore private constructor() : Provider(NAME, 1.0, "テスト用の Android Keystore") {
    init {
        put("KeyStore.$NAME", FakeKeyStoreSpi::class.java.name)
        put("KeyGenerator.AES", FakeAesKeyGenerator::class.java.name)
    }

    companion object {
        const val NAME = "AndroidKeyStore"

        /** 置いた鍵（alias ごと）。 */
        val keys: MutableMap<String, SecretKey> = Collections.synchronizedMap(mutableMapOf())

        fun install() {
            if (Security.getProvider(NAME) == null) Security.addProvider(FakeAndroidKeyStore())
        }
    }
}

class FakeKeyStoreSpi : KeyStoreSpi() {
    private val keys get() = FakeAndroidKeyStore.keys

    override fun engineGetKey(alias: String, password: CharArray?): Key? = keys[alias]
    override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null
    override fun engineGetCertificate(alias: String): Certificate? = null
    override fun engineGetCreationDate(alias: String): Date? = null
    override fun engineSetKeyEntry(alias: String, key: Key, password: CharArray?, chain: Array<out Certificate>?) {
        keys[alias] = key as SecretKey
    }

    override fun engineSetKeyEntry(alias: String, key: ByteArray, chain: Array<out Certificate>?) = throw UnsupportedOperationException()
    override fun engineSetCertificateEntry(alias: String, cert: Certificate) = throw UnsupportedOperationException()
    override fun engineDeleteEntry(alias: String) {
        keys.remove(alias)
    }

    override fun engineAliases(): Enumeration<String> = Collections.enumeration(keys.keys.toList())
    override fun engineContainsAlias(alias: String): Boolean = alias in keys
    override fun engineSize(): Int = keys.size
    override fun engineIsKeyEntry(alias: String): Boolean = alias in keys
    override fun engineIsCertificateEntry(alias: String): Boolean = false
    override fun engineGetCertificateAlias(cert: Certificate): String? = null
    override fun engineStore(stream: OutputStream?, password: CharArray?) = throw UnsupportedOperationException()
    override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit

    override fun engineGetEntry(alias: String, protParam: KeyStore.ProtectionParameter?): KeyStore.Entry? =
        keys[alias]?.let { KeyStore.SecretKeyEntry(it) }
}

/** `KeyGenParameterSpec` の alias に、AES の鍵を作って置く。 */
class FakeAesKeyGenerator : KeyGeneratorSpi() {
    private var spec: KeyGenParameterSpec? = null

    override fun engineInit(random: SecureRandom?) = throw UnsupportedOperationException("KeyGenParameterSpec で初期化してください")
    override fun engineInit(keysize: Int, random: SecureRandom?) = throw UnsupportedOperationException("KeyGenParameterSpec で初期化してください")
    override fun engineInit(params: AlgorithmParameterSpec, random: SecureRandom?) {
        spec = params as KeyGenParameterSpec
    }

    override fun engineGenerateKey(): SecretKey {
        val spec = checkNotNull(spec) { "初期化されていません" }
        val key = KeyGenerator.getInstance("AES", "SunJCE").apply { init(spec.keySize) }.generateKey()
        FakeAndroidKeyStore.keys[spec.keystoreAlias] = key
        return key
    }
}
