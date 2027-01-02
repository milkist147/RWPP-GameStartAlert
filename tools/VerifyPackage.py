#!/usr/bin/env python3
"""Static release checks for RWPP-GameStartAlert 1.2.5."""
from pathlib import Path
from zipfile import ZipFile
import sys

root = Path(__file__).resolve().parents[1]
jar = Path(sys.argv[1]) if len(sys.argv) > 1 else root / "dist/RWPP-GameStartAlert-1.2.5.jar"
if not jar.is_file():
    raise SystemExit(f"JAR not found: {jar}")

source_root = root / "src/main/java/cn/milkkfc/rwpp/gamestartalert"
ui_text = (source_root / "GameStartAlertSettingsUi.java").read_text(encoding="utf-8")
ext_text = (source_root / "GameStartAlertExtension.java").read_text(encoding="utf-8")
button_text = (source_root / "AeroButtons.java").read_text(encoding="utf-8")
audio_text = (source_root / "GameStartAudio.java").read_text(encoding="utf-8")

assert '"rwpp-client"' in ext_text
assert "AeroSettingTextField(" in ui_text
assert "Integer.MAX_VALUE," in ui_text
assert "draft.customOggPath,\n                true," in ui_text, "Text field must explicitly enable editing"
assert "ExtensionFileBridge.INSTANCE" in ext_text
assert "getOpenDocument()" in ext_text
assert "getReleaseImportedDocument()" in ext_text
assert "AeroButton-NpZTi58" in button_text
assert "MethodHandles.lookup().findStatic" in button_text
assert '"多个自定义 OGG（随机播放）"' in ext_text
assert "MAX_RANDOM_SOUNDS = 64" in ext_text
assert "ThreadLocalRandom.current().nextInt" in ext_text
assert 'audio.play(8, selected, context, "start-game-event-random-ogg")' in ext_text
assert "choice == 7 || choice == 8" in audio_text
assert "randomOgg.legacyMigrationDone" in ext_text
assert "settings-preview" in ext_text

with ZipFile(jar) as zf:
    names = set(zf.namelist())
    descriptor = zf.read("META-INF/extension.properties").decode("ISO-8859-1")
    required = [
        "id=cn.milkkfc.rwpp.gamestartalert",
        "version=1.2.5",
        r"authors=ChatGPT\u3001milkist",
        r"description=\u5728\u6e38\u620f\u5f00\u59cb\u65f6\u89e6\u53d1Windows\u4efb\u52a1\u680f\u56fe\u6807\u95ea\u70c1\u63d0\u793a\uff0c\u5e76\u64ad\u653e\u4e00\u6bb5\u63d0\u793a\u97f3\u3002\u63d0\u793a\u97f3\u53ef\u4ee5\u81ea\u5b9a\u4e49",
        "minRwmlVersion=1.0.5",
        "dependsOn=io.github.rwpp>=2.3.1",
        "mainClass=cn.milkkfc.rwpp.gamestartalert.GameStartAlertExtension",
    ]
    for item in required:
        assert item in descriptor, f"Missing descriptor item: {item}"

    assert "META-INF/rwml/class-patches.properties" not in names
    assert not any("SettingsScreen" in name for name in names)
    forbidden_prefixes = (
        "io/github/rwpp/", "io/github/rwml/", "kotlin/",
        "androidx/compose/", "com/sun/jna/", "org/objectweb/asm/",
    )
    bundled = [name for name in names if name.endswith(".class") and name.startswith(forbidden_prefixes)]
    assert not bundled, f"Unexpected bundled host dependency classes: {bundled[:10]}"

    required_classes = [
        "cn/milkkfc/rwpp/gamestartalert/GameStartAlertExtension.class",
        "cn/milkkfc/rwpp/gamestartalert/GameStartAudio.class",
        "cn/milkkfc/rwpp/gamestartalert/GameStartAlertSettingsUi.class",
        "cn/milkkfc/rwpp/gamestartalert/AeroButtons.class",
        "cn/milkkfc/rwpp/gamestartalert/WindowsTaskbarAlert.class",
    ]
    for item in required_classes:
        assert item in names, f"Missing compiled class: {item}"

print(f"PASS: {jar}")
print("PASS: descriptor targets RWML 1.0.5 / RWPP 2.3.1+")
print("PASS: official rwpp-client SettingsSections registration")
print("PASS: editable text field uses enabled=true / Integer.MAX_VALUE")
print("PASS: official ExtensionFileBridge document import and release APIs")
print("PASS: public AeroButton method handle, preview, and random OGG library")
print("PASS: one-time 1.2.4 single-OGG migration")
print("PASS: no RWML patch registration, SettingsScreen patch, or bundled host classes")
