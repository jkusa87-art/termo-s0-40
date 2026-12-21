"""Generate Windows icon from the exact central catalog PNG (GPL-3.0)."""
from pathlib import Path
from PIL import Image

root = Path(__file__).resolve().parents[1]
im = Image.open(root / "art/icon.png").convert("RGBA")
im.thumbnail((256, 256))
im.save(root / "windows/termo.ico", sizes=[(16, 16), (32, 32), (48, 48), (64, 64), (128, 128), (256, 256)])
