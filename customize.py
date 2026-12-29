#!/usr/bin/env python3
"""Gắn launcher.conf, icon.png và giao diện trong overlay/ vào mã nguồn Amethyst-Android.

Cách dùng: python3 customize.py <thư-mục-Amethyst-Android>
Chỉ chạy trên bản mã nguồn mới tải (chạy lần 2 sẽ báo lỗi).
"""
import colorsys
import re
import shutil
import sys
import unicodedata
from pathlib import Path

from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
OLD_ACCENT = "#9649b8"
# File trong overlay/ được phép ghi đè file gốc; mọi file khác phải là file mới.
OVERLAY_REPLACES = {
    "app_pojavlauncher/src/main/res/layout/fragment_launcher.xml",
    "app_pojavlauncher/src/main/res/layout-land/fragment_launcher.xml",
}


def die(msg):
    sys.exit(f"LỖI: {msg}")


def load_conf():
    conf = {}
    text = (HERE / "launcher.conf").read_text(encoding="utf-8-sig")
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        key, sep, value = line.partition("=")
        if not sep:
            die(f"dòng sai trong launcher.conf: {line}")
        conf[key.strip()] = unicodedata.normalize("NFC", value.strip())

    def need(key, test, hint):
        value = conf.get(key, "")
        if not test(value):
            die(f"{key}='{value}' không hợp lệ. {hint}")

    need("APP_NAME",
         lambda v: 0 < len(v) <= 30 and all(c.isalnum() or c in " -_." for c in v),
         "Tối đa 30 ký tự: chữ, số, cách, - _ .")
    need("PACKAGE_ID",
         lambda v: re.fullmatch(r"[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+", v)
         and not v.startswith("org.angelauramc"),
         "Ví dụ: vn.tenban.launcher")
    need("FOLDER_NAME", lambda v: re.fullmatch(r"[A-Za-z0-9_-]+", v),
         "Chỉ chữ không dấu, số, - _")
    for key in ("ACCENT_COLOR", "BACKGROUND_COLOR", "ICON_BG_COLOR"):
        need(key, lambda v: re.fullmatch(r"#[0-9A-Fa-f]{6}", v), "Dạng #RRGGBB")
    for key in ("DISCORD_URL", "WEBSITE_URL"):
        conf.setdefault(key, "")
        need(key, lambda v: v == "" or re.fullmatch(r"https://[^\s\"'<>&\\]+", v),
             "Để trống hoặc link https:// (không chứa dấu &)")
    return conf


def edit(path, old, new, count=1):
    """Thay đúng `count` chỗ; dừng nếu mã gốc không còn giống lúc viết script."""
    text = path.read_text(encoding="utf-8")
    found = text.count(old)
    if found != count:
        die(f"{path.name}: cần {count} chỗ '{old}' nhưng thấy {found}.")
    path.write_text(text.replace(old, new), encoding="utf-8")


def set_string(text, name, change):
    pattern = re.compile(rf'(<string name="{name}"[^>]*>)(.*?)(</string>)', re.S)
    return pattern.sub(lambda m: m[1] + change(m[2]) + m[3], text)


def hex_rgb(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5))


def patch_gradle(app, conf):
    gradle = app / "build.gradle"
    name, pkg = conf["APP_NAME"], conf["PACKAGE_ID"]
    old = "org.angelauramc.amethyst"
    edit(gradle, f'applicationId "{old}"', f'applicationId "{pkg}"')
    edit(gradle, "applicationIdSuffix '.debug'", "// không thêm hậu tố .debug")
    for key in ("app_name", "app_short_name"):
        edit(gradle, f'"string", "{key}", "Amethyst (Debug)"',
             f'"string", "{key}", "{name}"')
    edit(gradle, f"'application_package', '{old}.debug'",
         f"'application_package', '{pkg}'")
    for folder in ("gamefolder", "controlfolder"):
        edit(gradle, f"'{old}.scoped.{folder}.debug'", f"'{pkg}.scoped.{folder}'")


def patch_repositories(root):
    # Plugin Android nằm ở kho Google: hỏi kho đó trước, cổng plugin Gradle hỏi sau.
    edit(root / "settings.gradle",
         "gradlePluginPortal()\n        google()",
         "google()\n        gradlePluginPortal()")


def apply_overlay(root):
    """Chép giao diện mới (màn hình chính, màn Mod/Shader) vào mã nguồn."""
    source = HERE / "overlay"
    files = sorted(f for f in source.rglob("*") if f.is_file())
    if not files:
        die("thiếu thư mục overlay/ bên cạnh customize.py")
    for file in files:
        name = file.relative_to(source).as_posix()
        target = root / name
        if name in OVERLAY_REPLACES:
            if not target.is_file():
                die(f"mã gốc không còn file {name}")
        elif target.exists():
            die(f"file {name} đã có sẵn trong mã gốc")
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(file, target)


def patch_screens(app):
    """Đăng ký các màn mới, gắn nút cho các ô mới và xin tần số quét cao khi chơi."""
    service = '<service android:name=".services.ProgressService"'
    activities = "".join(
        '<activity\n'
        f'            android:name=".ml.{name}"\n'
        '            android:configChanges="keyboard|keyboardHidden|orientation|screenSize|'
        'smallestScreenSize|screenLayout|navigation"\n'
        '            android:exported="false" />\n\n        '
        for name in ("ContentManagerActivity", "FpsBoostActivity"))
    edit(app / "src/main/AndroidManifest.xml", service, activities + service)
    wired = "mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));"
    edit(app / "src/main/java/net/kdt/pojavlaunch/fragments/MainMenuFragment.java", wired,
         wired + "\n        net.kdt.pojavlaunch.ml.HomeButtons.bind(this, view);")
    sustained = "getWindow().setSustainedPerformanceMode(PREF_SUSTAINED_PERFORMANCE);"
    edit(app / "src/main/java/net/kdt/pojavlaunch/MainActivity.java", sustained,
         sustained + "\n        net.kdt.pojavlaunch.ml.HighRefreshRate.apply(this);")


def patch_strings(res, conf):
    name = conf["APP_NAME"]
    for path in sorted(res.glob("values*/strings.xml")):
        text = path.read_text(encoding="utf-8")
        new = text
        for key in ("app_name", "app_short_name"):
            new = set_string(new, key, lambda _: name)
        for key in ("error_fatal", "lazy_service_default_title"):
            new = set_string(new, key, lambda v: v.replace("Amethyst", name))
        if conf["DISCORD_URL"]:
            new = set_string(new, "discord_invite", lambda _: conf["DISCORD_URL"])
        if conf["WEBSITE_URL"]:
            new = set_string(new, "mcl_tab_wiki", lambda _: "Website")
        if new != text:
            path.write_text(new, encoding="utf-8")


def patch_java(app, conf):
    tools = app / "src/main/java/net/kdt/pojavlaunch/Tools.java"
    edit(tools, 'APP_NAME = "Amethyst";', f'APP_NAME = "{conf["APP_NAME"]}";')
    edit(tools, '"/games/Amethyst"', f'"/games/{conf["FOLDER_NAME"]}"')
    edit(tools, '"games/Amethyst"', f'"games/{conf["FOLDER_NAME"]}"')
    if conf["WEBSITE_URL"]:
        edit(tools, '"https://wiki.angelauramc.dev"', f'"{conf["WEBSITE_URL"]}"')


def patch_buttons(res, conf):
    hidden = []
    if not conf["WEBSITE_URL"]:
        hidden.append("news_button")
    if not conf["DISCORD_URL"]:
        hidden.append("discord_button")
    for layout in ("layout", "layout-land"):
        path = res / layout / "fragment_launcher.xml"
        for view in hidden:
            attr = f'android:id="@+id/{view}"'
            edit(path, attr, f'{attr}\n\t\t\t\tandroid:visibility="gone"')


def patch_colors(res, conf):
    colors = res / "values/colors.xml"
    edit(colors, f'"minebutton_color">{OLD_ACCENT}<',
         f'"minebutton_color">{conf["ACCENT_COLOR"]}<')
    edit(colors, '"background_app">#181818<',
         f'"background_app">{conf["BACKGROUND_COLOR"]}<')

    # Nút CHƠI là ảnh 9-patch: đổi màu phần tím, chừa viền 1px đánh dấu co giãn.
    path = res / "drawable/mine_button_unfocused.9.png"
    img = Image.open(path).convert("RGBA")
    pixels = img.load()
    _, base_s, base_v = colorsys.rgb_to_hsv(*(c / 255 for c in hex_rgb(OLD_ACCENT)))
    hue, sat, val = colorsys.rgb_to_hsv(*(c / 255 for c in hex_rgb(conf["ACCENT_COLOR"])))
    for x in range(1, img.width - 1):
        for y in range(1, img.height - 1):
            r, g, b, a = pixels[x, y]
            _, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if a and s > 0.2:
                rgb = colorsys.hsv_to_rgb(hue, min(1, sat * s / base_s),
                                          min(1, val * v / base_v))
                pixels[x, y] = tuple(round(c * 255) for c in rgb) + (a,)
    img.save(path)


def load_icon():
    """Trả về (ảnh vuông, full_bleed). Ảnh không trong suốt sẽ phủ kín icon."""
    src = Image.open(HERE / "icon.png").convert("RGBA")
    full_bleed = src.getchannel("A").getextrema()[0] == 255
    if full_bleed:
        side = min(src.size)
        left, top = (src.width - side) // 2, (src.height - side) // 2
        return src.crop((left, top, left + side, top + side)), True
    side = max(src.size)
    square = Image.new("RGBA", (side, side))
    square.paste(src, ((side - src.width) // 2, (side - src.height) // 2))
    return square, False


def scale(img, size):
    method = Image.Resampling.BOX if img.width > size else Image.Resampling.NEAREST
    return img.resize((size, size), method)


def centered(art, size, ratio, base=None):
    canvas = base.copy() if base else Image.new("RGBA", (size, size))
    inner = scale(art, round(size * ratio))
    offset = (size - inner.width) // 2
    canvas.alpha_composite(inner, (offset, offset))
    return canvas


def shaped(img, shape):
    big = img.width * 4
    mask = Image.new("L", (big, big), 0)
    draw = ImageDraw.Draw(mask)
    if shape == "circle":
        draw.ellipse((0, 0, big - 1, big - 1), fill=255)
    else:
        draw.rounded_rectangle((0, 0, big - 1, big - 1), radius=big * 0.18, fill=255)
    out = img.copy()
    out.putalpha(mask.resize(img.size, Image.Resampling.LANCZOS))
    return out


def patch_icons(res, conf):
    art, full_bleed = load_icon()
    bg_rgb = hex_rgb(conf["ICON_BG_COLOR"]) + (255,)

    def save(img, path):
        img.save(path, "WEBP", lossless=True)

    folders = sorted(res.glob("mipmap-*dpi"))
    if not folders:
        die("không thấy thư mục mipmap")
    for folder in folders:
        fg = folder / "ic_launcher_foreground.webp"
        n = Image.open(fg).width
        # Android cắt viền icon thích ứng, nên logo trong suốt chỉ chiếm 55%.
        save(scale(art, n) if full_bleed else centered(art, n, 0.55), fg)
        save(Image.new("RGBA", (n, n), bg_rgb), folder / "ic_launcher_background.webp")
        for filename, shape in (("ic_launcher.webp", "rounded"),
                                ("ic_launcher_round.webp", "circle")):
            path = folder / filename
            n = Image.open(path).width
            base = Image.new("RGBA", (n, n), bg_rgb)
            icon = centered(art, n, 1.0 if full_bleed else 0.78, base)
            save(shaped(icon, shape), path)

    save(scale(art, 1024), res / "drawable/ic_pojav_full.webp")
    edit(res / "values/ic_launcher_background.xml", "#FFFFFF", conf["ICON_BG_COLOR"])


def main():
    if len(sys.argv) != 2:
        die("cách dùng: python3 customize.py <thư-mục-Amethyst-Android>")
    app = Path(sys.argv[1]).resolve() / "app_pojavlauncher"
    res = app / "src/main/res"
    if not res.is_dir():
        die(f"không thấy {res}")
    conf = load_conf()

    patch_repositories(app.parent)
    apply_overlay(app.parent)
    patch_screens(app)
    patch_gradle(app, conf)
    patch_strings(res, conf)
    patch_java(app, conf)
    patch_buttons(res, conf)
    patch_colors(res, conf)
    patch_icons(res, conf)
    print(f"Đã gắn: {conf['APP_NAME']} ({conf['PACKAGE_ID']})")


if __name__ == "__main__":
    main()
