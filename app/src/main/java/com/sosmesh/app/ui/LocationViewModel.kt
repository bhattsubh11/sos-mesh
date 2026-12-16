package com.sosmesh.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sosmesh.app.location.FusedLocationProvider
import com.sosmesh.app.location.LocationFix
import com.sosmesh.app.location.LocationProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// A "sealed" type lists EVERY possible situation. The compiler then forces the screen to handle each one,
// so we cannot forget, say, the "location is switched off" case.
sealed interface LocationStatus {
    data object Unknown : LocationStatus          // not checked yet
    data object PermissionNeeded : LocationStatus
    data object LocationOff : LocationStatus      // phone's location switch is off
    data object Searching : LocationStatus
    data class Ready(val fix: LocationFix) : LocationStatus
    data object Unavailable : LocationStatus      // allowed and on, but no trustworthy position
}

class LocationViewModel(private val provider: LocationProvider) : ViewModel() {

    private val _status = MutableStateFlow<LocationStatus>(LocationStatus.Unknown)
    val status: StateFlow<LocationStatus> = _status.asStateFlow()

    private var search: Job? = null

    // The View tells us whether permission is granted, because checking it needs an Android Context.
    fun refresh(hasPermission: Boolean) {
        search?.cancel() // only the newest search may write the result
        when {
            !hasPermission -> _status.value = LocationStatus.PermissionNeeded
            !provider.isLocationEnabled() -> _status.value = LocationStatus.LocationOff
            else -> {
                _status.value = LocationStatus.Searching
                search = viewModelScope.launch {
                    val fix = provider.currentFix()
                    _status.value = if (fix != null) LocationStatus.Ready(fix) else LocationStatus.Unavailable
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { LocationViewModel(FusedLocationProvider(this[APPLICATION_KEY]!!)) }
        }
    }
}
