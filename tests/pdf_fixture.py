# SPDX-License-Identifier: GPL-3.0-or-later
"""Create a deterministic, synthetic two-page PDF with visibly different pages."""
import pathlib
import sys
def fixture(count=2):
    if not 1 <= count <= 7:
        raise ValueError("synthetic fixture page count must be 1–7")
    colors = [b"1 0 0", b"0 0 1", b"0 1 0"]
    kids = b" ".join(b"%d 0 R" % (3 + i * 2) for i in range(count))
    objs = [b"<< /Type /Catalog /Pages 2 0 R >>",
            b"<< /Type /Pages /Kids [" + kids + b"] /Count %d >>" % count]
    for i in range(count):
        stream = colors[i % len(colors)] + b" rg 30 30 140 200 re f\n"
        objs += [b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 260] /Resources << >> /Contents %d 0 R >>" % (4 + 2*i),
                 b"<< /Length %d >>\nstream\n" % len(stream) + stream + b"endstream"]
    doc = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for i, obj in enumerate(objs, 1):
        offsets.append(len(doc))
        doc += b"%d 0 obj\n" % i + obj + b"\nendobj\n"
    xref = len(doc)
    doc += b"xref\n0 %d\n0000000000 65535 f \n" % len(offsets)
    for offset in offsets[1:]:
        doc += b"%010d 00000 n \n" % offset
    doc += b"trailer\n<< /Size %d /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n" % (len(offsets), xref)
    return bytes(doc)
if __name__ == "__main__":
    pathlib.Path(sys.argv[1]).write_bytes(fixture(int(sys.argv[2]) if len(sys.argv) > 2 else 2))
