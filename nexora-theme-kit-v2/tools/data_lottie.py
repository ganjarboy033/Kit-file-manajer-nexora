# -*- coding: utf-8 -*-
"""Animasi format NxMotion v1 (tiruan Lottie sederhana). Dihasilkan deterministik."""
import math, random

PINK, RED, GOLD, GREEN, BLUE = "#FF4D79", "#EF4444", "#FBBF24", "#22C55E", "#38BDF8"


def L(shape, x=50, y=50, size=20, **kw):
    d = dict(shape=shape, x=x, y=y, size=size)
    d.update(kw)
    return d


def doc(name, dur, layers, loop=False, ease="out", w=100, h=100):
    return dict(nx=1, name=name, w=w, h=h, dur=dur, loop=loop, ease=ease, layers=layers)


def radial(n, r0, r1, t0, t1, make, jitter=0.0, seed=1):
    rnd = random.Random(seed)
    out = []
    for i in range(n):
        a = (i / n) * math.tau + rnd.uniform(-jitter, jitter)
        c, s = math.cos(a), math.sin(a)
        out.append(make(i, 50 + c * r0, 50 + s * r0, 50 + c * r1, 50 + s * r1, t0, t1))
    return out


def build():
    A = {}

    # 1 heart-pop
    layers = [
        L("ring", size=30, stroke=3, stroke_color=PINK, scale=[[0, 0.2], [600, 2.1]], opacity=[[0, 0.9], [600, 0]], delay=120),
        L("heart", size=34, fill=PINK, scale=[[0, 0], [260, 1.3], [420, 0.92], [560, 1]], rotate=[[0, -14], [260, 6], [560, 0]], ease="outBack"),
    ]
    layers += radial(8, 6, 34, 160, 800, lambda i, x0, y0, x1, y1, a, b: L(
        "sparkle" if i % 2 else "circle", size=7 if i % 2 else 5, fill=GOLD if i % 2 else "#FF9EB5",
        x=[[a, x0], [b, x1]], y=[[a, y0], [b, y1]], opacity=[[a, 1], [b, 0]], scale=[[a, 0.4], [b, 1]]))
    A["heart-pop"] = doc("heart-pop", 900, layers, ease="out")

    # 2 check-success
    A["check-success"] = doc("check-success", 1200, [
        L("circle", size=58, fill=GREEN, scale=[[0, 0], [300, 1.1], [450, 1]], ease="outBack"),
        L("ring", size=58, stroke=3, stroke_color=GREEN, scale=[[250, 1], [900, 1.7]], opacity=[[250, 0.8], [900, 0]]),
        L("check", size=34, stroke_color="#FFFFFF", stroke=7, trim=[[350, 0], [800, 1]], ease="inOut"),
    ])

    # 3 error-shake
    A["error-shake"] = doc("error-shake", 1100, [
        L("circle", size=58, fill=RED, scale=[[0, 0], [260, 1.1], [380, 1]],
          x=[[500, 50], [560, 46], [620, 54], [680, 47], [740, 53], [800, 50]], ease="outBack"),
        L("cross", size=30, stroke_color="#FFFFFF", stroke=7, trim=[[300, 0], [650, 1]],
          x=[[500, 50], [560, 46], [620, 54], [680, 47], [740, 53], [800, 50]], ease="inOut"),
    ])

    # 4 star-burst
    layers = [L("star", size=40, fill=GOLD, scale=[[0, 0], [300, 1.25], [520, 1]], rotate=[[0, -90], [520, 0]], ease="outBack")]
    layers += radial(12, 10, 44, 150, 900, lambda i, x0, y0, x1, y1, a, b: L(
        "star" if i % 3 == 0 else "circle", size=8 if i % 3 == 0 else 5,
        fill=["#FB7185", GOLD, BLUE][i % 3], x=[[a, x0], [b, x1]], y=[[a, y0], [b, y1]],
        opacity=[[a, 1], [b, 0]], rotate=[[a, 0], [b, 180]]))
    A["star-burst"] = doc("star-burst", 1000, layers)

    # 5 confetti
    rnd = random.Random(7)
    cols = [PINK, GOLD, BLUE, GREEN, "#A78BFA", "#FB923C"]
    layers = []
    for i in range(30):
        x0 = rnd.uniform(8, 92)
        t0 = rnd.randint(0, 500)
        t1 = t0 + rnd.randint(1300, 1800)
        layers.append(L(rnd.choice(["rect", "circle", "rect"]), size=rnd.uniform(4, 7), fill=cols[i % len(cols)],
                        x=[[t0, x0], [t1, x0 + rnd.uniform(-14, 14)]], y=[[t0, -8], [t1, 108]],
                        rotate=[[t0, 0], [t1, rnd.uniform(-540, 540)]], opacity=[[t0, 1], [t1 - 250, 1], [t1, 0]], ease="linear"))
    A["confetti"] = doc("confetti", 2400, layers, loop=True, ease="linear")

    # 6 sparkle-twinkle
    pts = [(24, 30, 14), (72, 22, 10), (60, 62, 16), (30, 74, 9), (82, 78, 12)]
    layers = []
    for i, (x, y, s) in enumerate(pts):
        d = i * 260
        layers.append(L("sparkle", x=x, y=y, size=s, fill=GOLD if i % 2 else "#FDE68A",
                        scale=[[d, 0], [d + 350, 1], [d + 700, 0]], rotate=[[d, 0], [d + 700, 90]],
                        opacity=[[d, 0], [d + 200, 1], [d + 700, 0]], ease="inOut"))
    A["sparkle-twinkle"] = doc("sparkle-twinkle", 1800, layers, loop=True)

    # 7 loading-orbit
    layers = [L("circle", size=14, fill="accent", scale=[[0, 1], [700, 1.2], [1400, 1]])]
    for k in range(3):
        off = k * 1400 / 3
        xs, ys = [], []
        for j in range(9):
            a = (j / 8) * math.tau + k * math.tau / 3
            xs.append([j * 175, 50 + math.cos(a) * 28])
            ys.append([j * 175, 50 + math.sin(a) * 28])
        layers.append(L("circle", size=9 - k, fill=["accent", "c1", "c2"][k], x=xs, y=ys, ease="linear"))
    A["loading-orbit"] = doc("loading-orbit", 1400, layers, loop=True, ease="linear")

    # 8 bubble-rise
    rnd = random.Random(3)
    layers = []
    for i in range(9):
        x = 14 + i * 9.5
        d = rnd.randint(0, 900)
        s = rnd.uniform(5, 13)
        layers.append(L("ring", size=s, stroke=1.6, stroke_color="c1" if i % 2 else "accent",
                        x=[[d, x], [d + 1700, x + rnd.uniform(-8, 8)]], y=[[d, 104], [d + 1700, -6]],
                        opacity=[[d, 0], [d + 250, 0.9], [d + 1400, 0.8], [d + 1700, 0]], ease="linear"))
    A["bubble-rise"] = doc("bubble-rise", 2600, layers, loop=True, ease="linear")

    # 9 upload-arrow
    A["upload-arrow"] = doc("upload-arrow", 1400, [
        L("ring", size=60, stroke=2.5, stroke_color="accent", scale=[[0, 0.8], [1400, 1.5]], opacity=[[0, 0.7], [1400, 0]]),
        L("arrow", size=34, stroke_color="accent", stroke=6, y=[[0, 54], [350, 44], [700, 54], [1400, 54]], ease="inOut"),
        L("round", size=40, radius=3, fill="accent", y=[[0, 84]], scale=[[0, 1]], aspect=0.12),
    ], loop=True, ease="inOut")

    # 10 petal-fall
    rnd = random.Random(11)
    layers = []
    for i in range(10):
        x = rnd.uniform(10, 90)
        d = rnd.randint(0, 1500)
        dur = rnd.randint(2200, 3000)
        layers.append(L("petal", size=rnd.uniform(7, 12), fill="#F9A8D4" if i % 2 else "#FBCFE8",
                        x=[[d, x], [d + dur * 0.5, x + 12], [d + dur, x - 6]], y=[[d, -8], [d + dur, 108]],
                        rotate=[[d, 0], [d + dur, 360]], opacity=[[d, 0], [d + 300, 1], [d + dur - 300, 1], [d + dur, 0]], ease="linear"))
    A["petal-fall"] = doc("petal-fall", 4600, layers, loop=True, ease="linear")

    # 11 ripple
    layers = []
    for k in range(3):
        d = k * 500
        layers.append(L("ring", size=40, stroke=3, stroke_color="accent", scale=[[d, 0.2], [d + 1500, 1.6]],
                        opacity=[[d, 0.9], [d + 1500, 0]], ease="out"))
    layers.append(L("circle", size=10, fill="accent"))
    A["ripple"] = doc("ripple", 2000, layers, loop=True)

    # 12 heartbeat
    A["heartbeat"] = doc("heartbeat", 1100, [
        L("heart", size=40, fill=PINK, scale=[[0, 1], [150, 1.2], [300, 1], [450, 1.12], [700, 1], [1100, 1]], ease="inOut"),
    ], loop=True)
    return A
