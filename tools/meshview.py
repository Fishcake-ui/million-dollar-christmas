"""Shared helpers: sample points on a triangle mesh and draw a quick shaded picture of points."""
import numpy as np
from PIL import Image


def face_materials(lod):
    """For every triangle, the number of its material slot."""
    n = len(lod['indices'])
    mat = np.zeros(n, dtype=np.int32)
    for k, m in enumerate(lod['materials']):
        a = m['first_index'] // 3
        mat[a:a + m['num_faces']] = k
    return mat


def sample_surface(lod, count, seed=1):
    """Random points spread evenly over the surface. Returns points, their triangle normals and material slots."""
    v = lod['vertices'].astype(np.float64)
    tri = lod['indices']
    a, b, c = v[tri[:, 0]], v[tri[:, 1]], v[tri[:, 2]]
    cross = np.cross(b - a, c - a)
    area = np.linalg.norm(cross, axis=1) / 2
    normal = cross / np.maximum(np.linalg.norm(cross, axis=1, keepdims=True), 1e-12)
    rng = np.random.default_rng(seed)
    pick = rng.choice(len(tri), size=count, p=area / area.sum())
    r1 = np.sqrt(rng.random(count))
    r2 = rng.random(count)
    pts = (1 - r1)[:, None] * a[pick] + (r1 * (1 - r2))[:, None] * b[pick] + (r1 * r2)[:, None] * c[pick]
    return pts, normal[pick], face_materials(lod)[pick]


def splat(points, colors, right, up, size=420, pad=0.06):
    """Draws points looking along the direction cross(right, up). Nearest point wins each pixel."""
    right = np.asarray(right, float)
    up = np.asarray(up, float)
    toward = np.cross(right, up)                    # points with a bigger value here are nearer the camera
    x = points @ right
    y = points @ up
    depth = points @ toward
    lo = min(x.min(), y.min())
    hi = max(x.max(), y.max())
    span = (hi - lo) * (1 + 2 * pad)
    cx, cy = (x.min() + x.max()) / 2, (y.min() + y.max()) / 2
    px = ((x - cx) / span + 0.5) * (size - 1)
    py = (0.5 - (y - cy) / span) * (size - 1)
    px = np.clip(px.round().astype(int), 0, size - 1)
    py = np.clip(py.round().astype(int), 0, size - 1)
    order = np.argsort(depth)                       # far first, so near points are written last
    img = np.full((size, size, 3), 26, dtype=np.uint8)
    img[py[order], px[order]] = colors[order]
    return Image.fromarray(img)
