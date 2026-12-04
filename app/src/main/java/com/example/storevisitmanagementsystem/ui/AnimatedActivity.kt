package com.example.storevisitmanagementsystem.ui

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import com.example.storevisitmanagementsystem.R
import com.example.storevisitmanagementsystem.util.AnimationUtils.isAnimationEnabled

abstract class AnimatedActivity : AppCompatActivity() {
    private val navigation = ForwardNavigationGate()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val enabled = isAnimationEnabled
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                if (enabled) R.anim.sv_slide_in_right else 0,
                if (enabled) R.anim.sv_slide_out_left else 0
            )
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                if (enabled) R.anim.sv_slide_in_left else 0,
                if (enabled) R.anim.sv_slide_out_right else 0
            )
        }
    }

    override fun onResume() {
        super.onResume()
        navigation.reset()
    }

    @Suppress("DEPRECATION")
    protected fun navigateForward(intent: Intent, beforeStart: () -> Unit = {}): Boolean {
        if (isFinishing || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return false
        if (!navigation.tryStart()) return false
        beforeStart()
        startActivity(intent)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (isAnimationEnabled) {
                overridePendingTransition(R.anim.sv_slide_in_right, R.anim.sv_slide_out_left)
            } else {
                overridePendingTransition(0, 0)
            }
        }
        return true
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !navigation.started) {
            if (isAnimationEnabled) {
                overridePendingTransition(R.anim.sv_slide_in_left, R.anim.sv_slide_out_right)
            } else {
                overridePendingTransition(0, 0)
            }
        }
    }
}

internal class ForwardNavigationGate {
    var started = false
        private set

    fun tryStart(): Boolean {
        if (started) return false
        started = true
        return true
    }

    fun reset() {
        started = false
    }
}
