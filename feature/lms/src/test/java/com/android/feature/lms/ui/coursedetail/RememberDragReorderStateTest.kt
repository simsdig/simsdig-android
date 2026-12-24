package com.android.feature.lms.ui.coursedetail

import android.os.Trace
import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.android.feature.lms.silenceAndroidLog
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

private const val ROW = 100f

/** A composition without a screen: it shows what `remember` keeps, not that a finger reaches it. */
@OptIn(ExperimentalCoroutinesApi::class)
class RememberDragReorderStateTest {

    @Before
    fun setUp() {
        silenceAndroidLog()
        // The runtime traces every composition.
        mockkStatic(Trace::class)
        every { Trace.beginSection(any()) } just Runs
        every { Trace.endSection() } just Runs
    }

    @After
    fun tearDown() = unmockkStatic(Trace::class)

    /** Compose runs a row's gesture with what the row had at its first touch, so that state has to stay the one in use. */
    @Test
    fun `rows that keep the state of their first touch still drag in the order on screen`() = runTest {
        val clock = BroadcastFrameClock()
        val recomposer = Recomposer(coroutineContext + clock)
        backgroundScope.launch(clock) { recomposer.runRecomposeAndApplyChanges() }
        var items by mutableStateOf(listOf("A", "B", "C"))
        lateinit var onScreen: DragReorderState<String>
        val composition = Composition(NoNodes, recomposer)
        composition.setContent { onScreen = rememberDragReorderState(items) { it } }
        val firstTouch = mutableMapOf<String, DragReorderState<String>>()

        fun drag(row: String, distance: Float) {
            val state = firstTouch.getOrPut(row) { onScreen }
            items.forEach { state.measured(it, ROW.toInt()) }
            state.start(row)
            state.drag(row, distance)
            state.drop(row)?.let { items = it }
            Snapshot.sendApplyNotifications()
            runCurrent()
            clock.sendFrame(0)
            runCurrent()
        }

        drag("A", ROW)
        assertEquals(listOf("B", "A", "C"), onScreen.order)
        drag("C", -ROW)
        assertEquals(listOf("B", "C", "A"), onScreen.order)
        drag("A", -ROW)
        assertEquals(listOf("B", "A", "C"), items)
        assertEquals(listOf("B", "A", "C"), onScreen.order)

        composition.dispose()
        recomposer.cancel()
    }

    private object NoNodes : AbstractApplier<Unit>(Unit) {
        override fun insertTopDown(index: Int, instance: Unit) = Unit
        override fun insertBottomUp(index: Int, instance: Unit) = Unit
        override fun remove(index: Int, count: Int) = Unit
        override fun move(from: Int, to: Int, count: Int) = Unit
        override fun onClear() = Unit
    }
}
