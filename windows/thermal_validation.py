"""Validate observed pixels before showing them as temperatures."""
import numpy as np


def checked_temperatures(raw, lut, width, height):
    if (width, height) not in {(240, 180), (256, 192), (384, 288), (640, 512)}:
        raise ValueError("Unsupported frame geometry")
    if raw.shape != (height, width) or raw.dtype.kind not in "ui":
        raise ValueError("Incomplete or non-integer frame")
    if lut.shape != (16384,) or raw.min() < 0 or raw.max() >= lut.size:
        raise ValueError("Invalid lookup table or pixel index")
    temperatures = lut[raw].astype(np.float32)
    if not np.isfinite(temperatures).all():
        raise ValueError("Invalid temperature at measured pixel")
    return temperatures


def palette_values(temperatures):
    values = temperatures.astype(np.float64)
    lo, hi = values.min(), values.max()
    if hi == lo:
        return np.zeros(values.shape, dtype=np.uint8)
    return np.clip((values - lo) * 255 / (hi - lo), 0, 255).astype(np.uint8)
