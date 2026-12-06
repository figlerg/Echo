#!/usr/bin/env python3
"""Install the app on a running emulator and screenshot every screen.

Navigation goes through the accessibility tree: dump it, look up a visible label and
tap its centre. That way the app needs no test dependency at all. The screen list is
read out of Exercise.kt, so it cannot drift away from the app.

Usage (an emulator or device must already be connected):
    python3 tools/screenshots.py --apk path/to/app-release.apk --out screenshots
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ElementTree
from pathlib import Path

PACKAGE = "io.github.figlerg.echo"
ACTIVITY = f"{PACKAGE}/.MainActivity"
EXERCISE_KT = Path("app/src/main/kotlin/io/github/figlerg/echo/data/Exercise.kt")
STRUDEL_MD = Path("app/src/main/assets/strudel.md")
STRUDEL_LABEL = "Strudel"
SETTINGS_LABEL = "Einstellungen und Statistik"
STATS_LABEL = "Statistik und Übungszeit"
KNOWLEDGE_LABEL = "Grundwissen"
KNOWLEDGE_TABS = ["Klavier", "Gitarre"]


def adb(*args: str) -> str:
    done = subprocess.run(["adb", *args], capture_output=True, check=True)
    return done.stdout.decode("utf-8", errors="replace")


def adb_bytes(*args: str) -> bytes:
    return subprocess.run(["adb", *args], capture_output=True, check=True).stdout


# --- the app's own screen list ------------------------------------------------------


def read_screens() -> list[tuple[str, list[str]]]:
    """Categories in app order, each with the titles of its exercises."""
    source = EXERCISE_KT.read_text(encoding="utf-8")
    categories = re.findall(r'^ {4}(\w+)\("([^"]+)",', source, re.MULTILINE)
    exercises = re.findall(r'^ {4}\w+\(Category\.(\w+), "([^"]+)"', source, re.MULTILINE)
    if not categories or not exercises:
        sys.exit(f"Keine Übungen in {EXERCISE_KT} gefunden.")
    return [
        (title, [name for category, name in exercises if category == key])
        for key, title in categories
    ]


def read_strudel_chapters() -> list[str]:
    return [line[2:].strip() for line in STRUDEL_MD.read_text(encoding="utf-8").splitlines() if line.startswith("# ")]


# --- reading and driving the screen -------------------------------------------------


def dump() -> list[tuple[str, tuple[int, int], int]]:
    """Every labelled node as (label, centre, area), largest area last."""
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb_bytes("exec-out", "cat", "/sdcard/ui.xml").decode("utf-8", errors="replace")
    nodes: list[tuple[str, tuple[int, int], int]] = []
    for node in ElementTree.fromstring(xml).iter("node"):
        label = node.get("text") or node.get("content-desc") or ""
        bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
        if not label.strip() or not bounds:
            continue
        left, top, right, bottom = (int(value) for value in bounds.groups())
        centre = ((left + right) // 2, (top + bottom) // 2)
        nodes.append((label, centre, (right - left) * (bottom - top)))
    return sorted(nodes, key=lambda entry: entry[2])


def find(
    label: str,
    nodes: list[tuple[str, tuple[int, int], int]],
    exact: bool = False,
) -> tuple[int, int] | None:
    """Centre of the node matching label, from the most to the least specific match.

    Compose merges a card into a single node, so its label reads like
    "Notenlesen, Noten benennen, 80 %". Matching a whole segment first keeps
    "Notenlesen" from hitting "Notenlesen auf Zeit". With exact, only whole
    texts or whole segments count.
    """
    def segments(text: str) -> list[str]:
        return [part.strip() for part in re.split(r", |\n", text)]

    matchers = [
        lambda text: text.strip() == label,
        lambda text: label in segments(text),
    ]
    if not exact:
        matchers += [
            lambda text: text.strip().startswith(label),
            lambda text: label in text,
        ]
    for matches in matchers:
        # Nodes are sorted by area, so the first hit is the smallest, most specific one.
        for text, centre, _ in nodes:
            if matches(text):
                return centre
    return None


def dismiss_system_dialog(nodes: list[tuple[str, tuple[int, int], int]]) -> bool:
    """A slow emulator likes to show "X isn't responding" on top of the app; wait it out."""
    if not any("isn't responding" in text or "reagiert nicht" in text for text, _, _ in nodes):
        return False
    button = find("Wait", nodes, exact=True) or find("Warten", nodes, exact=True)
    if not button:
        return False
    print("  Systemdialog weggeklickt")
    adb("shell", "input", "tap", str(button[0]), str(button[1]))
    time.sleep(1.0)
    return True


def tap(label: str, timeout: float = 20.0) -> None:
    """Wait for a label, tap it and wait until the screen has actually changed."""
    deadline = time.monotonic() + timeout
    while True:
        nodes = dump()
        if dismiss_system_dialog(nodes):
            continue
        centre = find(label, nodes)
        if centre:
            break
        if time.monotonic() > deadline:
            visible = " | ".join(sorted({text for text, _, _ in nodes}))
            sys.exit(f'"{label}" nicht gefunden. Sichtbar war: {visible}')
        time.sleep(0.5)

    before = [text for text, _, _ in nodes]
    adb("shell", "input", "tap", str(centre[0]), str(centre[1]))
    changed = time.monotonic() + 5.0
    while time.monotonic() < changed:
        time.sleep(0.4)
        if [text for text, _, _ in dump()] != before:
            break
    # Exercises draw a fretboard or staff right after; give that a moment to settle.
    time.sleep(0.6)


def back_until(label: str, attempts: int = 3) -> None:
    """Press back until label shows up.

    One press per level is not enough: an open soft keyboard takes the first
    press for itself and the screen stays where it is.
    """
    for _ in range(attempts):
        dismiss_system_dialog(dump())
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(0.8)
        if find(label, dump(), exact=True):
            return
    visible = " | ".join(sorted({text for text, _, _ in dump()}))
    sys.exit(f'Nach {attempts}x Zurück kein "{label}" zu sehen. Sichtbar war: {visible}')


def shot(out: Path, name: str) -> None:
    target = out / f"{name}.png"
    target.write_bytes(adb_bytes("exec-out", "screencap", "-p"))
    print(f"  {target} ({target.stat().st_size // 1024} kB)")


def slug(text: str) -> str:
    table = str.maketrans({"ä": "ae", "ö": "oe", "ü": "ue", "Ä": "ae", "Ö": "oe", "Ü": "ue", "ß": "ss"})
    return re.sub(r"[^a-z0-9]+", "-", text.lower().translate(table)).strip("-")


# --- the tour -----------------------------------------------------------------------


def screens_in(screens: list[tuple[str, list[str]]], category: str) -> list[str]:
    return next(exercises for title, exercises in screens if title == category)


def capture(out: Path, prefix: str, screens: list[tuple[str, list[str]]]) -> None:
    adb("shell", "am", "force-stop", PACKAGE)
    adb("shell", "am", "start", "-n", ACTIVITY)
    time.sleep(3.0)
    dismiss_system_dialog(dump())

    step = 0

    def numbered(name: str) -> str:
        nonlocal step
        step += 1
        return f"{prefix}{step:02d}-{slug(name)}"

    shot(out, numbered("start"))
    for category, exercises in screens:
        tap(category)
        shot(out, numbered(category))
        for exercise in exercises:
            tap(exercise)
            shot(out, numbered(exercise))
            # Another exercise's title only appears on the category screen, never on this one.
            back_until(next((title for title in exercises if title != exercise), category))
        back_until(SETTINGS_LABEL)

    tap(SETTINGS_LABEL)
    shot(out, numbered("einstellungen"))
    tap(STATS_LABEL)
    shot(out, numbered("statistik"))
    back_until(SETTINGS_LABEL)

    tap(KNOWLEDGE_LABEL)
    shot(out, numbered("grundwissen-blockfloete"))
    for tab in KNOWLEDGE_TABS:
        tap(tab)
        shot(out, numbered(f"grundwissen-{tab}"))
    back_until(SETTINGS_LABEL)

    tap(STRUDEL_LABEL)
    chapters = read_strudel_chapters()
    shot(out, numbered(f"strudel-{chapters[0]}"))
    for chapter in chapters[1:]:
        tap(chapter)
        shot(out, numbered(f"strudel-{chapter}"))
    back_until(SETTINGS_LABEL)

    # The recorder input only shows up after switching to it, which the tour above never does.
    category_of = {exercise: category for category, exercises in screens for exercise in exercises}
    for exercise, switch in (("Flötengriffe", "Ton greifen"), ("Notenlesen", "Flöte")):
        tap(category_of[exercise])
        tap(exercise)
        tap(switch)
        shot(out, numbered(f"{exercise}-{switch}"))
        back_until(next(title for title in screens_in(screens, category_of[exercise]) if title != exercise))
        back_until(SETTINGS_LABEL)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", required=True, type=Path)
    parser.add_argument("--out", default=Path("screenshots"), type=Path)
    parser.add_argument("--theme", default="dark", choices=["dark", "light", "both"])
    args = parser.parse_args()

    args.out.mkdir(parents=True, exist_ok=True)
    screens = read_screens()

    adb("wait-for-device")
    print(f"Installiere {args.apk}")
    adb("install", "-r", "-g", str(args.apk))

    themes = ["dark", "light"] if args.theme == "both" else [args.theme]
    for theme in themes:
        print(f"Farbschema: {theme}")
        adb("shell", "cmd", "uimode", "night", "yes" if theme == "dark" else "no")
        time.sleep(1.5)
        capture(args.out, f"{theme}-" if len(themes) > 1 else "", screens)

    print(f"{len(list(args.out.glob('*.png')))} Screenshots in {args.out}")


if __name__ == "__main__":
    main()
