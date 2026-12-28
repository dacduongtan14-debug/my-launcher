package net.kdt.pojavlaunch.ml;

import static android.content.res.Configuration.ORIENTATION_PORTRAIT;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import net.kdt.pojavlaunch.BaseActivity;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** Nhập, bật/tắt và xóa mod, shader, gói tài nguyên của phiên bản đang chọn. */
public class ContentManagerActivity extends BaseActivity {
    public static final String EXTRA_KIND = "ml_kind";
    private static final String TAG = "ContentManager";
    private static final int REQUEST_IMPORT = 4201;

    private ContentFiles.Kind mKind = ContentFiles.Kind.MOD;
    private File mGameDir;
    private String mVersionId;

    private ArrayAdapter<ContentFiles.Entry> mAdapter;
    private View mImportButton, mProgress, mTabMods, mTabShaders, mTabResourcePacks;
    private TextView mHint, mWarning, mPath;

    @Override
    public boolean setFullscreen() {
        return false;
    }

    @Override
    protected boolean shouldIgnoreNotch() {
        return getResources().getConfiguration().orientation == ORIENTATION_PORTRAIT;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MinecraftProfile profile;
        try {
            profile = LauncherProfiles.getCurrentProfile();
            mGameDir = Tools.getGameDirPath(profile);
        } catch (RuntimeException e) {
            Log.w(TAG, "No usable version is selected", e);
            Toast.makeText(this, R.string.ml_no_profile, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        mVersionId = String.valueOf(profile.lastVersionId);

        setContentView(R.layout.activity_ml_content);
        TextView subtitle = findViewById(R.id.ml_subtitle);
        subtitle.setText(TextUtils.isEmpty(profile.name) ? mVersionId : profile.name + " • " + mVersionId);
        mHint = findViewById(R.id.ml_hint);
        mWarning = findViewById(R.id.ml_warning);
        mPath = findViewById(R.id.ml_path);
        mProgress = findViewById(R.id.ml_progress);
        mImportButton = findViewById(R.id.ml_import);
        mTabMods = findViewById(R.id.ml_tab_mods);
        mTabShaders = findViewById(R.id.ml_tab_shaders);
        mTabResourcePacks = findViewById(R.id.ml_tab_resourcepacks);

        findViewById(R.id.ml_back).setOnClickListener(v -> finish());
        mImportButton.setOnClickListener(v -> pickFiles());
        mTabMods.setOnClickListener(v -> show(ContentFiles.Kind.MOD));
        mTabShaders.setOnClickListener(v -> show(ContentFiles.Kind.SHADER));
        mTabResourcePacks.setOnClickListener(v -> show(ContentFiles.Kind.RESOURCE_PACK));

        ListView list = findViewById(R.id.ml_list);
        list.setEmptyView(findViewById(R.id.ml_empty));
        mAdapter = new EntryAdapter();
        list.setAdapter(mAdapter);

        String kind = savedInstanceState != null
                ? savedInstanceState.getString(EXTRA_KIND)
                : getIntent().getStringExtra(EXTRA_KIND);
        show(kind == null ? ContentFiles.Kind.MOD : ContentFiles.Kind.valueOf(kind));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (mAdapter != null) refresh();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(EXTRA_KIND, mKind.name());
    }

    private File folder() {
        return new File(mGameDir, mKind.folder);
    }

    private void show(ContentFiles.Kind kind) {
        mKind = kind;
        mTabMods.setSelected(kind == ContentFiles.Kind.MOD);
        mTabShaders.setSelected(kind == ContentFiles.Kind.SHADER);
        mTabResourcePacks.setSelected(kind == ContentFiles.Kind.RESOURCE_PACK);
        mPath.setText(getString(R.string.ml_folder, folder().getAbsolutePath()));
        refresh();
    }

    private void refresh() {
        mAdapter.clear();
        mAdapter.addAll(ContentFiles.list(folder(), mKind));
        updateNotes();
    }

    /** Dòng hướng dẫn dưới các tab, và cảnh báo khi phiên bản đang chọn không dùng được file. */
    private void updateNotes() {
        ContentFiles.Loader loader = ContentFiles.loaderOf(mVersionId);
        int warning = 0;
        if (mKind == ContentFiles.Kind.MOD) {
            mHint.setText(R.string.ml_hint_mods);
            if (!ContentFiles.canLoadMods(loader)) warning = R.string.ml_warn_mods;
        } else if (mKind == ContentFiles.Kind.SHADER) {
            mHint.setText(R.string.ml_hint_shaders);
            if (!ContentFiles.hasOptiFine(loader, new File(mGameDir, ContentFiles.Kind.MOD.folder))) {
                warning = R.string.ml_warn_shaders;
            }
        } else {
            mHint.setText(R.string.ml_hint_resourcepacks);
        }
        if (warning == 0) {
            mWarning.setVisibility(View.GONE);
        } else {
            mWarning.setText(getString(warning, mVersionId));
            mWarning.setVisibility(View.VISIBLE);
        }
    }

    private void pickFiles() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(intent, REQUEST_IMPORT);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.ml_no_file_picker, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK || data == null) return;
        List<Uri> uris = new ArrayList<>();
        ClipData clip = data.getClipData();
        if (clip != null) {
            for (int i = 0; i < clip.getItemCount(); i++) uris.add(clip.getItemAt(i).getUri());
        } else if (data.getData() != null) {
            uris.add(data.getData());
        }
        if (!uris.isEmpty() && mAdapter != null) importFiles(uris, mKind);
    }

    /** Chép file ở luồng phụ để màn hình không bị đơ với file lớn. */
    private void importFiles(List<Uri> uris, ContentFiles.Kind kind) {
        setBusy(true);
        File target = new File(mGameDir, kind.folder);
        PojavApplication.sExecutorService.execute(() -> {
            List<String> saved = new ArrayList<>();
            List<String> problems = new ArrayList<>();
            for (Uri uri : uris) {
                String reported = displayName(uri);
                String name = ContentFiles.safeName(reported, kind);
                if (name == null) {
                    problems.add(getString(R.string.ml_error_type, reported, kind.extension));
                    continue;
                }
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("không đọc được");
                    ContentFiles.save(in, target, name);
                    saved.add(name);
                } catch (ContentFiles.BrokenFileException e) {
                    problems.add(getString(R.string.ml_error_broken, name));
                } catch (IOException | RuntimeException e) {
                    Log.w(TAG, "Import failed: " + name, e);
                    problems.add(getString(R.string.ml_error_copy, name, e.getMessage()));
                }
            }
            runOnUiThread(() -> finishImport(kind, saved, problems));
        });
    }

    private String displayName(Uri uri) {
        String[] columns = {OpenableColumns.DISPLAY_NAME};
        try (Cursor cursor = getContentResolver().query(uri, columns, null, null, null)) {
            if (cursor != null && cursor.moveToFirst() && !cursor.isNull(0)) return cursor.getString(0);
        } catch (RuntimeException e) {
            Log.w(TAG, "No file name for " + uri, e);
        }
        return String.valueOf(uri.getLastPathSegment());
    }

    private void finishImport(ContentFiles.Kind kind, List<String> saved, List<String> problems) {
        if (isFinishing() || isDestroyed()) return;
        setBusy(false);
        refresh();
        if (!saved.isEmpty()) {
            Toast.makeText(this, getString(R.string.ml_imported, saved.size()), Toast.LENGTH_SHORT).show();
        }
        if (!problems.isEmpty()) {
            message(R.string.ml_problems_title, TextUtils.join("\n", problems));
        }
        // Bấm Chơi khi có Sodium, lõi gốc chỉ cho chọn xóa nó đi, nên báo trước.
        if (kind == ContentFiles.Kind.MOD && ContentFiles.anyNameContains(saved, "sodium")) {
            message(R.string.ml_sodium_title, getString(R.string.ml_sodium_message,
                    getString(R.string.delete_sodium),
                    getString(R.string.sodium_override_title),
                    getString(R.string.preference_experimental_title)));
        }
    }

    private void setBusy(boolean busy) {
        mProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
        mImportButton.setEnabled(!busy);
        mImportButton.setAlpha(busy ? 0.5f : 1f);
    }

    private void message(int title, String text) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(text)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void switchMod(ContentFiles.Entry entry) {
        try {
            ContentFiles.toggle(entry.file);
        } catch (IOException e) {
            Log.w(TAG, "Toggle failed", e);
            Toast.makeText(this, R.string.ml_switch_failed, Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private void confirmDelete(ContentFiles.Entry entry) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.ml_delete_title)
                .setMessage(getString(R.string.ml_delete_message, entry.name))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.ml_delete, (dialog, which) -> {
                    if (!entry.file.delete()) {
                        Toast.makeText(this, R.string.ml_delete_failed, Toast.LENGTH_LONG).show();
                    }
                    refresh();
                })
                .show();
    }

    private class EntryAdapter extends ArrayAdapter<ContentFiles.Entry> {
        EntryAdapter() {
            super(ContentManagerActivity.this, 0);
        }

        @NonNull
        @Override
        public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
            View row = convertView != null ? convertView
                    : getLayoutInflater().inflate(R.layout.item_ml_content, parent, false);
            ContentFiles.Entry entry = getItem(position);

            TextView name = row.findViewById(R.id.ml_item_name);
            name.setText(entry.name);
            name.setAlpha(entry.enabled ? 1f : 0.5f);

            String info = ContentFiles.sizeText(entry.size);
            if (!entry.enabled) info += " • " + getString(R.string.ml_off);
            TextView details = row.findViewById(R.id.ml_item_info);
            details.setText(info);

            Button toggle = row.findViewById(R.id.ml_item_toggle);
            toggle.setVisibility(mKind == ContentFiles.Kind.MOD ? View.VISIBLE : View.GONE);
            toggle.setText(entry.enabled ? R.string.ml_disable : R.string.ml_enable);
            toggle.setOnClickListener(v -> switchMod(entry));

            row.findViewById(R.id.ml_item_delete).setOnClickListener(v -> confirmDelete(entry));
            return row;
        }
    }
}
