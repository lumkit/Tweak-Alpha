package io.github.lumkit.tweak.common.utils

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 覆盖 `/sys/class/devfreq` 下 GPU 节点名的通配匹配规则。
 */
class GpuDevfreqNodeTest {

    @Test
    fun matchesDotGpuSuffixNode() {
        // 中兴远航 41 实测节点
        assertTrue(GpuUtils.isGpuDevfreqNode("23140000.gpu"))
        assertTrue(GpuUtils.isGpuDevfreqNode("1c00000.gpu"))
    }

    @Test
    fun matchesLegacyMaliAndGpuFreqNodes() {
        assertTrue(GpuUtils.isGpuDevfreqNode("gpufreq"))
        assertTrue(GpuUtils.isGpuDevfreqNode("gpu"))
        assertTrue(GpuUtils.isGpuDevfreqNode("mali"))
        assertTrue(GpuUtils.isGpuDevfreqNode("13000000.mali"))
    }

    @Test
    fun ignoresNonGpuDevfreqNodes() {
        assertFalse(GpuUtils.isGpuDevfreqNode("dmc"))
        assertFalse(GpuUtils.isGpuDevfreqNode("cpufreq"))
        assertFalse(GpuUtils.isGpuDevfreqNode("soc:qcom,cpubw"))
        assertFalse(GpuUtils.isGpuDevfreqNode("devfreq-0"))
        assertFalse(GpuUtils.isGpuDevfreqNode(""))
    }

    @Test
    fun ignoresKgslDevfreqNodes() {
        // Adreno 由 kgsl 专用分支处理，通配匹配必须跳过，避免改变原有逻辑
        assertFalse(GpuUtils.isGpuDevfreqNode("5000000.qcom,kgsl-3d0"))
        assertFalse(GpuUtils.isGpuDevfreqNode("kgsl-3d0"))
    }

    @Test
    fun prefersDotGpuNodeOverOtherCandidates() {
        val dotGpuPriority = GpuUtils.devfreqNodePriority("23140000.gpu")
        val gpuFreqPriority = GpuUtils.devfreqNodePriority("gpufreq")
        val maliPriority = GpuUtils.devfreqNodePriority("13000000.mali")
        val genericGpuPriority = GpuUtils.devfreqNodePriority("gpu")

        assertTrue(dotGpuPriority < gpuFreqPriority)
        assertTrue(gpuFreqPriority < maliPriority)
        assertTrue(maliPriority < genericGpuPriority)
    }
}
