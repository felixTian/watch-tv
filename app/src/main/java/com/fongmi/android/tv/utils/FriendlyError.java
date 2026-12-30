package com.fongmi.android.tv.utils;

import androidx.annotation.Nullable;

import com.fongmi.android.tv.R;

/**
 * Maps technical playback/config error strings to plain, elder-friendly Chinese messages.
 */
public final class FriendlyError {

    private FriendlyError() {
    }

    public static String vodPlayback(@Nullable String rawMsg) {
        return ResUtil.getString(R.string.elder_error_vod_playback);
    }

    public static String livePlayback(@Nullable String rawMsg) {
        return ResUtil.getString(R.string.elder_error_live_playback);
    }

    public static String configLoad(@Nullable String rawMsg) {
        return ResUtil.getString(R.string.elder_error_config_load);
    }
}
