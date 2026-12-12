import json, glob, sys, os

base = r"C:\Users\Administrator\DoubaoWork\chats\2026-10-24\new-chat\zaluanwuzhang"
files = []
for root, dirs, fs in os.walk(base):
    for f in fs:
        if f.endswith(".json"):
            files.append(os.path.join(root, f))

ok = True
for fp in sorted(files):
    try:
        with open(fp, "r", encoding="utf-8") as fh:
            data = json.load(fh)  # strict
        print("OK  ", os.path.relpath(fp, base))
    except Exception as e:
        ok = False
        print("FAIL", os.path.relpath(fp, base), "->", e)

# ---------- enchantments unchanged ----------
ench = json.load(open(os.path.join(base, "data", "zaluanwuzhang", "enchantment", "explosion_attachment.json"), encoding="utf-8"))
assert ench["max_level"] == 5
post = ench["effects"]["minecraft:post_attack"]
assert len(post) == 3, "must have 3 entries"
for entry in post:
    assert entry["affected"] == "victim"
    assert entry["enchanted"] == "attacker"
    assert entry["requirements"]["predicate"]["is_direct"] is True
li = json.load(open(os.path.join(base, "data", "zaluanwuzhang", "enchantment", "lightning_attachment.json"), encoding="utf-8"))
assert li["effects"]["minecraft:post_attack"][0]["effect"]["type"] == "minecraft:summon_entity"
print("enchantments ok")

# ---------- Java mod: entrypoint + items ----------
fm = json.load(open(os.path.join(base, "fabric.mod.json"), encoding="utf-8"))
assert fm["version"] == "1.2.0"
assert fm["icon"] == "icon.png"
assert fm["entrypoints"]["main"] == ["com.zaluanwuzhang.ZaluanwuzhangMod"]
assert fm["depends"]["java"] == ">=25"
java_src = os.path.join(base, "java", "com", "zaluanwuzhang", "ZaluanwuzhangMod.java")
assert os.path.exists(java_src), "java source missing"
print("fabric.mod.json + java source ok")

# ---------- custom item model definitions ----------
for it in ("knuckles", "spiked_knuckles"):
    ip = os.path.join(base, "assets", "zaluanwuzhang", "items", it + ".json")
    i = json.load(open(ip, encoding="utf-8"))
    assert i["model"]["type"] == "minecraft:model"
    assert i["model"]["model"] == "zaluanwuzhang:item/" + it
    mp = os.path.join(base, "assets", "zaluanwuzhang", "models", "item", it + ".json")
    assert os.path.exists(mp), "missing model " + mp
    tp = os.path.join(base, "assets", "zaluanwuzhang", "textures", "item", it + ".png")
    assert os.path.exists(tp), "missing texture " + tp
print("item model definitions ok")

# ---------- recipes now target the real item ids ----------
def check_real_recipe(name, out_item):
    rp = os.path.join(base, "data", "zaluanwuzhang", "recipe", name + ".json")
    r = json.load(open(rp, encoding="utf-8"))
    assert r["result"]["id"] == "zaluanwuzhang:" + out_item
    assert "components" not in r["result"]
    return r

rk = check_real_recipe("knuckles", "knuckles")
assert rk["type"] == "minecraft:crafting_shaped"
assert set(rk["key"].keys()) == {"W", "L"}
assert rk["key"]["W"] == "#minecraft:wool" and rk["key"]["L"] == "minecraft:leather"
assert "".join(rk["pattern"]).count("W") == 3 and "".join(rk["pattern"]).count("L") == 1
rs = check_real_recipe("spiked_knuckles", "spiked_knuckles")
assert rs["type"] == "minecraft:crafting_shapeless"
# 26.3: ingredients 是 HolderSet -> 直接字符串（物品 id 或 #标签），不接受 {"item": ...} 旧格式
ing = rs["ingredients"]
assert ing == ["zaluanwuzhang:knuckles", "minecraft:iron_ingot"], ing
print("recipes ok (real item ids)")

# ---------- enchantable weapon tag extends with our items ----------
tag = json.load(open(os.path.join(base, "data", "minecraft", "tags", "item", "enchantable", "weapon.json"), encoding="utf-8"))
assert "replace" not in tag, "must merge, not replace"
assert tag["values"] == ["zaluanwuzhang:knuckles", "zaluanwuzhang:spiked_knuckles"]
print("enchantable weapon tag ok")

# ---------- old iron_sword override must be gone ----------
ov = os.path.join(base, "assets", "minecraft", "items", "iron_sword.json")
assert not os.path.exists(ov), "iron_sword override should be removed in Java version"
print("iron_sword override removed ok")

# ---------- lang ----------
for lf in ("zh_cn", "en_us"):
    lang = json.load(open(os.path.join(base, "assets", "zaluanwuzhang", "lang", lf + ".json"), encoding="utf-8"))
    assert "item.zaluanwuzhang.knuckles" in lang
    assert "item.zaluanwuzhang.spiked_knuckles" in lang
print("lang ok")

sys.exit(0 if ok else 1)
