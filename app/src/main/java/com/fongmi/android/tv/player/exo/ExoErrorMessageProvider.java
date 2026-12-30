package com.fongmi.android.tv.player.exo;

import androidx.media3.common.PlaybackException;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.utils.ResUtil;

public class ExoErrorMessageProvider {

    public String get(PlaybackException e) {
        return ResUtil.getString(R.string.elder_error_vod_playback);
    }
}
