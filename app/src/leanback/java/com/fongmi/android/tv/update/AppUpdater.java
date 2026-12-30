package com.fongmi.android.tv.update;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.fragment.app.FragmentActivity;

import com.fongmi.android.tv.App;
import com.fongmi.android.tv.BuildConfig;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.ui.dialog.UpdateDialog;
import com.fongmi.android.tv.utils.Download;
import com.fongmi.android.tv.utils.FileUtil;
import com.fongmi.android.tv.utils.Notify;
import com.fongmi.android.tv.utils.ResUtil;
import com.fongmi.android.tv.utils.Task;
import com.github.catvod.net.OkHttp;
import com.github.catvod.utils.Path;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Lightweight in-app OTA updater for TV builds (leanbackHome & leanbackGuard).
 */
public class AppUpdater {

    private static final String TAG_CHECK = "ota_check";
    private static final String TAG_DOWNLOAD = "ota_download";
    private static final long CHECK_TIMEOUT_MS = 10_000L;
    private static final long AUTO_CHECK_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final int HASH_BUFFER_SIZE = 64 * 1024;

    private final AtomicBoolean checking = new AtomicBoolean(false);
    private volatile long lastAutoCheckAt;

    public interface Listener {

        void onProgress(int progress);

        void onVerifying();

        void onReadyToInstall();

        void onError(String message);
    }

    private static class Loader {
        static volatile AppUpdater INSTANCE = new AppUpdater();
    }

    public static AppUpdater get() {
        return Loader.INSTANCE;
    }

    public void check(FragmentActivity activity, boolean manual) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        String url = BuildConfig.OTA_VERSION_URL;
        if (TextUtils.isEmpty(url)) {
            if (manual) Notify.show(R.string.update_check_failed);
            return;
        }
        if (!manual) {
            long now = SystemClock.elapsedRealtime();
            if (lastAutoCheckAt > 0L && now - lastAutoCheckAt < AUTO_CHECK_INTERVAL_MS) return;
            lastAutoCheckAt = now;
        }
        if (!checking.compareAndSet(false, true)) return;
        if (manual) Notify.show(R.string.update_checking);
        Task.execute(() -> {
            try (Response response = OkHttp.newCall(OkHttp.client(CHECK_TIMEOUT_MS), url, TAG_CHECK).execute()) {
                if (!response.isSuccessful()) {
                    if (manual) App.post(() -> Notify.show(R.string.update_check_failed));
                    return;
                }
                ResponseBody body = response.body();
                String json = body == null ? "" : body.string();
                UpdateInfo info = TextUtils.isEmpty(json) ? null : App.gson().fromJson(json, UpdateInfo.class);
                App.post(() -> handleCheckResult(activity, info, manual));
            } catch (Throwable ignored) {
                if (manual) App.post(() -> Notify.show(R.string.update_check_failed));
            } finally {
                checking.set(false);
            }
        });
    }

    private void handleCheckResult(FragmentActivity activity, UpdateInfo info, boolean manual) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (info != null && info.isNewer()) {
            UpdateDialog.showIfAbsent(activity, info);
        } else if (manual) {
            Notify.show(R.string.update_latest);
        }
    }

    public Download downloadAndInstall(FragmentActivity activity, UpdateInfo info, Listener listener) {
        String apkUrl = info.resolveApkUrl();
        File target = new File(Path.cache(), "watchtv-update-" + info.getVersionCode() + ".apk");
        Path.clear(target);
        Download download = Download.create(apkUrl, target).tag(TAG_DOWNLOAD);
        download.start(new Download.Callback() {
            @Override
            public void progress(int progress) {
                listener.onProgress(progress);
            }

            @Override
            public void error(String msg) {
                listener.onError(ResUtil.getString(R.string.update_download_failed));
            }

            @Override
            public void success(File file) {
                listener.onVerifying();
                verifyAndInstall(activity, file, info.resolveSha256(), listener);
            }
        });
        return download;
    }

    private void verifyAndInstall(FragmentActivity activity, File file, String expectedSha256, Listener listener) {
        Task.execute(() -> {
            if (!TextUtils.isEmpty(expectedSha256)) {
                String actual = computeSha256(file);
                if (TextUtils.isEmpty(actual) || !expectedSha256.trim().equalsIgnoreCase(actual)) {
                    Path.clear(file);
                    App.post(() -> listener.onError(ResUtil.getString(R.string.update_verify_failed)));
                    return;
                }
            }
            App.post(() -> {
                listener.onReadyToInstall();
                installApk(activity, file);
            });
        });
    }

    private void installApk(FragmentActivity activity, File file) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !activity.getPackageManager().canRequestPackageInstalls()) {
            try {
                Intent permIntent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + activity.getPackageName()));
                permIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(permIntent);
                Notify.show(R.string.update_install_permission);
                return;
            } catch (ActivityNotFoundException ignored) {
                // Some TV ROMs lack this settings screen; fall through and try launching the installer directly.
            }
        }
        try {
            Uri uri = FileUtil.getShareUri(file);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(intent);
        } catch (Throwable ignored) {
            Notify.show(R.string.update_install_failed);
        }
    }

    private static String computeSha256(File file) {
        if (file == null || !file.isFile()) return "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[HASH_BUFFER_SIZE];
            try (BufferedInputStream input = new BufferedInputStream(new FileInputStream(file))) {
                int read;
                while ((read = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }
            byte[] hash = digest.digest();
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format(Locale.ROOT, "%02x", b));
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }
}
