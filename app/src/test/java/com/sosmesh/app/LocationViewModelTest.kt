package com.sosmesh.app

import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.location.LocationProvider
import com.sosmesh.app.ui.LocationStatus
import com.sosmesh.app.ui.LocationViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

// A pretend GPS that the test controls: it can be "off", and it answers only when we tell it to.
private class FakeLocationProvider(var enabled: Boolean = true) : LocationProvider {
    var answer = CompletableDeferred<LocationFix?>()
    override fun isLocationEnabled() = enabled
    override suspend fun currentFix() = answer.await()
}

@OptIn(ExperimentalCoroutinesApi::class)
class LocationViewModelTest {

    private val gps = FakeLocationProvider()
    private lateinit var vm: LocationViewModel
    private val fix = LocationFix(22.5, 88.3, 12f)

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        vm = LocationViewModel(gps)
    }

    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun startsUnknown() = assertEquals(LocationStatus.Unknown, vm.status.value)

    @Test fun withoutPermissionItAsksForIt() {
        vm.refresh(hasPermission = false)
        assertEquals(LocationStatus.PermissionNeeded, vm.status.value)
    }

    @Test fun reportsWhenPhoneLocationIsOff() {
        gps.enabled = false
        vm.refresh(hasPermission = true)
        assertEquals(LocationStatus.LocationOff, vm.status.value)
    }

    @Test fun showsSearchingUntilTheFixArrives() {
        vm.refresh(hasPermission = true)
        assertEquals(LocationStatus.Searching, vm.status.value)
        gps.answer.complete(fix)
        assertEquals(LocationStatus.Ready(fix), vm.status.value)
    }

    @Test fun noFixMeansUnavailable() {
        gps.answer.complete(null)
        vm.refresh(hasPermission = true)
        assertEquals(LocationStatus.Unavailable, vm.status.value)
    }

    @Test fun anOlderSearchCannotOverwriteNewerState() {
        vm.refresh(hasPermission = true)   // search starts
        vm.refresh(hasPermission = false)  // permission revoked meanwhile
        gps.answer.complete(fix)           // late answer from the old search
        assertEquals(LocationStatus.PermissionNeeded, vm.status.value)
    }
}
