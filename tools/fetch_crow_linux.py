#!/usr/bin/env python3
"""Fetch verified proot + Alpine Linux for the Crow computer at build time.

Official sources only, pinned SHA-256 (2026-12-22):
- proot/libtalloc/libandroid-shmem .deb from packages.termux.dev
- Alpine minirootfs from dl-cdn.alpinelinux.org
Outputs: <out>/jniLibs/<abi>/libproot.so etc and <out>/assets/alpine-<arch>.tar (gzip content; .tar name survives AAPT)
"""
import hashlib
import io
import os
import shutil
import subprocess
import sys
import tarfile
import urllib.request

TERMUX = "https://packages.termux.dev/apt/termux-main/"
ALPINE = "https://dl-cdn.alpinelinux.org/alpine/v3.25/releases/"

PKGS = [
    ("arm64-v8a", "aarch64", [
        ("pool/main/p/proot/proot_5.1.107.105_aarch64.deb",
         "da329490a50b9708d3be17357013cb3cd1c20b84c1849b51d437cb19ea2b1439"),
        ("pool/main/libt/libtalloc/libtalloc_2.6.0_aarch64.deb",
         "9e1a28ccd53d96cf3f45ee51275f006f642cada4ee551dc38a1a96d4978d753d"),
        ("pool/main/liba/libandroid-shmem/libandroid-shmem_0.7_aarch64.deb",
         "0da3a24d558b93c92bcf8d611e0826a99ff96e396b148e6cdf33b47c47c57ff6"),
    ], ("aarch64/alpine-minirootfs-3.25.1-aarch64.tar.gz",
        "ec3045bc27d4fdb0a6f4405f7f8a71058477832225c03f853f062e949d442964")),
    ("x86_64", "x86_64", [
        ("pool/main/p/proot/proot_5.1.107.105_x86_64.deb",
         "34ffe5451db21351365202c4932b0713d668628c34aad4a04046fe2dacc9e388"),
        ("pool/main/libt/libtalloc/libtalloc_2.6.0_x86_64.deb",
         "55769ac31bb6ff4ac4ef3df9e12d4d78a48ac788047d3b45581bdcf577c93fff"),
        ("pool/main/liba/libandroid-shmem/libandroid-shmem_0.7_x86_64.deb",
         "ffa9e4c87467b158b148d0ff92dda796aa038276c2075af3269cdcdb06f25797"),
    ], ("x86_64/alpine-minirootfs-3.25.1-x86_64.tar.gz",
        "b1382140c8e6c1b83d2aa7a1e2f1ea96d049110e9e75f79ea64af63ec0fa5a53")),
]


def sha256(path):
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def download(url, sha, dest):
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    if os.path.isfile(dest) and sha256(dest) == sha:
        return
    print("CrowLinux: downloading", url, flush=True)
    req = urllib.request.Request(url, headers={"User-Agent": "TheCrow-build"})
    with urllib.request.urlopen(req, timeout=120) as r, open(dest, "wb") as f:
        shutil.copyfileobj(r, f)
    got = sha256(dest)
    if got != sha:
        raise SystemExit(f"CrowLinux SHA-256 mismatch for {url}: {got} != {sha}")


def extract_deb(deb_path, root):
    """A .deb is an ar archive holding data.tar.*; extract it with tarfile."""
    with open(deb_path, "rb") as f:
        data = f.read()
    assert data[:8] == b"!<arch>\n", "not a deb: " + deb_path
    off = 8
    while off + 60 <= len(data):
        header = data[off:off + 60]
        name = header[0:16].decode().strip()
        size = int(header[48:58].decode().strip())
        body = data[off + 60:off + 60 + size]
        if name.startswith("data.tar"):
            with tarfile.open(fileobj=io.BytesIO(body), mode="r:*") as tf:
                tf.extractall(root, filter="data")
            return
        off += 60 + size + (size % 2)
    raise SystemExit("no data.tar in " + deb_path)


def patch_talloc(path):
    """jniLibs must be lib*.so; proot links libtalloc.so.2 — rename in place."""
    with open(path, "rb") as f:
        blob = f.read()
    blob = blob.replace(b"libtalloc.so.2", b"libtalloc.so\x00\x00")
    with open(path, "wb") as f:
        f.write(blob)


def main():
    out = sys.argv[1]
    cache = os.path.join(out, "cache")
    os.makedirs(cache, exist_ok=True)
    for abi, arch, debs, (rootfs_path, rootfs_sha) in PKGS:
        jni_dir = os.path.join(out, "jniLibs", abi)
        os.makedirs(jni_dir, exist_ok=True)
        root = os.path.join(cache, arch, "root")
        if os.path.isdir(root):
            shutil.rmtree(root)
        os.makedirs(root)
        for path, sha in debs:
            deb = os.path.join(cache, os.path.basename(path))
            download(TERMUX + path, sha, deb)
            extract_deb(deb, root)
        usr = os.path.join(root, "data/data/com.termux/files/usr")
        copies = [
            ("bin/proot", "libproot.so"),
            ("libexec/proot/loader", "libprootloader.so"),
            ("lib/libtalloc.so.2.6.0", "libtalloc.so"),
            ("lib/libandroid-shmem.so", "libandroid-shmem.so"),
        ]
        for src_rel, dst_name in copies:
            src = os.path.join(usr, src_rel)
            if not os.path.isfile(src) or os.path.getsize(src) < 5000:
                raise SystemExit("CrowLinux missing/short: " + src)
            shutil.copyfile(src, os.path.join(jni_dir, dst_name))
        patch_talloc(os.path.join(jni_dir, "libproot.so"))
        patch_talloc(os.path.join(jni_dir, "libtalloc.so"))
        download(ALPINE + rootfs_path, rootfs_sha,
                 os.path.join(out, "assets", f"alpine-{arch}.tar"))
        print(f"CrowLinux: {abi} proot+Alpine ready", flush=True)


if __name__ == "__main__":
    main()
