"""Probe der freien Texterkennung (PaddleOCR-Modelle als ONNX) mit denselben Schritten wie die App
(ui/foto/Texterkennung.kt): Text finden (det), Zeilen ausschneiden, lesen (rec). Nur numpy, Pillow, onnxruntime.

Aufruf: python texterkennung_probe.py det.onnx rec.onnx zeichen.txt bild1 [bild2 ...]
"""
import math
import os
import sys

import numpy as np
import onnxruntime as ort
from PIL import Image

DET_MAX = int(os.environ.get("DET_MAX", 1280))  # längste Seite fürs Finden
MAX_SEITE = 2400     # so groß lädt die App das Foto
DET_SCHWELLE = 0.3   # Pixel gehört zu Text
BOX_SCHWELLE = 0.5   # mittlere Sicherheit einer Fläche
UNCLIP = 1.6         # Fläche vergrößern (das Netz liefert nur den Kern der Schrift)
REC_HOEHE = 48


def finden(det, bild):
    w, h = bild.size
    f = min(1.0, DET_MAX / max(w, h))
    nw, nh = max(32, round(w * f / 32) * 32), max(32, round(h * f / 32) * 32)
    a = np.asarray(bild.resize((nw, nh), Image.BILINEAR), dtype=np.float32)[:, :, ::-1] / 255.0  # BGR wie cv2
    a = (a - [0.485, 0.456, 0.406]) / [0.229, 0.224, 0.225]
    p = det.run(None, {det.get_inputs()[0].name: a.transpose(2, 0, 1)[None].astype(np.float32)})[0][0, 0]
    maske = p > DET_SCHWELLE
    # Flächen (8er-Nachbarschaft) per Stapel
    marke = np.zeros(maske.shape, np.int32)
    boxen = []
    n = 0
    for y0, x0 in zip(*np.nonzero(maske)):
        if marke[y0, x0]:
            continue
        n += 1
        stapel = [(y0, x0)]
        marke[y0, x0] = n
        pix = []
        while stapel:
            y, x = stapel.pop()
            pix.append((x, y))
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    yy, xx = y + dy, x + dx
                    if 0 <= yy < nh and 0 <= xx < nw and maske[yy, xx] and not marke[yy, xx]:
                        marke[yy, xx] = n
                        stapel.append((yy, xx))
        if len(pix) < 10:
            continue
        pa = np.array(pix, np.float64)
        score = float(p[pa[:, 1].astype(int), pa[:, 0].astype(int)].mean())
        if score < BOX_SCHWELLE:
            continue
        # Lage über Momente: Mitte, Winkel, Ausdehnung entlang der Achsen
        m = pa.mean(0)
        d = pa - m
        cxx, cyy, cxy = (d[:, 0] ** 2).mean(), (d[:, 1] ** 2).mean(), (d[:, 0] * d[:, 1]).mean()
        winkel = 0.5 * math.atan2(2 * cxy, cxx - cyy)
        # Schrift läuft waagerecht: immer die Achse nehmen, die näher an waagerecht liegt
        if winkel > math.pi / 4:
            winkel -= math.pi / 2
        elif winkel < -math.pi / 4:
            winkel += math.pi / 2
        c, s = math.cos(winkel), math.sin(winkel)
        u = d[:, 0] * c + d[:, 1] * s
        v = -d[:, 0] * s + d[:, 1] * c
        bw, bh = u.max() - u.min() + 1, v.max() - v.min() + 1
        if min(bw, bh) < 3:
            continue
        rand = bw * bh * UNCLIP / (2 * (bw + bh))
        mu, mv = (u.max() + u.min()) / 2, (v.max() + v.min()) / 2
        mx, my = m[0] + mu * c - mv * s, m[1] + mu * s + mv * c
        sx, sy = w / nw, h / nh
        boxen.append((mx * sx, my * sy, (bw + 2 * rand) * sx, (bh + 2 * rand) * sy, winkel, score))
    return boxen


def ausschneiden(bild, box):
    mx, my, bw, bh, winkel, _ = box
    # gedrehtes Rechteck auf waagerechte Zeile mit Höhe 48 bringen
    hoehe = REC_HOEHE
    breite = max(16, int(math.ceil(bw / bh * hoehe)))
    c, s = math.cos(winkel), math.sin(winkel)
    k = bh / hoehe
    # Zielpunkt (x,y) -> Quelle: Mitte + (x-breite/2)*k*achse_u + (y-hoehe/2)*k*achse_v
    a, b = c * k, -s * k
    d, e = s * k, c * k
    cx = mx - (breite / 2) * a - (hoehe / 2) * b
    cy = my - (breite / 2) * d - (hoehe / 2) * e
    return bild.transform((breite, hoehe), Image.AFFINE, (a, b, cx, d, e, cy), resample=Image.BILINEAR)


def lesen(rec, zeichen, zeile):
    a = np.asarray(zeile, dtype=np.float32)[:, :, ::-1] / 255.0
    a = (a - 0.5) / 0.5
    out = rec.run(None, {rec.get_inputs()[0].name: a.transpose(2, 0, 1)[None].astype(np.float32)})[0][0]
    idx = out.argmax(1)
    prob = out.max(1)
    text, sicher, vorher = [], [], 0
    for i, p in zip(idx, prob):
        if i != 0 and i != vorher:
            text.append(zeichen[i - 1] if i - 1 < len(zeichen) else " ")
            sicher.append(p)
        vorher = i
    return "".join(text).strip(), float(np.mean(sicher)) if sicher else 0.0


def main():
    det = ort.InferenceSession(sys.argv[1])
    rec = ort.InferenceSession(sys.argv[2])
    zeichen = [z.rstrip("\r\n") for z in open(sys.argv[3], encoding="utf-8")] + [" "]
    for datei in sys.argv[4:]:
        bild = Image.open(datei).convert("RGB")
        f = min(1.0, MAX_SEITE / max(bild.size))
        if f < 1:
            bild = bild.resize((round(bild.width * f), round(bild.height * f)), Image.BILINEAR)
        boxen = finden(det, bild)
        # schräges Foto: Lage im geraden Blatt angeben (mittlerer Winkel der breiten Zeilen)
        breite = sorted((b[4] for b in boxen if b[2] > 2 * b[3]))
        winkel = breite[len(breite) // 2] if breite else 0.0
        c, s = math.cos(-winkel), math.sin(-winkel)
        zeilen = []
        for box in boxen:
            t, p = lesen(rec, zeichen, ausschneiden(bild, box))
            if t and p >= 0.5:
                x, y = box[0] * c - box[1] * s, box[0] * s + box[1] * c
                zeilen.append((y, x, t, p))
        zeilen.sort()
        print(f"== {datei}: {len(zeilen)} Zeilen, Winkel {math.degrees(winkel):.1f}°")
        for y, x, t, p in zeilen:
            print(f"   {int(x):5d} {int(y):5d}  {p:.2f}  {t}")


if __name__ == "__main__":
    main()
