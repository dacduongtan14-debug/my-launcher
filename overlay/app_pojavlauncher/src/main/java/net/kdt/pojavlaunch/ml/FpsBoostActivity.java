package net.kdt.pojavlaunch.ml;

import static android.content.res.Configuration.ORIENTATION_PORTRAIT;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import net.kdt.pojavlaunch.BaseActivity;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.io.IOException;
import java.util.Map;

/** Chỉnh nhanh để game chạy được nhiều FPS hơn, và trả lại như cũ. */
public class FpsBoostActivity extends BaseActivity {
    private static final String TAG = "FpsBoost";
    /** Nơi cất giá trị cũ của các mục trong Cài đặt launcher. */
    private static final String BACKUP = "ml_fps_backup";
    private static final String[] SWITCHES = {
            "force_vsync", "vsync_in_zink", "sustainedPerformance", "alternate_surface"};
    private static final boolean[] FAST_VALUES = {false, false, false, true};
    private static final String RESOLUTION = "resolutionRatio";

    private File mGameDir;
    private TextView mStatus;
    private View mRestore;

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

        setContentView(R.layout.activity_ml_fps);
        TextView subtitle = findViewById(R.id.ml_fps_profile);
        String version = String.valueOf(profile.lastVersionId);
        subtitle.setText(TextUtils.isEmpty(profile.name) ? version : profile.name + " • " + version);

        int hz = HighRefreshRate.maxHz(this);
        TextView screen = findViewById(R.id.ml_fps_screen);
        screen.setText(getString(R.string.ml_fps_screen, hz));
        if (hz < FpsTuning.TARGET_FPS) {
            TextView warning = findViewById(R.id.ml_fps_warning);
            warning.setText(getString(R.string.ml_fps_screen_low, hz));
            warning.setVisibility(View.VISIBLE);
        }

        mStatus = findViewById(R.id.ml_fps_status);
        mRestore = findViewById(R.id.ml_fps_restore);
        findViewById(R.id.ml_back).setOnClickListener(v -> finish());
        findViewById(R.id.ml_fps_balanced).setOnClickListener(
                v -> apply(FpsTuning.Preset.BALANCED, R.string.ml_fps_balanced));
        findViewById(R.id.ml_fps_max).setOnClickListener(
                v -> apply(FpsTuning.Preset.MAX, R.string.ml_fps_max));
        mRestore.setOnClickListener(v -> restore());
        updateRestoreButton();
    }

    private void apply(FpsTuning.Preset preset, int nameId) {
        try {
            FpsTuning.apply(mGameDir, preset);
            int percent = applyLauncherSettings(preset);
            mStatus.setText(getString(R.string.ml_fps_done, getString(nameId), percent));
        } catch (IOException | RuntimeException e) {
            showFailure(e);
        }
        updateRestoreButton();
    }

    private void restore() {
        try {
            FpsTuning.restore(mGameDir);
            restoreLauncherSettings();
            mStatus.setText(R.string.ml_fps_restored);
        } catch (IOException | RuntimeException e) {
            showFailure(e);
        }
        updateRestoreButton();
    }

    private void showFailure(Exception e) {
        Log.w(TAG, "Could not change the settings", e);
        mStatus.setText(getString(R.string.ml_fps_failed, String.valueOf(e.getMessage())));
    }

    /** @return Tỉ lệ độ phân giải đã đặt, tính bằng %. */
    private int applyLauncherSettings(FpsTuning.Preset preset) {
        restoreLauncherSettings(); // tính lại từ cài đặt của người chơi, không chồng lên mức trước
        SharedPreferences prefs = LauncherPreferences.DEFAULT_PREF;

        // Chuỗi rỗng nghĩa là lúc đầu người chơi chưa chỉnh mục đó.
        SharedPreferences.Editor saved = backup().edit();
        for (String key : SWITCHES) {
            saved.putString(key,
                    prefs.contains(key) ? String.valueOf(prefs.getBoolean(key, false)) : "");
        }
        saved.putString(RESOLUTION,
                prefs.contains(RESOLUTION) ? String.valueOf(prefs.getInt(RESOLUTION, 100)) : "");
        saved.commit();

        DisplayMetrics screen = getResources().getDisplayMetrics();
        int percent = FpsTuning.resolutionPercent(preset,
                Math.min(screen.widthPixels, screen.heightPixels),
                Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100));

        SharedPreferences.Editor editor = prefs.edit();
        for (int i = 0; i < SWITCHES.length; i++) editor.putBoolean(SWITCHES[i], FAST_VALUES[i]);
        editor.putInt(RESOLUTION, percent);
        editor.commit();
        LauncherPreferences.loadPreferences(this);
        return percent;
    }

    private void restoreLauncherSettings() {
        Map<String, ?> saved = backup().getAll();
        if (saved.isEmpty()) return;
        SharedPreferences.Editor editor = LauncherPreferences.DEFAULT_PREF.edit();
        for (Map.Entry<String, ?> entry : saved.entrySet()) {
            String key = entry.getKey();
            String value = String.valueOf(entry.getValue());
            if (value.isEmpty()) editor.remove(key);
            else if (RESOLUTION.equals(key)) editor.putInt(key, Integer.parseInt(value));
            else editor.putBoolean(key, Boolean.parseBoolean(value));
        }
        editor.commit();
        backup().edit().clear().commit();
        LauncherPreferences.loadPreferences(this);
    }

    private SharedPreferences backup() {
        return getSharedPreferences(BACKUP, MODE_PRIVATE);
    }

    private void updateRestoreButton() {
        boolean possible = FpsTuning.hasBackup(mGameDir) || !backup().getAll().isEmpty();
        mRestore.setEnabled(possible);
        mRestore.setAlpha(possible ? 1f : 0.4f);
    }
}
