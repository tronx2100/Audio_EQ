package com.audioeq.data

import android.content.Context
import android.content.SharedPreferences
import com.audioeq.BuildConfig
import com.audioeq.audio.AudioProfile
import com.audioeq.audio.AutoEq
import com.audioeq.audio.EnhancerConfig
import com.audioeq.model.EngineMode
import com.audioeq.model.EqConstants
import com.audioeq.model.EqPreset
import com.audioeq.model.HeadphoneProfile
import com.audioeq.model.OutputRoute
import com.audioeq.model.PersonalHearingCurve
import com.audioeq.model.RouteMemoryProfile
import com.audioeq.ui.theme.MonetEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class EqRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("audio_eq_preferences_v5", Context.MODE_PRIVATE)
    private val dbHelper = EqualizerDatabaseHelper(context.applicationContext)

    private val _engineMode = MutableStateFlow(loadEngineMode())
    val engineMode: StateFlow<EngineMode> = _engineMode.asStateFlow()

    private val _masterEnabled = MutableStateFlow(prefs.getBoolean(KEY_MASTER_ENABLED, true))
    val masterEnabled: StateFlow<Boolean> = _masterEnabled.asStateFlow()

    private val _activeRoute = MutableStateFlow(loadActiveRoute())
    val activeRoute: StateFlow<OutputRoute> = _activeRoute.asStateFlow()

    private val _activeDeviceKey = MutableStateFlow(prefs.getString(KEY_ACTIVE_DEVICE_KEY, "speaker:builtin") ?: "speaker:builtin")
    val activeDeviceKey: StateFlow<String> = _activeDeviceKey.asStateFlow()

    // ---- standard preset per output device ----
    // A device can have one preset it always starts with when it connects (set explicitly by the
    // user). Without one it keeps its last sound, as before.
    private fun defaultPresetPrefKey(deviceKey: String) = "$DEVICE_DEFAULT_PRESET_PREFIX$deviceKey"
    private val _deviceDefaultPresetId = MutableStateFlow(prefs.getString(defaultPresetPrefKey(_activeDeviceKey.value), null))
    /** standard preset of the CURRENT device, or null */
    val deviceDefaultPresetId: StateFlow<String?> = _deviceDefaultPresetId.asStateFlow()

    fun deviceDefaultPresetIdFor(deviceKey: String): String? =
        prefs.getString(defaultPresetPrefKey(deviceKey), null)

    /** Sets (or with null removes) the standard preset of the current device. */
    fun setDeviceDefaultPreset(presetId: String?) {
        val key = defaultPresetPrefKey(_activeDeviceKey.value)
        prefs.edit().apply { if (presetId == null) remove(key) else putString(key, presetId) }.apply()
        _deviceDefaultPresetId.value = presetId
    }

    private val _presets = MutableStateFlow(dbHelper.loadAllPresets())
    val presets: StateFlow<List<EqPreset>> = _presets.asStateFlow()

    private val _currentRouteProfile = MutableStateFlow(
        dbHelper.loadRouteProfile(_activeRoute.value, _activeDeviceKey.value)
    )
    val currentRouteProfile: StateFlow<RouteMemoryProfile> = _currentRouteProfile.asStateFlow()

    private val _hearingCurve = MutableStateFlow(dbHelper.loadHearingCurve())
    val hearingCurve: StateFlow<PersonalHearingCurve> = _hearingCurve.asStateFlow()

    private val _enhancerConfig = MutableStateFlow(dbHelper.loadEnhancerConfig(_activeDeviceKey.value))
    val enhancerConfig: StateFlow<EnhancerConfig> = _enhancerConfig.asStateFlow()

    private val _deviceIntensity = MutableStateFlow(loadDeviceIntensity(_activeDeviceKey.value))
    val deviceIntensity: StateFlow<Float> = _deviceIntensity.asStateFlow()

    private val _customHeadphoneProfiles = MutableStateFlow<List<HeadphoneProfile>>(loadCustomHeadphoneProfiles())
    val customHeadphoneProfiles: StateFlow<List<HeadphoneProfile>> = _customHeadphoneProfiles.asStateFlow()

    private val _rootWarningAccepted = MutableStateFlow(
        prefs.getBoolean(KEY_ROOT_WARNING_ACCEPTED, false)
    )
    val rootWarningAccepted: StateFlow<Boolean> = _rootWarningAccepted.asStateFlow()

    /** Blacklist: ticked apps never get effects. */
    private val _excludedPackages = MutableStateFlow<Set<String>>(
        prefs.getStringSet(KEY_BLACKLISTED_PACKAGES, emptySet())?.toSet() ?: emptySet()
    )
    val excludedPackages: StateFlow<Set<String>> = _excludedPackages.asStateFlow()

    private val _compatibility10Band = MutableStateFlow(
        prefs.getBoolean(KEY_COMPAT_10_BAND, false)
    )
    val compatibility10Band: StateFlow<Boolean> = _compatibility10Band.asStateFlow()

    private val _transientMode = MutableStateFlow(
        prefs.getBoolean(KEY_TRANSIENT_MODE, false)
    )
    val transientMode: StateFlow<Boolean> = _transientMode.asStateFlow()

    private val _usbBitPerfectEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_USB_BIT_PERFECT, false)
    )
    val usbBitPerfectEnabled: StateFlow<Boolean> = _usbBitPerfectEnabled.asStateFlow()

    private val _legacyGlobalMixMode = MutableStateFlow(
        com.audioeq.model.LegacyGlobalMixMode.fromId(
            prefs.getString(KEY_LEGACY_GLOBAL_MIX_MODE, null)
        )
    )
    val legacyGlobalMixMode: StateFlow<com.audioeq.model.LegacyGlobalMixMode> =
        _legacyGlobalMixMode.asStateFlow()

    private val _themeMode = MutableStateFlow(
        prefs.getString(KEY_THEME_MODE, "light") ?: "light"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _seedHex = MutableStateFlow(
        prefs.getString(KEY_SEED_HEX, MonetEngine.DEFAULT_SEED_HEX) ?: MonetEngine.DEFAULT_SEED_HEX
    )
    val seedHex: StateFlow<String> = _seedHex.asStateFlow()

    private val _wallpaperExtractActive = MutableStateFlow(
        prefs.getBoolean(KEY_WALLPAPER_EXTRACT, false)
    )
    val wallpaperExtractActive: StateFlow<Boolean> = _wallpaperExtractActive.asStateFlow()

    private val _musicOnlyTracking = MutableStateFlow(
        prefs.getBoolean(KEY_MUSIC_ONLY_TRACKING, true)
    )
    val musicOnlyTracking: StateFlow<Boolean> = _musicOnlyTracking.asStateFlow()

    private val _githubRepo = MutableStateFlow(loadInitialGithubRepo())
    val githubRepo: StateFlow<String> = _githubRepo.asStateFlow()

    private val _useKnobs = MutableStateFlow(
        prefs.getBoolean(KEY_USE_KNOBS, false)
    )
    val useKnobs: StateFlow<Boolean> = _useKnobs.asStateFlow()

    private val _stftFrameDurationMs = MutableStateFlow(
        prefs.getFloat(KEY_STFT_FRAME_DURATION_MS, 40.0f)
    )
    val stftFrameDurationMs: StateFlow<Float> = _stftFrameDurationMs.asStateFlow()

    private val prefChangeListener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
        when (key) {
            KEY_MASTER_ENABLED -> _masterEnabled.value = sp.getBoolean(KEY_MASTER_ENABLED, true)
            KEY_MUSIC_ONLY_TRACKING -> {
                _musicOnlyTracking.value = sp.getBoolean(KEY_MUSIC_ONLY_TRACKING, true)
                com.audioeq.audio.MusicAppTracker.setIncludeNonMusicApps(!_musicOnlyTracking.value)
            }
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(prefChangeListener)
        // the app list is a blacklist now: drop the old whitelist and its hidden exclusions, otherwise
        // the former favourite apps would suddenly be excluded
        prefs.edit()
            .remove(KEY_EXCLUDED_MUSIC_PACKAGES)
            .remove(KEY_SELECTED_MUSIC_PACKAGES)
            .remove(KEY_SELECTED_APPS_V2_CLEAN)
            .apply()
        com.audioeq.audio.MusicAppTracker.setSelectedMusicPackages(emptySet())
        com.audioeq.audio.MusicAppTracker.setExcludedMusicPackages(_excludedPackages.value)
        // "Music apps only" is no longer a switch: always on, the blacklist does the rest
        if (!_musicOnlyTracking.value) setMusicOnlyTracking(true)
        com.audioeq.audio.MusicAppTracker.setIncludeNonMusicApps(false)
    }

    companion object {
        const val DEVICE_DEFAULT_PRESET_PREFIX = "device_default_preset_"
        private const val KEY_ENGINE_MODE = "engine_mode"
        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_ACTIVE_ROUTE = "active_route"
        private const val KEY_ACTIVE_DEVICE_KEY = "active_device_key"
        private const val KEY_ROOT_WARNING_ACCEPTED = "root_warning_accepted"
        private const val KEY_SELECTED_MUSIC_PACKAGES = "selected_music_packages"
        private const val KEY_SELECTED_APPS_V2_CLEAN = "selected_music_packages_v2_clean"
        private const val KEY_EXCLUDED_MUSIC_PACKAGES = "excluded_music_packages"
        private const val KEY_BLACKLISTED_PACKAGES = "blacklisted_packages"
        private const val KEY_COMPAT_10_BAND = "compat_10_band"
        private const val KEY_TRANSIENT_MODE = "transient_mode"
        private const val KEY_USB_BIT_PERFECT = "usb_bit_perfect"
        private const val KEY_LEGACY_GLOBAL_MIX_MODE = "legacy_global_mix_mode"
        private const val KEY_THEME_MODE = "theme_mode_v3"
        private const val KEY_SEED_HEX = "seed_hex_v3"
        private const val KEY_WALLPAPER_EXTRACT = "wallpaper_extract"
        private const val KEY_MUSIC_ONLY_TRACKING = "music_only_tracking"
        private const val KEY_GITHUB_REPO = "github_repo"
        private const val KEY_USE_KNOBS = "use_knobs_mode"
        private const val KEY_STFT_FRAME_DURATION_MS = "stft_frame_duration_ms"
    }

    private fun loadInitialGithubRepo(): String {
        val saved = prefs.getString(KEY_GITHUB_REPO, null)?.trim().orEmpty()
        if (saved.isNotEmpty()) return saved
        return BuildConfig.GITHUB_REPO.trim()
    }

    fun setGithubRepo(repoSlug: String) {
        val cleaned = GitHubUpdateChecker.normalizeRepoSlug(repoSlug) ?: repoSlug.trim()
        prefs.edit().putString(KEY_GITHUB_REPO, cleaned).apply()
        _githubRepo.value = cleaned
    }

    private fun loadEngineMode(): EngineMode {
        val raw = prefs.getString(KEY_ENGINE_MODE, EngineMode.LEGACY.id)
        return EngineMode.fromId(raw)
    }

    private fun loadActiveRoute(): OutputRoute {
        val raw = prefs.getString(KEY_ACTIVE_ROUTE, OutputRoute.SPEAKER.id)
        return OutputRoute.fromId(raw)
    }

    fun setEngineMode(mode: EngineMode) {
        prefs.edit().putString(KEY_ENGINE_MODE, mode.id).apply()
        dbHelper.setSetting(KEY_ENGINE_MODE, mode.id)
        _engineMode.value = mode
    }

    fun setMasterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
        dbHelper.setSetting(KEY_MASTER_ENABLED, enabled.toString())
        _masterEnabled.value = enabled
    }

    fun setMusicOnlyTracking(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MUSIC_ONLY_TRACKING, enabled).apply()
        dbHelper.setSetting(KEY_MUSIC_ONLY_TRACKING, enabled.toString())
        _musicOnlyTracking.value = enabled
        com.audioeq.audio.MusicAppTracker.setIncludeNonMusicApps(!enabled)
    }

    fun setRootWarningAccepted(accepted: Boolean) {
        prefs.edit().putBoolean(KEY_ROOT_WARNING_ACCEPTED, accepted).apply()
        _rootWarningAccepted.value = accepted
    }

    fun setExcludedPackages(pkgs: Set<String>) {
        _excludedPackages.value = pkgs
        prefs.edit().putStringSet(KEY_BLACKLISTED_PACKAGES, pkgs).apply()
        com.audioeq.audio.MusicAppTracker.setExcludedMusicPackages(pkgs)
    }

    fun clearExcludedPackages() = setExcludedPackages(emptySet())

    /** Blacklist toggle: ticked = this app never gets effects. */
    fun toggleExcludedPackage(pkg: String) {
        val current = _excludedPackages.value.toMutableSet()
        if (!current.remove(pkg)) current.add(pkg)
        setExcludedPackages(current)
    }

    fun setCompatibility10Band(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_COMPAT_10_BAND, enabled).apply()
        _compatibility10Band.value = enabled
    }

    fun setTransientMode(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TRANSIENT_MODE, enabled).apply()
        _transientMode.value = enabled
    }

    fun setUsbBitPerfectEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USB_BIT_PERFECT, enabled).apply()
        _usbBitPerfectEnabled.value = enabled
    }

    fun setLegacyGlobalMixMode(mode: com.audioeq.model.LegacyGlobalMixMode) {
        prefs.edit().putString(KEY_LEGACY_GLOBAL_MIX_MODE, mode.id).apply()
        _legacyGlobalMixMode.value = mode
    }

    fun setThemeMode(mode: String) {
        val normalized = mode.lowercase().takeIf { it in setOf("light", "dark", "system") } ?: "light"
        prefs.edit().putString(KEY_THEME_MODE, normalized).apply()
        dbHelper.setSetting(KEY_THEME_MODE, normalized)
        _themeMode.value = normalized
    }

    private val _hearingProfile = MutableStateFlow(dbHelper.loadHearingProfile(_activeDeviceKey.value))
    /** Hearing test result of the active output device, or null if not measured yet. */
    val hearingProfile: StateFlow<com.audioeq.model.StoredHearingProfile?> = _hearingProfile.asStateFlow()

    fun saveHearingTestResult(deviceLabel: String, result: com.audioeq.audio.HearingTestResult) {
        val key = _activeDeviceKey.value
        // a new measurement keeps the chosen correction level for this headset
        val level = dbHelper.loadHearingProfile(key)?.correctionLevel ?: 0
        dbHelper.saveHearingProfile(key, deviceLabel, result, level)
        _hearingProfile.value = dbHelper.loadHearingProfile(key)
    }

    fun setHearingCorrectionLevel(level: Int) {
        val key = _activeDeviceKey.value
        dbHelper.setHearingCorrectionLevel(key, level.coerceIn(0, 3))
        _hearingProfile.value = dbHelper.loadHearingProfile(key)
    }

    private val _hearingReferenceAge = MutableStateFlow(
        com.audioeq.audio.AgeReference.normalize(prefs.getInt("hearing_reference_age", com.audioeq.audio.AgeReference.DEFAULT_AGE))
    )
    /** Optional age for the grey reference curve in the hearing chart. */
    val hearingReferenceAge: StateFlow<Int> = _hearingReferenceAge.asStateFlow()

    fun setHearingReferenceAge(age: Int) {
        val a = com.audioeq.audio.AgeReference.normalize(age)
        prefs.edit().putInt("hearing_reference_age", a).apply()
        _hearingReferenceAge.value = a
    }

    private val _hearingProtection = MutableStateFlow(com.audioeq.audio.HearingProtection.read(context))
    val hearingProtection: StateFlow<com.audioeq.audio.HearingProtection.Choices> = _hearingProtection.asStateFlow()
    private val appContext = context.applicationContext

    fun setAllowSafeVolumeBypass(allow: Boolean) {
        com.audioeq.audio.HearingProtection.setAllowSafeVolumeBypass(appContext, allow)
        _hearingProtection.value = com.audioeq.audio.HearingProtection.read(appContext)
    }

    fun setStopOtherEqualizers(stop: Boolean) {
        com.audioeq.audio.HearingProtection.setStopOtherEqualizers(appContext, stop)
        _hearingProtection.value = com.audioeq.audio.HearingProtection.read(appContext)
    }

    fun setUseKnobs(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_KNOBS, enabled).apply()
        _useKnobs.value = enabled
    }

    fun setStftFrameDurationMs(ms: Float) {
        val normalized = when {
            ms < 15.0f -> 10.0f
            ms < 30.0f -> 20.0f
            else -> 40.0f
        }
        prefs.edit().putFloat(KEY_STFT_FRAME_DURATION_MS, normalized).apply()
        _stftFrameDurationMs.value = normalized
    }

    fun setSeedHex(hex: String, fromWallpaper: Boolean = false) {
        val normalized = if (hex.startsWith("#")) hex else "#$hex"
        prefs.edit()
            .putString(KEY_SEED_HEX, normalized)
            .putBoolean(KEY_WALLPAPER_EXTRACT, fromWallpaper)
            .apply()
        dbHelper.setSetting(KEY_SEED_HEX, normalized)
        _seedHex.value = normalized
        _wallpaperExtractActive.value = fromWallpaper
    }

    private fun loadDeviceIntensity(deviceKey: String): Float {
        return prefs.getFloat("device_intensity_$deviceKey", 1.0f).coerceIn(0f, 2f)
    }

    fun setDeviceIntensity(intensity: Float) {
        val clamped = intensity.coerceIn(0f, 2f)
        val devKey = _activeDeviceKey.value
        prefs.edit().putFloat("device_intensity_$devKey", clamped).apply()
        _deviceIntensity.value = clamped
    }

    fun switchOutputRoute(route: OutputRoute, deviceKey: String = route.id) {
        val normalizedKey = deviceKey.trim().ifEmpty { route.id }
        prefs.edit()
            .putString(KEY_ACTIVE_ROUTE, route.id)
            .putString(KEY_ACTIVE_DEVICE_KEY, normalizedKey)
            .apply()
        _activeRoute.value = route
        _activeDeviceKey.value = normalizedKey
        _currentRouteProfile.value = dbHelper.loadRouteProfile(route, normalizedKey)
        _enhancerConfig.value = dbHelper.loadEnhancerConfig(normalizedKey)
        _deviceIntensity.value = loadDeviceIntensity(normalizedKey)
        _hearingProfile.value = dbHelper.loadHearingProfile(normalizedKey)
        _deviceDefaultPresetId.value = deviceDefaultPresetIdFor(normalizedKey)
    }

    fun updateCurrentRouteProfile(transform: (RouteMemoryProfile) -> RouteMemoryProfile) {
        val updated = transform(_currentRouteProfile.value)
        dbHelper.saveRouteProfile(updated)
        _currentRouteProfile.value = updated
    }

    fun updateEnhancerConfig(transform: (EnhancerConfig) -> EnhancerConfig) {
        val devKey = _activeDeviceKey.value
        val updated = transform(_enhancerConfig.value)
        dbHelper.saveEnhancerConfig(updated, devKey)
        _enhancerConfig.value = updated
    }

    fun updateBandGain(index: Int, gainDb: Float, editRightChannel: Boolean = false) {
        if (index !in 0 until 10) return
        val clamped = gainDb.coerceIn(EqConstants.MIN_GAIN_DB, EqConstants.MAX_GAIN_DB)
        updateCurrentRouteProfile { current ->
            if (editRightChannel && current.splitLREnabled) {
                val r = current.rightBandGainsDb.toMutableList()
                r[index] = clamped
                current.copy(presetId = "custom", rightBandGainsDb = r)
            } else {
                val l = current.bandGainsDb.toMutableList()
                l[index] = clamped
                val r = if (!current.splitLREnabled) l else current.rightBandGainsDb
                current.copy(presetId = "custom", bandGainsDb = l, rightBandGainsDb = r)
            }
        }
    }

    /** Snapshot of everything a custom preset stores besides the EQ curve. */
    fun captureCurrentSound(): com.audioeq.model.PresetSound {
        val p = _currentRouteProfile.value
        return com.audioeq.model.PresetSound(
            enhancer = _enhancerConfig.value,
            tiltBassDb = p.tiltBassDb,
            tiltTrebleDb = p.tiltTrebleDb,
            intensity = _deviceIntensity.value,
            volumeContourEnabled = p.iso226ContourEnabled,
            levelerEnabled = p.levelerEnabled,
            levelerStrength = p.levelerStrength,
            levelerBoostDb = p.levelerBoostDb
        )
    }

    /**
     * Applies the EQ curve and – for custom presets saved with it – the complete sound (audio profile,
     * enhancers, subwoofer, tone card, loudness leveler). Built-in and old presets only change the curve.
     */
    fun applyPreset(preset: EqPreset) {
        val sound = preset.sound
        updateCurrentRouteProfile { current ->
            val withCurve = current.copy(
                presetId = preset.id,
                bandGainsDb = preset.gainsDb.take(10),
                rightBandGainsDb = if (!current.splitLREnabled) preset.gainsDb.take(10) else current.rightBandGainsDb
            )
            if (sound == null) {
                withCurve
            } else {
                withCurve.copy(
                    tiltBassDb = sound.tiltBassDb,
                    tiltTrebleDb = sound.tiltTrebleDb,
                    iso226ContourEnabled = sound.volumeContourEnabled,
                    levelerEnabled = sound.levelerEnabled,
                    levelerStrength = sound.levelerStrength,
                    levelerBoostDb = sound.levelerBoostDb
                )
            }
        }
        if (sound != null) {
            updateEnhancerConfig { sound.enhancer }
            setDeviceIntensity(sound.intensity)
        }
    }

    fun flattenBands() {
        val flatPreset = EqConstants.BUILT_IN_PRESETS.first()
        updateCurrentRouteProfile { current ->
            current.copy(
                presetId = flatPreset.id,
                bandGainsDb = List(10) { 0f },
                rightBandGainsDb = List(10) { 0f }
            )
        }
    }

    fun saveNewCustomPreset(
        name: String,
        gainsDb: List<Float>,
        preampDb: Float,
        highPassHz: Float
    ): EqPreset {
        val cleanName = name.trim().ifEmpty { "User Curve" }
        val newPreset = EqPreset(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            gainsDb = gainsDb.take(10),
            isCustom = true,
            recommendedPreampDb = preampDb,
            recommendedHighPassHz = highPassHz,
            sound = captureCurrentSound()
        )
        dbHelper.saveCustomPreset(newPreset)
        _presets.value = dbHelper.loadAllPresets()
        applyPreset(newPreset)
        return newPreset
    }

    /**
     * Overwrites an existing custom preset with the current curve instead of creating a new one.
     * Returns false if [presetId] is not a custom preset.
     */
    fun overwriteCustomPreset(
        presetId: String,
        name: String?,
        gainsDb: List<Float>,
        preampDb: Float,
        highPassHz: Float
    ): Boolean {
        val existing = _presets.value.firstOrNull { it.id == presetId && it.isCustom } ?: return false
        val updated = existing.copy(
            name = name?.trim()?.takeIf { it.isNotEmpty() } ?: existing.name,
            gainsDb = gainsDb.take(10),
            recommendedPreampDb = preampDb,
            recommendedHighPassHz = highPassHz,
            sound = captureCurrentSound()
        )
        if (!dbHelper.overwriteCustomPreset(updated)) return false
        _presets.value = dbHelper.loadAllPresets()
        applyPreset(updated)
        return true
    }

    fun exportSettingsJson(appVersion: String): String =
        SettingsBackup.export(dbHelper.backupDatabase(), prefs, appVersion)

    /** Writes a backup into storage. The caller must restart the app afterwards so all state reloads. */
    fun importSettingsJson(json: String): SettingsBackup.ImportResult =
        SettingsBackup.import(dbHelper.backupDatabase(), prefs, json)

    fun deleteCustomPreset(presetId: String) {
        dbHelper.deleteCustomPreset(presetId)
        _presets.value = dbHelper.loadAllPresets()
        // deleting the active preset keeps the current sound; it just has no name any more
        if (_currentRouteProfile.value.presetId == presetId) {
            updateCurrentRouteProfile { it.copy(presetId = "custom") }
        }
        // devices that had it as their standard preset simply have none any more
        val stale = prefs.all.filter { (k, v) -> k.startsWith(DEVICE_DEFAULT_PRESET_PREFIX) && v == presetId }.keys
        if (stale.isNotEmpty()) prefs.edit().apply { stale.forEach { remove(it) } }.apply()
        if (_deviceDefaultPresetId.value == presetId) _deviceDefaultPresetId.value = null
    }

    fun registerCustomHeadphoneProfile(profile: HeadphoneProfile) {
        val existing = _customHeadphoneProfiles.value.filterNot { it.id == profile.id }
        val updated = existing + profile
        _customHeadphoneProfiles.value = updated
        persistCustomHeadphoneProfiles(updated)
    }

    private fun loadCustomHeadphoneProfiles(): List<HeadphoneProfile> {
        val json = prefs.getString("custom_headphone_profiles_json", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(json)
            val list = mutableListOf<HeadphoneProfile>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = obj.getString("id")
                val name = obj.getString("name")
                val source = obj.optString("source", "Custom")
                val rig = obj.optString("rig", "HMS II.3")
                val corrArr = obj.optJSONArray("correction31Db")
                val corrList = if (corrArr != null) {
                    List(corrArr.length()) { corrArr.getDouble(it).toFloat() }
                } else List(31) { 0f }
                val raw = obj.optString("rawText", null)
                val peq = if (!raw.isNullOrBlank()) AutoEq.parsePeq(raw) else emptyList()
                val geq = if (!raw.isNullOrBlank() && peq.isEmpty()) AutoEq.parseGraphicEq(raw) else emptyList()
                list.add(
                    HeadphoneProfile(
                        id = id,
                        name = name,
                        source = source,
                        rig = rig,
                        peqFilters = peq,
                        graphicPoints = geq,
                        correction31Db = corrList,
                        rawText = raw
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCustomHeadphoneProfiles(profiles: List<HeadphoneProfile>) {
        try {
            val arr = org.json.JSONArray()
            for (p in profiles) {
                val obj = org.json.JSONObject()
                obj.put("id", p.id)
                obj.put("name", p.name)
                obj.put("source", p.source)
                obj.put("rig", p.rig)
                val corrArr = org.json.JSONArray()
                p.correction31Db.forEach { corrArr.put(it.toDouble()) }
                obj.put("correction31Db", corrArr)
                if (p.rawText != null) obj.put("rawText", p.rawText)
                arr.put(obj)
            }
            prefs.edit().putString("custom_headphone_profiles_json", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun getAllHeadphoneProfiles(): List<HeadphoneProfile> {
        return EqConstants.BUILT_IN_HEADPHONE_PROFILES + _customHeadphoneProfiles.value
    }

    fun saveSpeakerCalibration(routeId: String, measured31Db: List<Float>, correction31Db: List<Float>) {
        dbHelper.saveSpeakerCalibration(routeId, measured31Db, correction31Db)
    }

    fun loadSpeakerCalibration(routeId: String): Pair<List<Float>, List<Float>>? {
        return dbHelper.loadSpeakerCalibration(routeId)
    }

    fun clearSpeakerCalibration(routeId: String) {
        dbHelper.deleteSpeakerCalibration(routeId)
    }

    fun updateHearingCurve(curve: PersonalHearingCurve) {
        dbHelper.saveHearingCurve(curve)
        _hearingCurve.value = curve
    }
}
