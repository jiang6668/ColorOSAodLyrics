package com.codex.colorosaodlyrics;

import android.media.session.PlaybackState;

final class AodLyricState {
    private String lyric = "";
    private boolean playing;
    private boolean hasMetadata;

    synchronized void onLyric(String value) {
        lyric = value == null ? "" : value.trim();
    }

    synchronized void onPlaybackState(int state, boolean metadataPresent) {
        playing = state == PlaybackState.STATE_PLAYING;
        hasMetadata = metadataPresent;
        if (!playing || !hasMetadata) {
            lyric = "";
        }
    }

    synchronized Snapshot snapshot() {
        boolean visible = playing && hasMetadata && !lyric.isEmpty();
        return new Snapshot(visible, visible ? LyricFormatter.format(lyric) : "");
    }

    static final class Snapshot {
        final boolean visible;
        final String text;

        Snapshot(boolean visible, String text) {
            this.visible = visible;
            this.text = text;
        }
    }
}
