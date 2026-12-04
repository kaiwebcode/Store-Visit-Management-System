package com.example.storevisitmanagementsystem.util

import android.animation.Keyframe
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.animation.TimeInterpolator
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import kotlinx.coroutines.delay
import android.widget.TextView
import com.example.storevisitmanagementsystem.R

object AnimationUtils {

    /**
     * Checks if system animators/animations are enabled.
     */
    val Context.isAnimationEnabled: Boolean
        get() {
            return try {
                val scale = Settings.Global.getFloat(
                    contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
                )
                val animatorsEnabled = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ValueAnimator.areAnimatorsEnabled()
                } else {
                    true
                }
                scale > 0f && animatorsEnabled
            } catch (_: Exception) {
                true
            }
        }

    /**
     * Resets any running view property animations and restores default property values.
     */
    fun View.resetAnimationState() {
        animate().cancel()
        animate().setStartDelay(0L)
        alpha = 1.0f
        translationY = 0f
        translationX = 0f
        scaleX = 1.0f
        scaleY = 1.0f
        rotation = 0f
    }

    /**
     * Adds press and release scale feedback to a View while preserving normal ripple feedback,
     * and debounces click events to prevent double submissions.
     */
    fun View.setupPressScaleFeedback(
        debounceMs: Long = 500L,
        onSingleClick: ((View) -> Unit)? = null
    ) {
        var lastClickTime = 0L

        setOnTouchListener { view, event ->
            if (context.isAnimationEnabled) {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        view.animate()
                            .setStartDelay(0L)
                            .scaleX(0.95f)
                            .scaleY(0.95f)
                            .setDuration(120L)
                            .setInterpolator(AccelerateDecelerateInterpolator())
                            .start()
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        view.animate()
                            .setStartDelay(0L)
                            .scaleX(1.0f)
                            .scaleY(1.0f)
                            .setDuration(120L)
                            .setInterpolator(AccelerateDecelerateInterpolator())
                            .start()
                    }
                }
            }
            false
        }

        if (onSingleClick != null) {
            setOnClickListener { v ->
                val currentTime = SystemClock.elapsedRealtime()
                if (currentTime - lastClickTime >= debounceMs) {
                    lastClickTime = currentTime
                    onSingleClick(v)
                }
            }
        }
    }

    /**
     * Triggers a gentle horizontal shake animation for error feedback and announces it for accessibility.
     */
    fun View.shake(duration: Long = 400L) {
        if (!context.isAnimationEnabled) {
            if (this is TextView && this.text.isNotBlank()) {
                this.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
            }
            return
        }

        animate().cancel()
        translationX = 0f

        val kf0 = Keyframe.ofFloat(0f, 0f)
        val kf1 = Keyframe.ofFloat(0.15f, -16f)
        val kf2 = Keyframe.ofFloat(0.35f, 16f)
        val kf3 = Keyframe.ofFloat(0.55f, -12f)
        val kf4 = Keyframe.ofFloat(0.75f, 12f)
        val kf5 = Keyframe.ofFloat(0.9f, -4f)
        val kf6 = Keyframe.ofFloat(1.0f, 0f)

        val pvh = PropertyValuesHolder.ofKeyframe("translationX", kf0, kf1, kf2, kf3, kf4, kf5, kf6)
        ObjectAnimator.ofPropertyValuesHolder(this, pvh).apply {
            this.duration = duration
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

        if (this is TextView && this.text.isNotBlank()) {
            this.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_FOCUSED)
        }
    }

    /**
     * Displays a camera shutter flash animation on an overlay View.
     */
    fun View.flashShutter(duration: Long = 180L) {
        animate().cancel()
        if (!context.isAnimationEnabled) {
            visibility = View.GONE
            alpha = 1f
            return
        }

        alpha = 0f
        visibility = View.VISIBLE
        animate()
            .setStartDelay(0L)
            .alpha(0.75f)
            .setDuration(duration / 2)
            .withEndAction {
                animate()
                    .alpha(0f)
                    .setDuration(duration / 2)
                    .withEndAction {
                        visibility = View.GONE
                    }
                    .start()
            }
            .start()
    }

    fun View.animateEntrance(
        offsetY: Float = 0f,
        fromScale: Float = 1f,
        startDelay: Long = 0L,
        duration: Long = 220L,
        interpolator: TimeInterpolator = FastOutSlowInInterpolator()
    ) {
        resetAnimationState()
        if (!context.isAnimationEnabled) return

        alpha = 0f
        translationY = offsetY
        scaleX = fromScale
        scaleY = fromScale
        animate()
            .alpha(1f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(startDelay)
            .setDuration(duration)
            .setInterpolator(interpolator)
            .start()
    }

    fun View.animateItemEntrance(position: Int) {
        animateEntrance(offsetY = 40f, startDelay = minOf(position * 30L, 240L))
    }

    fun View.showWithFade() {
        if (visibility == View.VISIBLE) return
        visibility = View.VISIBLE
        animateEntrance(duration = 200L)
    }

    fun View.animateAlpha(target: Float) {
        if (!context.isAnimationEnabled) {
            resetAnimationState()
            return
        }
        animate().alpha(target).setStartDelay(0L).setDuration(120L).start()
    }

    /**
     * Pulse scale animation for checkmarks or success indicators.
     */
    fun View.pulseScale(scale: Float = 1.25f, duration: Long = 200L) {
        if (!context.isAnimationEnabled) return

        animate()
            .setStartDelay(0L)
            .scaleX(scale)
            .scaleY(scale)
            .setDuration(duration / 2)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .setDuration(duration / 2)
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .start()
            }
            .start()
    }

    fun View.setSyncingRotation(isSyncing: Boolean) {
        val current = getTag(R.id.tag_sync_animator) as? SyncRotation
        if (!isSyncing || !context.isAnimationEnabled) {
            current?.dispose()
            return
        }
        if (current == null) {
            val rotation = SyncRotation(this)
            setTag(R.id.tag_sync_animator, rotation)
            rotation.attach()
        }
    }

    private class SyncRotation(private val view: View) : View.OnAttachStateChangeListener {
        private val animator = ObjectAnimator.ofFloat(view, View.ROTATION, 0f, 360f).apply {
            duration = 1000L
            repeatCount = ObjectAnimator.INFINITE
            interpolator = LinearInterpolator()
        }

        private val lifecycle = SyncRotationLifecycle(
            start = { animator.start() },
            stop = {
                animator.cancel()
                view.rotation = 0f
            }
        )

        fun attach() {
            view.addOnAttachStateChangeListener(this)
            if (view.isAttachedToWindow) onViewAttachedToWindow(view)
        }

        override fun onViewAttachedToWindow(v: View) {
            lifecycle.attach(v.context.isAnimationEnabled)
        }

        override fun onViewDetachedFromWindow(v: View) {
            lifecycle.detach()
        }

        fun dispose() {
            lifecycle.dispose()
            view.removeOnAttachStateChangeListener(this)
            view.setTag(R.id.tag_sync_animator, null)
            view.rotation = 0f
        }
    }

    suspend fun waitForFeedback(animationsEnabled: Boolean, duration: Long = 250L) {
        if (animationsEnabled) delay(duration)
    }
}

internal class SyncRotationLifecycle(
    private val start: () -> Unit,
    private val stop: () -> Unit
) {
    private var running = false
    private var disposed = false

    fun attach(animationsEnabled: Boolean) {
        if (disposed || running || !animationsEnabled) return
        running = true
        start()
    }

    fun detach() {
        if (!running) return
        running = false
        stop()
    }

    fun dispose() {
        disposed = true
        detach()
    }
}
