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
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import co.aospa.glyph.Composer.GlyphComposerParser;
import co.aospa.glyph.Composer.GlyphPattern;
import co.aospa.glyph.Manager.SettingsManager;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.channels.FileChannel;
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
    private File currentRingtoneFile = null;
    private File currentPatternFile = null;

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
        title.setText("Apply Glyph Pattern");
        title.setTextSize(22);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setPadding(0, 0, 0, 20);

        statusText = new TextView(this);
        statusText.setText("Select a pattern to apply to your current ringtone");
        statusText.setTextSize(12);
        statusText.setPadding(0, 0, 0, 20);

        TextView ringtoneLabel = new TextView(this);
        ringtoneLabel.setText("Current Ringtone:");
        ringtoneLabel.setTextSize(16);
        ringtoneLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        ringtoneLabel.setPadding(0, 10, 0, 5);

        currentRingtoneText = new TextView(this);
        currentRingtoneText.setText("Loading...");
        currentRingtoneText.setTextSize(14);
        currentRingtoneText.setPadding(0, 0, 0, 20);

        TextView patternLabel = new TextView(this);
        patternLabel.setText("Current Glyph Pattern:");
        patternLabel.setTextSize(16);
        patternLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        patternLabel.setPadding(0, 10, 0, 5);

        currentPatternText = new TextView(this);
        currentPatternText.setText("Loading...");
        currentPatternText.setTextSize(14);
        currentPatternText.setPadding(0, 0, 0, 20);

        TextView availableLabel = new TextView(this);
        availableLabel.setText("Available Patterns (.glyphring files):");
        availableLabel.setTextSize(16);
        availableLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        availableLabel.setPadding(0, 10, 0, 5);

        patternListView = new ListView(this);
        patternListView.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        ViewGroup.LayoutParams lp = new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 400);
        patternListView.setLayoutParams(lp);

        selectPatternButton = new Button(this);
        selectPatternButton.setText("Apply Selected Pattern");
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
        Uri ringtoneUri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_RINGTONE);

        if (ringtoneUri != null) {
            String path = ringtoneUri.getPath();
            if (path != null) {
                currentRingtoneFile = new File(path);
                String ringtoneName = RingtoneManager.getRingtone(this, ringtoneUri).getTitle(this);
                currentRingtoneText.setText(ringtoneName);

                // Check for existing .glyphring file
                int lastDot = path.lastIndexOf('.');
                if (lastDot > 0) {
                    String basePath = path.substring(0, lastDot);
                    String glyphPath = basePath + ".glyphring";
                    File glyphFile = new File(glyphPath);

                    if (glyphFile.exists()) {
                        currentPatternFile = glyphFile;
                        GlyphPattern pattern = GlyphComposerParser.parseFromFile(glyphPath);
                        if (pattern != null) {
                            currentPatternText.setText(glyphFile.getName() + " (" +
                                    pattern.getFrames().size() + " frames, " +
                                    pattern.getDuration() + "ms)");
                        } else {
                            currentPatternText.setText(glyphFile.getName() + " (invalid)");
                        }
                    } else {
                        currentPatternText.setText("None (using fallback)");
                    }
                }
            }
        } else {
            currentRingtoneText.setText("No default ringtone set");
            currentPatternText.setText("N/A");
        }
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
            if (pattern != null) {
                patternNames.add(file.getName() + " (" + pattern.getFrames().size() +
                        " frames, " + pattern.getDuration() + "ms)");
            } else {
                patternNames.add(file.getName() + " (invalid)");
            }
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_single_choice, patternNames);
        patternListView.setAdapter(adapter);

        // Select current pattern if exists
        if (currentPatternFile != null) {
            for (int i = 0; i < patternFiles.size(); i++) {
                if (patternFiles.get(i).getAbsolutePath().equals(currentPatternFile.getAbsolutePath())) {
                    patternListView.setItemChecked(i, true);
                    patternListView.setSelection(i);
                    selectPatternButton.setEnabled(true);
                    break;
                }
            }
        }

        patternListView.setOnItemClickListener((parent, view, position, id) -> {
            selectPatternButton.setEnabled(true);
        });

        statusText.setText("Found " + patternFiles.size() + " pattern(s). Select one and tap Apply.");
    }

    private void applySelectedPattern() {
        int position = patternListView.getCheckedItemPosition();
        if (position == ListView.INVALID_POSITION) {
            Toast.makeText(this, "No pattern selected", Toast.LENGTH_SHORT).show();
            return;
        }

        File selectedPattern = patternFiles.get(position);

        if (currentRingtoneFile == null || !currentRingtoneFile.exists()) {
            Toast.makeText(this, "No current ringtone file found", Toast.LENGTH_SHORT).show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Apply Pattern")
                .setMessage("Apply '" + selectedPattern.getName() + "' to your current ringtone?\n" +
                        "This will copy the pattern file to match your ringtone.")
                .setPositiveButton("Apply", (dialog, which) -> {
                    copyPatternToRingtone(selectedPattern, currentRingtoneFile);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void copyPatternToRingtone(File sourcePattern, File ringtoneFile) {
        try {
            String ringtonePath = ringtoneFile.getAbsolutePath();
            int lastDot = ringtonePath.lastIndexOf('.');
            if (lastDot <= 0) {
                Toast.makeText(this, "Invalid ringtone file", Toast.LENGTH_SHORT).show();
                return;
            }

            String targetPath = ringtonePath.substring(0, lastDot) + ".glyphring";
            File targetFile = new File(targetPath);

            // Copy file
            try (FileInputStream fis = new FileInputStream(sourcePattern);
                 FileOutputStream fos = new FileOutputStream(targetFile);
                 FileChannel inChannel = fis.getChannel();
                 FileChannel outChannel = fos.getChannel()) {
                inChannel.transferTo(0, inChannel.size(), outChannel);
            }

            currentPatternFile = targetFile;
            GlyphPattern pattern = GlyphComposerParser.parseFromFile(targetPath);
            if (pattern != null) {
                currentPatternText.setText(targetFile.getName() + " (" +
                        pattern.getFrames().size() + " frames, " +
                        pattern.getDuration() + "ms)");
            }

            Toast.makeText(this, "Pattern applied successfully!", Toast.LENGTH_LONG).show();
            statusText.setText("Pattern '" + sourcePattern.getName() + "' applied to ringtone.");

        } catch (Exception e) {
            Log.e(TAG, "Error copying pattern", e);
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}