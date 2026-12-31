package com.winterfarmer.mysofalizer;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Html;
import android.text.method.LinkMovementMethod;
import android.util.Log;
import android.util.TypedValue;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {

    private static final int REQ_PICK_VIDEO = 101;
    private static final int REQ_PICK_SOFA = 102;
    private static final int REQ_PICK_EQ = 103;
    private static final int REQ_PICK_DIR = 104;

    private static final String HRTF_BASE_URL =
            "https://raw.githubusercontent.com/WinterFarmer/My-SofaLizeR-HRTF/main/";
    private static final String GITHUB_ISSUES_URL =
            "https://github.com/WinterFarmer/My-SofaLizeR/issues";

    // Output modes
    private static final String OUTPUT_NONE = "";
    private static final String OUTPUT_MKV = "mkv";
    private static final String OUTPUT_FLAC = "flac";
    private static final String OUTPUT_WAV = "wav";

    // Custom EQ modes
    private static final String EQ_UNSET = "";
    private static final String EQ_OFF = "off";
    private static final String EQ_CUSTOM = "custom";

    // HRTF preset keys
    private static final String HRTF_UNSET = "";
    private static final String HRTF_CUSTOM = "custom";

    private static class HrtfPreset {
        final String key;
        final int labelResId;
        final String fileName;
        final String sizeLabel;

        HrtfPreset(String key, int labelResId, String fileName, String sizeLabel) {
            this.key = key;
            this.labelResId = labelResId;
            this.fileName = fileName;
            this.sizeLabel = sizeLabel;
        }
    }

    private static final HrtfPreset[] HRTF_PRESETS = new HrtfPreset[]{
            new HrtfPreset("aachen_iem", R.string.hrtf_aachen_iem, "Aachen_IEM_MRT01.sofa", "8.0 MB"),
            new HrtfPreset("ari_headphone", R.string.hrtf_ari_headphone, "ari_headphone.sofa", "2.8 MB"),
            new HrtfPreset("ari_iem", R.string.hrtf_ari_iem, "ari_iem.sofa", "2.8 MB"),
            new HrtfPreset("ircam_bili_iem", R.string.hrtf_ircam_bili_iem, "IRCAM_BiLi_IEM_IRC_1101_R_HRIR_96000.sofa", "11.1 MB"),
            new HrtfPreset("kemar_headphone", R.string.hrtf_kemar_headphone, "kemar_headphone.sofa", "1.1 MB"),
            new HrtfPreset("kemar_iem", R.string.hrtf_kemar_iem, "kemar_iem.sofa", "5.1 MB"),
            new HrtfPreset("sadie_ii_iem", R.string.hrtf_sadie_ii_iem, "sadie_ii_iem.sofa", "11.1 MB")
    };

    private static class HrtfRowHolder {
        final View row;
        final TextView tvLabel;
        final View layoutDownload;
        final TextView tvSize;
        final View layoutProgress;
        final TextView tvProgress;
        final ImageView ivCheck;

        HrtfRowHolder(View row) {
            this.row = row;
            this.tvLabel = row.findViewById(R.id.tvOptionLabel);
            this.layoutDownload = row.findViewById(R.id.layoutOptionDownload);
            this.tvSize = row.findViewById(R.id.tvOptionSize);
            this.layoutProgress = row.findViewById(R.id.layoutOptionProgress);
            this.tvProgress = row.findViewById(R.id.tvOptionProgress);
            this.ivCheck = row.findViewById(R.id.ivOptionCheck);
        }
    }

    private static class ModalOption {
        final String key;
        final String label;
        final int iconResId;

        ModalOption(String key, String label, int iconResId) {
            this.key = key;
            this.label = label;
            this.iconResId = iconResId;
        }
    }

    private interface OnModalOptionSelected {
        void onSelected(ModalOption option);
    }

    // Video Picker Views
    private View layoutVideoEmpty;
    private View layoutVideoSelected;
    private View frameThumbnail;
    private ImageView ivVideoThumbnail;
    private TextView tvVideoDuration;
    private TextView tvVideoName;
    private TextView tvVideoAudioMeta;
    private TextView tvAudioBadge;

    // Configuration Card Views
    private TextView tvHrtfValue;
    private TextView tvEqValue;
    private TextView tvOutputValue;
    private TextView tvOutputDir;
    private RenderGlowButton btnStartRender;

    // State
    private String selectedVideoPath = "";
    private String selectedHrtfKey = HRTF_UNSET;
    private String selectedSofaPath = "";
    private String selectedEqMode = EQ_UNSET;
    private String selectedEqPath = "";
    private String selectedOutputMode = OUTPUT_NONE;
    private String outputDirPath = "/storage/emulated/0/Music/";
    private long totalDurationMs = 0;

    private final AtomicInteger probeGeneration = new AtomicInteger(0);

    // On-demand HRTF download state
    private final Map<String, Integer> activeDownloadProgress = new ConcurrentHashMap<>();
    private final Map<String, HrtfRowHolder> activeHrtfRowHolders = new HashMap<>();
    private Dialog currentHrtfDialog = null;

    // Render dialog & process state
    private AlertDialog progressDialog;
    private ProgressBar progressBar;
    private TextView tvProgressPercent;
    private TextView tvProgressStatus;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Process ffmpegProcess;
    private volatile boolean isRendering = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        try {
            setContentView(R.layout.activity_main);

            checkStoragePermission();
            initViews();
            setupEvents();
        } catch (Throwable t) {
            Log.e("MySofaLizeR", "Crash in MainActivity.onCreate", t);
            showCrashDebugDialog(t);
        }
    }

    private void showCrashDebugDialog(Throwable t) {
        final String stackTrace = Log.getStackTraceString(t);
        ScrollView scrollView = new ScrollView(this);
        int pad = Math.round(16f * getResources().getDisplayMetrics().density);
        scrollView.setPadding(pad, pad, pad, pad);

        TextView tvTrace = new TextView(this);
        tvTrace.setText(stackTrace);
        tvTrace.setTextSize(11f);
        tvTrace.setTypeface(Typeface.MONOSPACE);
        tvTrace.setTextIsSelectable(true);
        scrollView.addView(tvTrace);

        new AlertDialog.Builder(this)
                .setTitle("Startup Error (Debug)")
                .setView(scrollView)
                .setCancelable(false)
                .setPositiveButton("Copy", (dialog, which) -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null) {
                        cm.setPrimaryClip(ClipData.newPlainText("MySofaLizeR Crash", stackTrace));
                        Toast.makeText(this, "Stacktrace copied", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", (dialog, which) -> finish())
                .show();
    }

    private void checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Intent fallback = new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
                    startActivity(fallback);
                }
            }
        }
    }

    private void initViews() {
        layoutVideoEmpty = findViewById(R.id.layoutVideoEmpty);
        layoutVideoSelected = findViewById(R.id.layoutVideoSelected);
        frameThumbnail = findViewById(R.id.frameThumbnail);
        ivVideoThumbnail = findViewById(R.id.ivVideoThumbnail);
        tvVideoDuration = findViewById(R.id.tvVideoDuration);
        tvVideoName = findViewById(R.id.tvVideoName);
        tvVideoAudioMeta = findViewById(R.id.tvVideoAudioMeta);
        tvAudioBadge = findViewById(R.id.tvAudioBadge);

        tvHrtfValue = findViewById(R.id.tvHrtfValue);
        tvEqValue = findViewById(R.id.tvEqValue);
        tvOutputValue = findViewById(R.id.tvOutputValue);
        tvOutputDir = findViewById(R.id.tvOutputDir);
        tvOutputDir.setText(outputDirPath);
        btnStartRender = findViewById(R.id.btnStartRender);
        updateStartRenderButtonState();

        // Apply subtle 45-degree diagonal checkerboard background to Empty Video Card
        layoutVideoEmpty.setBackground(new CheckerboardDrawable(this));

        // Clip video thumbnail container to rounded 8dp corners
        final float radiusPx = 8f * getResources().getDisplayMetrics().density;
        frameThumbnail.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radiusPx);
            }
        });
        frameThumbnail.setClipToOutline(true);
    }

    private void setupEvents() {
        View.OnClickListener pickVideoListener = v -> openFilePicker("video/*", REQ_PICK_VIDEO);
        layoutVideoEmpty.setOnClickListener(pickVideoListener);
        findViewById(R.id.btnAddMovie).setOnClickListener(pickVideoListener);
        findViewById(R.id.btnEditVideo).setOnClickListener(pickVideoListener);

        findViewById(R.id.rowHrtfProfile).setOnClickListener(v -> showHrtfModal());
        findViewById(R.id.rowCustomEq).setOnClickListener(v -> showCustomEqModal());
        findViewById(R.id.rowOutput).setOnClickListener(v -> showOutputModal());

        View.OnClickListener pickDirListener = v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            startActivityForResult(intent, REQ_PICK_DIR);
        };
        findViewById(R.id.btnPickFolder).setOnClickListener(pickDirListener);
        findViewById(R.id.boxOutputDir).setOnClickListener(pickDirListener);

        btnStartRender.setOnClickListener(v -> startRealRendering());
        findViewById(R.id.btnReset).setOnClickListener(v -> resetAllSettings());
        findViewById(R.id.btnGithubIssues).setOnClickListener(v -> openGithubIssues());
    }

    private void resetAllSettings() {
        probeGeneration.incrementAndGet();

        selectedVideoPath = "";
        totalDurationMs = 0;
        ivVideoThumbnail.setImageDrawable(null);
        tvVideoDuration.setText("");
        tvVideoName.setText("");
        tvVideoAudioMeta.setText("");
        tvAudioBadge.setText("");
        tvAudioBadge.setVisibility(View.GONE);
        layoutVideoSelected.setVisibility(View.GONE);
        layoutVideoEmpty.setVisibility(View.VISIBLE);

        selectedHrtfKey = HRTF_UNSET;
        selectedSofaPath = "";
        tvHrtfValue.setText("");

        selectedEqMode = EQ_UNSET;
        selectedEqPath = "";
        tvEqValue.setText("");

        selectedOutputMode = OUTPUT_NONE;
        tvOutputValue.setText("");

        updateStartRenderButtonState();
        Toast.makeText(this, R.string.toast_reset, Toast.LENGTH_SHORT).show();
    }

    private boolean isRenderReady() {
        return !selectedVideoPath.isEmpty()
                && !selectedHrtfKey.isEmpty()
                && !selectedSofaPath.isEmpty()
                && new File(selectedSofaPath).exists()
                && !OUTPUT_NONE.equals(selectedOutputMode);
    }

    private void updateStartRenderButtonState() {
        if (btnStartRender == null) return;
        btnStartRender.setReady(isRenderReady());
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStartRenderButtonState();
    }

    private void openGithubIssues() {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_ISSUES_URL));
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.toast_error, e.getMessage()), Toast.LENGTH_SHORT).show();
        }
    }

    // -------------------------------------------------------------------------
    // Modal 1: HRTF Profile (On-Demand Download, Inline Progress & Long-Press Delete)
    // -------------------------------------------------------------------------

    private File getLocalHrtfFile(HrtfPreset preset) {
        File hrtfDir = new File(getFilesDir(), "hrtf");
        return new File(hrtfDir, preset.fileName);
    }

    private boolean isPresetDownloaded(HrtfPreset preset) {
        File f = getLocalHrtfFile(preset);
        return f.exists() && f.length() > 0;
    }

    private void showHrtfModal() {
        Dialog dialog = new Dialog(this, R.style.ModalDialogTheme);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_modal_options, null);
        dialog.setContentView(view);
        dialog.setCanceledOnTouchOutside(true);

        TextView tvTitle = view.findViewById(R.id.tvModalTitle);
        ImageButton btnClose = view.findViewById(R.id.btnModalClose);
        LinearLayout container = view.findViewById(R.id.containerModalOptions);
        View layoutFooter = view.findViewById(R.id.layoutModalFooter);
        TextView tvFooter = view.findViewById(R.id.tvModalFooter);

        tvTitle.setText(R.string.modal_hrtf_title);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        activeHrtfRowHolders.clear();
        currentHrtfDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (currentHrtfDialog == dialog) {
                currentHrtfDialog = null;
                activeHrtfRowHolders.clear();
            }
        });

        LayoutInflater inflater = LayoutInflater.from(this);
        int dividerColor = getResources().getColor(R.color.divider_subtle, getTheme());
        int dividerHeightPx = Math.max(1, Math.round(getResources().getDisplayMetrics().density));

        // 7 On-Demand Built-In Presets
        for (HrtfPreset preset : HRTF_PRESETS) {
            View row = inflater.inflate(R.layout.item_modal_option, container, false);
            HrtfRowHolder holder = new HrtfRowHolder(row);
            holder.tvLabel.setText(preset.labelResId);
            activeHrtfRowHolders.put(preset.key, holder);

            bindHrtfRowState(preset, holder);

            row.setOnClickListener(v -> {
                // Prevent double-click while downloading
                if (activeDownloadProgress.containsKey(preset.key)) {
                    return;
                }
                if (isPresetDownloaded(preset)) {
                    selectDownloadedPreset(preset, dialog);
                } else {
                    startPresetDownload(preset);
                }
            });

            row.setOnLongClickListener(v -> {
                if (activeDownloadProgress.containsKey(preset.key)) {
                    return true;
                }
                if (isPresetDownloaded(preset)) {
                    showDeleteLocalHrtfDialog(preset);
                    return true;
                }
                return false;
            });

            container.addView(row);

            View divider = new View(this);
            divider.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dividerHeightPx));
            divider.setBackgroundColor(dividerColor);
            container.addView(divider);
        }

        // 8th Option: Custom (choose file)
        View customRow = inflater.inflate(R.layout.item_modal_option, container, false);
        ImageView ivCustomIcon = customRow.findViewById(R.id.ivOptionIcon);
        TextView tvCustomLabel = customRow.findViewById(R.id.tvOptionLabel);
        ImageView ivCustomCheck = customRow.findViewById(R.id.ivOptionCheck);

        ivCustomIcon.setImageResource(R.drawable.ic_folder);
        ivCustomIcon.setVisibility(View.VISIBLE);
        tvCustomLabel.setText(R.string.hrtf_custom_choose);

        if (HRTF_CUSTOM.equals(selectedHrtfKey)) {
            customRow.setBackgroundResource(R.drawable.bg_modal_item_selected);
            tvCustomLabel.setTextColor(getResources().getColor(R.color.text_primary, getTheme()));
            ivCustomCheck.setVisibility(View.VISIBLE);
        } else {
            ivCustomCheck.setVisibility(View.GONE);
        }

        customRow.setOnClickListener(v -> {
            dialog.dismiss();
            openFilePicker("*/*", REQ_PICK_SOFA);
        });
        container.addView(customRow);

        // Footer with clickable link to sofaconventions.org
        layoutFooter.setVisibility(View.VISIBLE);
        tvFooter.setText(Html.fromHtml(getString(R.string.hrtf_footer_html), Html.FROM_HTML_MODE_LEGACY));
        tvFooter.setMovementMethod(LinkMovementMethod.getInstance());

        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void bindHrtfRowState(HrtfPreset preset, HrtfRowHolder holder) {
        if (holder == null) return;

        Integer progress = activeDownloadProgress.get(preset.key);
        boolean downloaded = isPresetDownloaded(preset);
        boolean isSelected = downloaded && preset.key.equals(selectedHrtfKey);

        if (isSelected) {
            holder.row.setBackgroundResource(R.drawable.bg_modal_item_selected);
            holder.tvLabel.setTextColor(getResources().getColor(R.color.text_primary, getTheme()));
        } else {
            setSelectableItemBackground(holder.row);
            holder.tvLabel.setTextColor(getResources().getColor(R.color.text_option, getTheme()));
        }

        if (progress != null) {
            // Downloading state: orange spinner + percentage
            holder.layoutDownload.setVisibility(View.GONE);
            holder.ivCheck.setVisibility(View.GONE);
            holder.layoutProgress.setVisibility(View.VISIBLE);
            holder.tvProgress.setText(progress + "%");
        } else if (downloaded) {
            // Downloaded state: hide size & download icon; show check if active
            holder.layoutDownload.setVisibility(View.GONE);
            holder.layoutProgress.setVisibility(View.GONE);
            holder.ivCheck.setVisibility(isSelected ? View.VISIBLE : View.GONE);
        } else {
            // Not downloaded state: size + muted download arrow
            holder.layoutProgress.setVisibility(View.GONE);
            holder.ivCheck.setVisibility(View.GONE);
            holder.tvSize.setText(preset.sizeLabel);
            holder.layoutDownload.setVisibility(View.VISIBLE);
        }
    }

    private void setSelectableItemBackground(View v) {
        TypedValue outValue = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)) {
            v.setBackgroundResource(outValue.resourceId);
        } else {
            v.setBackgroundResource(0);
        }
    }

    private void selectDownloadedPreset(HrtfPreset preset, Dialog dialogToDismiss) {
        File localFile = getLocalHrtfFile(preset);
        selectedHrtfKey = preset.key;
        selectedSofaPath = localFile.getAbsolutePath();
        tvHrtfValue.setText(getString(preset.labelResId));
        updateStartRenderButtonState();

        if (dialogToDismiss != null && dialogToDismiss.isShowing()) {
            dialogToDismiss.dismiss();
        }
    }

    private void startPresetDownload(HrtfPreset preset) {
        if (activeDownloadProgress.putIfAbsent(preset.key, 0) != null) {
            return;
        }
        HrtfRowHolder initialHolder = activeHrtfRowHolders.get(preset.key);
        bindHrtfRowState(preset, initialHolder);

        new Thread(() -> {
            File hrtfDir = new File(getFilesDir(), "hrtf");
            if (!hrtfDir.exists() && !hrtfDir.mkdirs()) {
                onPresetDownloadFailed(preset);
                return;
            }
            File finalFile = new File(hrtfDir, preset.fileName);
            File tmpFile = new File(hrtfDir, preset.fileName + ".tmp");
            HttpURLConnection conn = null;

            try {
                URL url = new URL(HRTF_BASE_URL + preset.fileName);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                conn.setRequestMethod("GET");

                int code = conn.getResponseCode();
                if (code != HttpURLConnection.HTTP_OK) {
                    throw new IOException("HTTP " + code);
                }

                long totalBytes = conn.getContentLengthLong();
                long downloadedBytes = 0;
                int lastPercent = 0;

                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(tmpFile)) {
                    byte[] buffer = new byte[16384];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                        downloadedBytes += read;
                        if (totalBytes > 0) {
                            int pct = (int) ((downloadedBytes * 100L) / totalBytes);
                            if (pct > 100) pct = 100;
                            if (pct != lastPercent) {
                                lastPercent = pct;
                                activeDownloadProgress.put(preset.key, pct);
                                final int uiPct = pct;
                                handler.post(() -> {
                                    HrtfRowHolder h = activeHrtfRowHolders.get(preset.key);
                                    if (h != null) {
                                        h.tvProgress.setText(uiPct + "%");
                                    }
                                });
                            }
                        }
                    }
                    out.flush();
                }

                if (tmpFile.length() <= 0) {
                    throw new IOException("Empty download");
                }
                if (finalFile.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    finalFile.delete();
                }
                if (!tmpFile.renameTo(finalFile)) {
                    throw new IOException("Failed to rename temporary SOFA file");
                }

                activeDownloadProgress.remove(preset.key);
                handler.post(() -> {
                    selectedHrtfKey = preset.key;
                    selectedSofaPath = finalFile.getAbsolutePath();
                    tvHrtfValue.setText(getString(preset.labelResId));
                    updateStartRenderButtonState();

                    HrtfRowHolder h = activeHrtfRowHolders.get(preset.key);
                    bindHrtfRowState(preset, h);

                    if (currentHrtfDialog != null && currentHrtfDialog.isShowing()) {
                        currentHrtfDialog.dismiss();
                    }
                });
            } catch (Exception e) {
                Log.e("MySofaLizeR", "HRTF download failed: " + preset.fileName, e);
                if (tmpFile.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    tmpFile.delete();
                }
                onPresetDownloadFailed(preset);
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }).start();
    }

    private void onPresetDownloadFailed(HrtfPreset preset) {
        activeDownloadProgress.remove(preset.key);
        handler.post(() -> {
            HrtfRowHolder h = activeHrtfRowHolders.get(preset.key);
            bindHrtfRowState(preset, h);
            Toast.makeText(this, R.string.toast_hrtf_download_failed, Toast.LENGTH_SHORT).show();
        });
    }

    private void showDeleteLocalHrtfDialog(HrtfPreset preset) {
        String label = getString(preset.labelResId);
        new AlertDialog.Builder(this)
                .setTitle(R.string.dialog_delete_hrtf_title)
                .setMessage(getString(R.string.dialog_delete_hrtf_message, label, preset.sizeLabel))
                .setPositiveButton(R.string.btn_delete, (d, which) -> {
                    File localFile = getLocalHrtfFile(preset);
                    if (localFile.exists()) {
                        //noinspection ResultOfMethodCallIgnored
                        localFile.delete();
                    }
                    if (preset.key.equals(selectedHrtfKey)) {
                        selectedHrtfKey = HRTF_UNSET;
                        selectedSofaPath = "";
                        tvHrtfValue.setText("");
                        updateStartRenderButtonState();
                    }
                    HrtfRowHolder h = activeHrtfRowHolders.get(preset.key);
                    bindHrtfRowState(preset, h);
                    Toast.makeText(this, getString(R.string.toast_hrtf_deleted, label), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.btn_cancel, null)
                .show();
    }

    // -------------------------------------------------------------------------
    // Modal 2 & 3: Custom EQ & Output
    // -------------------------------------------------------------------------

    private void showCustomEqModal() {
        List<ModalOption> options = new ArrayList<>();
        options.add(new ModalOption(EQ_OFF, getString(R.string.eq_off), 0));
        options.add(new ModalOption(EQ_CUSTOM, getString(R.string.eq_choose_file), R.drawable.ic_file_txt));

        showOptionModal(
                R.string.modal_eq_title,
                options,
                selectedEqMode,
                R.string.eq_footer_html,
                option -> {
                    if (EQ_OFF.equals(option.key)) {
                        selectedEqMode = EQ_OFF;
                        selectedEqPath = "";
                        tvEqValue.setText(getString(R.string.eq_off));
                    } else if (EQ_CUSTOM.equals(option.key)) {
                        openFilePicker("text/plain", REQ_PICK_EQ);
                    }
                }
        );
    }

    private void showOutputModal() {
        List<ModalOption> options = new ArrayList<>();
        options.add(new ModalOption(OUTPUT_MKV, getString(R.string.output_mux_mkv), 0));
        options.add(new ModalOption(OUTPUT_FLAC, getString(R.string.output_separate_flac), 0));
        options.add(new ModalOption(OUTPUT_WAV, getString(R.string.output_separate_wav), 0));

        showOptionModal(
                R.string.modal_output_title,
                options,
                selectedOutputMode,
                0,
                option -> {
                    selectedOutputMode = option.key;
                    tvOutputValue.setText(option.label);
                    updateStartRenderButtonState();
                }
        );
    }

    private void showOptionModal(
            int titleResId,
            List<ModalOption> options,
            String activeKey,
            int footerHtmlResId,
            OnModalOptionSelected callback
    ) {
        Dialog dialog = new Dialog(this, R.style.ModalDialogTheme);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_modal_options, null);
        dialog.setContentView(view);
        dialog.setCanceledOnTouchOutside(true);

        TextView tvTitle = view.findViewById(R.id.tvModalTitle);
        ImageButton btnClose = view.findViewById(R.id.btnModalClose);
        LinearLayout container = view.findViewById(R.id.containerModalOptions);
        View layoutFooter = view.findViewById(R.id.layoutModalFooter);
        TextView tvFooter = view.findViewById(R.id.tvModalFooter);

        tvTitle.setText(titleResId);
        btnClose.setOnClickListener(v -> dialog.dismiss());

        LayoutInflater inflater = LayoutInflater.from(this);
        int dividerColor = getResources().getColor(R.color.divider_subtle, getTheme());
        int dividerHeightPx = Math.max(1, Math.round(getResources().getDisplayMetrics().density));

        for (int i = 0; i < options.size(); i++) {
            final ModalOption opt = options.get(i);
            View row = inflater.inflate(R.layout.item_modal_option, container, false);
            ImageView ivIcon = row.findViewById(R.id.ivOptionIcon);
            TextView tvLabel = row.findViewById(R.id.tvOptionLabel);
            ImageView ivCheck = row.findViewById(R.id.ivOptionCheck);

            tvLabel.setText(opt.label);
            if (opt.iconResId != 0) {
                ivIcon.setImageResource(opt.iconResId);
                ivIcon.setVisibility(View.VISIBLE);
            } else {
                ivIcon.setVisibility(View.GONE);
            }

            boolean isSelected = activeKey != null && !activeKey.isEmpty() && activeKey.equals(opt.key);
            if (isSelected) {
                row.setBackgroundResource(R.drawable.bg_modal_item_selected);
                tvLabel.setTextColor(getResources().getColor(R.color.text_primary, getTheme()));
                ivCheck.setVisibility(View.VISIBLE);
            } else {
                ivCheck.setVisibility(View.GONE);
            }

            row.setOnClickListener(v -> {
                dialog.dismiss();
                callback.onSelected(opt);
            });

            container.addView(row);

            if (i < options.size() - 1) {
                View divider = new View(this);
                divider.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dividerHeightPx));
                divider.setBackgroundColor(dividerColor);
                container.addView(divider);
            }
        }

        if (footerHtmlResId != 0) {
            layoutFooter.setVisibility(View.VISIBLE);
            tvFooter.setText(Html.fromHtml(getString(footerHtmlResId), Html.FROM_HTML_MODE_LEGACY));
            tvFooter.setMovementMethod(LinkMovementMethod.getInstance());
        } else {
            layoutFooter.setVisibility(View.GONE);
        }

        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.88f);
            window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    // -------------------------------------------------------------------------
    // File Pickers & Background Video Metadata / Audio Probing
    // -------------------------------------------------------------------------

    private void openFilePicker(String mimeType, int reqCode) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.setType(mimeType);
        startActivityForResult(Intent.createChooser(intent, getString(R.string.picker_choose_file)), reqCode);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();

            if (requestCode == REQ_PICK_VIDEO) {
                selectedVideoPath = uriToActualPath(uri);
                onVideoSelected(selectedVideoPath);
            } else if (requestCode == REQ_PICK_SOFA) {
                selectedSofaPath = uriToActualPath(uri);
                selectedHrtfKey = HRTF_CUSTOM;
                tvHrtfValue.setText(new File(selectedSofaPath).getName());
                updateStartRenderButtonState();
            } else if (requestCode == REQ_PICK_EQ) {
                selectedEqPath = uriToActualPath(uri);
                selectedEqMode = EQ_CUSTOM;
                tvEqValue.setText(new File(selectedEqPath).getName());
            } else if (requestCode == REQ_PICK_DIR) {
                outputDirPath = uriToActualPath(uri);
                if (!outputDirPath.endsWith("/")) outputDirPath += "/";
                tvOutputDir.setText(outputDirPath);
            }
        }
    }

    private void onVideoSelected(String videoPath) {
        final int gen = probeGeneration.incrementAndGet();
        File f = new File(videoPath);

        layoutVideoEmpty.setVisibility(View.GONE);
        layoutVideoSelected.setVisibility(View.VISIBLE);

        tvVideoName.setText(f.getName());
        tvVideoDuration.setText("--:--:--");
        tvVideoDuration.setVisibility(View.VISIBLE);
        tvVideoAudioMeta.setText(R.string.audio_probing);
        tvAudioBadge.setVisibility(View.GONE);
        ivVideoThumbnail.setImageDrawable(null);
        totalDurationMs = 0;
        updateStartRenderButtonState();

        new Thread(() -> {
            // 1. Extract duration & thumbnail frame using MediaMetadataRetriever
            long durationMs = 0;
            Bitmap thumb = null;
            MediaMetadataRetriever mmr = new MediaMetadataRetriever();
            try {
                mmr.setDataSource(videoPath);
                String durStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                if (durStr != null) {
                    durationMs = Long.parseLong(durStr);
                }
                long seekUs = durationMs > 0
                        ? Math.min((durationMs * 1000L) / 10L, 15_000_000L)
                        : 1_000_000L;
                thumb = mmr.getFrameAtTime(seekUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
                if (thumb == null) {
                    thumb = mmr.getFrameAtTime();
                }
            } catch (Exception ignored) {
            } finally {
                try {
                    mmr.release();
                } catch (Exception ignored) {
                }
            }

            final long finalDurationMs = durationMs;
            final Bitmap finalThumb = thumb;
            handler.post(() -> {
                if (probeGeneration.get() != gen) return;
                totalDurationMs = finalDurationMs;
                if (finalDurationMs > 0) {
                    tvVideoDuration.setText(formatDurationHms(finalDurationMs));
                    tvVideoDuration.setVisibility(View.VISIBLE);
                } else {
                    tvVideoDuration.setVisibility(View.GONE);
                }
                if (finalThumb != null) {
                    ivVideoThumbnail.setImageBitmap(finalThumb);
                }
            });

            // 2. Fast FFmpeg probe to extract audio codec & channel count
            AudioProbeInfo probe = probeAudioWithFFmpeg(videoPath);
            handler.post(() -> {
                if (probeGeneration.get() != gen) return;
                if (probe.codecRaw != null && !probe.codecRaw.isEmpty()) {
                    if (probe.channels > 0) {
                        tvVideoAudioMeta.setText(getString(
                                R.string.audio_meta_format, probe.codecDisplay, probe.channels));
                    } else {
                        tvVideoAudioMeta.setText(probe.codecDisplay);
                    }
                    tvAudioBadge.setVisibility(View.VISIBLE);
                    if (probe.isDolby) {
                        tvAudioBadge.setBackgroundResource(R.drawable.bg_badge_dolby);
                        tvAudioBadge.setText(probe.dolbyBadgeLabel);
                    } else {
                        tvAudioBadge.setBackgroundResource(R.drawable.bg_badge_non_dolby);
                        tvAudioBadge.setText(R.string.badge_not_dolby);
                    }
                } else {
                    tvVideoAudioMeta.setText(R.string.audio_meta_unknown);
                    tvAudioBadge.setVisibility(View.VISIBLE);
                    tvAudioBadge.setBackgroundResource(R.drawable.bg_badge_non_dolby);
                    tvAudioBadge.setText(R.string.badge_not_dolby);
                }
            });
        }).start();
    }

    private static class AudioProbeInfo {
        String codecRaw = "";
        String codecDisplay = "";
        int channels = 0;
        boolean isDolby = false;
        String dolbyBadgeLabel = "";
    }

    private AudioProbeInfo probeAudioWithFFmpeg(String videoPath) {
        AudioProbeInfo info = new AudioProbeInfo();
        Process proc = null;
        try {
            String ffmpegBin = getApplicationInfo().nativeLibraryDir + "/libffmpeg.so";
            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegBin);
            cmd.add("-hide_banner");
            cmd.add("-i");
            cmd.add(videoPath);

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            proc = pb.start();

            BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()));
            String line;
            Pattern audioPattern = Pattern.compile("Stream\\s+#\\d+:\\d+.*?:\\s+Audio:\\s+([^,\\s(]+)(.*)", Pattern.CASE_INSENSITIVE);
            while ((line = reader.readLine()) != null) {
                Matcher m = audioPattern.matcher(line);
                if (m.find()) {
                    String rawCodec = m.group(1).toLowerCase(Locale.US).trim();
                    String rest = m.group(2) != null ? m.group(2) : "";
                    info.codecRaw = rawCodec;
                    info.codecDisplay = formatCodecName(rawCodec);
                    info.channels = parseChannelCount(rest);

                    String layoutTag = formatChannelLayoutTag(info.channels, rest);
                    String restLower = rest.toLowerCase(Locale.US);
                    if (rawCodec.equals("eac3")) {
                        info.isDolby = true;
                        if (restLower.contains("atmos") || restLower.contains("joc")) {
                            info.dolbyBadgeLabel = layoutTag.isEmpty()
                                    ? "Dolby Atmos"
                                    : "Dolby Atmos " + layoutTag;
                        } else {
                            info.dolbyBadgeLabel = layoutTag.isEmpty()
                                    ? "Dolby Digital+"
                                    : "Dolby Digital+ " + layoutTag;
                        }
                    } else if (rawCodec.equals("ac3")) {
                        info.isDolby = true;
                        info.dolbyBadgeLabel = layoutTag.isEmpty()
                                ? "Dolby Digital"
                                : "Dolby Digital " + layoutTag;
                    } else if (rawCodec.equals("truehd") || rawCodec.equals("mlp")) {
                        info.isDolby = true;
                        if (restLower.contains("atmos")) {
                            info.dolbyBadgeLabel = layoutTag.isEmpty()
                                    ? "Dolby Atmos TrueHD"
                                    : "Dolby Atmos " + layoutTag;
                        } else {
                            info.dolbyBadgeLabel = layoutTag.isEmpty()
                                    ? "Dolby TrueHD"
                                    : "Dolby TrueHD " + layoutTag;
                        }
                    } else {
                        info.isDolby = false;
                    }
                    break;
                }
            }
            proc.waitFor();
        } catch (Exception ignored) {
        } finally {
            if (proc != null) {
                proc.destroy();
            }
        }
        return info;
    }

    private String formatCodecName(String rawCodec) {
        switch (rawCodec) {
            case "eac3":
                return "E-AC3";
            case "ac3":
                return "AC3";
            case "truehd":
                return "TrueHD";
            case "mlp":
                return "MLP";
            case "dts":
                return "DTS";
            case "aac":
                return "AAC";
            case "opus":
                return "Opus";
            case "flac":
                return "FLAC";
            case "mp3":
                return "MP3";
            case "vorbis":
                return "Vorbis";
            default:
                if (rawCodec.startsWith("pcm_")) {
                    return "PCM";
                }
                return rawCodec.toUpperCase(Locale.US);
        }
    }

    private int parseChannelCount(String streamDetails) {
        if (streamDetails == null) return 0;
        String lower = streamDetails.toLowerCase(Locale.US);
        if (lower.contains("7.1")) return 8;
        if (lower.contains("6.1")) return 7;
        if (lower.contains("5.1")) return 6;
        if (lower.contains("5.0")) return 5;
        if (lower.contains("4.1")) return 5;
        if (lower.contains("4.0") || lower.contains("quad")) return 4;
        if (lower.contains("3.1")) return 4;
        if (lower.contains("3.0") || lower.contains("2.1")) return 3;
        if (lower.contains("stereo") || lower.contains("2.0")) return 2;
        if (lower.contains("mono") || lower.contains("1.0")) return 1;

        Matcher m = Pattern.compile("(\\d+)\\s*channels?").matcher(lower);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return 0;
    }

    private String formatChannelLayoutTag(int channels, String streamDetails) {
        String lower = streamDetails != null ? streamDetails.toLowerCase(Locale.US) : "";
        if (lower.contains("7.1") || channels == 8) return "7.1";
        if (lower.contains("6.1") || channels == 7) return "6.1";
        if (lower.contains("5.1") || channels == 6) return "5.1";
        if (lower.contains("5.0") || channels == 5) return "5.0";
        if (channels == 2) return "2.0";
        return "";
    }

    private String formatDurationHms(long durationMs) {
        long totalSeconds = durationMs / 1000L;
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds);
    }

    private String uriToActualPath(Uri uri) {
        String path = uri.getPath();
        if (path != null && path.contains(":")) {
            String[] split = path.split(":");
            if (split.length > 1) return "/storage/emulated/0/" + split[1];
        }
        return path != null ? path : "";
    }

    // -------------------------------------------------------------------------
    // AutoEQ Parser (Preserved)
    // -------------------------------------------------------------------------

    private String parseAutoEqFile(String filePath) {
        if (filePath == null || filePath.isEmpty()) return "";
        File file = new File(filePath);
        if (!file.exists()) return "";

        StringBuilder filters = new StringBuilder();
        Pattern pkPattern = Pattern.compile("(?i)(PK|LSC|HSC|LS|HS)\\s+Fc\\s+([\\d\\.]+)\\s*Hz\\s+Gain\\s+([\\-\\+\\d\\.]+)\\s*dB\\s+Q\\s+([\\d\\.]+)");

        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;

                // 1. Parsing Preamp (-X dB)
                if (line.toLowerCase(Locale.US).startsWith("preamp:")) {
                    String gain = line.substring(7).replace("dB", "").replace("db", "").trim();
                    if (!gain.isEmpty()) {
                        if (filters.length() > 0) filters.append(",");
                        filters.append("volume=").append(gain).append("dB");
                    }
                }
                // 2. Parsing Filter Parametrik
                else if (line.toLowerCase(Locale.US).startsWith("filter")) {
                    if (line.toUpperCase(Locale.US).contains("OFF")) continue;
                    Matcher m = pkPattern.matcher(line);
                    if (m.find()) {
                        String type = m.group(1).toUpperCase(Locale.US);
                        String fc = m.group(2);
                        String gain = m.group(3);
                        String q = m.group(4);

                        if (filters.length() > 0) filters.append(",");
                        if (type.equals("PK")) {
                            filters.append("equalizer=f=").append(fc).append(":width_type=q:w=").append(q).append(":g=").append(gain);
                        } else if (type.equals("LSC") || type.equals("LS")) {
                            filters.append("lowshelf=f=").append(fc).append(":width_type=q:w=").append(q).append(":g=").append(gain);
                        } else if (type.equals("HSC") || type.equals("HS")) {
                            filters.append("highshelf=f=").append(fc).append(":width_type=q:w=").append(q).append(":g=").append(gain);
                        }
                    }
                }
                // 3. Parsing GraphicEQ
                else if (line.startsWith("GraphicEQ:")) {
                    String data = line.substring(10).trim();
                    String[] points = data.split(";");
                    StringBuilder geq = new StringBuilder("firequalizer=gain_entry='");
                    boolean first = true;
                    for (String pt : points) {
                        String[] kv = pt.trim().split("\\s+");
                        if (kv.length >= 2) {
                            if (!first) geq.append(";");
                            geq.append("entry(").append(kv[0]).append(",").append(kv[1]).append(")");
                            first = false;
                        }
                    }
                    geq.append("'");
                    if (!first) {
                        if (filters.length() > 0) filters.append(",");
                        filters.append(geq);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return filters.toString();
    }

    // -------------------------------------------------------------------------
    // Render Validation & FFmpeg Execution
    // -------------------------------------------------------------------------

    private void startRealRendering() {
        if (selectedVideoPath.isEmpty()) {
            Toast.makeText(this, R.string.toast_select_video, Toast.LENGTH_SHORT).show();
            return;
        }
        if (selectedHrtfKey.isEmpty() || selectedSofaPath.isEmpty() || !new File(selectedSofaPath).exists()) {
            Toast.makeText(this, R.string.toast_select_hrtf, Toast.LENGTH_SHORT).show();
            return;
        }
        if (OUTPUT_NONE.equals(selectedOutputMode)) {
            Toast.makeText(this, R.string.toast_select_output, Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_progress, null);
        builder.setView(dialogView);
        builder.setCancelable(false);

        progressBar = dialogView.findViewById(R.id.progressBar);
        progressBar.setMax(100);
        progressBar.setProgress(0);

        tvProgressPercent = dialogView.findViewById(R.id.tvProgressPercent);
        tvProgressPercent.setText("0%");

        tvProgressStatus = dialogView.findViewById(R.id.tvProgressStatus);
        tvProgressStatus.setText(R.string.progress_init);

        Button btnCancel = dialogView.findViewById(R.id.btnCancelRender);

        progressDialog = builder.create();
        if (progressDialog.getWindow() != null) {
            progressDialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }
        progressDialog.show();
        isRendering = true;

        btnCancel.setOnClickListener(v -> {
            if (ffmpegProcess != null) ffmpegProcess.destroy();
            isRendering = false;
            progressDialog.dismiss();
            Toast.makeText(this, R.string.toast_render_cancelled, Toast.LENGTH_SHORT).show();
        });

        new Thread(this::runFFmpegCommand).start();
    }

    private void runFFmpegCommand() {
        try {
            String ffmpegBin = getApplicationInfo().nativeLibraryDir + "/libffmpeg.so";
            String outExt;
            if (OUTPUT_MKV.equals(selectedOutputMode)) {
                outExt = ".mkv";
            } else if (OUTPUT_WAV.equals(selectedOutputMode)) {
                outExt = ".wav";
            } else {
                outExt = ".flac";
            }

            String outFileName = "Binaural_" + System.currentTimeMillis() + outExt;
            String finalOutputPath = outputDirPath + outFileName;

            // Build filter chain (Sofalizer + optional AutoEQ)
            StringBuilder af = new StringBuilder();
            if (selectedSofaPath != null && !selectedSofaPath.isEmpty()) {
                af.append("sofalizer=sofa=").append(selectedSofaPath).append(":type=freq");
            } else {
                af.append("pan=stereo|c0=FL+0.7*FC+0.5*BL+0.5*SL|c1=FR+0.7*FC+0.5*BR+0.5*SR");
            }

            if (EQ_CUSTOM.equals(selectedEqMode) && !selectedEqPath.isEmpty()) {
                String eqChain = parseAutoEqFile(selectedEqPath);
                if (!eqChain.isEmpty()) {
                    af.append(",").append(eqChain);
                }
            }

            List<String> cmd = new ArrayList<>();
            cmd.add(ffmpegBin);
            cmd.add("-y");
            cmd.add("-progress");
            cmd.add("pipe:1");
            cmd.add("-nostats");
            cmd.add("-i");
            cmd.add(selectedVideoPath);
            cmd.add("-af");
            cmd.add(af.toString());

            if (OUTPUT_MKV.equals(selectedOutputMode)) {
                cmd.add("-c:v");
                cmd.add("copy");
                cmd.add("-c:a");
                cmd.add("flac");
            } else if (OUTPUT_WAV.equals(selectedOutputMode)) {
                cmd.add("-vn");
                cmd.add("-c:a");
                cmd.add("pcm_s24le");
            } else {
                cmd.add("-vn");
                cmd.add("-c:a");
                cmd.add("flac");
            }

            cmd.add(finalOutputPath);

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.redirectErrorStream(true);
            ffmpegProcess = pb.start();

            BufferedReader reader = new BufferedReader(new InputStreamReader(ffmpegProcess.getInputStream()));
            String line;
            String currentSpeed = "1.0x";

            while ((line = reader.readLine()) != null) {
                if (!isRendering) break;

                if (line.startsWith("speed=")) {
                    currentSpeed = line.substring(6).trim();
                }

                if (line.startsWith("out_time=")) {
                    String timeStr = line.substring(9).trim();
                    long currentMs = parseTimeToMs(timeStr);

                    if (totalDurationMs > 0) {
                        int percent = (int) ((currentMs * 100) / totalDurationMs);
                        if (percent > 100) percent = 100;
                        int finalPercent = percent;
                        String finalSpeed = currentSpeed;
                        String shortTime = timeStr.length() >= 8 ? timeStr.substring(0, 8) : timeStr;

                        handler.post(() -> {
                            progressBar.setProgress(finalPercent);
                            tvProgressPercent.setText(finalPercent + "%");
                            tvProgressStatus.setText(getString(R.string.progress_rendering, shortTime, finalSpeed));
                        });
                    }
                }
            }

            int exitCode = ffmpegProcess.waitFor();
            if (!isRendering) return;

            handler.post(() -> {
                isRendering = false;
                if (progressDialog != null && progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
                if (exitCode == 0) {
                    Toast.makeText(this, getString(R.string.toast_render_success, outFileName), Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, getString(R.string.toast_render_failed, exitCode), Toast.LENGTH_LONG).show();
                }
            });

        } catch (Exception e) {
            handler.post(() -> {
                isRendering = false;
                if (progressDialog != null && progressDialog.isShowing()) {
                    progressDialog.dismiss();
                }
                Toast.makeText(this, getString(R.string.toast_error, e.getMessage()), Toast.LENGTH_LONG).show();
            });
        }
    }

    private long parseTimeToMs(String timeStr) {
        try {
            String[] parts = timeStr.split(":");
            if (parts.length == 3) {
                long hours = Long.parseLong(parts[0]);
                long minutes = Long.parseLong(parts[1]);
                double seconds = Double.parseDouble(parts[2]);
                return (long) ((hours * 3600 + minutes * 60 + seconds) * 1000);
            }
        } catch (Exception ignored) {
        }
        return 0;
    }
}
