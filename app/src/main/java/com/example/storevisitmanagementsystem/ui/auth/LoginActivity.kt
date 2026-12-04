package com.example.storevisitmanagementsystem.ui.auth

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import android.os.Bundle
import android.view.View
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.storevisitmanagementsystem.BuildConfig
import com.example.storevisitmanagementsystem.data.local.preferences.TokenManagerImpl
import com.example.storevisitmanagementsystem.data.remote.api.ApiClient
import com.example.storevisitmanagementsystem.data.repository.AuthRepositoryImpl
import com.example.storevisitmanagementsystem.databinding.ActivityLoginBinding
import com.example.storevisitmanagementsystem.ui.store.StoreSelectionActivity
import com.example.storevisitmanagementsystem.ui.AnimatedActivity
import com.example.storevisitmanagementsystem.util.AnimationUtils.animateAlpha
import com.example.storevisitmanagementsystem.util.AnimationUtils.animateEntrance
import com.example.storevisitmanagementsystem.util.AnimationUtils.isAnimationEnabled
import com.example.storevisitmanagementsystem.util.AnimationUtils.waitForFeedback
import com.example.storevisitmanagementsystem.util.AnimationUtils.pulseScale
import com.example.storevisitmanagementsystem.util.AnimationUtils.setupPressScaleFeedback
import com.example.storevisitmanagementsystem.util.AnimationUtils.shake
import com.example.storevisitmanagementsystem.util.Resource
import com.example.storevisitmanagementsystem.util.Constants
import com.example.storevisitmanagementsystem.sync.SyncManager
import kotlinx.coroutines.launch

class LoginActivity : AnimatedActivity() {

    companion object {
        fun requireSignIn(activity: Activity) {
            Toast.makeText(activity, "Session expired. Sign in again.", Toast.LENGTH_SHORT).show()
            activity.startActivity(Intent(activity, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }
    }

    private lateinit var binding: ActivityLoginBinding

    private val viewModel: LoginViewModel by viewModels {
        val tokenManager = TokenManagerImpl(applicationContext)
        val apiService = ApiClient.getApiService(applicationContext)
        val authRepo = AuthRepositoryImpl(apiService, tokenManager)
        LoginViewModel.Factory(authRepo)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupListeners()
        observeViewModel()

        if (savedInstanceState == null) {
            playEntranceAnimation()
        }
    }

    private fun playEntranceAnimation() {
        val views = listOf(
            binding.layoutLogoHeader,
            binding.tvWelcomeHeading,
            binding.tvWelcomeSubtitle,
            binding.tilUsername,
            binding.tilPassword,
            binding.btnLogin
        )

        views.forEachIndexed { index, view ->
            view.animateEntrance(offsetY = 30f, startDelay = 100L + index * 50L, duration = 280L)
        }
    }

    private fun checkExistingSession() {
        val tokenManager = TokenManagerImpl(applicationContext)
        val token = tokenManager.getAuthToken()
        if (tokenManager.isLoggedIn() && token != null && (!BuildConfig.DEBUG || !token.startsWith(Constants.LOCAL_MOCK_TOKEN_PREFIX))) {
            navigateToStoreSelection {
                tokenManager.getUserId()?.let { SyncManager.scheduleSync(applicationContext, it) }
            }
        }
    }

    private fun setupListeners() {
        binding.btnLogin.setupPressScaleFeedback(onSingleClick = {
            val username = binding.etUsername.text.toString()
            val password = binding.etPassword.text.toString()
            viewModel.login(username, password)
        })
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.loginState.collect { resource ->
                    when (resource) {
                        is Resource.Loading -> {
                            binding.pbLoading.visibility = View.VISIBLE
                            binding.btnLogin.isEnabled = false
                            binding.btnLogin.animateAlpha(0.7f)
                            binding.tvError.visibility = View.GONE
                        }
                        is Resource.Success -> {
                            binding.pbLoading.visibility = View.GONE
                            binding.btnLogin.isEnabled = false
                            binding.btnLogin.text = "✓ SIGNED IN"
                            binding.btnLogin.animateAlpha(1f)
                            binding.btnLogin.pulseScale(1.08f, 200L)
                            waitForFeedback(isAnimationEnabled)
                            navigateToStoreSelection {
                                resource.data?.let { session ->
                                    if (BuildConfig.DEBUG && session.token.startsWith(Constants.LOCAL_MOCK_TOKEN_PREFIX)) {
                                        Toast.makeText(this@LoginActivity,
                                            "Local sign-in. Sign in again with the sync server running to upload.",
                                            Toast.LENGTH_LONG).show()
                                    } else {
                                        SyncManager.triggerImmediateSync(applicationContext, session.userId)
                                    }
                                }
                            }
                        }
                        is Resource.Error -> {
                            binding.pbLoading.visibility = View.GONE
                            binding.btnLogin.isEnabled = true
                            binding.btnLogin.animateAlpha(1f)
                            binding.tvError.text = resource.message
                            binding.tvError.visibility = View.VISIBLE
                            binding.tvError.shake()
                        }
                        null -> {
                            checkExistingSession()
                            binding.pbLoading.visibility = View.GONE
                            binding.btnLogin.isEnabled = true
                            binding.btnLogin.alpha = 1.0f
                            binding.tvError.visibility = View.GONE
                        }
                    }
                }
            }
        }
    }

    private fun navigateToStoreSelection(onNavigate: () -> Unit) {
        if (isFinishing || !viewModel.claimNavigation()) return
        if (navigateForward(Intent(this, StoreSelectionActivity::class.java), onNavigate)) {
            finish()
        }
    }
}
