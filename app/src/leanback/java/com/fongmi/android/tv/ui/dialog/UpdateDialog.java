package com.fongmi.android.tv.ui.dialog;

import android.content.DialogInterface;
import android.text.TextUtils;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;
import androidx.viewbinding.ViewBinding;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.DialogUpdateBinding;
import com.fongmi.android.tv.update.AppUpdater;
import com.fongmi.android.tv.update.UpdateInfo;
import com.fongmi.android.tv.utils.Download;
import com.fongmi.android.tv.utils.Notify;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Large-font TV dialog for in-app OTA updates.
 */
public class UpdateDialog extends BaseAlertDialog {

    public static final String TAG = "UpdateDialog";
    private static final String KEY_INFO = "update_info_json";

    private DialogUpdateBinding binding;
    private UpdateInfo info;
    private Download activeDownload;

    public static void showIfAbsent(FragmentActivity activity, UpdateInfo info) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed() || info == null) return;
        if (activity.getSupportFragmentManager().findFragmentByTag(TAG) != null) return;
        UpdateDialog dialog = new UpdateDialog().info(info);
        dialog.show(activity.getSupportFragmentManager(), TAG);
    }

    public UpdateDialog info(UpdateInfo info) {
        this.info = info;
        if (info != null) persist(KEY_INFO, App.gson().toJson(info));
        return this;
    }

    @Override
    protected void restoreArguments() {
        String json = persistedString(KEY_INFO, null);
        if (!TextUtils.isEmpty(json)) {
            info = App.gson().fromJson(json, UpdateInfo.class);
        }
    }

    @Override
    protected ViewBinding getBinding() {
        return binding = DialogUpdateBinding.inflate(getLayoutInflater());
    }

    @Override
    protected MaterialAlertDialogBuilder getBuilder() {
        return builder().setView(getBinding().getRoot());
    }

    @Override
    protected void initView() {
        if (info == null) return;
        binding.title.setText(getString(R.string.update_title, info.getDisplayVersion()));
        String changelog = TextUtils.isEmpty(info.getChangelog())
                ? getString(R.string.update_default_changelog)
                : info.getChangelog();
        binding.message.setText(changelog);
    }

    @Override
    protected void initEvent() {
        binding.cancel.setOnClickListener(v -> {
            cancelDownload();
            dismiss();
        });
        binding.positive.setOnClickListener(v -> startUpdate());
    }

    @Override
    public void onStart() {
        super.onStart();
        setWidth(0.55f);
        if (binding != null && binding.positive.isEnabled()) binding.positive.requestFocus();
    }

    private void startUpdate() {
        if (info == null || getActivity() == null) return;
        binding.positive.setEnabled(false);
        binding.progressBox.setVisibility(View.VISIBLE);
        binding.progressBar.setProgress(0);
        binding.progressText.setText(getString(R.string.update_downloading, 0));
        binding.cancel.setText(R.string.update_cancel);
        binding.cancel.requestFocus();
        activeDownload = AppUpdater.get().downloadAndInstall(requireActivity(), info, new AppUpdater.Listener() {
            @Override
            public void onProgress(int progress) {
                if (binding == null || !isAdded()) return;
                binding.progressBar.setProgress(progress);
                binding.progressText.setText(getString(R.string.update_downloading, progress));
            }

            @Override
            public void onVerifying() {
                if (binding == null || !isAdded()) return;
                binding.progressText.setText(R.string.update_verifying);
            }

            @Override
            public void onReadyToInstall() {
                activeDownload = null;
                dismiss();
            }

            @Override
            public void onError(String message) {
                activeDownload = null;
                if (binding == null || !isAdded()) return;
                binding.positive.setEnabled(true);
                binding.cancel.setText(R.string.update_later);
                binding.progressText.setText(message);
                Notify.show(message);
                binding.positive.requestFocus();
            }
        });
    }

    private void cancelDownload() {
        if (activeDownload != null) {
            activeDownload.cancel();
            activeDownload = null;
        }
    }

    @Override
    public void onDismiss(@NonNull DialogInterface dialog) {
        cancelDownload();
        super.onDismiss(dialog);
    }

    @Override
    public void onDestroyView() {
        cancelDownload();
        binding = null;
        super.onDestroyView();
    }
}
