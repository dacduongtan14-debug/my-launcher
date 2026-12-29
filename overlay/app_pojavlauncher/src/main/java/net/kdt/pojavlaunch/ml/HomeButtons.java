package net.kdt.pojavlaunch.ml;

import android.app.Activity;
import android.content.Intent;
import android.view.View;

import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.fragments.ProfileTypeSelectFragment;

/** Gắn chức năng cho các ô mà màn hình chính mới có thêm so với bản gốc. */
public final class HomeButtons {
    private HomeButtons() {}

    public static void bind(Fragment fragment, View root) {
        root.findViewById(R.id.ml_mods_button).setOnClickListener(
                v -> open(fragment.requireActivity(), ContentFiles.Kind.MOD));
        root.findViewById(R.id.ml_shaders_button).setOnClickListener(
                v -> open(fragment.requireActivity(), ContentFiles.Kind.SHADER));
        root.findViewById(R.id.ml_resourcepacks_button).setOnClickListener(
                v -> open(fragment.requireActivity(), ContentFiles.Kind.RESOURCE_PACK));
        root.findViewById(R.id.ml_add_version_button).setOnClickListener(
                v -> Tools.swapFragment(fragment.requireActivity(), ProfileTypeSelectFragment.class,
                        ProfileTypeSelectFragment.TAG, null));
        // Chỉ chỉnh cài đặt đồ họa nên tài khoản nào cũng dùng được.
        root.findViewById(R.id.ml_fps_button).setOnClickListener(
                v -> fragment.requireActivity().startActivity(
                        new Intent(fragment.requireActivity(), FpsBoostActivity.class)));
    }

    private static void open(Activity activity, ContentFiles.Kind kind) {
        // Cùng điều kiện tài khoản như nút "Mở thư mục trò chơi" của bản gốc.
        if (Tools.isDemoProfile(activity)) {
            Tools.hasNoOnlineProfileDialog(activity, activity.getString(R.string.demo_unsupported),
                    activity.getString(R.string.change_account));
        } else if (!Tools.hasOnlineProfile()) {
            Tools.hasNoOnlineProfileDialog(activity);
        } else {
            activity.startActivity(new Intent(activity, ContentManagerActivity.class)
                    .putExtra(ContentManagerActivity.EXTRA_KIND, kind.name()));
        }
    }
}
