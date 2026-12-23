#!/usr/bin/env python3
"""Validate that an emulator screenshot contains a rendered app surface."""
from __future__ import annotations
import struct
import sys
import zlib
from pathlib import Path

def paeth(a: int, b: int, c: int) -> int:
    p = a + b - c
    pa, pb, pc = abs(p-a), abs(p-b), abs(p-c)
    if pa <= pb and pa <= pc: return a
    if pb <= pc: return b
    return c

def inspect_png(path: Path):
    data = path.read_bytes()
    if not data.startswith(b"\x89PNG\r\n\x1a\n"):
        raise ValueError("Screenshot is not a PNG")
    pos, compressed = 8, bytearray()
    width = height = bit_depth = color_type = None
    while pos < len(data):
        length = struct.unpack_from(">I", data, pos)[0]
        kind = data[pos+4:pos+8]
        payload = data[pos+8:pos+8+length]
        pos += 12 + length
        if kind == b"IHDR":
            width, height, bit_depth, color_type, comp, filt, interlace = struct.unpack(">IIBBBBB", payload)
            if comp or filt or interlace: raise ValueError("Unsupported PNG encoding")
        elif kind == b"IDAT": compressed.extend(payload)
        elif kind == b"IEND": break
    channels = {0:1, 2:3, 4:2, 6:4}
    if width is None or bit_depth != 8 or color_type not in channels:
        raise ValueError(f"Unsupported PNG: depth={bit_depth}, color={color_type}")
    bpp, stride = channels[color_type], width * channels[color_type]
    raw = zlib.decompress(compressed)
    if len(raw) != height * (stride+1): raise ValueError("Invalid PNG data size")
    previous = bytearray(stride)
    off = luminance_sum = sampled = visible = 0
    colors = set()
    for _ in range(height):
        kind = raw[off]; off += 1
        row = bytearray(raw[off:off+stride]); off += stride
        if kind == 1:
            for i in range(stride): row[i] = (row[i] + (row[i-bpp] if i>=bpp else 0)) & 255
        elif kind == 2:
            for i in range(stride): row[i] = (row[i] + previous[i]) & 255
        elif kind == 3:
            for i in range(stride):
                left = row[i-bpp] if i>=bpp else 0
                row[i] = (row[i] + (left+previous[i])//2) & 255
        elif kind == 4:
            for i in range(stride):
                a = row[i-bpp] if i>=bpp else 0
                b = previous[i]
                c = previous[i-bpp] if i>=bpp else 0
                row[i] = (row[i] + paeth(a,b,c)) & 255
        elif kind != 0: raise ValueError(f"Unknown PNG filter {kind}")
        for x in range(0, width, 4):
            i = x*bpp
            if color_type == 0: r=g=b=row[i]; alpha=255
            elif color_type == 2: r,g,b=row[i:i+3]; alpha=255
            elif color_type == 4: r=g=b=row[i]; alpha=row[i+1]
            else: r,g,b,alpha=row[i:i+4]
            if alpha:
                luminance_sum += (2126*r + 7152*g + 722*b)/10000
                sampled += 1
                if max(r,g,b) > 24: visible += 1
                colors.add((r//32,g//32,b//32))
        previous = row
    return width,height,luminance_sum/max(sampled,1),visible/max(sampled,1),len(colors)

def main():
    w,h,avg,visible,colors = inspect_png(Path(sys.argv[1]))
    print(f"Screenshot: {w}x{h}, average luminance={avg:.1f}, visible pixels={visible:.1%}, color buckets={colors}")
    if w < 320 or h < 320 or avg < 5.0 or visible < 0.005 or colors < 3:
        raise SystemExit("Screenshot appears blank or MOLA failed to render a usable screen.")
if __name__ == "__main__": main()
