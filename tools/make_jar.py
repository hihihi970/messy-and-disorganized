import zipfile, os, sys, subprocess, shutil

src = r"E:\DoubaoWork\chats\2026-10-24\new-chat\zaluanwuzhang"
out = r"E:\DoubaoWork\chats\2026-10-24\new-chat\Messy-and-Disorganized-1.1.0.jar"
build = r"E:\DoubaoWork\chats\2026-10-24\new-chat\zaluanwuzhang-build"
skip = {"validate_json.py", "make_jar.py", "install_weapons.py", "build_launch.py",
        "launch_test.ps1", "run_test.ps1", "make_out.txt", "validate_out.txt"}

def is_dev(f):
    return f.endswith(".py") or f.endswith(".ps1") or f.endswith("_out.txt")

# ---------- 1) locate javac (JDK 25) ----------
javac = None
cands = [
    r"E:\DoubaoWork\chats\2026-10-24\new-chat\game-test\jdk25\jdk-25.0.4.1+1\bin\javac.exe",
]
# scan known JDK install roots
roots = [r"C:\Program Files\Eclipse Adoptium", r"C:\Program Files\Microsoft", r"C:\Program Files\Java"]
found = []
for root in roots:
    if os.path.isdir(root):
        for d in os.listdir(root):
            p = os.path.join(root, d, "bin", "javac.exe")
            if os.path.exists(p):
                found.append(p)
cands += found
for p in cands:
    if os.path.exists(p):
        javac = p
        break
if javac is None:
    print("ERROR: no javac found. JDK download needed.")
    sys.exit(2)
print("javac =", javac)

# ---------- 2) compile ----------
client_jar = r"E:\我的世界\versions\26.3-Fabric 0.20.1\26.3-Fabric 0.20.1.jar"
loader_jar = r"E:\我的世界\libraries\net\fabricmc\fabric-loader\0.20.1\fabric-loader-0.20.1.jar"
# third-party libraries the client jar depends on (datafixerupper, netty, gson, ...)
lib_jars = []
lib_root = r"E:\我的世界\libraries"
for root, dirs, fs in os.walk(lib_root):
    if "net\\fabricmc" in root:
        continue  # fabric-loader already included explicitly (order matters)
    for f in fs:
        if f.endswith(".jar") and "sources" not in f and "javadoc" not in f:
            lib_jars.append(os.path.join(root, f))
cp = client_jar + ";" + loader_jar + ";" + ";".join(lib_jars)
print("classpath jars: %d" % (len(lib_jars) + 2))

# sponge-mixin（fabric 的 mixin 库，位于 fabricmc 目录下，上面被跳过，需显式加入）
mixin_jar = r"E:\我的世界\libraries\net\fabricmc\sponge-mixin\0.17.5+mixin.0.8.7\sponge-mixin-0.17.5+mixin.0.8.7.jar"
if os.path.exists(mixin_jar):
    cp += ";" + mixin_jar
    print("mixin jar on classpath:", mixin_jar)

# ---------- 2.5) fabric-api modules (fabric-creative-tab-api-v1 + fabric-api-base) ----------
import io
fapi_jar = r"E:\我的世界\versions\26.3-Fabric 0.20.1\mods\fabric-api-0.165.0+26.3.jar"
fapi_cls = r"E:\DoubaoWork\chats\2026-10-24\new-chat\game-test\fapi-cls"
os.makedirs(fapi_cls, exist_ok=True)
if os.path.exists(fapi_jar):
    with zipfile.ZipFile(fapi_jar) as z:
        for n in z.namelist():
            if n.startswith("META-INF/jars/") and n.endswith(".jar"):
                name = os.path.basename(n)[:-4]
                if not ("api-base" in name or "creative-tab-api" in name or "object-builder-api" in name or "rendering-v1" in name or "entity-events" in name or "data-attachment-api" in name or "biome-api" in name or "key-mapping-api" in name or "networking-api" in name or "lifecycle-events" in name):
                    continue
                base = os.path.join(fapi_cls, name)
                os.makedirs(base, exist_ok=True)
                with zipfile.ZipFile(io.BytesIO(z.read(n))) as iz:
                    for m in iz.namelist():
                        if m.endswith(".class"):
                            iz.extract(m, base)
                cp += ";" + base
                print("fabric-api module on classpath:", name)
else:
    print("WARN: fabric-api jar not found; creative-tab registration will fail to compile")
classes = os.path.join(build, "classes")
# 清掉旧构建目录：残留的已删类 class 会被打进 jar
if os.path.isdir(build):
    shutil.rmtree(build, ignore_errors=True)
os.makedirs(classes, exist_ok=True)
java_sources = []
for root, dirs, fs in os.walk(os.path.join(src, "java")):
    for f in fs:
        if f.endswith(".java"):
            java_sources.append(os.path.join(root, f))
if not java_sources:
    print("ERROR: no java sources found under", os.path.join(src, "java"))
    sys.exit(2)
cmd = [javac, "-encoding", "UTF-8", "-cp", cp, "-d", classes] + java_sources
r = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
if r.returncode != 0:
    print("COMPILE FAILED rc=%d" % r.returncode)
    print(r.stdout)
    print(r.stderr)
    sys.exit(1)
print("compile OK: %d source files" % len(java_sources))

# ---------- 3) pack ----------
if os.path.exists(out):
    os.remove(out)
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
    # compiled classes first
    for root, dirs, fs in os.walk(classes):
        for f in sorted(fs):
            p = os.path.join(root, f)
            rel = os.path.relpath(p, classes).replace("\\", "/")
            z.write(p, rel)
            print("add", rel)
    # resources
    for root, dirs, fs in os.walk(src):
        # skip java sources and dev files
        dirs[:] = [d for d in dirs if d != "java"]
        for f in sorted(fs):
            if f in skip or is_dev(f):
                continue
            p = os.path.join(root, f)
            rel = os.path.relpath(p, src).replace("\\", "/")
            if rel == "assets/zaluanwuzhang/icon.png":
                rel = "icon.png"
            z.write(p, rel)
            print("add", rel)

print("---verify---")
with zipfile.ZipFile(out, "r") as z:
    for n in sorted(z.namelist()):
        assert "\\" not in n, "backslash in entry!"
        print(n)
print("OK: all entries use forward slashes")
