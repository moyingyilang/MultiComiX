package com.multicomix.core.platform

import javax.crypto.SecretKey

/**
 * 对称密钥来源。
 *
 * 与 [KeyValueStore] 一样是平台能力接口，放在 `core` 里让所有源和界面共用，
 * 而不是从 `source-jm` 反向依赖某个具体图源。
 */
interface SecretKeyProvider {
    /** 取（必要时创建）指定别名的 AES-256 密钥；不可用时返回 null。 */
    fun aesKey(alias: String): SecretKey?

    /**
     * 清除该别名的密钥材料（登出/清凭据时调用）。
     * 默认空实现，已有平台实现不受影响。
     */
    fun forget(alias: String) {}
}
