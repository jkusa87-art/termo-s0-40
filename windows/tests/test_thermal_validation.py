import unittest
import numpy as np
from thermal_validation import checked_temperatures, palette_values


class FrameTests(unittest.TestCase):
    def setUp(self):
        self.raw = np.full((192, 256), 4, dtype=np.uint16)
        self.lut = np.arange(16384, dtype=np.float32)

    def test_valid(self):
        self.lut[0] = np.nan  # unobserved table entry is irrelevant
        self.assertEqual(checked_temperatures(self.raw, self.lut, 256, 192).mean(), 4)

    def test_invalid_pixel(self):
        self.lut[4] = np.nan
        with self.assertRaises(ValueError):
            checked_temperatures(self.raw, self.lut, 256, 192)

    def test_short_frame(self):
        with self.assertRaises(ValueError):
            checked_temperatures(self.raw[:-1], self.lut, 256, 192)

    def test_palette_temperature_order(self):
        self.assertEqual(palette_values(np.array([[30., 10., 20.]])).tolist(), [[255, 0, 127]])
        self.assertEqual(palette_values(np.array([[20., 20.]])).tolist(), [[0, 0]])
