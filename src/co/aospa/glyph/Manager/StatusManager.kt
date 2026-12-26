/*
 * Copyright (C) 2022-2024 Paranoid Android
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package co.aospa.glyph.Manager

import co.aospa.glyph.Utils.ResourceUtils

object StatusManager {

    private const val TAG = "GlyphStatusManager"
    private const val DEBUG = true

    @JvmStatic
    var isAllLedActive: Boolean = false
        private set

    @JvmStatic
    var isAnimationActive: Boolean = false

    @JvmStatic
    var isChargingAnimationActive: Boolean = false

    @JvmStatic
    var isVolumeAnimationActive: Boolean = false

    @JvmStatic
    var isCallLedActive: Boolean = false

    @JvmStatic
    var isEssentialLedActive: Boolean = false

    @JvmStatic
    var isProgressAnimationActive: Boolean = false

    @JvmStatic
    var isBatterySavingActive: Boolean = false

    @JvmStatic
    var progressType: Int = 0

    @JvmStatic
    var progressLedLast: Int = 0

    @JvmStatic
    var chargingLedLast: Int = 0

    @JvmStatic
    var batteryArray: IntArray = IntArray(ResourceUtils.getInteger("glyph_settings_battery_levels_num"))

    @JvmStatic
    var volumeLedLast: Int = 0

    @JvmStatic
    var volumeArray: IntArray = IntArray(ResourceUtils.getInteger("glyph_settings_volume_levels_num"))

    @JvmStatic
    var progressArray: IntArray = IntArray(ResourceUtils.getInteger("glyph_settings_volume_levels_num"))

    @JvmStatic
    @Volatile
    var isCallLedEnabled: Boolean = false

    @JvmStatic
    fun setAllLedsActive(status: Boolean) {
        isAllLedActive = status
    }

    @JvmStatic
    fun isGlyphIdle(): Boolean =
        !(isAllLedActive || isCallLedActive || isAnimationActive
            || isChargingAnimationActive || isVolumeAnimationActive
            || isCallLedEnabled || isProgressAnimationActive)
}