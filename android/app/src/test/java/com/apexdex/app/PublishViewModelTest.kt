package com.apexdex.app

import com.apexdex.app.core.datastore.SessionState
import com.apexdex.app.core.device.ConnectionType
import com.apexdex.app.core.device.NetworkStatus
import com.apexdex.app.core.hardware.RoadSmoothnessLevel
import com.apexdex.app.core.hardware.VehicleLabelExtractor
import com.apexdex.app.data.model.ContentCategory
import com.apexdex.app.data.model.VehicleRarity
import com.apexdex.app.fakes.FakeAuthRepository
import com.apexdex.app.fakes.FakeBatteryStatusProvider
import com.apexdex.app.fakes.FakeContentRepository
import com.apexdex.app.fakes.FakeLocationProvider
import com.apexdex.app.fakes.FakeNetworkStatusProvider
import com.apexdex.app.fakes.FakeRecordingController
import com.apexdex.app.fakes.MainDispatcherRule
import com.apexdex.app.feature.publish.PublishViewModel
import com.apexdex.app.service.RecordingMetrics
import com.apexdex.app.service.RecordingStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PublishViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `live road trip fills telemetry and publishes online when connected`() = runTest {
        val contentRepo = FakeContentRepository()
        val authRepo = FakeAuthRepository(
            SessionState(token = "jwt", userId = 1, username = "diogo_gt")
        )
        val recordingController = FakeRecordingController()
        val networkProvider = FakeNetworkStatusProvider()

        val vm = PublishViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            recordingCoordinator = recordingController,
            locationTracker = FakeLocationProvider(),
            networkStatusProvider = networkProvider,
            batteryStatusProvider = FakeBatteryStatusProvider()
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        vm.onRecordingStarted()
        recordingController.emitMetrics(
            RecordingMetrics(
                status = RecordingStatus.RECORDING,
                elapsedSeconds = 120,
                distanceKm = 15.42,
                avgSpeedKmh = 62.5,
                maxGForce = 0.89,
                smoothnessScore = 91.0,
                smoothnessLevel = RoadSmoothnessLevel.SUAVE,
                lastLatitude = 40.3219,
                lastLongitude = -7.6131
            )
        )
        vm.finishRecordingAndFillDetails()

        assertEquals("15.42", vm.uiState.value.distanceKmText)
        assertEquals("62.5", vm.uiState.value.avgSpeedText)
        assertEquals("0.89", vm.uiState.value.maxGForceText)

        vm.onTitleChanged("Serra da Lousã")
        vm.onDescriptionChanged("Curvas rápidas pela serra")
        vm.submitPublish()

        assertEquals(1, contentRepo.allContentsFlow.value.size)
        assertNotNull(vm.uiState.value.publishedContentId)
        assertEquals(0, contentRepo.pendingUploadsFlow.value.size)

        collectJob.cancel()
    }

    @Test
    fun `offline publish saves draft into pending upload queue`() = runTest {
        val contentRepo = FakeContentRepository().apply { isNetworkConnected = false }
        val authRepo = FakeAuthRepository(
            SessionState(token = "jwt", userId = 1, username = "diogo_gt")
        )
        val networkProvider = FakeNetworkStatusProvider(
            NetworkStatus(isConnected = false, isMetered = false, connectionType = ConnectionType.NONE)
        )

        val vm = PublishViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            recordingCoordinator = FakeRecordingController(),
            locationTracker = FakeLocationProvider(),
            networkStatusProvider = networkProvider,
            batteryStatusProvider = FakeBatteryStatusProvider()
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        vm.onTitleChanged("Porsche 911 Turbo S offline")
        vm.onDescriptionChanged("Guardado sem cobertura móvel")
        vm.submitPublish()

        assertEquals(1, contentRepo.pendingUploadsFlow.value.size)
        assertEquals(1, vm.uiState.value.pendingUploadsCount)
        assertTrue(vm.uiState.value.statusBannerMessage?.contains("Guardado offline") == true)

        collectJob.cancel()
    }

    @Test
    fun `clearLocation removes gps and saveDraft persists locally`() = runTest {
        val contentRepo = FakeContentRepository()
        val authRepo = FakeAuthRepository(
            SessionState(token = "jwt", userId = 1, username = "diogo_gt")
        )
        val vm = PublishViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            recordingCoordinator = FakeRecordingController(),
            locationTracker = FakeLocationProvider(),
            networkStatusProvider = FakeNetworkStatusProvider(),
            batteryStatusProvider = FakeBatteryStatusProvider()
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        vm.stampCurrentLocation()
        assertNotNull(vm.uiState.value.latitude)
        vm.clearLocation()
        assertEquals(null, vm.uiState.value.latitude)
        assertEquals(null, vm.uiState.value.longitude)

        vm.onTitleChanged("Rascunho N222")
        vm.onDescriptionChanged("Guardar para terminar em casa")
        vm.onVehicleMakeChanged("Porsche")
        vm.saveDraft()

        assertEquals(1, contentRepo.draftsFlow.value.size)
        assertEquals("Rascunho N222", contentRepo.draftsFlow.value.first().title)
        // Formulário completamente limpo após guardar rascunho
        assertEquals("", vm.uiState.value.title)
        assertEquals("", vm.uiState.value.description)
        assertEquals("", vm.uiState.value.vehicleMake)
        assertTrue(vm.uiState.value.localImagePaths.isEmpty())

        collectJob.cancel()
    }

    @Test
    fun `ai vehicle scanner suggests vehicle and applies fields`() = runTest {
        val contentRepo = FakeContentRepository()
        val authRepo = FakeAuthRepository(
            SessionState(token = "jwt", userId = 1, username = "diogo_gt")
        )
        val fakeExtractor = object : VehicleLabelExtractor {
            override suspend fun extractLabels(localImagePath: String): List<String> =
                listOf("Sports car", "Porsche", "Spoiler")
        }
        val vm = PublishViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            recordingCoordinator = FakeRecordingController(),
            locationTracker = FakeLocationProvider(),
            networkStatusProvider = FakeNetworkStatusProvider(),
            batteryStatusProvider = FakeBatteryStatusProvider(),
            vehicleLabelExtractor = fakeExtractor
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        vm.setCategory(ContentCategory.CAR_SPOTTING)
        vm.onImageCompressed("/tmp/gt3rs.jpg")
        vm.identifyVehicleWithAi()

        val suggestion = vm.uiState.value.aiSuggestion
        assertNotNull(suggestion)
        assertTrue(suggestion?.isExactMatch == true)
        assertEquals("Porsche", suggestion?.vehicleMake)
        assertEquals(VehicleRarity.LEGENDARY, suggestion?.rarity)

        vm.applyAiSuggestion()
        assertEquals("Porsche", vm.uiState.value.vehicleMake)
        assertEquals("911 GT3 RS", vm.uiState.value.vehicleModel)
        assertEquals(VehicleRarity.LEGENDARY, vm.uiState.value.rarity)

        collectJob.cancel()
    }

    @Test
    fun `ai vehicle scanner never invents random model when only generic labels exist`() = runTest {
        val contentRepo = FakeContentRepository()
        val authRepo = FakeAuthRepository(
            SessionState(token = "jwt", userId = 1, username = "diogo_gt")
        )
        val genericExtractor = object : VehicleLabelExtractor {
            override suspend fun extractLabels(localImagePath: String): List<String> =
                listOf("Car", "Wheel", "Sports car")
        }
        val vm = PublishViewModel(
            contentRepository = contentRepo,
            authRepository = authRepo,
            recordingCoordinator = FakeRecordingController(),
            locationTracker = FakeLocationProvider(),
            networkStatusProvider = FakeNetworkStatusProvider(),
            batteryStatusProvider = FakeBatteryStatusProvider(),
            vehicleLabelExtractor = genericExtractor
        )
        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect() }

        vm.setCategory(ContentCategory.CAR_SPOTTING)
        vm.onImageCompressed("/tmp/unknown_car.jpg")
        vm.identifyVehicleWithAi()

        val suggestion = vm.uiState.value.aiSuggestion
        assertNotNull(suggestion)
        assertEquals(false, suggestion?.isExactMatch)
        assertEquals(null, suggestion?.vehicleMake)
        assertEquals(null, suggestion?.vehicleModel)
        assertEquals("Automóvel Desportivo", suggestion?.detectedTypeLabel)
        assertEquals(VehicleRarity.RARE, suggestion?.rarity)

        collectJob.cancel()
    }
}
