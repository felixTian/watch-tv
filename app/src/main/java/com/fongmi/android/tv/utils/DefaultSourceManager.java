package com.fongmi.android.tv.utils;

import android.text.TextUtils;

import com.fongmi.android.tv.BuildConfig;
import com.fongmi.android.tv.api.config.LiveConfig;
import com.fongmi.android.tv.api.config.VodConfig;
import com.fongmi.android.tv.bean.Config;
import com.fongmi.android.tv.bean.Site;
import com.github.catvod.utils.Prefers;

/**
 * Default pre-seeded source and one-click lock initializer for elderly builds.
 *
 * <p>On first launch (when no VOD config exists in Room), seeds {@link BuildConfig#DEFAULT_CONFIG_URL}
 * automatically. After the first successful config load, applies One-Click Lock once so elders cannot
 * accidentally change sources; subsequent manual unlocks by an admin are respected permanently.</p>
 */
public final class DefaultSourceManager {

    private static final String KEY_AUTO_LOCK_INITIALIZED = "elder_auto_lock_initialized";

    private DefaultSourceManager() {
    }

    public static Config ensureDefaultVodConfig() {
        Config existing = Config.findOne(0);
        if (existing != null && !existing.isEmpty()) return existing;
        String url = BuildConfig.DEFAULT_CONFIG_URL;
        if (TextUtils.isEmpty(url)) return Config.vod();
        Config config = Config.find(url, BuildConfig.DEFAULT_CONFIG_NAME, 0);
        config.enable().update();
        return config;
    }

    public static Config ensureDefaultLiveConfig() {
        Config existing = Config.findOne(1);
        if (existing != null && !existing.isEmpty()) return existing;
        String url = BuildConfig.DEFAULT_CONFIG_URL;
        if (TextUtils.isEmpty(url)) return Config.live();
        Config config = Config.find(url, BuildConfig.DEFAULT_CONFIG_NAME, 1);
        config.enable().update();
        return config;
    }

    public static void applyInitialLockIfNeeded() {
        if (Prefers.getBoolean(KEY_AUTO_LOCK_INITIALIZED, false)) return;
        if (ElderLock.isLocked()) {
            Prefers.put(KEY_AUTO_LOCK_INITIALIZED, true);
            return;
        }
        Site site = VodConfig.get().getHome();
        if (site == null || site.isEmpty() || TextUtils.isEmpty(site.getKey())) {
            for (Site item : VodConfig.get().getSites()) {
                if (item != null && !item.isEmpty() && !TextUtils.isEmpty(item.getKey())) {
                    site = item;
                    break;
                }
            }
        }
        if (site == null || site.isEmpty() || TextUtils.isEmpty(site.getKey())) return;
        ElderLock.lock(site.getKey());
        ElderLock.putRouteLocked(true);
        ElderLock.putSearchLocked(true);
        // Never lock live URL when it equals VodConfig.getUrl() (shared sync config).
        // SettingActivity#blockedByLiveLock() already blocks live edits while ElderLock.isLocked().
        String liveUrl = LiveConfig.getUrl();
        if (!TextUtils.isEmpty(liveUrl) && !liveUrl.equals(VodConfig.getUrl())) {
            ElderLock.putLiveKey(liveUrl);
        } else {
            ElderLock.putLiveKey("");
        }
        Prefers.put(KEY_AUTO_LOCK_INITIALIZED, true);
    }
}
