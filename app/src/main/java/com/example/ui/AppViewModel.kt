package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppItem
import com.example.data.ApprovalRequest
import com.example.data.LockedApp
import com.example.data.LockerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class AppViewModel(
    application: Application,
    private val repository: LockerRepository
) : AndroidViewModel(application) {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _installedApps = MutableStateFlow<List<AppItem>>(emptyList())
    val installedApps = _installedApps.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading = _loading.asStateFlow()

    val lockedApps: StateFlow<List<LockedApp>> = repository.lockedAppsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val approvalRequests: StateFlow<List<ApprovalRequest>> = repository.approvalRequestsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredApps: StateFlow<List<AppItem>> = combine(
        _installedApps,
        lockedApps,
        _searchQuery
    ) { installed, locked, query ->
        val lockedPackages = locked.map { it.packageName }.toSet()
        val mapped = installed.map { app ->
            app.copy(isLocked = lockedPackages.contains(app.packageName))
        }
        if (query.isBlank()) {
            mapped
        } else {
            mapped.filter {
                it.appName.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedSimulationApp = MutableStateFlow<AppItem?>(null)
    val selectedSimulationApp = _selectedSimulationApp.asStateFlow()

    init {
        loadInstalledApps()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _loading.value = true
            try {
                _installedApps.value = repository.getInstalledApps(getApplication())
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _loading.value = false
            }
        }
    }

    fun toggleAppLock(app: AppItem) {
        viewModelScope.launch(Dispatchers.IO) {
            if (app.isLocked) {
                repository.unlockApp(app.packageName)
            } else {
                repository.lockApp(app.packageName, app.appName)
            }
        }
    }

    fun startSimulation(app: AppItem) {
        _selectedSimulationApp.value = app
    }

    fun stopSimulation() {
        _selectedSimulationApp.value = null
    }

    fun sendApprovalRequest(
        packageName: String,
        appName: String,
        reason: String,
        b1: String,
        b2: String,
        b3: String,
        requestedDurationMinutes: Int,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val id = repository.createApprovalRequest(
                packageName, appName, reason, b1, b2, b3, requestedDurationMinutes
            )
            onSuccess(id)
        }
    }

    fun requestExtension(id: Long, minutes: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.requestExtension(id, minutes)
        }
    }

    suspend fun getActiveApprovedRequest(packageName: String): ApprovalRequest? {
        return repository.getActiveApprovedRequest(packageName)
    }

    suspend fun getPendingRequest(packageName: String): ApprovalRequest? {
        return repository.getPendingRequest(packageName)
    }

    fun updateRequestStatus(id: Long, status: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateRequestStatus(id, status)
        }
    }

    fun deleteRequest(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteRequest(id)
        }
    }

    companion object {
        fun provideFactory(application: Application, repository: LockerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return AppViewModel(application, repository) as T
                }
            }
    }
}
