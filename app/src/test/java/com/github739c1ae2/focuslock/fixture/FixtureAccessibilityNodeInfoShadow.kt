package com.github739c1ae2.focuslock.fixture

import android.view.accessibility.AccessibilityNodeInfo
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadows.ShadowAccessibilityNodeInfo

@Implements(AccessibilityNodeInfo::class)
open class FixtureAccessibilityNodeInfoShadow : ShadowAccessibilityNodeInfo() {

    @RealObject
    private lateinit var realNode: AccessibilityNodeInfo

    /**
     * Fixture 节点没有真实 Accessibility connection。
     * 因此在测试环境中，直接遍历 Robolectric 构造的本地节点树。
     */
    @Suppress("unused")
    @Implementation
    protected fun findAccessibilityNodeInfosByViewId(
        viewId: String
    ): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        collectByViewId(realNode, viewId, result)
        return result
    }

    private fun collectByViewId(
        node: AccessibilityNodeInfo,
        targetViewId: String,
        result: MutableList<AccessibilityNodeInfo>
    ) {
        if (node.viewIdResourceName == targetViewId) {
            result.add(node)
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            collectByViewId(child, targetViewId, result)
        }
    }
}