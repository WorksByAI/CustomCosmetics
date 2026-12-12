"""Generate the nickname emoji catalog, offline examples, and the server asset ZIP.

Input: the jdecked/twemoji v17.0.3 GitHub source ZIP. Requires Pillow.
"""
import hashlib
import io
import sys
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

from PIL import Image

resources = Path("src/main/resources/assets/customcosmetics")
examples = {"1f365", "1f3f3-200d-26a7"}
version = "17.0.3"
license_path = Path("LICENSES/Twemoji-CC-BY-4.0.txt")

with ZipFile(sys.argv[1]) as source:
    images = {}
    for name in sorted(source.namelist()):
        if "/assets/72x72/" in name and name.endswith(".png"):
            key = "-".join(cp for cp in Path(name).stem.split("-") if cp != "fe0f")
            images.setdefault(key, name)

    fallback = resources / "emoji"
    fallback.mkdir(parents=True, exist_ok=True)
    mappings = []
    with ZipFile(sys.argv[2], "w", compression=ZIP_DEFLATED) as server:
        for index, (key, name) in enumerate(sorted(images.items())):
            image = Image.open(io.BytesIO(source.read(name))).convert("RGBA")
            image = image.resize((18, 18), Image.Resampling.LANCZOS)
            with io.BytesIO() as output:
                image.save(output, format="PNG", optimize=True)
                data = output.getvalue()
            server.writestr(f"{key}.png", data)
            mappings.append(f"{key} {0xf0000 + index:x} {hashlib.sha256(data).hexdigest()}")
            if key in examples:
                (fallback / f"{key}.png").write_bytes(data)
        notice = (
            f"Twemoji v{version} graphics © Twitter, Inc. and other contributors.\n"
            "Maintained by jdecked/twemoji. CustomSkyBlock resizes the original graphics.\n"
            f"Source: https://github.com/jdecked/twemoji/tree/v{version}\n"
            "License: Creative Commons Attribution 4.0 International\n"
            "https://creativecommons.org/licenses/by/4.0/\n\n"
        )
        license_text = source.read(f"twemoji-{version}/LICENSE-GRAPHICS").decode("utf-8")
        license_text = "\n".join(line.rstrip() for line in license_text.splitlines()) + "\n"
        server.writestr("NOTICE.txt", notice + license_text)

    (resources / "font/nickname-emoji.txt").write_text("\n".join(mappings) + "\n", encoding="utf-8")
    license_path.write_text(license_text, encoding="utf-8")
