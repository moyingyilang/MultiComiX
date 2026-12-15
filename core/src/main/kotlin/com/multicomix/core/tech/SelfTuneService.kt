package com.multicomix.core.tech

/** 一次翻页观察值；与具体图片组件解耦。 */
data class TuneObservation(
    val latencyMs: Long,
    val bytes: Long?,
    val hitCache: Boolean,
    val failed: Boolean,
    val dwellMs: Long,
)

/**
 * 自调参服务。算法实现可换，界面只通过读取 [prefetchDepth] 与上报观察值接入。
 */
interface SelfTuneService {
    var enabled: Boolean

    /** 当前窗口建议的预取深度（实现保证在合法范围内）。 */
    val prefetchDepth: Int

    fun onPage(observation: TuneObservation)

    fun onCancellation()
}
