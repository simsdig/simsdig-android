package com.android.coreapp.ui.screen.profile

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.android.data.source.local.datastore.AuthPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = false,
    val userName : String? = null,
    val userEmail : String? = null,
    val userProfile : String? = null,
    val error: String? = null
)

class ProfileViewModel(
    private val authPreferences: AuthPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadCurrentUser()

    }

    private fun loadCurrentUser() {
        viewModelScope.launch {
            try {
                val userName = authPreferences.getUserName()
                val userEmail = authPreferences.getUserEmail()
                val userProfile = authPreferences.getUserProfile()

                _uiState.value = _uiState.value.copy(
                    userName = userName,
                    userEmail = userEmail,
                    userProfile = userProfile
                )
            } catch (e: Exception){
                _uiState.value = _uiState.value.copy(
                    error = e.message
                )
            }
        }
    }

    fun retry() {
        loadCurrentUser()
    }
}

