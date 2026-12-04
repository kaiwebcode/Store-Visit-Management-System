package com.example.storevisitmanagementsystem

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.example.storevisitmanagementsystem.data.remote.api.selectBackendHost
import com.example.storevisitmanagementsystem.data.remote.model.LoginResponse
import com.example.storevisitmanagementsystem.data.repository.IAuthRepository
import com.example.storevisitmanagementsystem.data.repository.SyncError
import com.example.storevisitmanagementsystem.data.repository.SyncRecovery
import com.example.storevisitmanagementsystem.data.repository.syncRecovery
import com.example.storevisitmanagementsystem.ui.ForwardNavigationGate
import com.example.storevisitmanagementsystem.ui.auth.LoginViewModel
import com.example.storevisitmanagementsystem.ui.task.TaskEditorViewModel
import com.example.storevisitmanagementsystem.util.AnimationUtils.waitForFeedback
import com.example.storevisitmanagementsystem.util.ConnectivityBanner
import com.example.storevisitmanagementsystem.util.Resource
import com.example.storevisitmanagementsystem.util.SyncRotationLifecycle
import com.example.storevisitmanagementsystem.util.collectConnectivityBanner
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnimationRegressionTest {
    @Before
    fun installMainDispatcher() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun restoreMainDispatcher() {
        Dispatchers.resetMain()
    }

    @Test
    fun configuredHostOverridesBothDeviceDefaults() {
        assertEquals("dev-backend.example", selectBackendHost("dev-backend.example", false))
        assertEquals("dev-backend.example", selectBackendHost("dev-backend.example", true))
        assertEquals("127.0.0.1", selectBackendHost("", false))
        assertEquals("10.0.2.2", selectBackendHost("", true))
    }

    @Test
    fun loginDoubleTapAndRecreationNavigateOnlyOnce() = runTest {
        val repository = PausedLoginRepository()
        val login = LoginViewModel(repository)
        var navigationCount = 0

        fun observe(owner: TestOwner) = backgroundScope.launch(Dispatchers.Main) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                login.loginState.collect {
                    if (it is Resource.Success) {
                        waitForFeedback(animationsEnabled = true)
                        if (login.claimNavigation()) navigationCount++
                    }
                }
            }
        }

        val original = TestOwner()
        observe(original)
        original.registry.currentState = Lifecycle.State.RESUMED
        login.login("agent", "secret")
        login.login("agent", "secret")
        runCurrent()
        assertEquals(1, repository.calls)

        val session = LoginResponse("token", "user", "agent", "Agent", "AGENT", "2027-01-01")
        repository.response.complete(Resource.Success(session))
        runCurrent()
        advanceTimeBy(100L)
        original.registry.currentState = Lifecycle.State.DESTROYED
        advanceTimeBy(250L)
        runCurrent()
        assertEquals(0, navigationCount)

        val recreated = TestOwner()
        observe(recreated)
        recreated.registry.currentState = Lifecycle.State.RESUMED
        runCurrent()
        advanceTimeBy(250L)
        runCurrent()
        assertEquals(1, navigationCount)
        recreated.registry.currentState = Lifecycle.State.CREATED
        runCurrent()
        recreated.registry.currentState = Lifecycle.State.RESUMED
        runCurrent()
        advanceTimeBy(250L)
        runCurrent()
        assertEquals(1, navigationCount)
        recreated.registry.currentState = Lifecycle.State.DESTROYED
        login.viewModelScope.cancel()
    }

    @Test
    fun storeRowsShareOneNavigationGate() {
        val navigation = ForwardNavigationGate()
        val launched = mutableListOf<String>()
        fun tap(id: String) {
            if (navigation.tryStart()) launched += id
        }

        tap("first-store")
        tap("second-store")
        assertEquals(listOf("first-store"), launched)
        navigation.reset()
        tap("second-store")
        assertEquals(listOf("first-store", "second-store"), launched)
    }

    @Test
    fun savingBlocksDuplicateTapsAndRestoredSuccess() = runTest {
        val handle = SavedStateHandle()
        val editor = TaskEditorViewModel(handle)
        val firstWrite = CompletableDeferred<Unit>()
        editor.save {
            firstWrite.await()
            Resource.Success(Unit)
        }
        editor.save { error("A second tap started another write") }
        runCurrent()
        assertTrue(editor.saveState.value is Resource.Loading)

        firstWrite.complete(Unit)
        runCurrent()
        editor.save { error("A completed edit was saved twice") }
        val recreated = TaskEditorViewModel(handle)
        assertTrue(recreated.saveState.value is Resource.Success)
        recreated.save { error("A restored success was saved twice") }
        runCurrent()
        editor.viewModelScope.cancel()
        recreated.viewModelScope.cancel()
    }

    @Test
    fun rotationStopsOffscreenRestartsOnAttachAndCannotResumeAfterRecycle() {
        val events = mutableListOf<String>()
        val rotation = SyncRotationLifecycle({ events += "start" }, { events += "stop" })
        rotation.attach(true)
        rotation.attach(true)
        rotation.detach()
        rotation.attach(true)
        rotation.dispose()
        rotation.attach(true)
        assertEquals(listOf("start", "stop", "start", "stop"), events)
    }

    @Test
    fun reconnectDismissalCannotHideANewOutage() = runTest {
        val online = MutableStateFlow(false)
        val shown = mutableListOf<ConnectivityBanner>()
        backgroundScope.launch { collectConnectivityBanner(online) { shown += it } }
        runCurrent()
        online.value = true
        runCurrent()
        advanceTimeBy(1000L)
        online.value = false
        runCurrent()
        advanceTimeBy(2500L)
        runCurrent()
        assertEquals(listOf(ConnectivityBanner.OFFLINE, ConnectivityBanner.RESTORED, ConnectivityBanner.OFFLINE), shown)
        online.value = true
        runCurrent()
        advanceTimeBy(2000L)
        runCurrent()
        assertEquals(ConnectivityBanner.HIDDEN, shown.last())
    }

    @Test
    fun syncRecoveryUsesStructuredOutcomeDespiteErrorMessage() {
        assertEquals(SyncRecovery.BACKOFF, Resource.Error<Int>("Permanent error in a 500 response").syncRecovery)
        assertEquals(SyncRecovery.REJECTED, SyncError<Int>(SyncRecovery.REJECTED, "No details").syncRecovery)
        assertEquals(SyncRecovery.SIGN_IN, SyncError<Int>(SyncRecovery.SIGN_IN, "No details").syncRecovery)
    }

    @Test
    fun disabledMotionSkipsFeedbackDelayAndRotation() = runTest {
        val before = testScheduler.currentTime
        waitForFeedback(animationsEnabled = false)
        assertEquals(before, testScheduler.currentTime)
        SyncRotationLifecycle({ fail("Rotation started with motion disabled") }, {}).attach(false)
    }

    private class TestOwner : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private class PausedLoginRepository : IAuthRepository {
        val response = CompletableDeferred<Resource<LoginResponse>>()
        var calls = 0
        override suspend fun login(username: String, pass: String): Resource<LoginResponse> {
            calls++
            return response.await()
        }
        override suspend fun logout() = Resource.Success(Unit)
        override fun isLoggedIn() = false
        override fun getActiveUserId(): String? = null
        override fun getActiveUserName(): String? = null
    }
}
