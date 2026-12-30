#!/usr/bin/env python3
"""Platypus maintainability baseline counters. Read-only, stdlib only.

Run:
    python tools/maintainability_baseline.py --out <path.json>

All recognition rules are recorded in the emitted JSON under "methodology".
This script reads the repository; the only optional write is --out.
"""

from __future__ import annotations

import argparse
import datetime as _dt
import hashlib
import json
import platform
import re
import subprocess
import sys
from pathlib import Path

SCHEMA = "platypus-maintainability-baseline/1"
MODULES = ("core", "ui", "app-desktop", "androidApp")


# ---------------------------------------------------------------------------
# Kotlin / Gradle Kotlin DSL masking: blank comments and string/char literals
# in place, preserving every newline and every character offset.
# ---------------------------------------------------------------------------

def mask_kotlin(text: str) -> str:
    out = list(text)
    n = len(text)

    def blank(a: int, b: int) -> None:
        for k in range(a, b):
            if out[k] not in "\r\n":
                out[k] = " "

    i = 0
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if c == "/" and nxt == "/":
            j = text.find("\n", i)
            if j < 0:
                j = n
            blank(i, j)
            i = j
            continue
        if c == "/" and nxt == "*":
            depth = 1
            j = i + 2
            while j < n and depth > 0:
                if text.startswith("/*", j):
                    depth += 1
                    j += 2
                elif text.startswith("*/", j):
                    depth -= 1
                    j += 2
                else:
                    j += 1
            blank(i, j)
            i = j
            continue
        if text.startswith('"""', i):
            j = i + 3
            while j < n and not text.startswith('"""', j):
                j += 1
            if j < n:
                j += 3
            blank(i, j)
            i = j
            continue
        if c == '"':
            j = i + 1
            while j < n:
                if text[j] == "\\":
                    j += 2
                    continue
                if text[j] == '"':
                    j += 1
                    break
                if text[j] == "\n":
                    break
                j += 1
            blank(i, j)
            i = j
            continue
        if c == "'":
            j = i + 1
            while j < n:
                if text[j] == "\\":
                    j += 2
                    continue
                if text[j] == "'":
                    j += 1
                    break
                if text[j] == "\n":
                    break
                j += 1
            blank(i, j)
            i = j
            continue
        i += 1
    return "".join(out)


# ---------------------------------------------------------------------------
# Generic helpers
# ---------------------------------------------------------------------------

def read_text(path: Path) -> str:
    return path.read_text(encoding="utf-8-sig")


def relpath(repo: Path, path: Path) -> str:
    return path.resolve().relative_to(repo.resolve()).as_posix()


def line_number(text: str, offset: int) -> int:
    return text.count("\n", 0, offset) + 1


def balanced_end(text: str, open_index: int, open_ch: str = "(", close_ch: str = ")") -> int:
    depth = 0
    for i in range(open_index, len(text)):
        ch = text[i]
        if ch == open_ch:
            depth += 1
        elif ch == close_ch:
            depth -= 1
            if depth == 0:
                return i
    return -1


def brace_block(raw: str, masked: str, start_idx: int):
    """Return (open_idx, close_idx) for the first {} block at/after start_idx."""
    i = masked.find("{", start_idx)
    if i < 0:
        return None
    j = balanced_end(masked, i, "{", "}")
    if j < 0:
        return None
    return i, j


def module_source_sets(repo: Path):
    """module -> {source_set_name: [*.kt paths]}, discovered under <module>/src/*."""
    result = {}
    for module in MODULES:
        base = repo / module / "src"
        sets = {}
        if base.is_dir():
            for d in sorted(base.iterdir()):
                if not d.is_dir():
                    continue
                files = sorted(p for p in d.rglob("*.kt") if p.is_file())
                if files:
                    sets[d.name] = files
        result[module] = sets
    return result


def split_main_test(sets):
    main, test = [], []
    for name, files in sets.items():
        (test if "test" in name.lower() else main).extend(files)
    return sorted(main), sorted(test)


# ---------------------------------------------------------------------------
# Core declarations
# ---------------------------------------------------------------------------

MODIFIER_WORDS = (
    "public|private|internal|protected|expect|actual|abstract|open|sealed|data|inner|"
    "external|fun|enum|annotation|value|inline|override|lateinit|const|suspend|operator|infix|tailrec"
)
DECL_RE = re.compile(
    r"(?<![\w.])((?:(?:@[\w:.]+(?:\s*\([^)]*\))?|(?:" + MODIFIER_WORDS + r")\b)\s+)*)"
    r"(object|interface|class)\s+([A-Za-z_]\w*)"
)


def scan_declarations(repo: Path, files, include_nested=False):
    """Find named object/interface/class declarations with Kotlin brace depth.

    Returns (entries, excluded). By default entries are depth-0 (top-level)
    declarations only; include_nested=True also returns named nested types
    (companion objects are always excluded from entries). excluded counts
    companion objects and nested declarations. Comments, strings and raw
    strings are masked first, so text inside them is never matched.
    """
    entries = []
    excluded = {
        "companion_objects": 0,
        "named_companion_objects": 0,
        "unnamed_companion_objects": 0,
        "nested_objects": 0,
        "nested_data_objects": 0,
        "nested_interfaces": 0,
        "nested_classes": 0,
    }
    for path in files:
        text = read_text(path)
        masked = mask_kotlin(text)
        companion_tokens_here = len(re.findall(r"\bcompanion\s+object\b", masked))
        excluded["companion_objects"] += companion_tokens_here
        named_companions_here = 0
        depth_at = [0] * len(masked)
        depth = 0
        for idx, ch in enumerate(masked):
            if ch == "{":
                depth += 1
            elif ch == "}":
                depth -= 1
            depth_at[idx] = depth
        for m in DECL_RE.finditer(masked):
            mods = [w for w in m.group(1).split() if w and not w.startswith("@")]
            kind = m.group(2)
            name = m.group(3)
            d = depth_at[m.start()]
            visibility = next((v for v in ("public", "private", "internal", "protected") if v in mods), "implicit(public)")
            entry = {
                "name": name,
                "kind": kind,
                "modifiers": mods,
                "data_object": kind == "object" and "data" in mods,
                "sealed": "sealed" in mods,
                "fun_interface": kind == "interface" and "fun" in mods,
                "visibility": visibility,
                "file": relpath(repo, path),
                "line": line_number(text, m.start(3)),
                "top_level": d == 0,
            }
            if d != 0:
                is_companion = False
                if kind == "object":
                    prefix = masked[max(0, m.start() - 80):m.start()]
                    if re.search(r"companion\s*$", prefix):
                        is_companion = True
                        named_companions_here += 1
                        excluded["named_companion_objects"] += 1
                    else:
                        excluded["nested_objects"] += 1
                        if "data" in mods:
                            excluded["nested_data_objects"] += 1
                elif kind == "interface":
                    excluded["nested_interfaces"] += 1
                else:
                    excluded["nested_classes"] += 1
                if include_nested and not is_companion:
                    entries.append(entry)
                continue
            entries.append(entry)
        excluded["unnamed_companion_objects"] += companion_tokens_here - named_companions_here
    entries.sort(key=lambda e: (e["name"], e["file"], e["line"]))
    return entries, excluded


# ---------------------------------------------------------------------------
# UI static calls to core objects and backend injection
# ---------------------------------------------------------------------------

def count_object_usage(repo: Path, files, objects):
    names = sorted({o["name"] for o in objects}, key=len, reverse=True)
    stats = {n: {"name": n, "member_accesses": 0, "call_like_accesses": 0, "files": set()} for n in names}
    if not names:
        return stats
    pat = re.compile(r"(?<![\w$])(" + "|".join(re.escape(n) for n in names) + r")\s*\.\s*([A-Za-z_]\w*)")
    for path in files:
        masked = mask_kotlin(read_text(path))
        rel = relpath(repo, path)
        for m in pat.finditer(masked):
            line_start = masked.rfind("\n", 0, m.start()) + 1
            prefix = masked[line_start:m.start()].lstrip()
            if prefix.startswith(("import ", "package ")):
                continue
            rec = stats[m.group(1)]
            rec["member_accesses"] += 1
            rec["files"].add(rel)
            tail = masked[m.end():m.end() + 200].lstrip()
            if tail.startswith("(") or re.match(r"<[^>()\n]*>\s*\(", tail):
                rec["call_like_accesses"] += 1
    for rec in stats.values():
        rec["files"] = sorted(rec["files"])
        rec["file_count"] = len(rec["files"])
    return stats


def scan_backend(repo: Path, files):
    type_pat = re.compile(r"\bLauncherBackend\b")
    param_pat = re.compile(r"\b([A-Za-z_]\w*)\s*:\s*LauncherBackend\b")
    access_pat = re.compile(r"\bbackend\s*(?:\?\.|!!\.|\.)\s*[A-Za-z_]\w*")
    alias_pat = re.compile(r"\bbackendRef\s*(?:\?\.|!!\.|\.)\s*[A-Za-z_]\w*")
    backend_id_pat = re.compile(r"\bbackend\b")
    backend_ref_id_pat = re.compile(r"\bbackendRef\b")
    refs = 0
    ref_files = set()
    param_names = {}
    param_decls = 0
    backend_accesses = 0
    backend_ref_accesses = 0
    backend_occurrences = 0
    backend_ref_occurrences = 0
    access_files = set()
    for path in files:
        masked = mask_kotlin(read_text(path))
        rel = relpath(repo, path)
        nrefs = len(type_pat.findall(masked))
        if nrefs:
            refs += nrefs
            ref_files.add(rel)
        for m in param_pat.finditer(masked):
            name = m.group(1)
            param_names[name] = param_names.get(name, 0) + 1
            param_decls += 1
        na = len(access_pat.findall(masked))
        if na:
            backend_accesses += na
            access_files.add(rel)
        nr = len(alias_pat.findall(masked))
        if nr:
            backend_ref_accesses += nr
            access_files.add(rel)
        backend_occurrences += len(backend_id_pat.findall(masked))
        backend_ref_occurrences += len(backend_ref_id_pat.findall(masked))
    return {
        "launcher_backend_type_references": refs,
        "files_referencing_launcher_backend": len(ref_files),
        "backend_parameter_declarations": param_decls,
        "backend_parameter_names": dict(sorted(param_names.items(), key=lambda kv: (-kv[1], kv[0]))),
        "backend_identifier_occurrences": backend_occurrences,
        "backend_member_accesses": backend_accesses,
        "backend_ref_identifier_occurrences": backend_ref_occurrences,
        "backend_ref_member_accesses": backend_ref_accesses,
        "total_injected_backend_member_accesses": backend_accesses + backend_ref_accesses,
        "files_with_injected_backend_member_accesses": len(access_files),
    }


# ---------------------------------------------------------------------------
# runCatching / Outcome / Result distribution
# ---------------------------------------------------------------------------

TOKEN_PATTERNS = {
    "runCatching": re.compile(r"\brunCatching\b"),
    "Outcome": re.compile(r"\bOutcome\b"),
    "Result": re.compile(r"\bResult\b"),
    "Result_generic": re.compile(r"\bResult\s*<"),
    "kotlin_Result_qualified": re.compile(r"\bkotlin\.Result\b"),
    "Result_companion_call": re.compile(r"\bResult\.(?:success|failure)\b"),
}


def scan_failure_tokens(repo: Path, sets):
    modules_out = {}
    grand = {"main": {k: 0 for k in ("files",) + tuple(TOKEN_PATTERNS)}, "test": {k: 0 for k in ("files",) + tuple(TOKEN_PATTERNS)}}
    for module in MODULES:
        main_files, test_files = split_main_test(sets.get(module, {}))
        rec = {"main": {"files": len(main_files)}, "test": {"files": len(test_files)}}
        for k in TOKEN_PATTERNS:
            rec["main"][k] = 0
            rec["test"][k] = 0
        for label, files in (("main", main_files), ("test", test_files)):
            for path in files:
                masked = mask_kotlin(read_text(path))
                for k, pat in TOKEN_PATTERNS.items():
                    rec[label][k] += len(pat.findall(masked))
        for label in ("main", "test"):
            for k in rec[label]:
                grand[label][k] += rec[label][k]
        modules_out[module] = rec
    return {"modules": modules_out, "total": grand}


# ---------------------------------------------------------------------------
# Gradle build-script facts
# ---------------------------------------------------------------------------

def gradle_files(repo: Path):
    return [p for p in [repo / "build.gradle.kts", repo / "core/build.gradle.kts", repo / "ui/build.gradle.kts",
                        repo / "app-desktop/build.gradle.kts", repo / "androidApp/build.gradle.kts"] if p.is_file()]


def task_block(raw: str, masked: str, task_name: str):
    pat = re.compile(
        r"(?:val\s+" + re.escape(task_name) + r"\s*=\s*)?tasks\.register(?:<[^>]*>)?\(\s*\"" + re.escape(task_name) + r"\""
    )
    m = pat.search(raw)
    if not m:
        return None
    seg = brace_block(raw, masked, m.end())
    if not seg:
        return None
    open_i, close_i = seg
    return {
        "start_line": line_number(raw, m.start()),
        "end_line": line_number(raw, close_i),
        "raw_block": raw[open_i:close_i + 1],
        "masked_block": masked[open_i:close_i + 1],
    }


def parse_checks(repo: Path):
    root_path = repo / "build.gradle.kts"
    raw = read_text(root_path)
    masked = mask_kotlin(raw)
    out = {"root_check_wiring": {}, "tasks": {}}

    m = re.search(
        r"subprojects\s*\{\s*tasks\.matching\s*\{\s*it\.name\s*==\s*\"check\"\s*\}\s*\.configureEach\s*\{",
        raw,
    )
    if m:
        open_i = raw.find("{", m.end() - 1)
        close_i = balanced_end(masked, open_i, "{", "}")
        block_raw = raw[open_i:close_i + 1]
        dep_m = re.search(r"dependsOn\s*\(", block_raw)
        names = []
        if dep_m:
            p_open = block_raw.find("(", dep_m.end() - 1)
            p_close = balanced_end(block_raw, p_open, "(", ")")
            args = block_raw[p_open + 1:p_close]
            names = re.findall(r"[A-Za-z_]\w*", args)
        out["root_check_wiring"] = {
            "file": "build.gradle.kts",
            "start_line": line_number(raw, open_i),
            "end_line": line_number(raw, close_i),
            "targets": names,
            "target_count": len(names),
        }

    # checkContractBoundaries (core)
    core_path = repo / "core" / "build.gradle.kts"
    if core_path.is_file():
        craw = read_text(core_path)
        cmasked = mask_kotlin(craw)
        tb = task_block(craw, cmasked, "checkContractBoundaries")
        if tb:
            rb = tb["raw_block"]
            out["tasks"]["checkContractBoundaries"] = {
                "file": "core/build.gradle.kts",
                "start_line": tb["start_line"],
                "end_line": tb["end_line"],
                "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
                "recognized_patterns": {
                    "platform_import": (re.search(r"val\s+platformImport\s*=\s*Regex\(\"\"\"([^\"]+)\"\"\"\)", rb) or [None, ""])[1],
                    "engine_import": (re.search(r"val\s+engineImport\s*=\s*Regex\(\"\"\"([^\"]+)\"\"\"\)", rb) or [None, ""])[1],
                    "object_decl": (re.search(r"val\s+objectDecl\s*=\s*Regex\(\"\"\"([^\"]+)\"\"\"\)", rb) or [None, ""])[1],
                    "top_level_var": (re.search(r"val\s+topLevelVar\s*=\s*Regex\(\"\"\"([^\"]+)\"\"\"\)", rb) or [None, ""])[1],
                },
                "wired_into_core_check": bool(re.search(r"tasks\.named\(\"check\"\)\s*\{\s*dependsOn\(checkContractBoundaries\)", craw)),
            }

    # checkCancellationSafety
    tb = task_block(raw, masked, "checkCancellationSafety")
    if tb:
        rb = tb["raw_block"]
        mb = tb["masked_block"]
        modules = []
        sm = re.search(r"val\s+scanned\s*=\s*listOf\(([^)]*)\)", rb)
        if sm:
            modules = re.findall(r"\"([\w-]+)\"", sm.group(1))
        exc_types = re.findall(r"type\s*!=\s*\"(\w+)\"", rb)
        glob_inc = re.search(r"include\(\"([^\"]+)\"\)", rb)
        out["tasks"]["checkCancellationSafety"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "source_include_glob": glob_inc.group(1) if glob_inc else None,
            "excludes_test_sources": ("isTest" in rb) and ("src/test" in rb),
            "recognized_catch_types": exc_types,
            "only_suspend_functions": ("suspend" in rb) and ("funHead" in rb),
            "guard_catch_chain_has_CancellationException": bool(re.search(r'"CancellationException"', rb)),
            "guard_catch_body_rethrows_caught_variable": ("body.contains(\"throw \" + variable)" in rb),
            "scans_runCatching": "runCatching" in rb,
            "scans_Outcome_or_Result": ("Outcome" in rb) or ("Result" in rb),
            "catches_allow_runCatching": True,
            "visible_in_check": "checkCancellationSafety" in out["root_check_wiring"].get("targets", []),
            "code_checks": {
                "catch_regex_line": bool(re.search(r"catchHead\s*=\s*Regex", rb)),
                "fun_head_regex_line": bool(re.search(r"funHead\s*=\s*Regex", rb)),
                "type_head_regex_line": bool(re.search(r"typeHead\s*=\s*Regex", rb)),
            },
        }

    # checkGlobalState
    tb = task_block(raw, masked, "checkGlobalState")
    if tb:
        rb = tb["raw_block"]
        mb = tb["masked_block"]
        keys = []
        km = re.search(r"val\s+inRegister\s*=\s*mapOf\s*\(", rb)
        if km:
            p_open = rb.find("(", km.end() - 1)
            p_close = balanced_end(mb, p_open, "(", ")")
            if p_close > p_open:
                reg_src = rb[p_open:p_close]
                keys = re.findall(r"\"([A-Za-z_]\w*\.[A-Za-z_]\w*)\"\s+to\b", reg_src)
        by_owner = {}
        for k in keys:
            owner = k.split(".", 1)[0]
            by_owner[owner] = by_owner.get(owner, 0) + 1
        inc = [m.group(1) for m in re.finditer(r"include\(\"([^\"]+)\"\)", rb)]
        exc = [m.group(1) for m in re.finditer(r"exclude\(\"([^\"]+)\"\)", rb)]
        out["tasks"]["checkGlobalState"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "include_globs": inc,
            "exclude_globs": exc,
            "registered_count": len(keys),
            "registered_keys": sorted(keys),
            "registered_by_owner": dict(sorted(by_owner.items(), key=lambda kv: (-kv[1], kv[0]))),
            "visible_in_check": "checkGlobalState" in out["root_check_wiring"].get("targets", []),
        }

    # checkRunCatchingSafety (2026-12-23 B3)
    tb = task_block(raw, masked, "checkRunCatchingSafety")
    if tb:
        rb = tb["raw_block"]
        modules = []
        sm = re.search(r"val\s+scannedModules\s*=\s*listOf\(([^)]*)\)", rb)
        if sm:
            modules = re.findall(r"\"([\w-]+)\"", sm.group(1))
        glob_inc = re.search(r"include\(\"([^\"]+)\"\)", rb)
        baseline_rel = None
        bm = re.search(r"gradle/([A-Za-z0-9_.-]+)\"", rb)
        if bm:
            baseline_rel = "gradle/" + bm.group(1)
        baseline_entries = []
        if baseline_rel is not None:
            bfile = repo / baseline_rel
            if bfile.is_file():
                for line in read_text(bfile).splitlines():
                    t = line.strip()
                    if t and not t.startswith("#"):
                        baseline_entries.append(t)
        out["tasks"]["checkRunCatchingSafety"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "source_include_glob": glob_inc.group(1) if glob_inc else None,
            "baseline_file": baseline_rel,
            "baseline_entries": len(baseline_entries),
            "baseline_keys": baseline_entries,
            "fails_on_unregistered": "unregistered" in rb,
            "fails_on_expired": "expired" in rb,
            "only_suspend_functions": "suspendWord" in rb,
            "visible_in_check": "checkRunCatchingSafety" in out["root_check_wiring"].get("targets", []),
        }

    # checkResultUsage (2026-12-26): kotlin.Result 构造点冻结名单
    tb = task_block(raw, masked, "checkResultUsage")
    if tb:
        rb = tb["raw_block"]
        mb = tb["masked_block"]
        modules = []
        sm = re.search(r"val\s+scannedModules\s*=\s*listOf\(([^)]*)\)", rb)
        if sm:
            modules = re.findall(r"\"([\w-]+)\"", sm.group(1))
        allowed = []
        am = re.search(r"val\s+allowed\s*=\s*mapOf\s*\(", rb)
        if am:
            p_open = rb.find("(", am.end() - 1)
            p_close = balanced_end(mb, p_open, "(", ")")
            if p_close > p_open:
                reg_src = rb[p_open:p_close]
                allowed = re.findall(r"\"([^\"]+\.kt)\"\s+to\b", reg_src)
        out["tasks"]["checkResultUsage"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "allowed_files": allowed,
            "allowed_count": len(allowed),
            "visible_in_check": "checkResultUsage" in out["root_check_wiring"].get("targets", []),
        }

    # checkLayerBoundaries (2026-12-28): 桌面/移动线不互引、core 不反引端上、长任务作用域只许一处
    tb = task_block(raw, masked, "checkLayerBoundaries")
    if tb:
        rb = tb["raw_block"]
        modules = []
        sm = re.search(r"val\s+scanned\s*=\s*listOf\(([^)]*)\)", rb)
        if sm:
            modules = re.findall(r"\"([\w-]+)\"", sm.group(1))
        prefixes = sorted(set(re.findall(r"\"(io\.github\.huang404yan\.platypus\.[\w.]+|android\.)\"\s+to\b", rb)))
        scope_root_m = re.search(r"val\s+uiMain\s*=\s*file\(\"([^\"]+)\"\)", rb)
        scope_allowed = []
        sam = re.search(r"val\s+scopeAllowed\s*=\s*(emptySet<[^>]*>|setOf\(([^)]*)\))", rb)
        if sam:
            scope_allowed = re.findall(r"\"([^\"]+)\"", sam.group(1))
        out["tasks"]["checkLayerBoundaries"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "forbidden_import_prefixes": prefixes,
            "long_task_scope_scan_root": scope_root_m.group(1) if scope_root_m else None,
            "long_task_scope_allowed": scope_allowed,
            "long_task_scope_marker": "CoroutineScope(SupervisorJob" if "CoroutineScope(SupervisorJob" in rb else None,
            "visible_in_check": "checkLayerBoundaries" in out["root_check_wiring"].get("targets", []),
        }

    # checkProcessBoundaries (2026-12-28): engine/contract 不许自己起进程
    tb = task_block(raw, masked, "checkProcessBoundaries")
    if tb:
        rb = tb["raw_block"]
        inc = [m.group(1) for m in re.finditer(r"include\(\"([^\"]+)\"\)", rb)]
        markers = re.findall(r'\.contains\("([^"]+)"\)', rb)
        out["tasks"]["checkProcessBoundaries"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_root": "core" if 'file("core")' in rb else None,
            "include_globs": inc,
            "forbidden_markers": markers,
            "visible_in_check": "checkProcessBoundaries" in out["root_check_wiring"].get("targets", []),
        }

    # checkEngineBoundaries (2026-12-28): engine/contract 不许自己 new File
    tb = task_block(raw, masked, "checkEngineBoundaries")
    if tb:
        rb = tb["raw_block"]
        inc = [m.group(1) for m in re.finditer(r"include\(\"([^\"]+)\"\)", rb)]
        fm = re.search(r'val\s+fileCall\s*=\s*Regex\("((?:[^"\\]|\\.)*)"\)', rb)
        out["tasks"]["checkEngineBoundaries"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_root": "core" if 'file("core")' in rb else None,
            "include_globs": inc,
            "forbidden_call_regex": fm.group(1) if fm else None,
            "visible_in_check": "checkEngineBoundaries" in out["root_check_wiring"].get("targets", []),
        }

    # checkEngineImports (2026-12-28): engine 不许直接碰文件流/网络/进程，白名单文件除外
    tb = task_block(raw, masked, "checkEngineImports")
    if tb:
        rb = tb["raw_block"]
        inc = [m.group(1) for m in re.finditer(r"include\(\"([^\"]+)\"\)", rb)]
        allowed_files = sorted(set(re.findall(r'"([\w/]+\.kt)"\s+to\b', rb)))
        markers = sorted(set(re.findall(r'contains\("([^"]+)"\)', rb)))
        imp_prefixes = sorted(set(s for s in re.findall(r'startsWith\("([^"]+)"\)', rb) if s.startswith("import ")))
        net_symbols = re.findall(r'symbol\s*!=\s*"(\w+)"', rb)
        out["tasks"]["checkEngineImports"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_root": "core" if 'file("core")' in rb else None,
            "include_globs": inc,
            "allowed_low_level_files": allowed_files,
            "allowed_low_level_count": len(allowed_files),
            "forbidden_markers": markers,
            "forbidden_import_prefixes": imp_prefixes,
            "allowed_net_import_symbols": net_symbols,
            "visible_in_check": "checkEngineImports" in out["root_check_wiring"].get("targets", []),
        }

    # checkCoreLayout (2026-12-28): core 顶层只许三个区与三张常量表
    tb = task_block(raw, masked, "checkCoreLayout")
    if tb:
        rb = tb["raw_block"]
        pkg_m = re.search(r'val\s+corePkg\s*=\s*"([^"]+)"', rb)
        main_m = re.search(r'val\s+mainDir\s*=\s*file\("([^"]+)"\s*\+\s*corePkg\)', rb)
        test_m = re.search(r'val\s+testDir\s*=\s*file\("([^"]+)"\s*\+\s*corePkg\)', rb)
        dirs_m = re.search(r'val\s+allowedDirs\s*=\s*setOf\(([^)]*)\)', rb)
        files_m = re.search(r'val\s+allowedFiles\s*=\s*setOf\(([^)]*)\)', rb)
        out["tasks"]["checkCoreLayout"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "core_package_prefix": pkg_m.group(1) if pkg_m else None,
            "main_source_prefix": main_m.group(1) if main_m else None,
            "test_source_prefix": test_m.group(1) if test_m else None,
            "allowed_top_level_dirs": re.findall(r'"([^"]+)"', dirs_m.group(1)) if dirs_m else [],
            "allowed_top_level_files": re.findall(r'"([^"]+)"', files_m.group(1)) if files_m else [],
            "checks_test_dirs": "testDir.listFiles()" in rb,
            "visible_in_check": "checkCoreLayout" in out["root_check_wiring"].get("targets", []),
        }

    # checkPlatformAccess (2026-12-28): 端上不许直接 import core/platform
    tb = task_block(raw, masked, "checkPlatformAccess")
    if tb:
        rb = tb["raw_block"]
        mb = tb["masked_block"]
        modules = []
        sm = re.search(r'val\s+scanned\s*=\s*listOf\(([^)]*)\)', rb)
        if sm:
            modules = re.findall(r'"([\w-]+)"', sm.group(1))
        prefix_m = re.search(r'val\s+prefix\s*=\s*"([^"]+)"', rb)
        allowed_suffixes = []
        am = re.search(r'val\s+allowed\s*=\s*listOf\(([^)]*)\)', rb)
        if am:
            allowed_suffixes = re.findall(r'"([^"]+)"', am.group(1))
        allowed_files = []
        fm = re.search(r'val\s+allowedFiles\s*=\s*listOf\s*\(', rb)
        if fm:
            p_open = rb.find("(", fm.end() - 1)
            p_close = balanced_end(mb, p_open, "(", ")")
            if p_close > p_open:
                allowed_files = re.findall(r'"([^"]+\.kt)"', rb[p_open:p_close + 1])
        out["tasks"]["checkPlatformAccess"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "forbidden_import_prefix": prefix_m.group(1) if prefix_m else None,
            "allowed_import_suffixes": allowed_suffixes,
            "allowed_files": allowed_files,
            "allowed_count": len(allowed_files),
            "visible_in_check": "checkPlatformAccess" in out["root_check_wiring"].get("targets", []),
        }

    # checkSystemShellAccess (2026-12-28): 端上不许自己调系统外壳（Desktop/AWT/Intent/剪贴板）
    tb = task_block(raw, masked, "checkSystemShellAccess")
    if tb:
        rb = tb["raw_block"]
        mb = tb["masked_block"]
        modules = []
        sm = re.search(r'val\s+scanned\s*=\s*listOf\(([^)]*)\)', rb)
        if sm:
            modules = re.findall(r'"([\w-]+)"', sm.group(1))
        allowed_files = []
        am = re.search(r'val\s+allowedFiles\s*=\s*listOf\(([^)]*)\)', rb)
        if am:
            allowed_files = re.findall(r'"([^"]+\.kt)"', am.group(1))
        patterns = []
        pm = re.search(r'val\s+patterns\s*=\s*listOf\s*\(', rb)
        if pm:
            p_open = rb.find("(", pm.end() - 1)
            p_close = balanced_end(mb, p_open, "(", ")")
            if p_close > p_open:
                patterns = re.findall(r'Regex\("((?:[^"\\]|\\.)*)"\)', rb[p_open:p_close + 1])
        out["tasks"]["checkSystemShellAccess"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "allowed_files": allowed_files,
            "allowed_count": len(allowed_files),
            "forbidden_patterns": patterns,
            "visible_in_check": "checkSystemShellAccess" in out["root_check_wiring"].get("targets", []),
        }

    # checkFilePickerAccess (2026-12-28): 端上不许自己弹文件选择窗口
    tb = task_block(raw, masked, "checkFilePickerAccess")
    if tb:
        rb = tb["raw_block"]
        mb = tb["masked_block"]
        modules = []
        sm = re.search(r'val\s+scanned\s*=\s*listOf\(([^)]*)\)', rb)
        if sm:
            modules = re.findall(r'"([\w-]+)"', sm.group(1))
        allowed_files = []
        am = re.search(r'val\s+allowedFiles\s*=\s*listOf\(([^)]*)\)', rb)
        if am:
            allowed_files = re.findall(r'"([^"]+\.kt)"', am.group(1))
        patterns = []
        pm = re.search(r'val\s+patterns\s*=\s*listOf\s*\(', rb)
        if pm:
            p_open = rb.find("(", pm.end() - 1)
            p_close = balanced_end(mb, p_open, "(", ")")
            if p_close > p_open:
                patterns = re.findall(r'Regex\("((?:[^"\\]|\\.)*)"\)', rb[p_open:p_close + 1])
        out["tasks"]["checkFilePickerAccess"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "allowed_files": allowed_files,
            "allowed_count": len(allowed_files),
            "forbidden_patterns": patterns,
            "visible_in_check": "checkFilePickerAccess" in out["root_check_wiring"].get("targets", []),
        }

    # checkUiTextMigration (2026-12-28): 搬过 i18n 的页面不许退回中文字面量、声明键必须被引用
    tb = task_block(raw, masked, "checkUiTextMigration")
    if tb:
        rb = tb["raw_block"]
        modules = re.findall(r'fileTree\("([\w-]+)"\)', rb)
        ui_text_m = re.search(r'"(core/src/[^"]*UiText\.kt)"', rb)
        pages = []
        pm = re.search(r'val\s+migratedUiPages\s*=\s*listOf\s*\(', raw)
        if pm:
            p_open = raw.find("(", pm.end() - 1)
            p_close = balanced_end(masked, p_open, "(", ")")
            if p_close > p_open:
                pages = re.findall(r'"([^"]+\.kt)"', raw[p_open:p_close + 1])
        scoped = []
        sm = re.search(r'val\s+scopedKeyPrefixes\s*=\s*listOf\s*\(', raw)
        if sm:
            p_open = raw.find("(", sm.end() - 1)
            p_close = balanced_end(masked, p_open, "(", ")")
            if p_close > p_open:
                for tm in re.finditer(r'Triple\(\s*"([^"]+)"\s*,\s*"([^"]+)"\s*,\s*"([^"]+)"\s*\)', raw[p_open:p_close + 1]):
                    scoped.append({"prefix": tm.group(1), "module": tm.group(2), "pattern": tm.group(3)})
        out["tasks"]["checkUiTextMigration"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "ui_text_file": ui_text_m.group(1) if ui_text_m else None,
            "migrated_pages": pages,
            "migrated_page_count": len(pages),
            "scoped_key_prefixes": scoped,
            "scoped_key_prefix_count": len(scoped),
            "visible_in_check": "checkUiTextMigration" in out["root_check_wiring"].get("targets", []),
        }

    # checkServerConsoleSplit (2026-12-28): 服务端控制台界面文件不许出现状态流/协程/进程
    tb = task_block(raw, masked, "checkServerConsoleSplit")
    if tb:
        rb = tb["raw_block"]
        mb = tb["masked_block"]
        inc = [m.group(1) for m in re.finditer(r'include\("([^"]+)"\)', rb)]
        exc = [m.group(1) for m in re.finditer(r'exclude\("([^"]+)"\)', rb)]
        patterns = []
        pm = re.search(r'val\s+patterns\s*=\s*listOf\s*\(', rb)
        if pm:
            p_open = rb.find("(", pm.end() - 1)
            p_close = balanced_end(mb, p_open, "(", ")")
            if p_close > p_open:
                patterns = re.findall(r'Regex\("((?:[^"\\]|\\.)*)"\)', rb[p_open:p_close + 1])
        out["tasks"]["checkServerConsoleSplit"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_root": "ui" if 'file("ui")' in rb else None,
            "include_globs": inc,
            "exclude_globs": exc,
            "forbidden_patterns": patterns,
            "visible_in_check": "checkServerConsoleSplit" in out["root_check_wiring"].get("targets", []),
        }

    # checkUiStringsPassed (2026-12-28): 界面层调用带 strings 默认参的助手函数必须显式传
    tb = task_block(raw, masked, "checkUiStringsPassed")
    if tb:
        rb = tb["raw_block"]
        modules = re.findall(r'fileTree\("([\w-]+)"\)', rb)
        roots_m = re.search(r'for\s*\(root\s+in\s+listOf\(([^)]*)\)\)', rb)
        scan_roots = re.findall(r'"([^"]+)"', roots_m.group(1)) if roots_m else []
        sd_m = re.search(r'val\s+stringDefault\s*=\s*Regex\("((?:[^"\\]|\\.)*)"\)', rb)
        out["tasks"]["checkUiStringsPassed"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "scan_roots": scan_roots,
            "string_default_regex": sd_m.group(1) if sd_m else None,
            "fails_on_empty_scan": ("fnCount == 0 || callCount == 0" in rb),
            "visible_in_check": "checkUiStringsPassed" in out["root_check_wiring"].get("targets", []),
        }

    # checkAccessibleNames (2026-12-28): 可点图形与进度条必须有 contentDescription
    tb = task_block(raw, masked, "checkAccessibleNames")
    if tb:
        rb = tb["raw_block"]
        modules = []
        sm = re.search(r'val\s+scanned\s*=\s*listOf\(([^)]*)\)', rb)
        if sm:
            modules = re.findall(r'"([\w-]+)"', sm.group(1))
        targets = []
        tm = re.search(r'val\s+targets\s*=\s*listOf\(([^)]*)\)', rb)
        if tm:
            targets = re.findall(r'"([^"]+)"', tm.group(1))
        marker_m = re.search(r'val\s+nameMarker\s*=\s*"([^"]+)"', rb)
        window_m = re.search(r'val\s+window\s*=\s*(\d+)', rb)
        out["tasks"]["checkAccessibleNames"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_modules": modules,
            "scan_under_src": (".resolve(\"src\")" in rb and "root.walkTopDown()" not in rb),
            "targets": targets,
            "name_marker": marker_m.group(1) if marker_m else None,
            "lookahead_window": int(window_m.group(1)) if window_m else None,
            "visible_in_check": "checkAccessibleNames" in out["root_check_wiring"].get("targets", []),
        }

    # checkDonateLinks (2026-12-28): 参考开发者打赏入口只增不减，且有分发指南
    tb = task_block(raw, masked, "checkDonateLinks")
    if tb:
        rb = tb["raw_block"]
        files = {}
        for key in ("credits", "distribution", "aboutDesktop", "aboutAndroid"):
            fm = re.search(r'val\s+' + key + r'\s*=\s*file\("([^"]+)"\)', rb)
            files[key] = fm.group(1) if fm else None
        donate_names = [m.group(1) for m in re.finditer(r'"([^"]+)"\s+to\s+"https?://[^"]+"', rb)]
        out["tasks"]["checkDonateLinks"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "credits_file": files["credits"],
            "distribution_file": files["distribution"],
            "about_desktop_file": files["aboutDesktop"],
            "about_android_file": files["aboutAndroid"],
            "required_donate_entries": donate_names,
            "required_count": len(donate_names),
            "requires_homepage_link": "InfoRowLink" in rb,
            "requires_donate_section": "DonateSection" in rb,
            "requires_credits_filter": "Credits.items.filter" in rb,
            "visible_in_check": "checkDonateLinks" in out["root_check_wiring"].get("targets", []),
        }

    # checkNoticeCredits (2026-12-28): NOTICE 的设计参考段必须列全 Credits.kt 的 REFERENCE 致谢
    tb = task_block(raw, masked, "checkNoticeCredits")
    if tb:
        rb = tb["raw_block"]
        notice_m = re.search(r'val\s+notice\s*=\s*file\("([^"]+)"\)', rb)
        credits_m = re.search(r'val\s+credits\s*=\s*file\("([^"]+)"\)', rb)
        ref_m = re.search(r'val\s+refs\s*=\s*Regex\("((?:[^"\\]|\\.)*)"\)', rb)
        out["tasks"]["checkNoticeCredits"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "notice_file": notice_m.group(1) if notice_m else None,
            "credits_file": credits_m.group(1) if credits_m else None,
            "notice_section_marker": "== 设计参考" if "== 设计参考" in rb else None,
            "reference_regex": ref_m.group(1) if ref_m else None,
            "visible_in_check": "checkNoticeCredits" in out["root_check_wiring"].get("targets", []),
        }

    # checkDependencyLicenses (2026-12-28): 第三方依赖许可证必须在白名单内，并产出 SBOM
    tb = task_block(raw, masked, "checkDependencyLicenses")
    if tb:
        rb = tb["raw_block"]
        la = re.search(r'val\s+licenseAllowlistFile\s*=\s*file\("([^"]+)"\)', raw)
        sd = re.search(r'val\s+licenseSbomDir\s*=\s*layout\.buildDirectory\.dir\("([^"]+)"\)', raw)
        modules = []
        mm = re.search(r'val\s+licenseSbomModules\s*=\s*linkedMapOf\s*\(', raw)
        if mm:
            p_open = raw.find("(", mm.end() - 1)
            p_close = balanced_end(masked, p_open, "(", ")")
            if p_close > p_open:
                for tm in re.finditer(r'"([:\w-]+)"\s+to\s+"([\w-]+)"', raw[p_open:p_close + 1]):
                    modules.append({"module": tm.group(1), "configuration": tm.group(2)})
        out["tasks"]["checkDependencyLicenses"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "allowlist_file": la.group(1) if la else None,
            "sbom_dir": sd.group(1) if sd else None,
            "sbom_modules": modules,
            "sbom_module_count": len(modules),
            "sbom_outputs": [n for n in ("THIRD-PARTY.txt", "THIRD-PARTY.json") if n in rb],
            "fails_on_empty_collection": "collected == 0" in rb,
            "uses_coordinate_overrides": "byCoordinates" in rb,
            "visible_in_check": "checkDependencyLicenses" in out["root_check_wiring"].get("targets", []),
        }

    # checkRuntimeModules (2026-12-28): 打包运行时 modules 必须含物理内存探测所需模块
    tb = task_block(raw, masked, "checkRuntimeModules")
    if tb:
        rb = tb["raw_block"]
        desktop_build = None
        dm = re.search(r"file\(\s*\"([^\"]+)\"\s*\)", rb)
        if dm:
            desktop_build = dm.group(1)
        required_modules = []
        rm = re.search(r"val\s+required\s*=\s*listOf\(([^)]*)\)", rb)
        if rm:
            required_modules = re.findall(r"\"([\w.]+)\"", rm.group(1))
        out["tasks"]["checkRuntimeModules"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "scanned_file": desktop_build,
            "required_modules": required_modules,
            "visible_in_check": "checkRuntimeModules" in out["root_check_wiring"].get("targets", []),
        }

    # checkMaintainabilityBaseline (2026-12-28): Gradle Exec 跑本脚本做接线/解析对账
    tb = task_block(raw, masked, "checkMaintainabilityBaseline")
    if tb:
        rb = tb["raw_block"]
        script_m = re.search(r"\"(tools/maintainability_baseline\.py)\"", raw)
        baseline_m = re.search(r"\"(gradle/unparsed-check-baseline\.txt)\"", raw)
        report_m = re.search(r"\"([^\"]*maintainability-baseline\.json)\"", raw)
        out["tasks"]["checkMaintainabilityBaseline"] = {
            "file": "build.gradle.kts",
            "start_line": tb["start_line"],
            "end_line": tb["end_line"],
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", rb) or [None, ""])[1],
            "script_file": script_m.group(1) if script_m else None,
            "baseline_file": baseline_m.group(1) if baseline_m else None,
            "report_file": report_m.group(1) if report_m else None,
            "always_runs": "upToDateWhen { false }" in rb,
            "visible_in_check": "checkMaintainabilityBaseline" in out["root_check_wiring"].get("targets", []),
        }

    # 源码门禁必须只在 src 下 walkTopDown：整模块扫描会踩到并行生成/删除的 build/generated（2026-12-30）
    src_walk_gates = []
    for name in out["root_check_wiring"].get("targets", []):
        tb = task_block(raw, masked, name)
        if not tb:
            continue
        rb = tb["raw_block"]
        if "walkTopDown()" not in rb:
            continue
        bounded = (".resolve(\"src\")" in rb) and ("root.walkTopDown()" not in rb)
        if name in out["tasks"] and isinstance(out["tasks"][name], dict):
            out["tasks"][name]["scan_under_src"] = bounded
        src_walk_gates.append({"task": name, "scan_under_src": bounded})
    out["source_walk_gates"] = {
        "bounded_to_src": [g["task"] for g in src_walk_gates if g["scan_under_src"]],
        "unbounded": [g["task"] for g in src_walk_gates if not g["scan_under_src"]],
    }

    wired_targets = out["root_check_wiring"].get("targets", [])
    out["unparsed_root_check_targets"] = [t for t in wired_targets if t not in out["tasks"]]

    # 未解析目标必须与本清单一致；不一致时 main 写盘后返回非零。
    baseline_rel = "gradle/unparsed-check-baseline.txt"
    baseline_path = repo / baseline_rel
    baseline_entries = []
    if baseline_path.is_file():
        for line in read_text(baseline_path).splitlines():
            t = line.strip()
            if t and not t.startswith("#"):
                baseline_entries.append(t)
    known = set(baseline_entries)
    unparsed_set = set(out["unparsed_root_check_targets"])
    out["unparsed_root_check_baseline"] = {
        "file": baseline_rel,
        "entries": len(baseline_entries),
        "registered": baseline_entries,
        "unregistered": [t for t in out["unparsed_root_check_targets"] if t not in known],
        "expired": [t for t in baseline_entries if t not in unparsed_set],
    }

    # Gradle-script references to runCatching / Outcome / Result
    refs = []
    for f in gradle_files(repo):
        fraw = read_text(f)
        fmasked = mask_kotlin(fraw)
        raw_lines = fraw.splitlines()
        masked_lines = fmasked.splitlines()
        for i, line in enumerate(raw_lines, 1):
            if re.search(r"\b(?:runCatching|Outcome|Result)\b", line):
                in_code = (i - 1 < len(masked_lines)) and bool(re.search(r"\b(?:runCatching|Outcome|Result)\b", masked_lines[i - 1]))
                refs.append({"file": relpath(repo, f), "line": i, "in_code": in_code, "text": line.strip()[:240]})
    task_names = []
    for f in gradle_files(repo):
        fraw = read_text(f)
        for m in re.finditer(r"tasks\.register(?:<[^>]*>)?\(\s*\"([A-Za-z_]\w*)\"", fraw):
            task_names.append({"name": m.group(1), "file": relpath(repo, f), "line": line_number(fraw, m.start())})
    out["registered_task_names"] = task_names
    out["failure_related_registered_task_names"] = sorted({t["name"] for t in task_names if re.search(r"runcatching|outcome|result", t["name"], re.I)})
    out["failure_contract_in_gradle_scripts"] = {
        "token_references": refs,
        "machine_gate_for_runCatching_Outcome_Result_usage": bool(out["failure_related_registered_task_names"]),
        "note": "True when a registered Gradle task name mentions runCatching/Outcome/Result (case-insensitive); see failure_related_registered_task_names. checkRunCatchingSafety freezes suspend-scope runCatching call sites in gradle/runCatching-baseline.txt (unregistered or expired entries fail); it is not a blanket ban on runCatching/Outcome/Result tokens.",
    }
    return out


def parse_app_desktop(repo: Path):
    ad_path = repo / "app-desktop" / "build.gradle.kts"
    raw = read_text(ad_path)
    masked = mask_kotlin(raw)
    manual = []
    for m in re.finditer(r"tasks\.register<JavaExec>\(\s*\"([A-Za-z_]\w*)\"\s*\)", raw):
        seg = brace_block(raw, masked, m.end())
        block_raw = raw[seg[0]:seg[1] + 1] if seg else ""
        manual.append({
            "name": m.group(1),
            "line": line_number(raw, m.start()),
            "description": (re.search(r"description\s*=\s*\"([^\"]*)\"", block_raw) or [None, ""])[1],
            "main_class": (re.search(r"mainClass\.set\(\"([^\"]*)\"\)", block_raw) or [None, ""])[1],
        })

    headless = []
    hm = re.search(r"val\s+headlessAcceptanceSpecs\s*=\s*listOf\s*\(", raw)
    if hm:
        open_i = raw.find("(", hm.end() - 1)
        close_i = balanced_end(masked, open_i, "(", ")")
        spec_src = raw[open_i:close_i + 1]
        for tm in re.finditer(r"Triple\(\s*\"([A-Za-z_]\w*)\"\s*,\s*\"([\w-]+)\"\s*,\s*\"([A-Za-z_]\w*)\"\s*\)", spec_src):
            headless.append({"task_name": tm.group(1), "dir_name": tm.group(2), "main_name": tm.group(3)})

    check_dep = []
    cm = re.search(r"tasks\.named\(\"check\"\)\s*\{([^}]*)\}", raw, re.S)
    if cm:
        for dm in re.finditer(r"dependsOn\s*\(([^)]*)\)", cm.group(1)):
            args = dm.group(1)
            for sm in re.finditer(r"\"([A-Za-z_]\w*)\"|([A-Za-z_]\w*)", args):
                name = sm.group(1) or sm.group(2)
                if name and name not in ("dependsOn",):
                    check_dep.append(name)

    verify_tb = task_block(raw, masked, "verifyHeadlessAcceptance")
    verify_deps = []
    if verify_tb:
        for dm in re.finditer(r"dependsOn\s*\(([^)]*)\)", verify_tb["raw_block"]):
            verify_deps += re.findall(r"[A-Za-z_]\w*", dm.group(1))

    return {
        "file": "app-desktop/build.gradle.kts",
        "manual_javaexec_count": len(manual),
        "manual_javaexec_tasks": manual,
        "generated_headless_javaexec_count": len(headless),
        "generated_headless_javaexec_tasks": headless,
        "check_depends_on": sorted(set(check_dep)),
        "verify_headless_task": None if not verify_tb else {
            "start_line": verify_tb["start_line"],
            "end_line": verify_tb["end_line"],
            "depends_on": verify_deps,
        },
        "manual_tasks_directly_in_check_depends_on": sorted(set(t["name"] for t in manual) & set(check_dep)),
        "manual_tasks_all_outside_check": not (set(t["name"] for t in manual) & set(check_dep)),
    }


# ---------------------------------------------------------------------------
# Git snapshot (read-only commands)
# ---------------------------------------------------------------------------

def git_bytes(repo: Path, args):
    try:
        p = subprocess.run(["git", "-C", str(repo)] + args, capture_output=True)
    except (OSError, FileNotFoundError):
        return None
    return p.stdout if p.returncode == 0 else None


def git_snapshot(repo: Path):
    head_b = git_bytes(repo, ["rev-parse", "HEAD"])
    branch_b = git_bytes(repo, ["rev-parse", "--abbrev-ref", "HEAD"])
    status_b = git_bytes(repo, ["status", "--short"])
    diff_b = git_bytes(repo, ["diff"])
    stat_b = git_bytes(repo, ["diff", "--stat"])
    untracked_b = git_bytes(repo, ["ls-files", "--others", "--exclude-standard"])
    out = {}
    if head_b is not None:
        out["head"] = head_b.decode("utf-8", "replace").strip()
    if branch_b is not None:
        out["branch"] = branch_b.decode("utf-8", "replace").strip()
    if status_b is not None:
        lines = status_b.decode("utf-8", "replace").splitlines()
        out["status_short_lines"] = len(lines)
        out["status_short"] = lines
        out["status_counts"] = {
            "untracked": sum(1 for l in lines if l.startswith("??")),
            "modified": sum(1 for l in lines if l[:2].strip() == "M"),
            "deleted": sum(1 for l in lines if l[:2].strip() == "D"),
            "other": sum(1 for l in lines if l.startswith("??") is False and l[:2].strip() not in ("M", "D")),
        }
    if diff_b is not None:
        out["diff_sha256"] = hashlib.sha256(diff_b).hexdigest()
        out["diff_bytes"] = len(diff_b)
    if stat_b is not None:
        sl = stat_b.decode("utf-8", "replace").strip().splitlines()
        out["diff_stat_last_line"] = sl[-1] if sl else ""
    if untracked_b is not None:
        ul = untracked_b.decode("utf-8", "replace").splitlines()
        out["untracked_files_all"] = ul
        out["untracked_files_all_count"] = len(ul)
    return out


# ---------------------------------------------------------------------------
# Main
# ---------------------------------------------------------------------------

METHODOLOGY = {
    "schema": SCHEMA,
    "masking": "Before any counting, comments (// and nested /* */) and string/char literals (including raw triple-quoted strings and template interpolation contents) are replaced by spaces in place; newlines and offsets are preserved. Everything inside those regions is excluded from all counts.",
    "core_declarations": {
        "scope": "core/src/main/**/*.kt (discovered under core/src/* source sets whose name does not contain test).",
        "rule": "Named declarations (object|interface|class) whose opening position has Kotlin brace depth 0 are top-level. Modifier chain may include public/private/internal/sealed/data/fun/inner/expect/actual/... and annotations. data object counts as object; sealed interface and fun interface count as interface.",
        "excluded_from_top_level": "Named companion objects and unnamed companion object { ... } blocks are counted as companion_objects (named vs unnamed split reported), never as top-level. Named nested objects at brace depth > 0 are excluded from top_level and split into nested_objects (incl. data) and nested_data_objects; named nested interfaces and nested classes are counted separately. Anonymous object expressions (object : Type) are not named declarations and are not counted; text inside comments/strings is masked and never counted.",
    },
    "ui_object_usage": {
        "scope": "ui/src/**/*.kt source sets whose name does not contain test (today only ui/src/jvmMain).",
        "rule": "Count textual member accesses Name.member where Name is the simple name of a core top-level object; import/package lines are excluded. member_accesses counts every such access; call_like_accesses is the subset whose member is immediately followed by ( or by <...>(. Counts are syntactic and include pure helper/data objects (e.g. text tables): they are NOT a count of services that must be extracted behind interfaces.",
        "caveats": "Name collisions with UI-local declarations are reported separately; fully-qualified uses and local aliases are not resolved.",
    },
    "ui_backend_injection": {
        "scope": "same UI main scope as above.",
        "rule": "launcher_backend_type_references counts token LauncherBackend; backend_parameter_declarations counts tokens identifier: LauncherBackend (any identifier name, distribution reported); member accesses count identifier backend followed by . / ?. / !!., and separately local alias backendRef followed by the same; total is their sum. Only simple names backend/backendRef are counted; other aliases are not resolved.",
    },
    "failure_expressions": {
        "scope": "all *.kt under each module's src/* source sets; split into main (set name without test) and test (name contains test).",
        "rule": "token counts in masked code: runCatching, Outcome, Result, Result< (explicit generic spelling), kotlin.Result (qualified), and Result.success/failure (companion calls). Whole-word matching. The Result token count includes user-defined types named Result; declarations_named_Result lists top-level and named nested type declarations carrying that name with a top_level flag (companion objects are not listed). This is token distribution, not a call graph.",
    },
    "gradle_facts": {
        "scope": "build.gradle.kts, core/ui/app-desktop/androidApp build.gradle.kts.",
"rule": "Task blocks and registered keys are parsed from the Kotlin DSL source; masked text is used for brace/paren balance; raw text is used only to read string literals. checkCancellationSafety fields are derived from its block text; checkGlobalState keys from the inRegister mapOf keys; checkRuntimeModules fields come from its required modules list and the scanned desktop build path; checkMaintainabilityBaseline fields come from its script/baseline/report paths. Any root-check task whose block calls walkTopDown() gets scan_under_src, true only if the block resolves \"src\" and never calls root.walkTopDown(); checks.source_walk_gates lists bounded_to_src and unbounded, and any unbounded task makes the script exit 1 after writing the JSON. unparsed_root_check_targets lists root check dependsOn targets that have no parsed task block; they must match gradle/unparsed-check-baseline.txt. A target absent from that list is reported under checks.unparsed_root_check_baseline.unregistered, an entry that is parsed or no longer wired under .expired, and either condition makes the script exit 1 after writing the JSON.",
    },
}


def build_payload(repo: Path):
    sets = module_source_sets(repo)
    core_main, _ = split_main_test(sets.get("core", {}))
    ui_main, _ = split_main_test(sets.get("ui", {}))

    core_decls, excluded = scan_declarations(repo, core_main)
    objects = [d for d in core_decls if d["kind"] == "object"]
    interfaces = [d for d in core_decls if d["kind"] == "interface"]
    classes = [d for d in core_decls if d["kind"] == "class"]
    # UI-local declarations for collision reporting
    ui_decls, _ = scan_declarations(repo, ui_main)
    ui_object_homonyms = sorted({d["name"] for d in ui_decls if d["kind"] == "object"} & {o["name"] for o in objects})
    ui_type_homonyms = sorted({d["name"] for d in ui_decls if d["kind"] in ("object", "interface")} & {o["name"] for o in objects + interfaces})

    checks = parse_checks(repo)
    global_state = checks["tasks"].get("checkGlobalState", {})
    global_keys = set(global_state.get("registered_keys", []))
    state_owners = {k.split(".", 1)[0] for k in global_keys}

    usage = count_object_usage(repo, ui_main, objects)
    used_list = []
    for name, rec in sorted(usage.items(), key=lambda kv: (-kv[1]["member_accesses"], kv[0])):
        used_list.append({
            "name": name,
            "member_accesses": rec["member_accesses"],
            "call_like_accesses": rec["call_like_accesses"],
            "file_count": rec["file_count"],
            "files": rec["files"],
            "registered_global_state_owner": name in state_owners,
        })
    total_member = sum(r["member_accesses"] for r in used_list)
    total_calls = sum(r["call_like_accesses"] for r in used_list)
    accessed_objects = [r for r in used_list if r["member_accesses"] > 0]

    backend = scan_backend(repo, ui_main)
    failures = scan_failure_tokens(repo, sets)
    result_decls = []
    for module in MODULES:
        module_main, module_test = split_main_test(sets.get(module, {}))
        for label, files in (("main", module_main), ("test", module_test)):
            decls_here, _ = scan_declarations(repo, files, include_nested=True)
            for d in decls_here:
                if d["kind"] in ("class", "interface", "object") and d["name"] == "Result":
                    result_decls.append({
                        "module": module,
                        "source": label,
                        "kind": d["kind"],
                        "file": d["file"],
                        "line": d["line"],
                        "modifiers": d["modifiers"],
                        "top_level": d["top_level"],
                    })
    failures["declarations_named_Result"] = result_decls
    failures["note"] = "Result token count includes user-defined types named Result; declarations_named_Result lists top-level and named nested type declarations with that name (top_level flag). kotlin.Result qualified uses and Result.success/failure calls are separate token counts."
    appdesk = parse_app_desktop(repo)
    git = git_snapshot(repo)

    payload = {
        "schema": SCHEMA,
        "generated_at": _dt.datetime.now().astimezone().isoformat(timespec="seconds"),
        "environment": {"python": platform.python_version(), "platform": platform.platform()},
        "repo": {"path": str(repo), **git},
        "methodology": METHODOLOGY,
        "core_types": {
            "top_level_object_count": len(objects),
            "top_level_interface_count": len(interfaces),
            "top_level_class_count_for_context": len(classes),
            "objects": {
                "total": len(objects),
                "data_object": sum(1 for d in objects if d["data_object"]),
                "plain_object": sum(1 for d in objects if not d["data_object"]),
                "declarations": objects,
            },
            "interfaces": {
                "total": len(interfaces),
                "sealed_interface": sum(1 for d in interfaces if d["sealed"]),
                "fun_interface": sum(1 for d in interfaces if d["fun_interface"]),
                "plain_or_other": sum(1 for d in interfaces if not d["sealed"] and not d["fun_interface"]),
                "declarations": interfaces,
            },
            "excluded_nested_or_companion": excluded,
            "source_files_scanned": len(core_main),
        },
        "ui_core_object_usage": {
            "scope_source_files": len(ui_main),
            "core_top_level_objects": len(objects),
            "core_objects_accessed": len(accessed_objects),
            "core_objects_not_accessed": len(objects) - len(accessed_objects),
            "total_member_accesses": total_member,
            "total_call_like_accesses": total_calls,
            "objects_accessed_with_global_state_registration": [r["name"] for r in accessed_objects if r["registered_global_state_owner"]],
            "ui_local_object_name_collisions_with_core_objects": ui_object_homonyms,
            "ui_local_type_name_collisions_with_core_types": ui_type_homonyms,
            "per_object": used_list,
        },
        "ui_backend_injection": backend,
        "failure_expressions": failures,
        "checks": checks,
        "app_desktop": appdesk,
        "global_mutable_state": {
            "registered_count": global_state.get("registered_count"),
            "registered_keys": global_state.get("registered_keys", []),
            "registered_by_owner": global_state.get("registered_by_owner", {}),
        },
    }
    return payload


def main(argv=None):
    parser = argparse.ArgumentParser(description="Platypus maintainability baseline counters (read-only).")
    parser.add_argument("--repo", default=None, help="repository root (default: parent of tools/)")
    parser.add_argument("--out", default=None, help="write JSON to this path instead of stdout")
    args = parser.parse_args(argv)

    repo = Path(args.repo).resolve() if args.repo else Path(__file__).resolve().parent.parent
    if not (repo / "core").is_dir():
        print("error: repo root not found: " + str(repo), file=sys.stderr)
        return 2
    payload = build_payload(repo)
    text = json.dumps(payload, ensure_ascii=False, indent=2) + "\n"
    if args.out:
        out = Path(args.out)
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(text, encoding="utf-8", newline="\n")
        print("wrote " + str(out) + " (" + str(len(text.encode("utf-8"))) + " bytes)")
    else:
        sys.stdout.write(text)
    baseline = payload.get("checks", {}).get("unparsed_root_check_baseline", {})
    unregistered = baseline.get("unregistered", [])
    expired = baseline.get("expired", [])
    unbounded_walks = payload.get("checks", {}).get("source_walk_gates", {}).get("unbounded", [])
    if unregistered or expired or unbounded_walks:
        print("error: 根 check 接线与 tools/maintainability_baseline.py 的解析结果不一致：", file=sys.stderr)
        if unregistered:
            print("  未解析且未登记进 gradle/unparsed-check-baseline.txt：" + "、".join(unregistered), file=sys.stderr)
        if expired:
            print("  gradle/unparsed-check-baseline.txt 已过期（已解析或不再接线）：" + "、".join(expired), file=sys.stderr)
        if unbounded_walks:
            print("  源码门禁仍在整模块 walkTopDown()，必须改为 file(module).resolve(\"src\").walkTopDown()：" + "、".join(unbounded_walks), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
