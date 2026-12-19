/*
 * Copyright (C) Silicon Circuits and the Tarangini contributors. This file
 * is part of Tarangini, free software under the GNU General Public License,
 * version 3 only. See the LICENSE file. SPDX-License-Identifier: GPL-3.0-only
 */

package com.siliconcircuits.tarangini.core.ui.component

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.siliconcircuits.tarangini.core.testing.RegisterComponentActivityRule
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** The drag of a row, on a real list with rows of 100 pixels. */
@RunWith(RobolectricTestRunner::class)
class ReorderStateTest {
    private val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val registerActivity = RegisterComponentActivityRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(registerActivity).around(composeRule)

    private var rows by mutableStateOf(listOf("a", "b", "c", "d"))
    private val list = LazyListState()
    private val swap = { from: Int, to: Int ->
        rows = rows.toMutableList().apply { add(to, removeAt(from)) }
        true
    }
    private lateinit var reorder: ReorderState

    /** Shows the rows in a list that has room for [ROOM] of them. */
    private fun showList(onSwap: (Int, Int) -> Boolean = swap) {
        composeRule.setContent {
            val rowHeight = with(LocalDensity.current) { ROW_PX.toDp() }
            reorder = rememberReorderState(list, onSwap)
            LazyColumn(state = list, modifier = Modifier.height(rowHeight * ROOM).testTag(LIST)) {
                items(rows, key = { it }) {
                    Text(it, Modifier.dragToMove(it, reorder).height(rowHeight).fillMaxWidth())
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** Holds the row [title] until the drag starts, moves the finger by [pixels] and keeps it there. */
    private fun holdAndMove(title: String, pixels: Float) {
        composeRule.onNodeWithText(title).performTouchInput {
            down(center)
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
            // The first step is taken up by the slop of the drag.
            moveBy(Offset(0f, pixels / 2))
            moveBy(Offset(0f, pixels / 2))
        }
        composeRule.waitForIdle()
    }

    private fun lift() {
        composeRule.onNodeWithTag(LIST).performTouchInput { up() }
        composeRule.waitForIdle()
    }

    private fun drag(pixels: Float) {
        composeRule.runOnUiThread { reorder.dragBy(pixels) }
        composeRule.waitForIdle()
    }

    @Test
    fun `a row dragged past the middle of the next one changes places with it and stays under the finger`() {
        showList()
        composeRule.runOnUiThread { reorder.start("a") }

        drag(40f)
        assertEquals(listOf("a", "b", "c", "d"), rows)

        drag(20f)
        assertEquals(listOf("b", "a", "c", "d"), rows)
        // The finger is 60 pixels from the start. The row now has its place 100 pixels down, so it is drawn 40 up.
        assertEquals(-40f, reorder.offset)
    }

    @Test
    fun `a long drag moves the row place by place, down and up again`() {
        showList()
        composeRule.runOnUiThread { reorder.start("a") }

        repeat(5) { drag(50f) }
        assertEquals(listOf("b", "c", "a", "d"), rows)

        repeat(5) { drag(-50f) }
        assertEquals(listOf("a", "b", "c", "d"), rows)
    }

    @Test
    fun `a drag ends when the row it holds goes away`() {
        showList()
        holdAndMove("b", 20f)
        assertEquals("b", reorder.draggedKey)

        composeRule.runOnUiThread { rows = rows - "b" }
        composeRule.waitForIdle()

        assertNull(reorder.draggedKey)
    }

    @Test
    fun `a drag ends when the list jumps away from the row it holds`() {
        rows = List(40) { "row $it" }
        showList()
        holdAndMove("row 1", 20f)
        assertEquals("row 1", reorder.draggedKey)

        composeRule.runOnUiThread { list.requestScrollToItem(30) }
        composeRule.waitForIdle()

        assertNull(reorder.draggedKey)
    }

    @Test
    fun `the end of a drag puts the row back in line`() {
        showList()
        composeRule.runOnUiThread { reorder.start("b") }
        drag(30f)

        composeRule.runOnUiThread { reorder.end() }

        assertNull(reorder.draggedKey)
        assertEquals(0f, reorder.offset)
    }

    @Test
    fun `a refused swap leaves the row where it is and it can still move the other way`() {
        rows = listOf("a", "b", "c", "d")
        showList { from, to -> to != 2 && swap(from, to) }
        composeRule.runOnUiThread { reorder.start("b") }

        drag(100f)
        assertEquals(listOf("a", "b", "c", "d"), rows)
        assertEquals(100f, reorder.offset)

        drag(-200f)
        assertEquals(listOf("b", "a", "c", "d"), rows)
    }

    @Test
    fun `a hold and then a drag moves the row`() {
        showList()

        holdAndMove("a", 160f)
        lift()

        assertEquals(listOf("b", "a", "c", "d"), rows)
    }

    @Test
    fun `a row held at the bottom edge scrolls the list to its end`() {
        rows = (1..20).map { "row $it" }
        showList()

        holdAndMove("row 2", 300f)

        assertEquals("row 2", rows.last())
        assertFalse(list.canScrollForward)
        lift()
        assertNull(reorder.draggedKey)
    }

    @Test
    fun `a row held at the top edge scrolls the list to its start`() {
        rows = (1..20).map { "row $it" }
        showList()
        composeRule.runOnUiThread { runBlocking { list.scrollToItem(16) } }
        composeRule.waitForIdle()

        holdAndMove("row 19", -300f)

        assertEquals("row 19", rows.first())
        assertFalse(list.canScrollBackward)
        lift()
    }

    private companion object {
        const val ROW_PX = 100
        const val ROOM = 4
        const val LIST = "list"
    }
}
