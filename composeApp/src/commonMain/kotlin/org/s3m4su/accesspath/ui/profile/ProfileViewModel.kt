package org.s3m4su.accesspath.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.s3m4su.accesspath.data.api.ProfileApi
import org.s3m4su.accesspath.data.api.ProfileRequestDto
import org.s3m4su.accesspath.data.legal.LEGAL_VERSION

/**
 * Estado del perfil funcional (opt-in). Las necesidades seleccionadas se editan
 * en local y solo se envian al guardar con consentimiento explicito.
 */
data class ProfileUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val selectedNeeds: Set<String> = emptySet(),
    val hasConsent: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null,
    /** Casilla de consentimiento explicito (art. 9 RGPD). Nunca premarcada. */
    val consentChecked: Boolean = false
) {
    /** Se puede guardar si hay necesidades y consentimiento vigente o dado ahora. */
    val canSave: Boolean get() = !saving && selectedNeeds.isNotEmpty() && (hasConsent || consentChecked)
}

class ProfileViewModel : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        loadJob = viewModelScope.launch {
            ProfileApi.get()
                .onSuccess { profile ->
                    _state.update {
                        it.copy(
                            loading = false,
                            selectedNeeds = profile.needs.toSet(),
                            hasConsent = profile.hasConsent,
                            error = null
                        )
                    }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            loading = false,
                            error = "No se pudo cargar el perfil."
                        )
                    }
                }
        }
    }

    fun onConsentChange(value: Boolean) {
        _state.update { it.copy(consentChecked = value, saved = false, error = null) }
    }

    fun toggleNeed(key: String) {
        _state.update { current ->
            val next = current.selectedNeeds.toMutableSet().apply {
                if (key in this) remove(key) else add(key)
            }
            current.copy(selectedNeeds = next, saved = false, error = null)
        }
    }

    /** Guarda necesidades + consentimiento explicito (opt-in). */
    fun save() {
        val current = _state.value
        if (current.saving || !current.canSave) return
        val needs = current.selectedNeeds.toList()
        _state.update { it.copy(saving = true, error = null, saved = false) }
        viewModelScope.launch {
            ProfileApi.set(ProfileRequestDto(needs = needs, consent = true, consentVersion = LEGAL_VERSION))
                .onSuccess { profile ->
                    _state.update {
                        it.copy(
                            saving = false,
                            saved = true,
                            hasConsent = profile.hasConsent,
                            selectedNeeds = profile.needs.toSet(),
                            error = null
                        )
                    }
                }
                .onFailure {
                    _state.update {
                        it.copy(saving = false, error = "No se pudo guardar.")
                    }
                }
        }
    }

    /** Borra el perfil entero y retira el consentimiento. */
    fun delete() {
        if (_state.value.saving) return
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            ProfileApi.delete()
                .onSuccess {
                    _state.update {
                        it.copy(
                            loading = false,
                            saving = false,
                            selectedNeeds = emptySet(),
                            hasConsent = false,
                            consentChecked = false,
                            saved = false,
                            error = null
                        )
                    }
                }
                .onFailure {
                    _state.update {
                        it.copy(saving = false, error = "No se pudo borrar.")
                    }
                }
        }
    }
}
