#!/usr/bin/env python3
"""Static release checks for RWPP-GameStartAlert 1.2.4."""
from pathlib import Path
from zipfile import ZipFile
import sys

jar = Path(sys.argv[1] if len(sys.argv) > 1 else "dist/RWPP-GameStartAlert-1.2.4.jar")
if not jar.is_file():
    raise SystemExit(f"JAR not found: {jar}")

ui_source = Path("src/main/java/cn/milkkfc/rwpp/gamestartalert/GameStartAlertSettingsUi.java")
ext_source = Path("src/main/java/cn/milkkfc/rwpp/gamestartalert/GameStartAlertExtension.java")
ui_text = ui_source.read_text(encoding="utf-8")
ext_text = ext_source.read_text(encoding="utf-8")
assert "MutableState<GameStartAlertExtension.SettingsDraft>" in ui_text
assert "draftState.getValue()" in ui_text
assert "draftState.setValue(extension.getSettingsDraft())" in ui_text
assert '"rwpp-client"' in ext_text
assert "AeroSettingTextField(" in ui_text
assert "draft.customOggPath," + "\n                true," in ui_text, "Text field must explicitly enable editing"
assert "Integer.MAX_VALUE," in ui_text, "Text field must use an effectively unlimited character limit"
assert "Function1<Integer, Boolean> isItemEnabled = index -> Boolean.TRUE;" in ui_text

with ZipFile(jar) as zf:
    names = set(zf.namelist())
    descriptor = zf.read("META-INF/extension.properties").decode("ISO-8859-1")
    required = [
        "id=cn.milkkfc.rwpp.gamestartalert",
        "version=1.2.4",
        r"authors=ChatGPT\u3001milkist",
        r"description=\u5728\u6e38\u620f\u5f00\u59cb\u65f6\u89e6\u53d1Windows\u4efb\u52a1\u680f\u56fe\u6807\u95ea\u70c1\u63d0\u793a\uff0c\u5e76\u64ad\u653e\u4e00\u6bb5\u63d0\u793a\u97f3\u3002\u63d0\u793a\u97f3\u53ef\u4ee5\u81ea\u5b9a\u4e49",
        "minRwmlVersion=1.0.5",
        "dependsOn=io.github.rwpp>=2.3.1",
        "mainClass=cn.milkkfc.rwpp.gamestartalert.GameStartAlertExtension",
    ]
    for item in required:
        assert item in descriptor, f"Missing descriptor item: {item}"

    assert "META-INF/rwml/class-patches.properties" not in names, "Unexpected RWML patch registration"
    assert not any("SettingsScreen" in name for name in names), "Unexpected SettingsScreen patch class"
    forbidden_prefixes = (
        "io/github/rwpp/",
        "io/github/rwml/",
        "kotlin/",
        "androidx/compose/",
        "com/sun/jna/",
    )
    bundled = [name for name in names if name.endswith(".class") and name.startswith(forbidden_prefixes)]
    assert not bundled, f"Unexpected bundled host dependency classes: {bundled[:10]}"

    required_classes = [
        "cn/milkkfc/rwpp/gamestartalert/GameStartAlertExtension.class",
        "cn/milkkfc/rwpp/gamestartalert/GameStartAudio.class",
        "cn/milkkfc/rwpp/gamestartalert/GameStartAlertSettingsUi.class",
        "cn/milkkfc/rwpp/gamestartalert/WindowsTaskbarAlert.class",
    ]
    for item in required_classes:
        assert item in names, f"Missing compiled class: {item}"

print(f"PASS: {jar}")
print("PASS: RWML 1.0.5 / RWPP 2.3.1 descriptor constraints")
print("PASS: client SettingsSections category")
print("PASS: Compose-observable draft state for immediate UI updates")
print("PASS: AeroSettingTextField explicitly enabled")
print("PASS: AeroSettingTextField uses Integer.MAX_VALUE length limit")
print("PASS: no Mixin/ASM/ClassFilePatch or SettingsScreen patch")
print("PASS: RWPP/RWML/Kotlin/Compose host classes are not bundled")
