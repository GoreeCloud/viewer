"""Synthetic in-app GoreeMark tests using the pinned external engine."""
import pathlib
import subprocess
import sys
import tempfile

viewer, engine, source = map(lambda x: pathlib.Path(x).resolve(), sys.argv[1:])
sys.path.insert(0, str(source / "tools"))
from check_media import fixture

def run(*args):
    return subprocess.run([str(a) for a in args], check=True, timeout=25,
                          capture_output=True).stdout

with tempfile.TemporaryDirectory(prefix="viewer-gmd-test-") as t:
    p = pathlib.Path(t)
    doc = source / "examples/native-viewer.gmd"
    image = p / "sample.png"
    image.write_bytes(fixture())
    archive = p / "learning.gmdx"
    archive.write_bytes(run(engine, "pack", doc, f"sample.png={image}"))
    before = archive.read_bytes()
    run(viewer, "--goreemark-ui-test", archive)
    assert archive.read_bytes() == before
    # A sidecar must not trigger integrity-only opening automatically.
    archive.with_suffix(".gmdx.sig").write_bytes(b"synthetic invalid signature")
    run(viewer, "--goreemark-denial-test", archive)
    locked = p / "learning.gmdx.age"
    locked.write_bytes(b"synthetic locked fixture")
    run(viewer, "--goreemark-denial-test", locked)
    link = p / "linked.gmd"
    link.symlink_to(doc)
    run(viewer, "--goreemark-denial-test", link)
print("Embedded package PNG, reactive calculation, source preservation and locked/sidecar/symlink denial passed")
