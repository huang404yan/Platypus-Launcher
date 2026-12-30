#!/usr/bin/env python3
"""Measure real launcher cold start: spawn exe -> first visible titled window of its process tree."""
import argparse
import ctypes
import ctypes.wintypes as wt
import os
import re
import statistics
import subprocess
import sys
import time


class PROCESSENTRY32W(ctypes.Structure):
    _fields_ = [
        ("dwSize", wt.DWORD),
        ("cntUsage", wt.DWORD),
        ("th32ProcessID", wt.DWORD),
        ("th32DefaultHeapID", ctypes.c_void_p),
        ("th32ModuleID", wt.DWORD),
        ("cntThreads", wt.DWORD),
        ("th32ParentProcessID", wt.DWORD),
        ("pcPriClassBase", ctypes.c_long),
        ("dwFlags", wt.DWORD),
        ("szExeFile", wt.WCHAR * 260),
    ]


def _win():
    if sys.platform != "win32":
        raise SystemExit("measure_cold_start.py 只支持 Windows")
    user32 = ctypes.WinDLL("user32", use_last_error=True)
    kernel32 = ctypes.WinDLL("kernel32", use_last_error=True)
    user32.IsWindowVisible.argtypes = [wt.HWND]
    user32.IsWindowVisible.restype = ctypes.c_bool
    user32.GetWindowTextLengthW.argtypes = [wt.HWND]
    user32.GetWindowTextLengthW.restype = ctypes.c_int
    user32.GetWindowTextW.argtypes = [wt.HWND, wt.LPWSTR, ctypes.c_int]
    user32.GetWindowTextW.restype = ctypes.c_int
    user32.GetWindowThreadProcessId.argtypes = [wt.HWND, ctypes.POINTER(wt.DWORD)]
    user32.GetWindowThreadProcessId.restype = wt.DWORD
    user32.EnumWindows.argtypes = [ctypes.c_void_p, wt.LPARAM]
    user32.EnumWindows.restype = wt.BOOL
    kernel32.CreateToolhelp32Snapshot.argtypes = [wt.DWORD, wt.DWORD]
    kernel32.CreateToolhelp32Snapshot.restype = wt.HANDLE
    kernel32.Process32FirstW.argtypes = [wt.HANDLE, ctypes.POINTER(PROCESSENTRY32W)]
    kernel32.Process32FirstW.restype = wt.BOOL
    kernel32.Process32NextW.argtypes = [wt.HANDLE, ctypes.POINTER(PROCESSENTRY32W)]
    kernel32.Process32NextW.restype = wt.BOOL
    kernel32.CloseHandle.argtypes = [wt.HANDLE]
    kernel32.CloseHandle.restype = wt.BOOL
    return user32, kernel32


USER32, KERNEL32 = _win()
ENUM_PROC = ctypes.WINFUNCTYPE(wt.BOOL, wt.HWND, wt.LPARAM)


def visible_titled_windows():
    found = []

    def callback(hwnd, _lparam):
        if not USER32.IsWindowVisible(hwnd):
            return True
        n = USER32.GetWindowTextLengthW(hwnd)
        if n <= 0:
            return True
        buf = ctypes.create_unicode_buffer(n + 1)
        USER32.GetWindowTextW(hwnd, buf, n + 1)
        pid = wt.DWORD(0)
        USER32.GetWindowThreadProcessId(hwnd, ctypes.byref(pid))
        found.append((pid.value, buf.value))
        return True

    cb = ENUM_PROC(callback)
    USER32.EnumWindows(cb, 0)
    return found


def descendants(root_pid):
    snap = KERNEL32.CreateToolhelp32Snapshot(0x2, 0)
    if not snap or snap == ctypes.c_void_p(-1).value:
        return {root_pid}
    parents = {}
    entry = PROCESSENTRY32W()
    entry.dwSize = ctypes.sizeof(PROCESSENTRY32W)
    try:
        ok = KERNEL32.Process32FirstW(snap, ctypes.byref(entry))
        while ok:
            parents[int(entry.th32ProcessID)] = int(entry.th32ParentProcessID)
            ok = KERNEL32.Process32NextW(snap, ctypes.byref(entry))
    finally:
        KERNEL32.CloseHandle(snap)
    pids = {root_pid}
    changed = True
    while changed:
        changed = False
        for pid, ppid in parents.items():
            if ppid in pids and pid not in pids:
                pids.add(pid)
                changed = True
    return pids


def kill_tree(pid):
    subprocess.run(["taskkill", "/PID", str(pid), "/T", "/F"], capture_output=True, text=True)


def one_run(exe, env, timeout, title_re):
    started = time.perf_counter()
    proc = subprocess.Popen([str(exe)], cwd=str(exe.parent), env=env)
    pids = {proc.pid}
    last_tree = 0.0
    deadline = started + timeout
    try:
        while time.perf_counter() < deadline:
            if proc.poll() is not None:
                raise RuntimeError(f"进程提前退出 code={proc.returncode}")
            now = time.perf_counter()
            if now - last_tree >= 0.2:
                pids = descendants(proc.pid)
                last_tree = now
            for pid, title in visible_titled_windows():
                if pid in pids and title.strip():
                    if title_re is None or title_re.search(title):
                        return (now - started) * 1000.0, title
            time.sleep(0.005)
        raise TimeoutError(f"{timeout:.1f}s 内没有出现可见带标题窗口")
    finally:
        kill_tree(proc.pid)
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()


def main():
    parser = argparse.ArgumentParser(description="真实启动器 exe 冷启动：从 spawn 到首个可见带标题窗口（毫秒）")
    parser.add_argument("--exe", required=True)
    parser.add_argument("--runs", type=int, default=3)
    parser.add_argument("--timeout", type=float, default=30.0)
    parser.add_argument("--between-ms", type=int, default=1500)
    parser.add_argument("--title-regex", default=None)
    parser.add_argument("--env", action="append", default=[], metavar="KEY=VALUE", help="额外环境变量，例如 PLATYPUS_PORTABLE=1")
    args = parser.parse_args()
    exe = __import__("pathlib").Path(args.exe).resolve()
    if not exe.is_file():
        raise SystemExit(f"exe 不存在：{exe}")
    env = os.environ.copy()
    for item in args.env:
        if "=" not in item:
            raise SystemExit(f"--env 需要 KEY=VALUE：{item}")
        key, value = item.split("=", 1)
        env[key] = value
    title_re = re.compile(args.title_regex) if args.title_regex else None
    times = []
    for idx in range(1, args.runs + 1):
        try:
            ms, title = one_run(exe, env, args.timeout, title_re)
            times.append(ms)
            print(f"run={idx} elapsedMs={ms:.1f} title={title!r}")
        except Exception as exc:
            print(f"run={idx} FAILED {type(exc).__name__}: {exc}")
            return 1
        if idx < args.runs:
            time.sleep(args.between_ms / 1000.0)
    print(f"summary runs={len(times)} medianMs={statistics.median(times):.1f} minMs={min(times):.1f} maxMs={max(times):.1f}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
