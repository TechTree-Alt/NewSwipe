#!/usr/bin/env python3
"""Sample the installed NewSwipe process through adb. CSV to stdout, summary to stderr."""
import argparse
import math
import re
import statistics
import subprocess
import sys
import time

PACKAGE = "com.alternative_studios.newswipe"
LIMIT_BYTES = 80_000_000


def pss_kib(dump):
    # The newer summary also contains TOTAL RSS and swap on the same line.
    match = re.search(r"TOTAL PSS:\s*(\d+)", dump) or re.search(r"(?m)^\s*TOTAL\s+(\d+)", dump)
    if not match:
        raise ValueError("No total PSS in dumpsys meminfo")
    return int(match[1])


def shell(*args):
    return subprocess.check_output(["adb", "shell", *args], text=True, timeout=15).strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--samples", type=int, default=120)
    args = parser.parse_args()
    if args.samples < 1:
        parser.error("Provide a positive sample count")
    samples = []
    print("timestamp,pid,pss_KiB", flush=True)
    for _ in range(args.samples):
        if samples:
            time.sleep(1)
        pid = shell("pidof", "-s", PACKAGE)
        if not pid.isdecimal() or (samples and pid != previous):
            sys.exit("NewSwipe stopped or restarted. Repeat this scenario.")
        previous = pid
        value = pss_kib(shell("dumpsys", "meminfo", pid))
        samples.append(value)
        print(f"{time.time():.3f},{pid},{value}", flush=True)
    samples.sort()
    print(f"KiB: median={statistics.median(samples)} p95={samples[math.ceil(len(samples)*.95)-1]} "
          f"max={max(samples)}", file=sys.stderr)
    return int(max(samples) * 1024 >= LIMIT_BYTES)


if __name__ == "__main__":
    sys.exit(main())
