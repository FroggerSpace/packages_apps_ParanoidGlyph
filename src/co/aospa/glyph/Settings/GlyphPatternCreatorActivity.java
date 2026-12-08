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
import android.app.AlertDialog;
import android.content.Intent;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import co.aospa.glyph.Composer.GlyphPattern;
import co.aospa.glyph.Manager.AnimationManager;
import co.aospa.glyph.Manager.SettingsManager;
import co.aospa.glyph.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.List;

public class GlyphPatternCreatorActivity extends Activity {

    private static final String TAG = "GlyphPatternCreator";
    private static final int LED_COUNT = 7; // Phone (4a): 6 white Glyph Bar LEDs + 1 red recording LED

    private TextView statusText;
    private GridLayout ledGrid;
    private SeekBar brightnessSeeker;
    private SeekBar durationSeeker;
    private TextView brightnessValue;
    private TextView durationValue;
    private LinearLayout framesList;
    private Button addFrameButton;
    private Button previewButton;
    private Button stopPreviewButton;
    private Button saveButton;

    private boolean[] selectedZones = new boolean[LED_COUNT];
    private List<FrameData> frames = new ArrayList<>();
    private int currentBrightness = 4095;
    private int currentDuration = 200;

    private boolean isPreviewRunning = false;
    private Handler previewHandler;

    private class FrameData {
        long timestamp;
        int[] zones;
        int brightness;
        int duration;

        FrameData(long timestamp, int[] zones, int brightness, int duration) {
            this.timestamp = timestamp;
            this.zones = zones;
            this.brightness = brightness;
            this.duration = duration;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        previewHandler = new Handler(getMainLooper());

        ScrollView scrollView = createLayout();
        setContentView(scrollView);
    }

    private ScrollView createLayout() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);

        LinearLayout mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setPadding(40, 100, 40, 40);

        TextView title = new TextView(this);
        title.setText("Glyph Pattern Creator");
        title.setTextSize(22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setPadding(0, 0, 0, 20);

        statusText = new TextView(this);
        statusText.setText("Design your custom Glyph pattern. Phone (4a) has 6 white LEDs (0-5) + 1 red LED (6).");
        statusText.setTextSize(12);
        statusText.setTextColor(0xFF999999);
        statusText.setPadding(0, 0, 0, 20);

        // Quick Templates
        TextView templatesLabel = new TextView(this);
        templatesLabel.setText("Quick Templates (15s):");
        templatesLabel.setTextSize(16);
        templatesLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        templatesLabel.setPadding(0, 10, 0, 5);

        TextView templatesDesc = new TextView(this);
        templatesDesc.setText("Load a pre-made pattern, then customize if needed");
        templatesDesc.setTextSize(11);
        templatesDesc.setTextColor(0xFF999999);
        templatesDesc.setPadding(0, 0, 0, 10);

        LinearLayout templatesLayout = new LinearLayout(this);
        templatesLayout.setOrientation(LinearLayout.HORIZONTAL);

        Button waveButton = new Button(this);
        waveButton.setText("Wave");
        waveButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        waveButton.setOnClickListener(v -> loadTemplate("wave"));

        Button pulseButton = new Button(this);
        pulseButton.setText("Pulse");
        pulseButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        pulseButton.setOnClickListener(v -> loadTemplate("pulse"));

        Button blinkButton = new Button(this);
        blinkButton.setText("Blink");
        blinkButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        blinkButton.setOnClickListener(v -> loadTemplate("blink"));

        templatesLayout.addView(waveButton);
        templatesLayout.addView(pulseButton);
        templatesLayout.addView(blinkButton);

        LinearLayout templatesLayout2 = new LinearLayout(this);
        templatesLayout2.setOrientation(LinearLayout.HORIZONTAL);

        Button breatheButton = new Button(this);
        breatheButton.setText("Breathe");
        breatheButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        breatheButton.setOnClickListener(v -> loadTemplate("breathe"));

        Button randomButton = new Button(this);
        randomButton.setText("Random");
        randomButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        randomButton.setOnClickListener(v -> loadTemplate("random"));

        Button allButton = new Button(this);
        allButton.setText("All On");
        allButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        allButton.setOnClickListener(v -> loadTemplate("allon"));

        templatesLayout2.addView(breatheButton);
        templatesLayout2.addView(randomButton);
        templatesLayout2.addView(allButton);

        // LED Grid
        TextView ledLabel = new TextView(this);
        ledLabel.setText("Select LED Zones:");
        ledLabel.setTextSize(16);
        ledLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        ledLabel.setPadding(0, 10, 0, 5);

        ledGrid = new GridLayout(this);
        ledGrid.setColumnCount(2);
        ledGrid.setRowCount((LED_COUNT + 1) / 2);

        for (int i = 0; i < LED_COUNT; i++) {
            final int zone = i;
            CheckBox checkBox = new CheckBox(this);
            checkBox.setText("LED " + i + (i == 6 ? " (Red)" : " (White)"));
            checkBox.setTextSize(12);
            checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                selectedZones[zone] = isChecked;
                updateStatus();
            });
            ledGrid.addView(checkBox);
        }

        Button clearButton = new Button(this);
        clearButton.setText("Clear Selection");
        clearButton.setOnClickListener(v -> clearLedSelection());

        // Frame settings
        TextView frameSettingsLabel = new TextView(this);
        frameSettingsLabel.setText("Frame Settings:");
        frameSettingsLabel.setTextSize(16);
        frameSettingsLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        frameSettingsLabel.setPadding(0, 10, 0, 5);

        LinearLayout brightnessLayout = new LinearLayout(this);
        brightnessLayout.setOrientation(LinearLayout.HORIZONTAL);
        brightnessLayout.setPadding(0, 5, 0, 5);

        TextView brightnessLabel = new TextView(this);
        brightnessLabel.setText("Brightness: ");
        brightnessLabel.setTextSize(14);
        brightnessLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        brightnessValue = new TextView(this);
        brightnessValue.setText("4095");
        brightnessValue.setTextSize(14);
        brightnessValue.setTypeface(null, android.graphics.Typeface.BOLD);

        brightnessSeeker = new SeekBar(this);
        brightnessSeeker.setMax(4095);
        brightnessSeeker.setProgress(currentBrightness);
        brightnessSeeker.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentBrightness = progress;
                brightnessValue.setText(String.valueOf(progress));
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        brightnessLayout.addView(brightnessLabel);
        brightnessLayout.addView(brightnessValue);

        LinearLayout durationLayout = new LinearLayout(this);
        durationLayout.setOrientation(LinearLayout.HORIZONTAL);
        durationLayout.setPadding(0, 5, 0, 5);

        TextView durationLabel = new TextView(this);
        durationLabel.setText("Duration (ms): ");
        durationLabel.setTextSize(14);
        durationLabel.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        durationValue = new TextView(this);
        durationValue.setText("200");
        durationValue.setTextSize(14);
        durationValue.setTypeface(null, android.graphics.Typeface.BOLD);

        durationSeeker = new SeekBar(this);
        durationSeeker.setMax(2000);
        durationSeeker.setProgress(currentDuration);
        durationSeeker.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                currentDuration = progress;
                durationValue.setText(String.valueOf(progress));
            }
            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        durationLayout.addView(durationLabel);
        durationLayout.addView(durationValue);

        addFrameButton = new Button(this);
        addFrameButton.setText("Add Frame");
        addFrameButton.setOnClickListener(v -> addFrame());

        // Frames list
        TextView framesLabel = new TextView(this);
        framesLabel.setText("Frames (" + frames.size() + "):");
        framesLabel.setTextSize(16);
        framesLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        framesLabel.setPadding(0, 10, 0, 5);

        framesList = new LinearLayout(this);
        framesList.setOrientation(LinearLayout.VERTICAL);

        // Preview controls
        LinearLayout previewLayout = new LinearLayout(this);
        previewLayout.setOrientation(LinearLayout.HORIZONTAL);
        previewLayout.setPadding(0, 10, 0, 10);

        previewButton = new Button(this);
        previewButton.setText("Preview Pattern");
        previewButton.setEnabled(false);
        previewButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        previewButton.setOnClickListener(v -> previewPattern());

        stopPreviewButton = new Button(this);
        stopPreviewButton.setText("Stop");
        stopPreviewButton.setEnabled(false);
        stopPreviewButton.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        stopPreviewButton.setOnClickListener(v -> stopPreview());

        previewLayout.addView(previewButton);
        previewLayout.addView(stopPreviewButton);

        saveButton = new Button(this);
        saveButton.setText("Save Pattern");
        saveButton.setEnabled(false);
        saveButton.setOnClickListener(v -> savePattern());

        mainLayout.addView(title);
        mainLayout.addView(statusText);
        mainLayout.addView(templatesLabel);
        mainLayout.addView(templatesDesc);
        mainLayout.addView(templatesLayout);
        mainLayout.addView(templatesLayout2);
        mainLayout.addView(ledLabel);
        mainLayout.addView(ledGrid);
        mainLayout.addView(clearButton);
        mainLayout.addView(frameSettingsLabel);
        mainLayout.addView(brightnessLayout);
        mainLayout.addView(brightnessSeeker);
        mainLayout.addView(durationLayout);
        mainLayout.addView(durationSeeker);
        mainLayout.addView(addFrameButton);
        mainLayout.addView(framesLabel);
        mainLayout.addView(framesList);
        mainLayout.addView(previewLayout);
        mainLayout.addView(saveButton);

        scrollView.addView(mainLayout);
        return scrollView;
    }

    private void updateStatus() {
        int selectedCount = 0;
        for (boolean b : selectedZones) if (b) selectedCount++;

        StringBuilder sb = new StringBuilder();
        sb.append("Frames: ").append(frames.size()).append(" | Selected LEDs: ").append(selectedCount).append("/").append(LED_COUNT);
        if (selectedCount == 0) {
            sb.append(" (select at least one LED)");
        }
        statusText.setText(sb.toString());
    }

    private void clearLedSelection() {
        for (int i = 0; i < LED_COUNT; i++) {
            selectedZones[i] = false;
        }
        // Update checkboxes
        for (int i = 0; i < ledGrid.getChildCount(); i++) {
            if (ledGrid.getChildAt(i) instanceof CheckBox) {
                ((CheckBox) ledGrid.getChildAt(i)).setChecked(false);
            }
        }
        updateStatus();
    }

    private void addFrame() {
        int selectedCount = 0;
        for (boolean b : selectedZones) if (b) selectedCount++;

        if (selectedCount == 0) {
            Toast.makeText(this, "Select at least one LED zone", Toast.LENGTH_SHORT).show();
            return;
        }

        int[] zonesArray = new int[selectedCount];
        int idx = 0;
        for (int i = 0; i < LED_COUNT; i++) {
            if (selectedZones[i]) {
                zonesArray[idx++] = i;
            }
        }

        long timestamp = frames.isEmpty() ? 0 : frames.get(frames.size() - 1).timestamp + frames.get(frames.size() - 1).duration;
        FrameData frame = new FrameData(timestamp, zonesArray, currentBrightness, currentDuration);
        frames.add(frame);

        // Add to UI
        TextView frameView = new TextView(this);
        frameView.setText("Frame " + frames.size() + ": LEDs " + java.util.Arrays.toString(zonesArray) +
                " | Brightness: " + currentBrightness + " | Duration: " + currentDuration + "ms");
        frameView.setTextSize(12);
        frameView.setPadding(10, 5, 10, 5);
        frameView.setBackgroundResource(android.R.drawable.list_selector_background);
        framesList.addView(frameView);

        updateStatus();
        refreshFramesList();
        previewButton.setEnabled(true);
        saveButton.setEnabled(true);

        Toast.makeText(this, "Frame added (t=" + timestamp + "ms)", Toast.LENGTH_SHORT).show();
    }

    private void refreshFramesList() {
        // Frames list is built incrementally in addFrame()
        TextView framesLabel = (TextView) ((LinearLayout) framesList.getParent()).getChildAt(2);
        framesLabel.setText("Frames (" + frames.size() + "):");
    }

    private void loadTemplate(String type) {
        frames.clear();
        framesList.removeAllViews();
        clearLedSelection();

        switch (type) {
            case "wave":
                generateWaveTemplate();
                break;
            case "pulse":
                generatePulseTemplate();
                break;
            case "blink":
                generateBlinkTemplate();
                break;
            case "breathe":
                generateBreatheTemplate();
                break;
            case "random":
                generateRandomTemplate();
                break;
            case "allon":
                generateAllOnTemplate();
                break;
        }

        refreshFramesList();
        updateStatus();
        previewButton.setEnabled(true);
        saveButton.setEnabled(true);

        Toast.makeText(this, "Template loaded: " + type.toUpperCase() + " (15s, " + frames.size() + " frames)", Toast.LENGTH_LONG).show();
    }

    private void generateWaveTemplate() {
        int frameCount = 30;
        int ledsPerFrame = 2;

        for (int i = 0; i < frameCount; i++) {
            long timestamp = i * 500;

            int startZone = (i * ledsPerFrame) % LED_COUNT;
            int[] zones = new int[ledsPerFrame];
            for (int j = 0; j < ledsPerFrame; j++) {
                zones[j] = (startZone + j) % LED_COUNT;
            }

            frames.add(new FrameData(timestamp, zones, 4095, 400));
            // Update checkboxes for visual feedback
            for (int zone : zones) {
                selectedZones[zone] = true;
            }
        }
    }

    private void generatePulseTemplate() {
        int[] allZones = new int[LED_COUNT];
        for (int i = 0; i < LED_COUNT; i++) {
            allZones[i] = i;
        }

        for (int pulse = 0; pulse < 10; pulse++) {
            long baseTime = pulse * 1500;

            for (int step = 0; step < 5; step++) {
                long timestamp = baseTime + (step * 60);
                int brightness = 800 + (step * 650);
                frames.add(new FrameData(timestamp, allZones.clone(), brightness, 60));
            }

            frames.add(new FrameData(baseTime + 300, allZones.clone(), 4095, 400));

            for (int step = 0; step < 5; step++) {
                long timestamp = baseTime + 700 + (step * 60);
                int brightness = 4095 - (step * 650);
                frames.add(new FrameData(timestamp, allZones.clone(), brightness, 60));
            }
        }
        // Mark all as selected for visual feedback
        for (int i = 0; i < LED_COUNT; i++) selectedZones[i] = true;
    }

    private void generateBlinkTemplate() {
        int[] zonesEven = {0, 2, 4, 6};
        int[] zonesOdd = {1, 3, 5};

        for (int i = 0; i < 30; i++) {
            long timestamp = i * 500;

            int[] currentZones;
            if (i % 2 == 0) {
                currentZones = zonesEven;
            } else {
                currentZones = zonesOdd;
            }

            frames.add(new FrameData(timestamp, currentZones, 4095, 250));
        }
        // Mark all as selected for visual feedback
        for (int i = 0; i < LED_COUNT; i++) selectedZones[i] = true;
    }

    private void generateBreatheTemplate() {
        int[] allZones = new int[LED_COUNT];
        for (int i = 0; i < LED_COUNT; i++) {
            allZones[i] = i;
        }

        for (int breath = 0; breath < 5; breath++) {
            long baseTime = breath * 3000;

            // Fade in
            for (int step = 0; step < 10; step++) {
                long timestamp = baseTime + (step * 150);
                int brightness = 400 + (step * 370);
                frames.add(new FrameData(timestamp, allZones.clone(), brightness, 150));
            }

            // Hold
            frames.add(new FrameData(baseTime + 1500, allZones.clone(), 4095, 500));

            // Fade out
            for (int step = 0; step < 10; step++) {
                long timestamp = baseTime + 2000 + (step * 150);
                int brightness = 4095 - (step * 370);
                frames.add(new FrameData(timestamp, allZones.clone(), brightness, 150));
            }
        }
        // Mark all as selected for visual feedback
        for (int i = 0; i < LED_COUNT; i++) selectedZones[i] = true;
    }

    private void generateRandomTemplate() {
        java.util.Random rand = new java.util.Random();

        for (int i = 0; i < 40; i++) {
            long timestamp = i * 375;
            int zoneCount = rand.nextInt(LED_COUNT) + 1;
            int[] zones = new int[zoneCount];

            for (int j = 0; j < zoneCount; j++) {
                zones[j] = rand.nextInt(LED_COUNT);
            }

            int brightness = rand.nextInt(3000) + 1000;
            int duration = rand.nextInt(400) + 100;

            frames.add(new FrameData(timestamp, zones, brightness, duration));
        }
        // Mark all as selected for visual feedback
        for (int i = 0; i < LED_COUNT; i++) selectedZones[i] = true;
    }

    private void generateAllOnTemplate() {
        int[] allZones = new int[LED_COUNT];
        for (int i = 0; i < LED_COUNT; i++) {
            allZones[i] = i;
        }

        for (int i = 0; i < 20; i++) {
            long timestamp = i * 750;
            frames.add(new FrameData(timestamp, allZones.clone(), 4095, 500));
        }
        // Mark all as selected for visual feedback
        for (int i = 0; i < LED_COUNT; i++) selectedZones[i] = true;
    }

    private void previewPattern() {
        if (frames.isEmpty()) {
            Toast.makeText(this, "No frames to preview", Toast.LENGTH_SHORT).show();
            return;
        }

        isPreviewRunning = true;
        updatePreviewButtons();

        statusText.setText("Playing pattern on Glyphs...");

        new Thread(() -> {
            try {
                for (int i = 0; i < frames.size() && isPreviewRunning; i++) {
                    FrameData frame = frames.get(i);

                    int[] ledPattern = new int[LED_COUNT];
                    for (int zone : frame.zones) {
                        if (zone >= 0 && zone < LED_COUNT) {
                            ledPattern[zone] = frame.brightness;
                        }
                    }

                    final int[] pattern = ledPattern;
                    runOnUiThread(() -> AnimationManager.updateLedFrame(pattern));
                    Thread.sleep(frame.duration);
                }

                // Clear LEDs after preview
                runOnUiThread(() -> {
                    AnimationManager.clearLEDs();
                    statusText.setText("Preview complete. Frames: " + frames.size());
                });

            } catch (InterruptedException e) {
                Log.d(TAG, "Preview interrupted");
            } finally {
                isPreviewRunning = false;
                runOnUiThread(this::updatePreviewButtons);
            }
        }).start();
    }

    private void stopPreview() {
        isPreviewRunning = false;
        AnimationManager.clearLEDs();
        AnimationManager.clearLEDs();
        updatePreviewButtons();
        statusText.setText("Preview stopped. Frames: " + frames.size());
    }

    private void updatePreviewButtons() {
        previewButton.setEnabled(!frames.isEmpty() && !isPreviewRunning);
        stopPreviewButton.setEnabled(isPreviewRunning);
    }

    private void savePattern() {
        if (frames.isEmpty()) {
            Toast.makeText(this, "No frames to save", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Save Pattern");

        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setHint("pattern_name");
        builder.setView(input);

        builder.setPositiveButton("Save", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                Toast.makeText(this, "Please enter a name", Toast.LENGTH_SHORT).show();
                return;
            }

            // Add .glyphring extension if not present
            if (!name.endsWith(".glyphring")) {
                name += ".glyphring";
            }

            savePatternToFile(name);
        });
        builder.setNegativeButton("Cancel", null);
        builder.show();
    }

    private void savePatternToFile(String filename) {
        try {
            File ringtonesDir = new File(Environment.getExternalStorageDirectory(), "Glyph/Ringtones");
            if (!ringtonesDir.exists()) {
                ringtonesDir.mkdirs();
            }

            File file = new File(ringtonesDir, filename);

            // Get current ringtone for audio_file field
            Uri ringtoneUri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE);
            String audioFile = "";
            if (ringtoneUri != null) {
                audioFile = ringtoneUri.getPath();
            }

            // Calculate total duration
            long totalDuration = 0;
            for (FrameData frame : frames) {
                totalDuration = Math.max(totalDuration, frame.timestamp + frame.duration);
            }

            // Build JSON
            JSONObject json = new JSONObject();
            json.put("version", 1);
            json.put("audio_file", audioFile);
            json.put("duration", totalDuration);

            JSONArray framesArray = new JSONArray();
            for (FrameData frame : frames) {
                JSONObject frameJson = new JSONObject();
                frameJson.put("timestamp", frame.timestamp);
                frameJson.put("brightness", frame.brightness);
                frameJson.put("duration", frame.duration);

                JSONArray zonesArray = new JSONArray();
                for (int zone : frame.zones) {
                    zonesArray.put(zone);
                }
                frameJson.put("zones", zonesArray);

                framesArray.put(frameJson);
            }
            json.put("frames", framesArray);

            try (FileWriter writer = new FileWriter(file)) {
                writer.write(json.toString(4)); // Pretty print with 4-space indent
            }

            Toast.makeText(this, "Pattern saved to Glyph/Ringtones/" + filename, Toast.LENGTH_LONG).show();
            statusText.setText("Saved: " + filename + " (" + frames.size() + " frames, " + totalDuration + "ms)");

        } catch (Exception e) {
            Log.e(TAG, "Error saving pattern", e);
            Toast.makeText(this, "Error saving: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onDestroy() {
        stopPreview();
        super.onDestroy();
    }
}