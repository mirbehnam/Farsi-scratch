package ir.behnamapps.fascratch.inappbilling.learning

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.app.KeyguardManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ir.behnamapps.fascratch.MainActivity

/** Stops on pause, screen exit, lock, lesson popup or two minutes without accepted activity. */
@Composable internal fun CodingTimeEffect(activity: MainActivity, editorVisible: Boolean,
    idleTimeoutMs: Long = CodingIdleWindow.TIMEOUT_MS) {
    DisposableEffect(activity, editorVisible, idleTimeoutMs) {
        val repo = LearningRepository.get(activity)
        val idle = CodingIdleWindow(SystemClock.elapsedRealtime(), idleTimeoutMs)
        val touches = CodingTouchActivity(CodingTouchActivity.RADIUS_DP * activity.resources.displayMetrics.density)
        val handler = Handler(Looper.getMainLooper())
        var counting: Boolean? = null
        fun update() {
            val interactive = activity.getSystemService(PowerManager::class.java)?.isInteractive == true
            val locked = activity.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
            val active = editorVisible && idle.active(SystemClock.elapsedRealtime()) && interactive && !locked &&
                activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (active != counting) { counting = active; repo.codingActive(active) }
        }
        // One pending deadline, not a polling loop or a new timer/recomposition per touch.
        val deadline = object : Runnable {
            override fun run() {
                val remaining = idle.remainingMs(SystemClock.elapsedRealtime())
                if (remaining > 0) handler.postDelayed(this, remaining) else update()
            }
        }
        val interaction: () -> Unit = {
            val now = SystemClock.elapsedRealtime()
            val wasIdle = !idle.active(now)
            idle.interact(now)
            if (wasIdle) {
                update()
                handler.removeCallbacks(deadline)
                handler.postDelayed(deadline, idleTimeoutMs)
            }
        }
        val pointerInteraction: (MotionEvent) -> Unit = { event ->
            var valid = false
            // Use screen coordinates, including for additional pointers on pre-29 Android.
            val offsetX = event.rawX - event.x
            val offsetY = event.rawY - event.y
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    val index = event.actionIndex
                    valid = touches.down(event.getPointerId(index), event.getX(index) + offsetX, event.getY(index) + offsetY)
                }
                MotionEvent.ACTION_MOVE -> for (index in 0 until event.pointerCount) {
                    if (touches.move(event.getPointerId(index), event.getX(index) + offsetX, event.getY(index) + offsetY)) valid = true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    val index = event.actionIndex
                    valid = touches.move(event.getPointerId(index), event.getX(index) + offsetX, event.getY(index) + offsetY)
                    touches.up(event.getPointerId(index))
                }
                MotionEvent.ACTION_CANCEL -> touches.cancel()
            }
            if (valid) interaction()
        }
        if (editorVisible) {
            activity.editorTouchListener = pointerInteraction
            activity.editorTypingListener = interaction
            handler.postDelayed(deadline, idleTimeoutMs)
        }
        val observer = LifecycleEventObserver { _, _ -> update() }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) { update() }
        }
        val registered = runCatching { ContextCompat.registerReceiver(activity, receiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
        }, ContextCompat.RECEIVER_NOT_EXPORTED); true }.getOrDefault(false)
        activity.lifecycle.addObserver(observer)
        update()
        onDispose {
            handler.removeCallbacks(deadline)
            if (activity.editorTouchListener === pointerInteraction) activity.editorTouchListener = null
            if (activity.editorTypingListener === interaction) activity.editorTypingListener = null
            activity.lifecycle.removeObserver(observer)
            if (registered) runCatching { activity.unregisterReceiver(receiver) }
            repo.codingActive(false)
        }
    }
}
