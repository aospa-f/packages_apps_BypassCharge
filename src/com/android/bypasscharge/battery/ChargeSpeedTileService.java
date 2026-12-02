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
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.android.bypasscharge.R;

public class ChargeSpeedTileService extends TileService {

    private boolean mListening;

    private final BroadcastReceiver mStateReceiver =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (ChargeSpeedConfig.ACTION_CHARGE_SPEED_CHANGED.equals(
                            intent.getAction())) {
                        updateUI();
                    }
                }
            };

    private void updateUI() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }

        if (!ChargeSpeedConfig.isSupported(this)) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.charge_speed_unavailable));
        } else {
            int step = ChargeSpeedConfig.getCurrentStep(this);
            tile.setState(
                    ChargeSpeedConfig.isMaxStep(step) ? Tile.STATE_INACTIVE : Tile.STATE_ACTIVE);
            tile.setSubtitle(ChargeSpeedConfig.formatStepTileSubtitle(this, step));
        }
        tile.updateTile();
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateUI();
        if (!mListening) {
            registerReceiver(
                    mStateReceiver,
                    new IntentFilter(ChargeSpeedConfig.ACTION_CHARGE_SPEED_CHANGED),
                    Context.RECEIVER_NOT_EXPORTED);
            mListening = true;
        }
    }

    @Override
    public void onStopListening() {
        if (mListening) {
            unregisterReceiver(mStateReceiver);
            mListening = false;
        }
        super.onStopListening();
    }

    @Override
    public void onClick() {
        super.onClick();
        if (!ChargeSpeedConfig.isSupported(this)) {
            updateUI();
            return;
        }

        int nextStep = (ChargeSpeedConfig.getCurrentStep(this) + 1) % ChargeSpeedConfig.STEP_COUNT;
        ChargeSpeedConfig.setStep(this, nextStep);
        updateUI();
    }
}
