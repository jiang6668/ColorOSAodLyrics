$ErrorActionPreference = 'Stop'
$source = Get-Content -Raw "$PSScriptRoot\..\app\src\main\java\com\codex\colorosaodlyrics\HookEntry.java"
$protocol = Get-Content -Raw "$PSScriptRoot\..\app\src\main\java\com\codex\colorosaodlyrics\AodToggleProtocol.java"
if ($source -match 'AodMediaControlPanel|MediaData|bindPlayer|getLyricData') {
    throw 'Android 16 AOD references remain'
}
foreach ($required in @(
    'AodMediaLayout',
    'onPrimaryMetadataOrStateChanged',
    'onMediaLayoutDestroy',
    'Cslyric_LyricView',
    'handleText'
)) {
    if ($source -notmatch [regex]::Escape($required)) {
        throw "Required GM1913 integration is missing: $required"
    }
}
if ($protocol -notmatch 'doze_always_on') {
    throw 'All-day AOD secure setting protocol is missing'
}
Write-Output 'PASS: GM1913 AOD lyric and toggle structure is correct'
