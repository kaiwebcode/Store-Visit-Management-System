package com.example.storevisitmanagementsystem.util

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.example.storevisitmanagementsystem.R
import com.example.storevisitmanagementsystem.util.AnimationUtils.isAnimationEnabled
import com.example.storevisitmanagementsystem.util.AnimationUtils.resetAnimationState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object NetworkMonitor {
    private fun observeNetworkState(context: Context): Flow<Boolean> = callbackFlow {
        val manager = context.getSystemService(ConnectivityManager::class.java)

        // Register and sample under the same lock so the initial sample cannot overwrite
        // a newer capabilities callback.
        val lock = Any()
        val callback = object : ConnectivityManager.NetworkCallback() {
            private var defaultNetwork: Network? = null

            override fun onAvailable(network: Network) {
                synchronized(lock) { defaultNetwork = network }
            }

            override fun onLost(network: Network) {
                synchronized(lock) {
                    if (defaultNetwork == null || defaultNetwork == network) {
                        defaultNetwork = null
                        trySend(false)
                    }
                }
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                synchronized(lock) {
                    if (defaultNetwork == network) trySend(capabilities.hasValidatedInternet())
                }
            }
        }

        synchronized(lock) {
            manager.registerDefaultNetworkCallback(callback)
            val capabilities = manager.activeNetwork?.let(manager::getNetworkCapabilities)
            trySend(capabilities?.hasValidatedInternet() == true)
        }
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()

    private fun NetworkCapabilities.hasValidatedInternet(): Boolean =
        hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    suspend fun collectOfflineBanner(banner: View, icon: ImageView, label: TextView) {
        try {
            collectConnectivityBanner(observeNetworkState(banner.context.applicationContext)) { state ->
                val wasVisible = banner.visibility == View.VISIBLE
                banner.resetAnimationState()

                if (state == ConnectivityBanner.HIDDEN) {
                    if (wasVisible && banner.context.isAnimationEnabled) {
                        suspendCancellableCoroutine { finished ->
                            banner.animate()
                                .translationY(-120f)
                                .setDuration(250L)
                                .setInterpolator(FastOutSlowInInterpolator())
                                .withEndAction { finished.resume(Unit) }
                                .start()
                        }
                    }
                    banner.visibility = View.GONE
                    banner.resetAnimationState()
                } else {
                    val offline = state == ConnectivityBanner.OFFLINE
                    icon.setImageResource(if (offline) R.drawable.ic_clock else R.drawable.ic_check)
                    icon.imageTintList = ColorStateList.valueOf(
                        Color.parseColor(if (offline) "#FBBF24" else "#34D399")
                    )
                    label.text = if (offline) "Internet unavailable. Changes are saved locally."
                        else "Connection restored"
                    banner.setBackgroundColor(Color.parseColor(if (offline) "#1E293B" else "#064E3B"))
                    banner.visibility = View.VISIBLE
                    if (!wasVisible && banner.context.isAnimationEnabled) {
                        banner.translationY = -120f
                        banner.animate()
                            .translationY(0f)
                            .setDuration(250L)
                            .setInterpolator(FastOutSlowInInterpolator())
                            .start()
                    }
                }
            }
        } finally {
            banner.resetAnimationState()
            banner.visibility = View.GONE
        }
    }
}

internal enum class ConnectivityBanner { OFFLINE, RESTORED, HIDDEN }

internal suspend fun collectConnectivityBanner(
    online: Flow<Boolean>,
    render: suspend (ConnectivityBanner) -> Unit
) {
    var wasOffline = false
    online.distinctUntilChanged().collectLatest { connected ->
        if (!connected) {
            wasOffline = true
            render(ConnectivityBanner.OFFLINE)
        } else if (wasOffline) {
            wasOffline = false
            render(ConnectivityBanner.RESTORED)
            delay(2000L)
            render(ConnectivityBanner.HIDDEN)
        } else {
            render(ConnectivityBanner.HIDDEN)
        }
    }
}
