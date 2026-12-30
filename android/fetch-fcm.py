#!/usr/bin/env python3
"""Download FCM SDK AAR/JAR resmi Google Maven ke android/libs (tanpa Gradle).
Versi dipin dari firebase-messaging 24.1.0. Libs tidak masuk repo."""
import pathlib, urllib.request, zipfile, io, sys

DEPS = [
    # group, artifact, version, type
    ("com.google.firebase", "firebase-messaging", "24.1.0", "aar"),
    ("com.google.firebase", "firebase-common", "21.0.0", "aar"),
    ("com.google.firebase", "firebase-components", "18.0.0", "aar"),
    ("com.google.firebase", "firebase-datatransport", "18.2.0", "aar"),
    ("com.google.firebase", "firebase-encoders", "17.0.0", "jar"),
    ("com.google.firebase", "firebase-encoders-json", "18.0.0", "aar"),
    ("com.google.firebase", "firebase-encoders-proto", "16.0.0", "jar"),
    ("com.google.firebase", "firebase-iid-interop", "17.1.0", "aar"),
    ("com.google.firebase", "firebase-installations", "17.2.0", "aar"),
    ("com.google.firebase", "firebase-installations-interop", "17.1.0", "aar"),
    ("com.google.firebase", "firebase-measurement-connector", "19.0.0", "aar"),
    ("com.google.firebase", "firebase-annotations", "16.2.0", "jar"),
    ("com.google.android.datatransport", "transport-api", "3.1.0", "aar"),
    ("com.google.android.datatransport", "transport-backend-cct", "3.1.8", "aar"),
    ("com.google.android.datatransport", "transport-runtime", "3.1.8", "aar"),
    ("com.google.android.gms", "play-services-base", "18.0.1", "aar"),
    ("com.google.android.gms", "play-services-basement", "18.3.0", "aar"),
    ("com.google.android.gms", "play-services-cloud-messaging", "17.2.0", "aar"),
    ("com.google.android.gms", "play-services-stats", "17.0.2", "aar"),
    ("com.google.android.gms", "play-services-tasks", "18.1.0", "aar"),
    ("androidx.annotation", "annotation", "1.5.0", "jar"),
    ("androidx.concurrent", "concurrent-futures", "1.1.0", "jar"),
    ("androidx.core", "core", "1.9.0", "aar"),
    ("androidx.collection", "collection", "1.2.0", "jar"),
    ("androidx.lifecycle", "lifecycle-common", "2.5.1", "jar"),
    ("androidx.lifecycle", "lifecycle-runtime", "2.5.1", "aar"),
    ("androidx.arch.core", "core-common", "2.1.0", "jar"),
    ("androidx.arch.core", "core-runtime", "2.1.0", "aar"),
    ("androidx.versionedparcelable", "versionedparcelable", "1.1.1", "aar"),
    ("com.google.guava", "listenablefuture", "1.0", "jar"),
    ("javax.inject", "javax.inject", "1", "jar"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-core-jvm", "1.6.4", "jar"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-android", "1.6.4", "jar"),
    ("org.jetbrains.kotlinx", "kotlinx-coroutines-play-services", "1.6.4", "jar"),
]
REPOS = ["https://dl.google.com/dl/android/maven2", "https://repo.maven.apache.org/maven2"]
root = pathlib.Path(__file__).parent / "libs"
root.mkdir(exist_ok=True)

for g, a, v, t in DEPS:
    dest = root / f"{a}-{v}.{t}"
    if dest.exists() and dest.stat().st_size > 0:
        continue
    data = None
    for r in REPOS:
        u = f"{r}/{g.replace('.', '/')}/{a}/{v}/{a}-{v}.{t}"
        try:
            data = urllib.request.urlopen(u, timeout=30).read()
            break
        except Exception:
            pass
    if not data:
        sys.exit(f"Gagal download {g}:{a}:{v}")
    dest.write_bytes(data)
    print("download", dest.name, len(data))

# Extract classes.jar + res + AndroidManifest dari tiap AAR ke libs/extracted/<artifact>/
out = root / "extracted"
for g, a, v, t in DEPS:
    if t != "aar":
        continue
    d = out / a
    if (d / "classes.jar").exists():
        continue
    d.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(root / f"{a}-{v}.aar") as z:
        for name in z.namelist():
            if name.endswith("/"): continue
            if name == "classes.jar" or name == "AndroidManifest.xml" or name.startswith("res/"):
                target = d / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(z.read(name))
print("FCM libs siap di", root)
