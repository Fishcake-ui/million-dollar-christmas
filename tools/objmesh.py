"""Reads a Wavefront .obj file into the same simple shape the other tools use (vertices + triangles)."""
import numpy as np


def load_obj(path):
    """Returns {'vertices': Nx3 floats, 'indices': Mx3 ints, 'materials': one slot covering everything}."""
    verts = []
    tris = []
    with open(path, 'r', errors='replace') as f:
        for line in f:
            if line.startswith('v '):
                p = line.split()
                verts.append((float(p[1]), float(p[2]), float(p[3])))
            elif line.startswith('f '):
                # A face corner looks like "12/5/7"; only the first number (the vertex) matters here.
                idx = [int(c.split('/')[0]) - 1 for c in line.split()[1:]]
                for k in range(1, len(idx) - 1):      # fan: turns 4 sided faces into triangles
                    tris.append((idx[0], idx[k], idx[k + 1]))
    tri = np.array(tris, dtype=np.int64)
    return {'vertices': np.array(verts, dtype=np.float32), 'indices': tri,
            'materials': [{'name': 'all', 'first_index': 0, 'num_faces': len(tri)}]}
