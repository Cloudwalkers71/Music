package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.RepeatModeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dspDataStore: DataStore<Preferences> by preferencesDataStore(name = "aura_pulse_prefs")

data class PersistedDspSettings(
    val isEnabled: Boolean = true,
    val activePresetName: String = "Atmos Vibe",
    val bandLevelsDb: List<Float> = listOf(3.5f, 1.5f, -0.5f, 2.5f, 4.0f),
    val bassStrength: Float = 0.48f,
    val trebleStrength: Float = 0.40f,
    val virtualizerStrength: Float = 0.65f,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val shuffleEnabled: Boolean = false
)

class DspPreferencesRepository(private val context: Context) {

    private object Keys {
        val DSP_ENABLED = booleanPreferencesKey("dsp_enabled")
        val PRESET_NAME = stringPreferencesKey("preset_name")
        val BAND_LEVELS = stringPreferencesKey("band_levels_csv")
        val BASS_STRENGTH = floatPreferencesKey("bass_strength")
        val TREBLE_STRENGTH = floatPreferencesKey("treble_strength")
        val VIRTUALIZER_STRENGTH = floatPreferencesKey("virtualizer_strength")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
    }

    val settingsFlow: Flow<PersistedDspSettings> = context.dspDataStore.data.map { prefs ->
        val bands = prefs[Keys.BAND_LEVELS]
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: listOf(3.5f, 1.5f, -0.5f, 2.5f, 4.0f)

        val repeat = prefs[Keys.REPEAT_MODE]?.let { raw ->
            runCatching { RepeatModeState.valueOf(raw) }.getOrNull()
        } ?: RepeatModeState.OFF

        PersistedDspSettings(
            isEnabled = prefs[Keys.DSP_ENABLED] ?: true,
            activePresetName = prefs[Keys.PRESET_NAME] ?: "Atmos Vibe",
            bandLevelsDb = bands,
            bassStrength = prefs[Keys.BASS_STRENGTH] ?: 0.48f,
            trebleStrength = prefs[Keys.TREBLE_STRENGTH] ?: 0.40f,
            virtualizerStrength = prefs[Keys.VIRTUALIZER_STRENGTH] ?: 0.65f,
            repeatMode = repeat,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false
        )
    }

    suspend fun saveDspSettings(
        isEnabled: Boolean,
        activePresetName: String,
        bandLevelsDb: List<Float>,
        bassStrength: Float,
        trebleStrength: Float,
        virtualizerStrength: Float
    ) {
        context.dspDataStore.edit { prefs ->
            prefs[Keys.DSP_ENABLED] = isEnabled
            prefs[Keys.PRESET_NAME] = activePresetName
            prefs[Keys.BAND_LEVELS] = bandLevelsDb.joinToString(",")
            prefs[Keys.BASS_STRENGTH] = bassStrength
            prefs[Keys.TREBLE_STRENGTH] = trebleStrength
            prefs[Keys.VIRTUALIZER_STRENGTH] = virtualizerStrength
        }
    }

    suspend fun saveRepeatAndShuffle(repeatMode: RepeatModeState, shuffleEnabled: Boolean) {
        context.dspDataStore.edit { prefs ->
            prefs[Keys.REPEAT_MODE] = repeatMode.name
            prefs[Keys.SHUFFLE_ENABLED] = shuffleEnabled
        }
    }
}
