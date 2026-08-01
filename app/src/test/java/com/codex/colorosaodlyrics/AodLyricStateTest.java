package com.codex.colorosaodlyrics;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.media.session.PlaybackState;
import org.junit.Test;

public class AodLyricStateTest {
    @Test
    public void lyricIsHiddenUntilPlaybackStarts() {
        AodLyricState state = new AodLyricState();
        state.onLyric("hello");

        assertFalse(state.snapshot().visible);

        state.onPlaybackState(PlaybackState.STATE_PLAYING, true);

        assertTrue(state.snapshot().visible);
        assertEquals("hello", state.snapshot().text);
    }

    @Test
    public void pauseClearsLyricAndResumeRemainsHidden() {
        AodLyricState state = playing("hello");

        state.onPlaybackState(PlaybackState.STATE_PAUSED, true);

        assertFalse(state.snapshot().visible);
        assertEquals("", state.snapshot().text);

        state.onPlaybackState(PlaybackState.STATE_PLAYING, true);

        assertFalse(state.snapshot().visible);
    }

    @Test
    public void emptyOrNullLyricHidesImmediately() {
        AodLyricState state = playing("hello");

        state.onLyric("");
        assertFalse(state.snapshot().visible);

        state.onLyric("new lyric");
        assertTrue(state.snapshot().visible);

        state.onLyric(null);
        assertFalse(state.snapshot().visible);
    }

    @Test
    public void missingMetadataClearsLyricAndHidesImmediately() {
        AodLyricState state = playing("hello");

        state.onPlaybackState(PlaybackState.STATE_PLAYING, false);

        assertFalse(state.snapshot().visible);
        assertEquals("", state.snapshot().text);
    }

    @Test
    public void freshLyricAfterResumeShows() {
        AodLyricState state = playing("old lyric");
        state.onPlaybackState(PlaybackState.STATE_STOPPED, true);
        state.onPlaybackState(PlaybackState.STATE_PLAYING, true);
        assertFalse(state.snapshot().visible);

        state.onLyric("1234567890123");

        assertTrue(state.snapshot().visible);
        assertEquals("123456789012\n3", state.snapshot().text);
    }

    private static AodLyricState playing(String lyric) {
        AodLyricState state = new AodLyricState();
        state.onLyric(lyric);
        state.onPlaybackState(PlaybackState.STATE_PLAYING, true);
        return state;
    }
}
