"""List date/GPS EXIF presence for every .jpg in a folder: python3 tools/exifscan.py <dir>. Header scan only (first 128 KB)."""
import struct, sys, glob, os

def scan(path):
    d = open(path, 'rb').read(131072)
    i = d.find(b'Exif\0\0')
    if i < 0:
        return None, False
    t = d[i + 6:]
    e = '<' if t[:2] == b'II' else '>'
    off = struct.unpack(e + 'I', t[4:8])[0]
    date = None; gps = False; exif_ifd = None
    def ifd(o):
        n = struct.unpack(e + 'H', t[o:o + 2])[0]
        for k in range(n):
            tag, typ, cnt, val = struct.unpack(e + 'HHI4s', t[o + 2 + 12 * k:o + 14 + 12 * k])
            yield tag, typ, cnt, val
    for tag, typ, cnt, val in ifd(off):
        if tag == 306:
            date = t[struct.unpack(e + 'I', val)[0]:][:19].decode('ascii', 'replace')
        if tag == 0x8769:
            exif_ifd = struct.unpack(e + 'I', val)[0]
        if tag == 0x8825:
            gps = True
    if exif_ifd:
        for tag, typ, cnt, val in ifd(exif_ifd):
            if tag == 0x9003:
                date = t[struct.unpack(e + 'I', val)[0]:][:19].decode('ascii', 'replace')
    return date, gps

for p in sorted(glob.glob(sys.argv[1] + '/*.jpg')):
    try:
        print(os.path.basename(p), scan(p))
    except Exception as ex:
        print(os.path.basename(p), 'ERR', ex)
