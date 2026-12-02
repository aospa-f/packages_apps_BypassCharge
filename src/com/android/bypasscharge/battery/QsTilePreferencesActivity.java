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

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.service.quicksettings.TileService;

/**
 * Routes {@link TileService#ACTION_QS_TILE_PREFERENCES} to the settings activity matching
 * {@link Intent#EXTRA_COMPONENT_NAME}.
 */
public class QsTilePreferencesActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent source = getIntent();
        ComponentName tileComponent = source != null
                ? source.getParcelableExtra(Intent.EXTRA_COMPONENT_NAME, ComponentName.class)
                : null;

        Class<?> target = (tileComponent != null
                && ChargeSpeedTileService.class.getName().equals(tileComponent.getClassName()))
                ? ChargeSpeedActivity.class
                : BypassChargeActivity.class;

        Intent targetIntent = new Intent(this, target);
        targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(targetIntent);
        finish();
    }
}
