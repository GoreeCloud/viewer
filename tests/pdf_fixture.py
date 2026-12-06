# SPDX-License-Identifier: GPL-3.0-or-later
"""Create a deterministic, synthetic two-page PDF with visibly different pages."""
import pathlib
import sys
def fixture():
    streams = [b"1 0 0 rg 30 30 140 200 re f\n", b"0 0 1 rg 30 30 140 200 re f\n"]
    objs = [b"<< /Type /Catalog /Pages 2 0 R >>",
            b"<< /Type /Pages /Kids [3 0 R 5 0 R] /Count 2 >>",
            b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 260] /Resources << >> /Contents 4 0 R >>",
            b"<< /Length %d >>\nstream\n" % len(streams[0]) + streams[0] + b"endstream",
            b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 200 260] /Resources << >> /Contents 6 0 R >>",
            b"<< /Length %d >>\nstream\n" % len(streams[1]) + streams[1] + b"endstream"]
    doc = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for i, obj in enumerate(objs, 1):
        offsets.append(len(doc))
        doc += b"%d 0 obj\n" % i + obj + b"\nendobj\n"
    xref = len(doc)
    doc += b"xref\n0 7\n0000000000 65535 f \n"
    for offset in offsets[1:]:
        doc += b"%010d 00000 n \n" % offset
    doc += b"trailer\n<< /Size 7 /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n" % xref
    return bytes(doc)
if __name__ == "__main__":
    pathlib.Path(sys.argv[1]).write_bytes(fixture())
