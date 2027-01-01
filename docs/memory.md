# Measuring NewSwipe memory

The reference for ordinary typing is **total process PSS below 80,000,000 bytes**
(78,125 KiB). Temporary peaks during language switching, searches or settings
are acceptable when they preserve responsiveness or reduce repeated work.
PSS includes the app's share of mapped pages, native memory and graphics.
A Java heap limit or the sum of the cache budgets cannot establish this target.

Use a physical device with USB debugging and an authorized adb connection.
Select the device with ANDROID_SERIAL if needed. Start NewSwipe before sampling.
From the repository root, run one capture per scenario.

```sh
python3 tools/measure_pss.py --samples 120 > glide.csv
```

The sampler writes timestamp, PID and PSS to CSV and reports median, p95 and
maximum on stderr. It exits with status 1 if a sample reaches the limit.
Check stderr for device errors or a restarted process before interpreting a
run. Sampling once per second can miss short peaks. Use Android Studio's
memory profiler separately for allocation traces.

Compare equivalent release builds before and after on the same OS, device,
theme, packs and settings. Repeat three times per edition. The editions use
the same package name. Use a test profile to preserve personal settings.

| Scenario | Checks |
| --- | --- |
| Opening and typing | First key latency, taps, swipes and corrections |
| Glide with standard Korean pack | Repeat fixed gestures, switch layouts and compare ranked suggestions |
| Japanese, Chinese and Hanja | Switch languages, compose, commit and check learning |
| Clipboard, emoji and settings | Scroll, rotate, reopen and verify pasted text and images |
| Image search where available | Scroll both ways, test panoramas, transparent previews, GIFs and original insertion |
| Idle and reopen | Compare 20-second and 75-second pauses, first key latency and suggestions |

The optional **About → Memory usage** recording samples roughly five and eighteen seconds
after opening the keyboard or image search and around 60 and 68 seconds
after hiding. The last two samples bracket idle cleanup. The labels list loaded
components and distinguish started app screens from stopped ones, including
screens opened before the IME started. A started screen can be partially
covered. No typed text, queries or URLs are recorded.
Native allocated and Java used bytes are heap statistics that overlap with PSS.
Do not add that figure or cache sizes to the total. The settings screen's live
reading includes the settings window. Compare keyboard records separately.
Disable recording for baseline captures.

## Responsiveness and power

Switch between Korean and English every 10 seconds for two minutes. Check
the cumulative KO and EN load counts and combined load time in the optional
report. These are successful dictionary publications since service creation.
They exclude glide preparation and do not measure first key latency or energy.
With stable packs and no memory pressure, each dictionary should load once.
Repeat with short pauses between messages and after a 75-second idle period.
For energy comparisons, turn logging off, hold brightness and network conditions
constant and compare CPU time, frame timing and available power rails in Perfetto.

The previous language stays available for 30 seconds. A second switch within
30 seconds extends retention to 90 seconds. Image results defer the scheduled
inactive-language trim until at least 30 seconds after leaving the results.
Memory pressure can evict inactive dictionaries sooner.
Inactive panels are released after 10 seconds or on entering image results.
After 60 seconds hidden the IME releases dictionaries and learned caches.
It requests at most one GC then, only if no app screen was started at cleanup
and the worker still sees a hidden keyboard and at least 16 MiB of Java usage.
Opening or closing image results does not request GC.

## Clipboard

Open a long image history, scroll to the bottom and back, then switch between
pinned and normal tabs. Nearby previews load on demand with at most two pending
requests per panel. The optional report distinguishes visible and retained
clipboard panels and counts their decoded thumbnail bytes. This excludes view
objects, GPU textures, downloads and conversions. Avoid adding it to PSS.

## Preview and glide caches

Grid previews decode to a visible area
of at most 320 × 240 pixels. Insertion uses the original download path.
The compressed preview cache is limited to 1 MiB with a 64 KiB entry limit.
Larger previews decode directly from the temporary download file, which
is deleted after decoding. The decoded cache is limited to 2 MiB. Visible cells can hold additional images. Two workers can download in parallel. Only one preview can be decoding or waiting for delivery at a time. A
preview absent from both caches may be fetched again. The glide index cache
targets 4 MiB of primitive arrays, retaining the active layout even if it
alone exceeds that budget. Neither cache limit caps total process memory.
