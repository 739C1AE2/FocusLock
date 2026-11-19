package com.github739c1ae2.focuslock.adapter

import android.view.accessibility.AccessibilityNodeInfo
import com.github739c1ae2.focuslock.fixture.AccessibilityNodeInfoFixture
import com.github739c1ae2.focuslock.fixture.FixtureAccessibilityNodeInfoShadow
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [37],
    shadows = [FixtureAccessibilityNodeInfoShadow::class]
)
class BiliAdapterTest {

    /** 手机打开详情页，处于简介标签页时，能正确读取 UP 主和视频标题 */
    @Test
    fun detailAboutTab_extractsCurrentVideoAuthorAndTitle() {
        val fixture = AccessibilityNodeInfoFixture.fromResource(
            "adapter/bili/detail_about_tab.xml"
        )
        val configOnlyMatchedUploaders = mapOf(
            "uploaders" to ConfigValue.StringListValue(listOf("其他UP主", "当前视频UP主")),
            "up_match_rule" to ConfigValue.StringValue("exact")
        )
        assertEquals(
            "未读取到 UP 主信息",
            AdapterLockState.PASS,
            runAdapter(
                configOnlyMatchedUploaders,
                fixture.root
            )
        )

        val configOnlyMatchedTitles = mapOf(
            "title_keywords" to ConfigValue.StringListValue(listOf("当前视频标题"))
        )
        assertEquals(
            "未读取到视频标题信息",
            AdapterLockState.PASS,
            runAdapter(
                configOnlyMatchedTitles,
                fixture.root
            )
        )

        val configOnlyNotMatchedUploaders = mapOf(
            "uploaders" to ConfigValue.StringListValue(listOf("推荐视频1的UP主")),
            "up_match_rule" to ConfigValue.StringValue("exact")
        )
        assertEquals(
            "读取到错误的 UP 主信息",
            AdapterLockState.BLOCK,
            runAdapter(
                configOnlyNotMatchedUploaders,
                fixture.root
            )
        )

        val configOnlyNotMatchedTitles = mapOf(
            "title_keywords" to ConfigValue.StringListValue(
                listOf(
                    "当前视频分集1", // 这是分集的小标题，不是总标题
                    "推荐视频1"
                )
            )
        )
        assertEquals(
            "读取到错误的视频标题信息",
            AdapterLockState.BLOCK,
            runAdapter(
                configOnlyNotMatchedTitles,
                fixture.root
            )
        )
    }

    private fun runAdapter(
        config: Map<String, ConfigValue>,
        root: AccessibilityNodeInfo,
        pkg: String = "tv.danmaku.bili"
    ): AdapterLockState {
        return BiliAdapter.Factory.create(config)
            .apply {
                onAttach(pkg)
                onEvent(null, root)
            }
            .currentLockState
    }

}