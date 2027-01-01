"""Exercise the exact APK downloaded from the build. Use a clean emulator only."""
import pathlib
import re
import subprocess
import time
from xml.etree import ElementTree

PACKAGE = "com.shixing.guard"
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
    print(shell("am", "start", "-W", "-n", PACKAGE + "/com.shixing.app.MainActivity"), flush=True)


def fixture(name="alpha"):
    print(shell("am", "start", "-W", "-n", f"dev.shixing.{name}/android.app.Activity"), flush=True)


def visible():
    windows = shell("dumpsys", "window", "windows")
    return "拾星应用守护" in windows


def await_gate(want):
    for _ in range(20):
        if visible() == want:
            return
        time.sleep(0.45)
    raise AssertionError(("Unexpected overlay state", want))


def data():
    prefs = adb("exec-out", "run-as", PACKAGE, "cat", "shared_prefs/stars.xml")
    return {v.get("name"): int(v.get("value")) for v in ElementTree.fromstring(prefs).iter("int")}


def guard_test():
    assert shell("getprop", "ro.kernel.qemu") == "1" or shell("getprop", "ro.boot.qemu") == "1"
    assert "AccessibilityService" not in shell("dumpsys", "package", PACKAGE)
    tap("选择应用      0 个已选")
    tap("AAA alpha")
    tap("保存")
    find("选择应用      1 个已选")
    capture("05-permissions")
    shell("input", "keyevent", "KEYCODE_HOME")
    for op in ["GET_USAGE_STATS", "SYSTEM_ALERT_WINDOW"]:
        shell("appops", "set", PACKAGE, op, "allow")
    launch()
    tap("守护")
    find("使用情况访问权限      已允许")
    find("悬浮窗      已允许")
    tap("启动守护")
    find("测试拦截")
    capture("06-running")
    fixture("beta")
    time.sleep(2)
    assert not visible(), "Unselected package blocked"
    fixture()
    await_gate(True)
    find("是习惯，还是需要？")
    capture("07-prompt")
    tap("退出应用，点亮一颗星")
    await_gate(False)
    time.sleep(2)
    assert "dev.shixing.alpha" not in shell("dumpsys", "activity", "top").split("ACTIVITY ")[-1].splitlines()[0]
    assert data().get("count") == 1, data()
    print("Verified home and a single new star", flush=True)
    fixture()
    await_gate(True)
    tap("申请使用")
    find("解锁 2 分钟")
    capture("08-duration")
    tap("自定义")
    tap("解锁 1 分钟")
    since = time.monotonic()
    await_gate(False)
    time.sleep(2)
    assert any(key.endswith("_open.dev.shixing.alpha") and n == 1 for key, n in data().items())
    fixture("beta")
    time.sleep(1.5)
    assert not visible()
    fixture()
    time.sleep(1.5)
    assert not visible(), "Early reblock"
    while time.monotonic() - since < 54:
        assert not visible(), "Early expiry"
        time.sleep(3)
    await_gate(True)
    elapsed = time.monotonic() - since
    print(f"Re-blocked after {elapsed:.1f} seconds", flush=True)
    assert 57 <= elapsed < 72, elapsed
    find("这次的时间到了")
    capture("09-expired")
    fixture("beta")
    await_gate(False)
    launch()
    tap("星空")
    tap("开始专注")
    fixture()
    await_gate(True)
    find("专注还在继续")
    capture("10-focus-gate")
    tap("紧急使用 1 分钟")
    await_gate(False)
    assert data().get("count") == 1
    launch()
    tap("守护")
    tap("停止守护")
    find("守护未启动")
    fixture()
    time.sleep(2)
    assert not visible()
    print("Verified focus, emergency, and stop", flush=True)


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
    tap("守护")
    guard_test()
    print("Smoke test passed")
except Exception:
    capture("failure")
    print(shell("dumpsys", "window", "windows")[:1200])
    print(shell("logcat", "-b", "crash", "-d")[-3500:])
    raise
