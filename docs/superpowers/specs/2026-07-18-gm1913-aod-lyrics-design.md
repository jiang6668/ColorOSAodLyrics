# GM1913 AOD Lyrics Design

## Scope

Add screen-off lyrics to the OnePlus 7 Pro GM1913 running Android 12 by reusing its native `AodMediaLayout`. Deliver the feature as a standalone LSPosed module scoped to `com.android.systemui`.

This phase does not enable all-day AOD and does not replace `SystemUI.apk` or `Aod.apk`.

## Architecture

Hook the device's existing class:

`com.oplusos.systemui.aod.aodclock.off.media.AodMediaLayout`

The module will:

- capture the native media text view when an AOD media layout is created;
- register one receiver in the SystemUI process for CSLyric's `Lyric_Data` broadcast;
- track the latest lyric and the playback state reported by `onPrimaryMetadataOrStateChanged`;
- reuse the native media container, color, lifecycle, and parent positioning;
- clear stale view references when the AOD media layout is destroyed.

The current Android 16 `AodMediaControlPanel.bindPlayer` integration and `MediaData` polling are removed from this device-specific implementation.

## Display State

The media layout is visible only when playback is active and the latest lyric is non-empty.

On pause, stop, media-session removal, or an empty lyric:

- clear the displayed lyric;
- set the media layout to `GONE` immediately;
- leave the native AOD clock layout in control.

UI changes run on the SystemUI main thread. Hook or reflection failures are logged and leave the native AOD usable.

## Text Formatting

Lyrics are centered and do not scroll or animate.

- 1-12 Unicode code points: one line.
- 13-24 code points: two lines, at most 12 code points per line.
- Prefer a nearby space or common punctuation boundary; otherwise split after 12 code points.
- More than 24 code points: keep at most 11 code points on line two and append `...` visually as a single ellipsis character.
- The text view uses `maxLines=2`, centered gravity, and no marquee.

## Burn-In Protection

Do not move the lyric view independently and do not add a movement timer. The lyric remains inside the native AOD hierarchy and follows the system's existing periodic root-layout movement. Clock, date, lyric, and battery therefore retain their relative positions while moving together.

The lyric view redraws only when the lyric or playback state changes.

## Safety And Rollback

- Activate only in `com.android.systemui` and only when the GM1913 Android 12 class and methods exist.
- Run original hooked methods before applying lyric state.
- Do not patch system APKs or change all-day AOD settings.
- Use weak view references and one application-context receiver.
- If a required view cannot be resolved, hide the lyric media area and log the failure.
- Disable the LSPosed module and restart SystemUI to roll back completely.

## Verification

Automated checks cover:

- empty lyrics;
- 12, 13, 24, and 25 code-point lyrics;
- punctuation-aware wrapping;
- surrogate pairs and emoji;
- absence of Android 16 AOD class references;
- presence of the GM1913 `AodMediaLayout` hooks.

Device checks cover:

- play, pause, stop, and song changes;
- short, two-line, and truncated lyrics;
- screen off, screen on, and AOD recreation;
- no stale final lyric after playback stops;
- SystemUI stability;
- lyric, clock, and battery moving together during native burn-in protection shifts.

## Deferred Work

Enabling all-day AOD is a separate phase because it changes device capability gates and AOD lifetime policy. It will be designed and tested only after this lyric integration is stable.
