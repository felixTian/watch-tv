package com.fongmi.android.tv.update;

import android.os.Build;
import android.text.TextUtils;

import com.fongmi.android.tv.BuildConfig;
import com.google.gson.annotations.SerializedName;

import java.util.Map;

/**
 * OTA version metadata parsed from {@link BuildConfig#OTA_VERSION_URL}.
 *
 * <p>Supports both flat ({@code apkUrl}/{@code sha256}) and per-variant/ABI {@code packages} maps
 * keyed like {@code leanback-home-arm64-v8a} or {@code leanback-home-arm64_v8a}.</p>
 */
public class UpdateInfo {

    @SerializedName("versionCode")
    private int versionCode;

    @SerializedName("versionName")
    private String versionName;

    @SerializedName("apkUrl")
    private String apkUrl;

    @SerializedName("changelog")
    private String changelog;

    @SerializedName("sha256")
    private String sha256;

    @SerializedName("packages")
    private Map<String, PackageInfo> packages;

    public static class PackageInfo {

        @SerializedName("apkUrl")
        private String apkUrl;

        @SerializedName("sha256")
        private String sha256;

        public String getApkUrl() {
            return apkUrl;
        }

        public String getSha256() {
            return sha256;
        }
    }

    public int getVersionCode() {
        return versionCode;
    }

    public String getVersionName() {
        return versionName;
    }

    public String getApkUrl() {
        return apkUrl;
    }

    public String getChangelog() {
        return changelog;
    }

    public String getSha256() {
        return sha256;
    }

    public Map<String, PackageInfo> getPackages() {
        return packages;
    }

    public String getDisplayVersion() {
        return !TextUtils.isEmpty(versionName) ? versionName : String.valueOf(versionCode);
    }

    public boolean isNewer() {
        return versionCode > BuildConfig.VERSION_CODE && !TextUtils.isEmpty(resolveApkUrl());
    }

    public String resolveApkUrl() {
        PackageInfo pkg = findMatchingPackage();
        if (pkg != null && !TextUtils.isEmpty(pkg.getApkUrl())) return pkg.getApkUrl().trim();
        return apkUrl == null ? "" : apkUrl.trim();
    }

    public String resolveSha256() {
        PackageInfo pkg = findMatchingPackage();
        if (pkg != null && !TextUtils.isEmpty(pkg.getSha256())) return pkg.getSha256().trim();
        return sha256 == null ? "" : sha256.trim();
    }

    private PackageInfo findMatchingPackage() {
        if (packages == null || packages.isEmpty()) return null;
        String flavor = "leanbackGuard".equals(BuildConfig.FLAVOR) ? "leanback-guard" : "leanback-home";
        if (Build.SUPPORTED_ABIS != null) {
            for (String abi : Build.SUPPORTED_ABIS) {
                if (TextUtils.isEmpty(abi)) continue;
                PackageInfo direct = packages.get(flavor + "-" + abi);
                if (direct != null) return direct;
                PackageInfo underscored = packages.get(flavor + "-" + abi.replace('-', '_'));
                if (underscored != null) return underscored;
            }
        }
        return null;
    }
}
