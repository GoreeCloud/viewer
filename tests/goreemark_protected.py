"""Synthetic protected document admission through actual integrated Qt application."""
import pathlib, subprocess, sys, tempfile, os
viewer, engine, source, keygen = map(lambda x: pathlib.Path(x).resolve(), sys.argv[1:])
sys.path.insert(0, str(source / "tools"))
from check_media import fixture
env=dict(os.environ)
env.pop("SSH_AUTH_SOCK",None);env.pop("SSH_AGENT_PID",None)
def run(*args,input=None):
    r=subprocess.run([str(a) for a in args], input=input, capture_output=True, timeout=25, env=env)
    if r.returncode:
        raise RuntimeError(f"fixture command failed: {pathlib.Path(args[0]).name}, exit {r.returncode}")
    return r.stdout
with tempfile.TemporaryDirectory(prefix="viewer-protected-test-") as t:
    p=pathlib.Path(t)
    image=p/"sample.png";image.write_bytes(fixture())
    archive=p/"learning.gmdx"
    payload=run(engine,"pack",source/"examples/native-viewer.gmd",f"sample.png={image}")
    archive.write_bytes(payload)
    identity=p/"identity";wrong=p/"wrong"
    for k in [identity,wrong]:
        run(keygen,"-o",k);k.chmod(0o600)
    recipient=run(keygen,"-y",identity).decode().strip()
    encrypted=p/"learning.gmdx.age";cipher=run(engine,"package-encrypt",archive,recipient);encrypted.write_bytes(cipher)
    signer=p/"signer";run("ssh-keygen","-q","-t","ed25519","-N","","-f",signer)
    signature=p/"detached.sig"
    signature.write_bytes(run("ssh-keygen","-Y","sign","-f",signer,"-n","goreemark-gmdx-v1","-O","hashalg=sha512",input=payload))
    pub=signer.with_suffix(".pub")
    def check(doc,ident="-",sig="-",key="-",auth=True,ok=True):
        run(viewer,"--goreemark-protected-test",doc,ident,sig,key,"auth" if auth else "decrypt","pass" if ok else "deny")
    check(archive,sig=signature,key=pub)
    check(encrypted,identity,signature,pub)
    check(encrypted,identity,auth=False)
    check(encrypted,wrong,auth=False,ok=False)
    check(encrypted,identity,signature,"-",ok=False)
    check(archive,auth=False,ok=False)
    identity.chmod(0o644);check(encrypted,identity,auth=False,ok=False);identity.chmod(0o600)
    encrypted.write_bytes(cipher[:-1]);check(encrypted,identity,auth=False,ok=False);encrypted.write_bytes(cipher)
    sidecar=p/"learning.gmdx.sig";sidecar.write_bytes(signature.read_bytes())
    check(encrypted,identity,auth=False,ok=False)
    check(encrypted,identity,sidecar,pub)
    signature.write_bytes(b"invalid signature")
    check(archive,sig=signature,key=pub,ok=False)
    assert archive.read_bytes()==payload and encrypted.read_bytes()==cipher
print("Protected viewer: 11 positive/negative admissions, trust labels and source preservation passed")
