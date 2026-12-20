package ir.behnamapps.fascratch

import android.os.SystemClock
import android.view.WindowManager
import android.view.MotionEvent
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import ir.behnamapps.fascratch.inappbilling.learning.CodingTimeEffect
import ir.behnamapps.fascratch.inappbilling.learning.LearningRepository
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.Job
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Real Activity input routing and Handler; the production 120-second boundary has unit coverage. */
@RunWith(AndroidJUnit4::class)
class CodingActivityTest {
    @Test fun repeatedPointStopsDifferentPointAndTypingResumeAndLessonPopupSuppressesCoding() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val repository = LearningRepository.get(instrumentation.targetContext)
        val field = LearningRepository::class.java.getDeclaredField("codingJob").apply { isAccessible = true }
        fun running(): Boolean = (field.get(repository) as? Job)?.isActive == true
        fun await(expected: Boolean) {
            val until = SystemClock.elapsedRealtime() + 5_000
            while (running() != expected && SystemClock.elapsedRealtime() < until) Thread.sleep(30)
            assertEquals("Coding job active", expected, running())
        }
        val editorVisible = mutableStateOf(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            fun tap(xDp: Float, yDp: Float) = scenario.onActivity { activity ->
                val density = activity.resources.displayMetrics.density
                val at = SystemClock.uptimeMillis()
                for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                    val event = MotionEvent.obtain(at, at, action, xDp * density, yDp * density, 0)
                    try { activity.dispatchTouchEvent(event) } finally { event.recycle() }
                }
            }
            scenario.onActivity { activity ->
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                activity.setContent { CodingTimeEffect(activity, editorVisible.value, idleTimeoutMs = 1_500) }
            }
            await(true)
            tap(40f, 80f)
            repeat(6) { Thread.sleep(350); tap(40f, 80f) }
            await(false) // Repeated DOWN/UP invokes generic interaction too; neither may extend time.
            scenario.onActivity { it.onUserInteraction() }
            Thread.sleep(100)
            assertFalse("Generic activity notifications must not bypass the touch filter", running())
            tap(42f, 82f)
            Thread.sleep(100)
            assertFalse("Small coordinate jitter must not resume coding", running())
            tap(120f, 80f)
            await(true)
            await(false)
            scenario.onActivity { it.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_A)) }
            await(true)
            await(false)
            scenario.onActivity { activity ->
                activity.openScratchTextInput("coding-test", "a", 1, 1, false)
                activity.updateScratchTextInput("coding-test", TextFieldValue("a"))
            }
            Thread.sleep(100)
            assertFalse("Unchanged text or selection must not count as typing", running())
            scenario.onActivity { it.updateScratchTextInput("coding-test", TextFieldValue("ab")) }
            await(true)
            scenario.onActivity { editorVisible.value = false } // Same gate as an open lesson popup.
            await(false)
            tap(220f, 80f)
            scenario.onActivity { it.updateScratchTextInput("coding-test", TextFieldValue("abc")) }
            Thread.sleep(150)
            assertFalse("Touches while watching or paused in a lesson cannot start coding", running())
            scenario.onActivity { editorVisible.value = true }
            await(true)
            scenario.onActivity { editorVisible.value = false }
            await(false)
            scenario.onActivity { it.finishScratchTextInput() }
        }
        assertFalse(running())
    }
}
