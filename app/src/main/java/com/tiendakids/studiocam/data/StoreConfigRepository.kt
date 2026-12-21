package com.tiendakids.studiocam.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tiendakids.studiocam.domain.model.AspectRatioFormat
import com.tiendakids.studiocam.domain.model.PresetId
import com.tiendakids.studiocam.domain.model.StoreConfig
import com.tiendakids.studiocam.domain.model.StoreConfigValidator
import com.tiendakids.studiocam.domain.model.ValidationResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.storeConfigDataStore by preferencesDataStore(name = "store_config")

class StoreConfigRepository(private val context: Context) {
    private object Keys {
        val STORE_NAME = stringPreferencesKey("store_name")
        val STORE_SUBTITLE = stringPreferencesKey("store_subtitle")
        val LOGO_URI = stringPreferencesKey("logo_uri")
        val DEFAULT_PRESET = stringPreferencesKey("default_preset")
        val DEFAULT_FORMAT = stringPreferencesKey("default_format")
        val DEFAULT_BADGE = stringPreferencesKey("default_badge")
    }

    val configFlow: Flow<StoreConfig> = context.storeConfigDataStore.data.map { prefs ->
        val presetName = prefs[Keys.DEFAULT_PRESET]
        val formatName = prefs[Keys.DEFAULT_FORMAT]
        StoreConfig(
            storeName = prefs[Keys.STORE_NAME] ?: "MI TIENDA",
            storeSubtitle = prefs[Keys.STORE_SUBTITLE] ?: "KIDS",
            logoUri = prefs[Keys.LOGO_URI]?.takeIf { it.isNotBlank() },
            defaultPreset = PresetId.entries.firstOrNull { it.name == presetName }
                ?: PresetId.BOUTIQUE_PASTEL,
            defaultFormat = AspectRatioFormat.entries.firstOrNull { it.name == formatName }
                ?: AspectRatioFormat.SQUARE_1_1,
            defaultBadge = prefs[Keys.DEFAULT_BADGE] ?: "NUEVA TEMPORADA",
        )
    }

    suspend fun save(config: StoreConfig): ValidationResult {
        val validation = StoreConfigValidator.validate(config)
        if (validation is ValidationResult.Invalid) {
            return validation
        }

        context.storeConfigDataStore.edit { prefs ->
            prefs[Keys.STORE_NAME] = config.storeName.trim()
            prefs[Keys.STORE_SUBTITLE] = config.storeSubtitle.trim()
            prefs[Keys.DEFAULT_PRESET] = config.defaultPreset.name
            prefs[Keys.DEFAULT_FORMAT] = config.defaultFormat.name
            prefs[Keys.DEFAULT_BADGE] = config.defaultBadge.trim()
            val logo = config.logoUri
            if (logo.isNullOrBlank()) {
                prefs.remove(Keys.LOGO_URI)
            } else {
                prefs[Keys.LOGO_URI] = logo
            }
        }
        return ValidationResult.Valid
    }
}
