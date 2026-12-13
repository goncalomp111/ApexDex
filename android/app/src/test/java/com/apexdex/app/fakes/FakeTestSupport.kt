package com.apexdex.app.fakes

import com.apexdex.app.core.datastore.SessionState
import com.apexdex.app.core.datastore.ThemeMode
import com.apexdex.app.core.device.BatteryState
import com.apexdex.app.core.device.BatteryStatusProvider
import com.apexdex.app.core.device.ConnectionType
import com.apexdex.app.core.device.NetworkStatus
import com.apexdex.app.core.device.NetworkStatusProvider
import com.apexdex.app.core.hardware.LocationPoint
import com.apexdex.app.core.hardware.LocationProvider
import com.apexdex.app.data.model.UserProfile
import com.apexdex.app.data.repository.AuthRepository
import com.apexdex.app.service.RecordingController
import com.apexdex.app.service.RecordingMetrics
import com.apexdex.app.service.RecordingStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

class FakeAuthRepository(
    initialSession: SessionState = SessionState(isGuestMode = true)
) : AuthRepository {
    val state = MutableStateFlow(initialSession)
    override val sessionFlow: Flow<SessionState> = state

    override suspend fun login(username: String, password: String): Result<UserProfile> =
        Result.failure(UnsupportedOperationException())

    override suspend fun register(
        username: String,
        email: String,
        password: String,
        fullName: String?,
        bio: String?,
        interests: List<String>
    ): Result<UserProfile> = Result.failure(UnsupportedOperationException())

    override suspend fun enterGuestMode() {
        state.value = SessionState(isGuestMode = true)
    }

    override suspend fun logout() {
        state.value = SessionState()
    }

    override suspend fun toggleTheme() {
        val next = if (state.value.themeMode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        state.value = state.value.copy(themeMode = next)
    }
}

class FakeNetworkStatusProvider(
    initial: NetworkStatus = NetworkStatus(isConnected = true, isMetered = false, connectionType = ConnectionType.WIFI)
) : NetworkStatusProvider {
    override val networkStatus = MutableStateFlow(initial)
}

class FakeBatteryStatusProvider(
    initial: BatteryState = BatteryState(levelPercent = 85, isPowerSaveMode = false)
) : BatteryStatusProvider {
    override val batteryState = MutableStateFlow(initial)
}

class FakeLocationProvider(
    var currentPoint: LocationPoint? = LocationPoint(40.3219, -7.6131, 60.0)
) : LocationProvider {
    override suspend fun getCurrentLocation(): LocationPoint? = currentPoint
}

class FakeRecordingController : RecordingController {
    private val _metrics = MutableStateFlow(RecordingMetrics())
    override val metrics: StateFlow<RecordingMetrics> = _metrics

    fun emitMetrics(value: RecordingMetrics) {
        _metrics.value = value
    }

    override fun startFresh() {
        _metrics.value = RecordingMetrics(status = RecordingStatus.RECORDING)
    }

    override fun pause() {
        _metrics.value = _metrics.value.copy(status = RecordingStatus.PAUSED)
    }

    override fun resume() {
        _metrics.value = _metrics.value.copy(status = RecordingStatus.RECORDING)
    }

    override fun finish() {
        _metrics.value = _metrics.value.copy(status = RecordingStatus.FINISHED)
    }

    override fun reset() {
        _metrics.value = RecordingMetrics(status = RecordingStatus.IDLE)
    }
}
