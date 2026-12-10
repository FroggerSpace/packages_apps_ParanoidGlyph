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

    private boolean isPreviewRunning = false;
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

        TextView title = new TextView(this);
        title.setText("Glyph Pattern Preview");
        title.setTextSize(20);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setPadding(0, 0, 0, 30);

        statusText = new TextView(this);
        statusText.setText("Analyzing current ringtone...");
        statusText.setTextSize(14);
        statusText.setPadding(0, 0, 0, 30);
        statusText.setLineSpacing(8, 1.0f);

        TextView infoText = new TextView(this);
        infoText.setText("This preview shows the Glyph pattern for your current ringtone.\n" +
                "Composer pattern: Custom pattern from .glyphring file (if available).\n" +
                "Fallback pattern: Default notification animation used when no composer pattern exists.\n\n" +
                "Phone (4a) has 6 white Glyph Bar LEDs + 1 red recording LED.");
        infoText.setTextSize(12);
        infoText.setTextColor(0xFF999999);
        infoText.setPadding(0, 0, 0, 30);

        previewComposerButton = new Button(this);
        previewComposerButton.setText("Preview Composer Pattern");
        previewComposerButton.setEnabled(false);
        previewComposerButton.setOnClickListener(v -> previewComposerPattern());

        previewFallbackButton = new Button(this);
        previewFallbackButton.setText("Preview Fallback Pattern");
        previewFallbackButton.setEnabled(false);
        previewFallbackButton.setOnClickListener(v -> previewFallbackPattern());

        stopButton = new Button(this);
        stopButton.setText("Stop Preview");
        stopButton.setEnabled(false);
        stopButton.setOnClickListener(v -> stopPreview());

        LinearLayout buttonLayout = new LinearLayout(this);
        buttonLayout.setOrientation(LinearLayout.VERTICAL);
        buttonLayout.setPadding(0, 10, 0, 10);
        buttonLayout.addView(previewComposerButton);
        buttonLayout.addView(previewFallbackButton);
        buttonLayout.addView(stopButton);

        layout.addView(title);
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
                statusText.setText("Current ringtone: " + getRingtoneTitle(currentRingtoneUri) + "\n\n" +
                        "✓ Composer pattern found (" + composerPattern.getFrames().size() + " frames, " +
                        composerPattern.getDuration() + "ms)\n\n" +
                        "Tap 'Preview Composer Pattern' to play it on Glyphs.");
            } else {
                statusText.setText("Current ringtone: " + getRingtoneTitle(currentRingtoneUri) + "\n\n" +
                        "No composer pattern applied to this ringtone.\n" +
                        "Fallback pattern will be used instead.");
            }
        } else {
            statusText.setText("No default ringtone set.\n\n" +
                    "Set a ringtone in Sound settings to preview patterns.");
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
            Toast.makeText(this, "No composer pattern available", Toast.LENGTH_SHORT).show();
            return;
        }

        isPreviewRunning = true;
        updateButtonsState();
        statusText.setText("Playing composer pattern on Glyphs...");

        previewThread = new Thread(() -> {
            try {
                AnimationManager.playComposerPattern(composerPattern, false);
            } finally {
                runOnUiThread(() -> {
                    isPreviewRunning = false;
                    updateButtonsState();
                    statusText.setText("Composer pattern preview complete.");
                });
            }
        });
        previewThread.start();
    }

    private void previewFallbackPattern() {
        isPreviewRunning = true;
        updateButtonsState();
        statusText.setText("Playing fallback pattern (default notification animation)...");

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
                    statusText.setText("Fallback pattern preview complete.");
                });
            }
        });
        previewThread.start();
    }

    private void stopPreview() {
        if (previewThread != null && isPreviewRunning) {
            previewThread.interrupt();
        }
        statusText.setText("Preview stopped.");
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
