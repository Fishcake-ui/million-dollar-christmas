"""Reads a .uemodel file (the UEFormat mesh container, version 5 layout) into plain Python lists.
Only what is needed for a static mesh: positions, triangles, normals, colours, UVs and material slots."""
import struct, gzip
import numpy as np


class Reader:
    def __init__(self, data):
        self.d = data
        self.pos = 0

    def i32(self):
        v = struct.unpack_from('<i', self.d, self.pos)[0]
        self.pos += 4
        return v

    def fstr(self):
        n = self.i32()
        s = self.d[self.pos:self.pos + n]
        self.pos += n
        return s.decode('utf-8', 'replace')

    def take(self, n):
        b = self.d[self.pos:self.pos + n]
        self.pos += n
        return b


def load(path):
    raw = open(path, 'rb').read()
    assert raw[:8] == b'UEFORMAT', 'not a UEFormat file'
    r = Reader(raw)
    r.pos = 8
    ident = r.fstr()
    version = r.take(1)[0]
    name = r.fstr()
    compressed = r.take(1)[0]
    if compressed:
        ctype = r.fstr()
        usize = r.i32()
        r.i32()
        body = raw[r.pos:]
        if ctype == 'GZIP':
            data = gzip.decompress(body)
        else:
            import zstandard
            data = zstandard.ZstdDecompressor().decompress(body, max_output_size=usize)
    else:
        data = raw[r.pos:]
    out = {'ident': ident, 'version': version, 'name': name, 'sections': [], 'lods': []}
    r = Reader(data)
    while r.pos < len(data):
        sec = r.fstr()
        count = r.i32()
        size = r.i32()
        end = r.pos + size
        out['sections'].append((sec, count, size))
        if sec == 'LODS':
            for _ in range(count):
                lod_name = r.fstr()
                lod_size = r.i32()
                lod_end = r.pos + lod_size
                lod = {'name': lod_name, 'parts': []}
                while r.pos < lod_end:
                    part = r.fstr()
                    n = r.i32()
                    psize = r.i32()
                    pend = r.pos + psize
                    lod['parts'].append((part, n, psize))
                    blob = data[r.pos:pend]
                    if part == 'VERTICES':
                        lod['vertices'] = np.frombuffer(blob, '<f4').reshape(n, 3).copy()
                    elif part == 'INDICES':
                        lod['indices'] = np.frombuffer(blob, '<i4').reshape(-1, 3).copy()
                    elif part == 'NORMALS':
                        lod['normals_raw'] = blob
                    elif part == 'TEXCOORDS':
                        # n UV channels; each: int32 count, then count * (float u, float v)
                        rr = Reader(blob)
                        chans = []
                        for _ in range(n):
                            cnt = rr.i32()
                            chans.append(np.frombuffer(rr.take(cnt * 8), '<f4').reshape(cnt, 2).copy())
                        lod['uvs'] = chans
                    elif part == 'VERTEXCOLORS':
                        lod['colors_raw'] = blob
                    elif part == 'MATERIALS':
                        rr = Reader(blob)
                        mats = []
                        for _ in range(n):
                            mname = rr.fstr()
                            first = rr.i32()
                            faces = rr.i32()
                            mats.append({'name': mname, 'first_index': first, 'num_faces': faces})
                        lod['materials'] = mats
                    r.pos = pend
                out['lods'].append(lod)
                r.pos = lod_end
        r.pos = end
    return out


if __name__ == '__main__':
    import sys
    m = load(sys.argv[1])
    print(m['ident'], 'version', m['version'], m['name'])
    print('sections', m['sections'])
    for lod in m['lods']:
        print(lod['name'], lod['parts'])
        v = lod['vertices']
        print(' vertices', v.shape, 'min', v.min(0), 'max', v.max(0))
        print(' triangles', lod['indices'].shape, 'index range', lod['indices'].min(), lod['indices'].max())
        for mat in lod.get('materials', []):
            print(' material', mat)
        for i, uv in enumerate(lod.get('uvs', [])):
            print(' uv', i, uv.shape, uv.min(0), uv.max(0))
