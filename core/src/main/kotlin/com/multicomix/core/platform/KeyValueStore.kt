package com.multicomix.core.platform

/**
 * 极简键值存储。
 *
 * 这是**平台能力接口**，不属于某一个图源：各源与界面自己的本机状态
 * （搜索历史、阅读进度、凭据加密存储）都可以依赖它。
 */
interface KeyValueStore {
    fun getString(key: String, def: String? = null): String?
    fun putString(key: String, value: String?)

    fun getBoolean(key: String, def: Boolean = false): Boolean
    fun putBoolean(key: String, value: Boolean)

    fun getInt(key: String, def: Int = 0): Int
    fun putInt(key: String, value: Int)

    fun getLong(key: String, def: Long = 0L): Long
    fun putLong(key: String, value: Long)

    fun remove(key: String)

    /** 清空本存储下的全部键（安全存储的登出清理需要）。 */
    fun clear()
}
