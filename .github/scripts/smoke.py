"""Exercise the exact APK downloaded from the build. Use a clean emulator only."""
import pathlib
import re
import subprocess
import time
from xml.etree import ElementTree

PACKAGE = "com.shixing.app"
OUT = pathlib.Path("screenshots")


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=35)


def shell(*args):
    return adb("shell", *args).decode("utf-8").strip()


def capture(name):
    (OUT / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))


def find(label):
    seen = []
    for _ in range(4):
        time.sleep(0.55)
        shell("uiautomator", "dump", "/sdcard/window.xml")
        ui = ElementTree.fromstring(adb("exec-out", "cat", "/sdcard/window.xml"))
        seen = [el.get("text") for el in ui.iter("node") if el.get("text")]
        for el in ui.iter("node"):
            if el.get("text") == label:
                print("OK", label, flush=True)
                return el
    raise AssertionError((label, seen))


def tap(label):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", find(label).get("bounds")))
    shell("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))


def launch():
    print(shell("am", "start", "-W", "-n", PACKAGE + "/.MainActivity"), flush=True)


try:
    launch()
    find("开始专注")
    capture("01-sky")
    tap("5 分")
    tap("开始专注")
    find("提前结束")
    capture("02-focus")
    shell("am", "force-stop", PACKAGE)
    launch()
    tap("提前结束")
    tap("结束")
    find("开始专注")
    tap("记录")
    find("拾星记录")
    capture("03-history")
    tap("守护")
    find("应用守护")
    capture("04-guard")
    tap("星空")
    find("开始专注")
    print("Smoke test passed")
except Exception:
    capture("failure")
    print(shell("logcat", "-b", "crash", "-d")[-3500:])
    raise
