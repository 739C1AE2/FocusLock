package com.github739c1ae2.focuslock.fixture

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import org.robolectric.Shadows.shadowOf
import org.w3c.dom.Element
import org.w3c.dom.Node
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory

class AccessibilityNodeInfoFixture private constructor(
    val root: AccessibilityNodeInfo
) {

    companion object {

        fun fromResource(path: String): AccessibilityNodeInfoFixture {

            val classLoader =
                Thread.currentThread().contextClassLoader
                    ?: AccessibilityNodeInfoFixture::class.java.classLoader

            val input = requireNotNull(
                classLoader?.getResourceAsStream(path)
            ) {
                "Fixture XML not found: $path"
            }

            return input.use { fromXml(it) }
        }

        /**
         * 从 XML InputStream 构造节点树。
         */
        fun fromXml(input: InputStream): AccessibilityNodeInfoFixture {

            val factory = DocumentBuilderFactory.newInstance().apply {
                setFeature(
                    "http://apache.org/xml/features/disallow-doctype-decl",
                    true
                )
                setFeature(
                    "http://xml.org/sax/features/external-general-entities",
                    false
                )
                setFeature(
                    "http://xml.org/sax/features/external-parameter-entities",
                    false
                )
                isExpandEntityReferences = false
            }

            val document = factory.newDocumentBuilder().parse(input)
            val documentRoot = document.documentElement

            val xmlRoot = if (documentRoot.tagName == "node") {
                documentRoot
            } else {
                documentRoot.directChildren()
                    .firstOrNull { it.tagName == "node" }
            } ?: error("No root node found in UIAutomator XML")

            val root = buildNode(xmlRoot)

            return AccessibilityNodeInfoFixture(root)
        }

        private fun Element.directChildren(): List<Element> {

            val result = mutableListOf<Element>()

            for (index in 0 until childNodes.length) {

                val child = childNodes.item(index)

                if (child.nodeType == Node.ELEMENT_NODE) {
                    result.add(child as Element)
                }
            }

            return result
        }

        /**
         * 递归构造 AccessibilityNodeInfo。
         */
        private fun buildNode(
            element: Element
        ): AccessibilityNodeInfo {
            val info = AccessibilityNodeInfo()

            element.stringAttr("text")?.let {
                info.text = it
            }

            element.stringAttr("content-desc")?.let {
                info.contentDescription = it
            }

            element.stringAttr("class")?.let {
                info.className = it
            }

            element.stringAttr("package")?.let {
                info.packageName = it
            }

            element.stringAttr("resource-id")?.let {
                info.viewIdResourceName = it
            }

            info.isCheckable = element.booleanAttr("checkable")
            info.setChecked(
                if (element.booleanAttr("checked")) {
                    AccessibilityNodeInfo.CHECKED_STATE_TRUE
                } else {
                    AccessibilityNodeInfo.CHECKED_STATE_FALSE
                }
            )

            info.isClickable = element.booleanAttr("clickable")
            info.isEnabled = element.booleanAttr("enabled")

            info.isFocusable = element.booleanAttr("focusable")
            info.isFocused = element.booleanAttr("focused")

            info.isLongClickable = element.booleanAttr("long-clickable")

            info.isScrollable = element.booleanAttr("scrollable")
            info.isPassword = element.booleanAttr("password")
            info.isSelected = element.booleanAttr("selected")


            element.stringAttr("bounds")?.let { value ->
                info.setBoundsInScreen(parseBounds(value))
            }

            element.directChildren()
                .filter { it.tagName == "node" }
                .forEach { childElement ->

                val child = buildNode(childElement)

                // Robolectric Shadow API：
                // 同时建立 parent-child 关系。
                shadowOf(info).addChild(child)
            }

            return info
        }

        /**
         * 获取 XML 字符串属性。
         *
         * 区分属性不存在和属性值为空字符串。
         */
        private fun Element.stringAttr(name: String): String? {

            return if (hasAttribute(name)) {
                getAttribute(name)
            } else {
                null
            }
        }

        /**
         * 读取 Boolean 属性。
         */
        private fun Element.booleanAttr(name: String): Boolean {

            val value = stringAttr(name) ?: return false

            return when (value.lowercase()) {
                "true" -> true
                "false" -> false
                else -> error(
                    "Invalid Boolean attribute: $name=$value"
                )
            }
        }

        /**
         * 将 [left,top][right,bottom] 转换为 Rect。
         */
        private fun parseBounds(value: String): Rect {

            val regex = Regex(
                """^\[(-?\d+),(-?\d+)]\[(-?\d+),(-?\d+)]$"""
            )

            val match = regex.matchEntire(value)
                ?: error("Invalid bounds format: $value")

            val (left, top, right, bottom) = match.destructured

            return Rect(
                left.toInt(),
                top.toInt(),
                right.toInt(),
                bottom.toInt()
            )
        }
    }
}