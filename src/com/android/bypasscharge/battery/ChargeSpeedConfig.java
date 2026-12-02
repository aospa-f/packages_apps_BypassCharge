/*
 * Copyright (C) 2026 The AOSPA Project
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

package com.android.bypasscharge.battery;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.UserHandle;
import android.service.quicksettings.TileService;
import android.util.Log;

import androidx.preference.PreferenceManager;

import com.android.bypasscharge.R;
import com.android.bypasscharge.utils.FileUtils;

/**
 * Shared state for the charge-speed sysfs control.
 *
 * <p>Maps six user-facing wattage presets onto the OPlus {@code cool_down} sysfs node for
 * OnePlus 13R ({@code giulia}):
 * <ul>
 *   <li>Step 0 (10 W): {@code cool_down = 1} (1.0 A bus / 2.0 A batt in SuperVOOC/PPS; ~6 W PD)</li>
 *   <li>Step 1 (20 W): {@code cool_down = 6} (2.0 A bus / 4.0 A batt in SuperVOOC/PPS; 18 W PD)</li>
 *   <li>Step 2 (30 W): {@code cool_down = 10} (3.0 A bus / 6.0 A batt in SuperVOOC/PPS)</li>
 *   <li>Step 3 (45 W): {@code cool_down = 15} (4.5 A bus / 9.0 A batt in SuperVOOC/PPS)</li>
 *   <li>Step 4 (65 W): {@code cool_down = 20} (6.5 A bus / 13.0 A batt in SuperVOOC)</li>
 *   <li>Step 5 (80 W Max): {@code cool_down = 0} (uncapped; up to 80 W SuperVOOC / 55 W PPS)</li>
 * </ul>
 */
public final class ChargeSpeedConfig {
    private static final String TAG = "ChargeSpeed";

    public static final String KEY = "charge_speed_step";
    private static final String LEGACY_LEVEL_KEY = "charge_speed_level";

    private static final int[] STEP_WATTS = {10, 20, 30, 45, 65, 80};
    private static final int[] STEP_COOL_DOWN = {1, 6, 10, 15, 20, 0};

    public static final int MIN_STEP = 0;
    public static final int MAX_STEP = STEP_WATTS.length - 1;
    public static final int STEP_COUNT = STEP_WATTS.length;
    public static final int DEFAULT_STEP = 2; // 30 W

    public static final String ACTION_CHARGE_SPEED_CHANGED =
            "com.android.bypasscharge.battery.CHARGE_SPEED_CHANGED";
    public static final String EXTRA_CHARGE_SPEED_STEP = "charge_speed_step";

    private ChargeSpeedConfig() {
        // This class is not supposed to be instantiated
    }

    public static String getPath(Context context) {
        return context.getString(R.string.config_ChargeSpeedPath);
    }

    public static boolean isSupported(Context context) {
        return FileUtils.fileExists(getPath(context));
    }

    public static int clampStep(int step) {
        return Math.max(MIN_STEP, Math.min(MAX_STEP, step));
    }

    public static boolean isMaxStep(int step) {
        return clampStep(step) == MAX_STEP;
    }

    public static int getWattsForStep(int step) {
        return STEP_WATTS[clampStep(step)];
    }

    public static int getCoolDownForStep(int step) {
        return STEP_COOL_DOWN[clampStep(step)];
    }

    /** Maps a kernel {@code cool_down} value back to the closest wattage preset index. */
    public static int getStepForCoolDown(int coolDown) {
        if (coolDown <= 0) {
            return MAX_STEP;
        }
        int bestStep = 0;
        int bestDistance = Integer.MAX_VALUE;
        for (int i = 0; i < MAX_STEP; i++) {
            int distance = Math.abs(STEP_COOL_DOWN[i] - coolDown);
            if (distance < bestDistance) {
                bestDistance = distance;
                bestStep = i;
            }
        }
        return bestStep;
    }

    public static String formatStepLabel(Context context, int step) {
        step = clampStep(step);
        return context.getString(R.string.charge_speed_watts, STEP_WATTS[step]);
    }

    public static String formatStepPill(Context context, int step) {
        step = clampStep(step);
        if (isMaxStep(step)) {
            return context.getString(R.string.charge_speed_pill_max);
        }
        return formatStepLabel(context, step);
    }

    public static String formatStepTileSubtitle(Context context, int step) {
        step = clampStep(step);
        if (isMaxStep(step)) {
            return context.getString(R.string.charge_speed_watts_max, STEP_WATTS[step]);
        }
        return formatStepLabel(context, step);
    }

    public static String formatStepSummary(Context context, int step) {
        step = clampStep(step);
        if (isMaxStep(step)) {
            return context.getString(R.string.charge_speed_max_summary, STEP_WATTS[step]);
        }
        return context.getString(R.string.charge_speed_limit_summary, STEP_WATTS[step]);
    }

    public static int getSavedStep(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (prefs.contains(KEY)) {
            return clampStep(prefs.getInt(KEY, DEFAULT_STEP));
        }
        if (prefs.contains(LEGACY_LEVEL_KEY)) {
            return getStepForCoolDown(prefs.getInt(LEGACY_LEVEL_KEY, STEP_COOL_DOWN[DEFAULT_STEP]));
        }
        return DEFAULT_STEP;
    }

    /** Reads the live sysfs {@code cool_down} value, falling back to the saved preset. */
    public static int getCurrentStep(Context context) {
        String value = FileUtils.readOneLine(getPath(context));
        if (value != null) {
            try {
                return getStepForCoolDown(Integer.parseInt(value.trim()));
            } catch (NumberFormatException e) {
                Log.w(TAG, "Invalid charge speed value: " + value);
            }
        }
        return getSavedStep(context);
    }

    /**
     * Writes the preset's {@code cool_down} value, persists the step, and notifies the tile.
     *
     * @return true when the sysfs write succeeded
     */
    public static boolean setStep(Context context, int step) {
        step = clampStep(step);
        int coolDown = getCoolDownForStep(step);
        if (!FileUtils.writeLine(getPath(context), Integer.toString(coolDown))) {
            Log.w(TAG, "Failed to write cool_down=" + coolDown + " for step " + step);
            return false;
        }

        PreferenceManager.getDefaultSharedPreferences(context)
                .edit()
                .putInt(KEY, step)
                .remove(LEGACY_LEVEL_KEY)
                .apply();

        Intent intent = new Intent(ACTION_CHARGE_SPEED_CHANGED);
        intent.putExtra(EXTRA_CHARGE_SPEED_STEP, step);
        intent.setFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY);
        context.sendBroadcastAsUser(intent, UserHandle.CURRENT);

        try {
            TileService.requestListeningState(
                    context, new ComponentName(context, ChargeSpeedTileService.class));
        } catch (Exception e) {
            Log.w(TAG, "Failed to request tile update", e);
        }
        return true;
    }

    /** Restores the saved wattage preset at boot without sending a tile refresh. */
    public static boolean applySavedStep(Context context) {
        if (!isSupported(context)) {
            return false;
        }
        int coolDown = getCoolDownForStep(getSavedStep(context));
        return FileUtils.writeLine(getPath(context), Integer.toString(coolDown));
    }
}
