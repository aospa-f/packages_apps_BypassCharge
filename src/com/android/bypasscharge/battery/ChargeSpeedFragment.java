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

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.widget.Toast;

import androidx.preference.Preference;

import com.android.bypasscharge.R;
import com.android.settingslib.widget.SettingsBasePreferenceFragment;
import com.android.settingslib.widget.SliderPreference;

public class ChargeSpeedFragment extends SettingsBasePreferenceFragment
        implements Preference.OnPreferenceChangeListener {

    private SliderPreference mChargeSpeedPreference;
    private boolean mReceiverRegistered;

    private final BroadcastReceiver mStateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (ChargeSpeedConfig.ACTION_CHARGE_SPEED_CHANGED.equals(intent.getAction())) {
                syncFromSystem();
            }
        }
    };

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        setPreferencesFromResource(R.xml.charge_speed_settings, rootKey);

        mChargeSpeedPreference = findPreference(ChargeSpeedConfig.KEY);
        if (mChargeSpeedPreference == null) {
            return;
        }

        final Context appContext = requireContext().getApplicationContext();
        mChargeSpeedPreference.setPersistent(false);

        if (!ChargeSpeedConfig.isSupported(appContext)) {
            mChargeSpeedPreference.setEnabled(false);
            mChargeSpeedPreference.setSummary(R.string.charge_speed_summary_not_supported);
            return;
        }

        mChargeSpeedPreference.setMin(ChargeSpeedConfig.MIN_STEP);
        mChargeSpeedPreference.setMax(ChargeSpeedConfig.MAX_STEP);
        mChargeSpeedPreference.setSliderIncrement(1);
        mChargeSpeedPreference.setTickVisible(true);
        mChargeSpeedPreference.setHapticFeedbackMode(SliderPreference.HAPTIC_FEEDBACK_MODE_ON_TICKS);
        mChargeSpeedPreference.setLabelFormater(
                value -> ChargeSpeedConfig.formatStepPill(appContext, Math.round(value)));
        mChargeSpeedPreference.setOnPreferenceChangeListener(this);

        syncFromSystem();

        appContext.registerReceiver(
                mStateReceiver,
                new IntentFilter(ChargeSpeedConfig.ACTION_CHARGE_SPEED_CHANGED),
                Context.RECEIVER_NOT_EXPORTED);
        mReceiverRegistered = true;
    }

    @Override
    public void onResume() {
        super.onResume();
        syncFromSystem();
    }

    @Override
    public void onDestroy() {
        if (mReceiverRegistered) {
            requireContext().getApplicationContext().unregisterReceiver(mStateReceiver);
            mReceiverRegistered = false;
        }
        super.onDestroy();
    }

    private void syncFromSystem() {
        if (mChargeSpeedPreference == null || !mChargeSpeedPreference.isEnabled()) {
            return;
        }
        Context context = getContext();
        if (context == null) {
            return;
        }
        int step = ChargeSpeedConfig.getCurrentStep(context);
        mChargeSpeedPreference.setValue(step);
        updateStepText(context, step);
    }

    private void updateStepText(Context context, int step) {
        String label = ChargeSpeedConfig.formatStepTileSubtitle(context, step);
        mChargeSpeedPreference.setSummary(ChargeSpeedConfig.formatStepSummary(context, step));
        mChargeSpeedPreference.setSliderStateDescription(label);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        if (!ChargeSpeedConfig.KEY.equals(preference.getKey())) {
            return true;
        }

        Context context = getContext();
        if (context == null) {
            return false;
        }

        int step = ChargeSpeedConfig.clampStep((Integer) newValue);
        if (!ChargeSpeedConfig.setStep(context, step)) {
            Toast.makeText(context, R.string.charge_speed_failed, Toast.LENGTH_SHORT).show();
            return false;
        }
        updateStepText(context, step);
        return true;
    }
}
