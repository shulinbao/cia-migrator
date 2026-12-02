import zipfile, os
out = r"C:\Users\Steve-Duo\Documents\deepseek-harness\test\dl\migrator\build"
src = os.path.join(out,"base.apk")
dst = os.path.join(out,"app-unsigned.apk")
dex = os.path.join(out,"dex","classes.dex")
zin = zipfile.ZipFile(src)
zout = zipfile.ZipFile(dst, "w")
for item in zin.infolist():
    data = zin.read(item.filename)
    ct = item.compress_type
    if item.filename == "resources.arsc":
        ct = zipfile.ZIP_STORED
    zout.writestr(zipfile.ZipInfo(item.filename, item.date_time), data, compress_type=ct)
zi = zipfile.ZipInfo("classes.dex"); zi.compress_type = zipfile.ZIP_DEFLATED
zout.writestr(zi, open(dex,"rb").read())
zout.close(); zin.close()
print("packaged:", os.path.getsize(dst))
