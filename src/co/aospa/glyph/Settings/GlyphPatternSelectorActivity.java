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
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import co.aospa.glyph.R;

import co.aospa.glyph.Composer.GlyphComposerParser;
import co.aospa.glyph.Composer.GlyphPattern;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class GlyphPatternSelectorActivity extends Activity {

    private static final String TAG = "GlyphPatternSelector";

    private TextView statusText;
    private TextView currentRingtoneText;
    private TextView currentPatternText;
    private ListView patternListView;
    private Button selectPatternButton;

    private List<File> patternFiles = new ArrayList<>();
    private Uri currentRingtoneUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scrollView = createLayout();
        setContentView(scrollView);

        loadCurrentRingtone();
        scanPatterns();
    }

    private ScrollView createLayout() {
        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);

        LinearLayout mainLayout = new LinearLayout(this);
        mainLayout.setOrientation(LinearLayout.VERTICAL);
        mainLayout.setPadding(40, 100, 40, 40);

        TextView title = new TextView(this);
        title.setText(R.string.glyph_settings_composer_apply_title);
        title.setTextSize(22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setPadding(0, 0, 0, 20);

        statusText = new TextView(this);
        statusText.setText(R.string.composer_selector_scanning);
        statusText.setTextSize(12);
        statusText.setPadding(0, 0, 0, 20);

        TextView ringtoneLabel = new TextView(this);
        ringtoneLabel.setText("Ringtone");
        ringtoneLabel.setTextSize(16);
        ringtoneLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        ringtoneLabel.setPadding(0, 10, 0, 5);

        currentRingtoneText = new TextView(this);
        currentRingtoneText.setText("Loading...");
        currentRingtoneText.setTextSize(14);
        currentRingtoneText.setPadding(0, 0, 0, 20);

        TextView patternLabel = new TextView(this);
        patternLabel.setText("Current Pattern");
        patternLabel.setTextSize(16);
        patternLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        patternLabel.setPadding(0, 10, 0, 5);

        currentPatternText = new TextView(this);
        currentPatternText.setText("Loading...");
        currentPatternText.setTextSize(14);
        currentPatternText.setPadding(0, 0, 0, 20);

        TextView availableLabel = new TextView(this);
        availableLabel.setText(R.string.composer_selector_available);
        availableLabel.setTextSize(16);
        availableLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        availableLabel.setPadding(0, 10, 0, 5);

        patternListView = new ListView(this);
        patternListView.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 400);
        patternListView.setLayoutParams(lp);

        selectPatternButton = new Button(this);
        selectPatternButton.setText(R.string.composer_selector_apply);
        selectPatternButton.setEnabled(false);
        selectPatternButton.setOnClickListener(v -> applySelectedPattern());

        mainLayout.addView(title);
        mainLayout.addView(statusText);
        mainLayout.addView(ringtoneLabel);
        mainLayout.addView(currentRingtoneText);
        mainLayout.addView(patternLabel);
        mainLayout.addView(currentPatternText);
        mainLayout.addView(availableLabel);
        mainLayout.addView(patternListView);
        mainLayout.addView(selectPatternButton);

        scrollView.addView(mainLayout);
        return scrollView;
    }

    private void loadCurrentRingtone() {
        currentRingtoneUri = RingtoneManager.getActualDefaultRingtoneUri(
                this, RingtoneManager.TYPE_RINGTONE);
        if (currentRingtoneUri == null) {
            currentRingtoneText.setText(R.string.composer_selector_no_ringtone);
            currentPatternText.setText("N/A");
            selectPatternButton.setEnabled(false);
            return;
        }

        try {
            currentRingtoneText.setText(Ringtone.getTitle(this, currentRingtoneUri, false, false));
        } catch (RuntimeException e) {
            Log.w(TAG, "Could not read ringtone title", e);
            currentRingtoneText.setText("Unavailable ringtone");
        }

        GlyphPattern pattern = GlyphComposerParser.getPatternForRingtone(this, currentRingtoneUri);
        currentPatternText.setText(pattern == null ? "None (fallback)"
                : pattern.getFrames().size() + " frames · " + pattern.getDuration() + "ms");
    }

    private void scanPatterns() {
        patternFiles.clear();

        // Scan Glyph/Ringtones directory
        File ringtonesDir = new File(Environment.getExternalStorageDirectory(), "Glyph/Ringtones");
        if (!ringtonesDir.exists()) {
            ringtonesDir.mkdirs();
        }

        File[] files = ringtonesDir.listFiles((dir, name) -> name.endsWith(".glyphring"));
        if (files != null) {
            for (File file : files) {
                patternFiles.add(file);
            }
        }

        // Also scan Glyph/Notifications and Glyph/Call directories
        String[] dirs = {"Glyph/Notifications", "Glyph/Call"};
        for (String dirName : dirs) {
            File dir = new File(Environment.getExternalStorageDirectory(), dirName);
            if (dir.exists()) {
                File[] dirFiles = dir.listFiles((d, name) -> name.endsWith(".glyphring"));
                if (dirFiles != null) {
                    for (File file : dirFiles) {
                        patternFiles.add(file);
                    }
                }
            }
        }

        // Sort by name
        patternFiles.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));

        // Create adapter
        List<String> patternNames = new ArrayList<>();
        for (File file : patternFiles) {
            GlyphPattern pattern = GlyphComposerParser.parseFromFile(file.getAbsolutePath());
            if (GlyphComposerParser.isValid(pattern)) {
                patternNames.add(file.getName() + " (" + pattern.getFrames().size() +
                        " frames, " + pattern.getDuration() + "ms)");
            } else {
                patternNames.add(file.getName() + " (invalid)");
            }
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_single_choice, patternNames);
        patternListView.setAdapter(adapter);

        patternListView.setOnItemClickListener((parent, view, position, id) -> {
            selectPatternButton.setEnabled(currentRingtoneUri != null);
        });

        int count = patternFiles.size();
        statusText.setText(count + (count == 1 ? " pattern" : " patterns") + " in Glyph/{Ringtones,Notifications,Call}");
    }

    private void applySelectedPattern() {
        int position = patternListView.getCheckedItemPosition();
        if (position == ListView.INVALID_POSITION) {
            Toast.makeText(this, R.string.composer_selector_no_selection, Toast.LENGTH_SHORT).show();
            return;
        }

        File selectedPattern = patternFiles.get(position);

        if (currentRingtoneUri == null) {
            Toast.makeText(this, R.string.composer_selector_no_ringtone, Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle(R.string.composer_selector_apply)
                .setMessage("Use '" + selectedPattern.getName() + "' for your current ringtone?")
                .setPositiveButton("Apply", (dialog, which) -> {
                    applyPatternToRingtone(selectedPattern);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void applyPatternToRingtone(File sourcePattern) {
        try {
            if (!currentRingtoneUri.equals(RingtoneManager.getActualDefaultRingtoneUri(
                    this, RingtoneManager.TYPE_RINGTONE))) {
                loadCurrentRingtone();
                Toast.makeText(this, R.string.composer_selector_ringtone_changed, Toast.LENGTH_LONG).show();
                return;
            }

            GlyphComposerParser.applyPatternToRingtone(this, currentRingtoneUri, sourcePattern);
            loadCurrentRingtone();

            Toast.makeText(this, R.string.composer_selector_applied, Toast.LENGTH_SHORT).show();
            statusText.setText("Using '" + sourcePattern.getName() + "'");

        } catch (Exception e) {
            Log.e(TAG, "Error applying pattern", e);
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
