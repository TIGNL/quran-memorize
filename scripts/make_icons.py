# Generate legacy launcher icons (API 24-25) as PNG files.
# Pure Python (zlib), no image library needed.
import os
import struct
import zlib

GREEN = (27, 94, 32)
WHITE = (255, 255, 255)
GOLD = (201, 162, 39)

SIZES = {
    'mdpi': 48,
    'hdpi': 72,
    'xhdpi': 96,
    'xxhdpi': 144,
    'xxxhdpi': 192,
}


def in_poly(x, y, pts):
    inside = False
    n = len(pts)
    j = n - 1
    for i in range(n):
        xi, yi = pts[i]
        xj, yj = pts[j]
        if ((yi > y) != (yj > y)) and (x < (xj - xi) * (y - yi) / (yj - yi) + xi):
            inside = not inside
        j = i
    return inside


def pixel(nx, ny):
    # nx, ny in 0..1, y down.
    # rounded square background
    r = 0.20
    dx = max(abs(nx - 0.5) - (0.5 - r), 0)
    dy = max(abs(ny - 0.5) - (0.5 - r), 0)
    if dx * dx + dy * dy > r * r:
        return None
    # open book (two pages)
    cx, cy = 0.5, 0.52
    left = [(cx - 0.30, cy - 0.20), (cx - 0.03, cy - 0.14), (cx - 0.03, cy + 0.22), (cx - 0.30, cy + 0.16)]
    right = [(cx + 0.30, cy - 0.20), (cx + 0.03, cy - 0.14), (cx + 0.03, cy + 0.22), (cx + 0.30, cy + 0.16)]
    spine = [(cx - 0.012, cy - 0.14), (cx + 0.012, cy - 0.14), (cx + 0.012, cy + 0.22), (cx - 0.012, cy + 0.22)]
    if in_poly(nx, ny, spine):
        return GOLD
    if in_poly(nx, ny, left) or in_poly(nx, ny, right):
        return WHITE
    return GREEN


def render(size):
    ss = 4
    rows = []
    for y in range(size):
        row = bytearray([0])
        for x in range(size):
            acc = [0, 0, 0]
            cnt = 0
            for sy in range(ss):
                for sx in range(ss):
                    nx = (x + (sx + 0.5) / ss) / size
                    ny = (y + (sy + 0.5) / ss) / size
                    c = pixel(nx, ny)
                    if c is None:
                        continue
                    acc[0] += c[0]
                    acc[1] += c[1]
                    acc[2] += c[2]
                    cnt += 1
            if cnt == 0:
                row += bytes((0, 0, 0, 0))
            else:
                row += bytes((acc[0] // cnt, acc[1] // cnt, acc[2] // cnt, 255))
        rows.append(bytes(row))
    raw = b''.join(rows)

    def chunk(tag, data):
        c = struct.pack('>I', len(data)) + tag + data
        return c + struct.pack('>I', zlib.crc32(tag + data) & 0xffffffff)

    ihdr = struct.pack('>IIBBBBB', size, size, 8, 6, 0, 0, 0)
    png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', ihdr) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    return png


def main():
    res = 'app/src/main/res'
    for density, size in SIZES.items():
        d = os.path.join(res, 'mipmap-' + density)
        os.makedirs(d, exist_ok=True)
        with open(os.path.join(d, 'ic_launcher.png'), 'wb') as f:
            f.write(render(size))
        print('wrote', d, size)


if __name__ == '__main__':
    main()
