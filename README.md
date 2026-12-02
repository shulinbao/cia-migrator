# CIA Migrator（迁移到游典）

一个极简 Android App：把 **Azahar/AzaharPlus 用户目录**里已安装的 3DS 标题（`.cia` 安装后的结果）**复制**到
**游典（com.youdian.youdian_app）内置 Azahar 核心**的存储目录，让游典也能直接启动这些游戏。

## 背景

- 游典自带 Azahar 内核，但**没有解密密钥**，只能跑未加密的 CIA；它也不会「安装」游戏（其 NAND 里没有 title 目录）
- AzaharPlus 有密钥，能安装加密 CIA，标题写入共享用户目录
- 实测：把 AzaharPlus 装好的标题目录复制到游典对应目录后，游典能直接识别并启动

## 目录对应关系

| 用途 | 路径 |
|---|---|
| 源（AzaharPlus 用户目录） | `<SD>/Freedeck/Azaharplus`（App 内自己选） |
| 目标（游典 Azahar 目录） | `<SD>/youdian/saves/Azahar`（App 内自己选） |

实际复制的是：

```
sdmc/Nintendo 3DS/<id0>/<id1>/title/00040000/<titleID>/
sdmc/Nintendo 3DS/<id0>/<id1>/extdata/00000000/<titleID>/
```

已存在的标题会跳过，只补新增。

## 使用

1. 安装 APK，授予「所有文件访问」权限
2. 打开 App
3. 「选择 AzaharPlus 用户目录」→ 选 `Freedeck/Azaharplus`
4. 「选择游典 Azahar 目录」→ 选 `youdian/saves/Azahar`
5. 点「开始迁移」→ 重启游典

选择会记住，以后新装 CIA 后只需打开 App 点一次。

## 构建

依赖：JDK 17、Android build-tools（`aapt2`、`d8`、`zipalign`、`apksigner`）、`platform-35/android.jar`、
`androidx.documentfile:documentfile:1.0.1`（AAR 里的 `classes.jar`）。

```bash
aapt2 link -o base.apk --manifest AndroidManifest.xml -I android.jar \
    --min-sdk-version 29 --target-sdk-version 34
javac -encoding UTF-8 -source 8 -target 8 -classpath "android.jar;documentfile.jar" \
    -d classes src/com/ustdh/migrator/MainActivity.java
d8 --lib android.jar --min-api 29 --output dex classes/**/*.class documentfile.jar
# 打包（resources.arsc 必须 STORE 且 4 字节对齐）
python tools/pack.py
zipalign -p -f 4 app-unsigned.apk app-aligned.apk
apksigner sign --ks mykey.jks --out migrator-signed.apk app-aligned.apk
```

## 注意

- 复制是逐文件进行的（SAF DocumentFile），5.8 GB 全量同步会花些时间；日常增量很小
- 只处理 `sdmc` 下的标题；NAND 标题（安装在系统存储的）目前不迁移
