/*
 * Copyright (C) 2024-2025 Paranoid Android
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

package co.aospa.glyph.Settings;

import android.app.Activity;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import co.aospa.glyph.R;

import co.aospa.glyph.Composer.GlyphComposerParser;
import co.aospa.glyph.Composer.GlyphPattern;
import co.aospa.glyph.Manager.AnimationManager;

public class GlyphPatternPreviewActivity extends Activity {

    private static final String TAG = "GlyphPatternPreview";

    private TextView statusText;
    private Button previewComposerButton;
    private Button previewFallbackButton;
    private Button stopButton;

    private Uri currentRingtoneUri;
    private GlyphPattern composerPattern;
    private boolean hasComposerPattern = false;

    private volatile boolean isPreviewRunning = false;
    private volatile boolean previewStopped = false;
    private Thread previewThread;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = createLayout();
        setContentView(scrollView);

        scrollView.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            int bottom = insets.getSystemWindowInsetBottom();
            v.setPadding(v.getPaddingLeft(), top, v.getPaddingRight(), bottom);
            return insets.consumeSystemWindowInsets();
        });

        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE |
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
        );

        analyzeCurrentRingtone();
    }

    private ScrollView createLayout() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        int paddingHorizontal = 50;
        int paddingVertical = 50;
        layout.setPadding(paddingHorizontal, paddingVertical, paddingHorizontal, paddingVertical);

        statusText = new TextView(this);
        statusText.setText("Loading...");
        statusText.setTextSize(14);
        statusText.setPadding(0, 0, 0, 12);
        statusText.setLineSpacing(6, 1.0f);

        TextView infoText = new TextView(this);
        infoText.setText("Default: system animation");
        infoText.setTextSize(12);
        infoText.setTextColor(0xFF999999);
        infoText.setPadding(0, 0, 0, 24);

        previewComposerButton = new Button(this);
        previewComposerButton.setText(R.string.composer_play_pattern);
        previewComposerButton.setEnabled(false);
        previewComposerButton.setOnClickListener(v -> previewComposerPattern());

        previewFallbackButton = new Button(this);
        previewFallbackButton.setText(R.string.composer_play_default);
        previewFallbackButton.setEnabled(false);
        previewFallbackButton.setOnClickListener(v -> previewFallbackPattern());

        stopButton = new Button(this);
        stopButton.setText(R.string.composer_stop);
        stopButton.setEnabled(false);
        stopButton.setOnClickListener(v -> stopPreview());

        LinearLayout buttonLayout = new LinearLayout(this);
        buttonLayout.setOrientation(LinearLayout.VERTICAL);
        buttonLayout.setPadding(0, 10, 0, 10);
        buttonLayout.addView(previewComposerButton);
        buttonLayout.addView(previewFallbackButton);
        buttonLayout.addView(stopButton);

        layout.addView(statusText);
        layout.addView(infoText);
        layout.addView(buttonLayout);

        scrollView.addView(layout);
        return scrollView;
    }

    private void analyzeCurrentRingtone() {
        currentRingtoneUri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE);

        if (currentRingtoneUri != null) {
            composerPattern = GlyphComposerParser.getPatternForRingtone(this, currentRingtoneUri);
            hasComposerPattern = composerPattern != null;
            if (hasComposerPattern) {
                statusText.setText("Ringtone: " + getRingtoneTitle(currentRingtoneUri) + "\n" +
                        "Composer pattern: " + composerPattern.getFrames().size() + " frames · " +
                        composerPattern.getDuration() + "ms");
            } else {
                statusText.setText("Ringtone: " + getRingtoneTitle(currentRingtoneUri) + "\n" +
                        "Composer pattern: None");
            }
        } else {
            statusText.setText(R.string.composer_selector_no_ringtone);
        }

        updateButtonsState();
    }

    private String getRingtoneTitle(Uri uri) {
        try {
            return Ringtone.getTitle(this, uri, false, false);
        } catch (RuntimeException e) {
            return "Unknown";
        }
    }

    private void previewComposerPattern() {
        if (composerPattern == null || composerPattern.getFrames() == null) {
            Toast.makeText(this, R.string.composer_no_pattern, Toast.LENGTH_SHORT).show();
            return;
        }

        previewStopped = false;
        isPreviewRunning = true;
        updateButtonsState();
        statusText.setText(R.string.composer_playing);

        previewThread = new Thread(() -> {
            try {
                AnimationManager.playComposerPattern(composerPattern, false);
            } finally {
                runOnUiThread(() -> {
                    isPreviewRunning = false;
                    updateButtonsState();
                    if (!previewStopped) {
                        statusText.setText(R.string.composer_preview_done);
                    }
                });
            }
        });
        previewThread.start();
    }

    private void previewFallbackPattern() {
        previewStopped = false;
        isPreviewRunning = true;
        updateButtonsState();
        statusText.setText(R.string.composer_playing_default);

        previewThread = new Thread(() -> {
            try {
                // Play default notification animation
                AnimationManager.playCsv(this, "Sharp", false);
            } catch (Exception e) {
                Log.e(TAG, "Error playing fallback pattern", e);
            } finally {
                runOnUiThread(() -> {
                    isPreviewRunning = false;
                    updateButtonsState();
                    if (!previewStopped) {
                        statusText.setText(R.string.composer_preview_done);
                    }
                });
            }
        });
        previewThread.start();
    }

    private void stopPreview() {
        previewStopped = true;
        isPreviewRunning = false;
        if (previewThread != null) {
            previewThread.interrupt();
            previewThread = null;
        }
        AnimationManager.clearLEDs();
        updateButtonsState();
        statusText.setText(R.string.composer_preview_stopped);
    }

    private void updateButtonsState() {
        previewComposerButton.setEnabled(hasComposerPattern && !isPreviewRunning);
        previewFallbackButton.setEnabled(!isPreviewRunning);
        stopButton.setEnabled(isPreviewRunning);
    }

    @Override
    protected void onDestroy() {
        stopPreview();
        super.onDestroy();
    }
}
