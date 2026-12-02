package com.ustdh.migrator;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.documentfile.provider.DocumentFile;

public class MainActivity extends Activity {
    private static final int REQ_SRC = 1001;
    private static final int REQ_DST = 1002;

    private SharedPreferences prefs;
    private TextView srcLabel, dstLabel, status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("migrator", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 50, 40, 40);
        root.setBackgroundColor(Color.WHITE);

        TextView title = new TextView(this);
        title.setText("CIA 迁移到游典");
        title.setTextSize(22);
        title.setGravity(Gravity.START);
        root.addView(title);

        srcLabel = new TextView(this);
        srcLabel.setTextSize(14);
        srcLabel.setPadding(0, 18, 0, 6);
        root.addView(srcLabel);

        Button pickSrc = new Button(this);
        pickSrc.setText("选择 AzaharPlus 用户目录");
        pickSrc.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickDir(REQ_SRC); }
        });
        root.addView(pickSrc);

        dstLabel = new TextView(this);
        dstLabel.setTextSize(14);
        dstLabel.setPadding(0, 18, 0, 6);
        root.addView(dstLabel);

        Button pickDst = new Button(this);
        pickDst.setText("选择游典 Azahar 目录");
        pickDst.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pickDir(REQ_DST); }
        });
        root.addView(pickDst);

        Button run = new Button(this);
        run.setText("开始迁移");
        run.setPadding(0, 24, 0, 24);
        run.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startMigrate(); }
        });
        root.addView(run);

        status = new TextView(this);
        status.setTextSize(13);
        status.setTextColor(Color.DKGRAY);
        status.setPadding(0, 20, 0, 20);
        ScrollView sc = new ScrollView(this);
        sc.addView(status);
        root.addView(sc);

        setContentView(root);
        refreshLabels();
    }

    private void refreshLabels() {
        String s = prefs.getString("src", "");
        String d = prefs.getString("dst", "");
        srcLabel.setText(s.isEmpty() ? "AzaharPlus 目录：未选择" : "AzaharPlus 目录：\n" + s);
        dstLabel.setText(d.isEmpty() ? "游典目录：未选择" : "游典目录：\n" + d);
    }

    private void pickDir(int req) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(i, req); }
        catch (Exception e) { status.append("无法打开选择器: " + e.getMessage() + "\n"); }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        } catch (Exception ignored) { }
        prefs.edit().putString(req == REQ_SRC ? "src" : "dst", uri.toString()).apply();
        refreshLabels();
    }

    private void log(final String s) {
        runOnUiThread(new Runnable() { public void run() { status.append(s + "\n"); } });
    }

    private void startMigrate() {
        final String s = prefs.getString("src", "");
        final String d = prefs.getString("dst", "");
        if (s.isEmpty() || d.isEmpty()) { status.setText("请先选择两个目录。\n"); return; }
        status.setText("开始迁移…\n");
        new Thread(new Runnable() { public void run() { migrate(Uri.parse(s), Uri.parse(d)); } }).start();
    }

    private void migrate(Uri srcUri, Uri dstUri) {
        DocumentFile src = DocumentFile.fromTreeUri(this, srcUri);
        DocumentFile dst = DocumentFile.fromTreeUri(this, dstUri);
        if (src == null || dst == null) { log("✗ 无法访问所选目录"); return; }

        DocumentFile srcSdmc = find(src, "sdmc");
        DocumentFile dstSdmc = find(dst, "sdmc");
        if (srcSdmc == null) { log("✗ 源目录里没有 sdmc（选的是 AzaharPlus 根目录吗？）"); return; }
        if (dstSdmc == null) { log("✗ 目标目录里没有 sdmc（选的是 y.../saves/Azahar 吗？）"); return; }

        int copied = 0, skipped = 0;
        DocumentFile srcN3 = find(srcSdmc, "Nintendo 3DS");
        DocumentFile dstN3 = findOrCreate(dstSdmc, "Nintendo 3DS");
        if (srcN3 == null) { log("✗ 源 sdmc 下没有 Nintendo 3DS"); return; }

        for (DocumentFile id0 : srcN3.listFiles()) {
            if (!id0.isDirectory()) continue;
            DocumentFile dstId0 = findOrCreate(dstN3, id0.getName());
            for (DocumentFile id1 : id0.listFiles()) {
                if (!id1.isDirectory()) continue;
                DocumentFile dstId1 = findOrCreate(dstId0, id1.getName());
                // title
                DocumentFile srcTitle = find(id1, "title");
                if (srcTitle != null) {
                    DocumentFile srcT = find(srcTitle, "00040000");
                    if (srcT != null) {
                        DocumentFile dstT = findOrCreate(findOrCreate(dstId1, "title"), "00040000");
                        for (DocumentFile t : srcT.listFiles()) {
                            if (!t.isDirectory()) continue;
                            DocumentFile existing = find(dstT, t.getName());
                            if (existing != null && find(existing, "content") != null) { skipped++; continue; }
                            log("复制标题 " + t.getName() + " …");
                            DocumentFile target = existing != null ? existing : dstT.createDirectory(t.getName());
                            if (target != null && copyDir(t, target)) copied++;
                        }
                    }
                }
                // extdata
                DocumentFile srcExt = find(id1, "extdata");
                if (srcExt != null) {
                    DocumentFile srcE = find(srcExt, "00000000");
                    if (srcE != null) {
                        DocumentFile dstE = findOrCreate(findOrCreate(dstId1, "extdata"), "00000000");
                        for (DocumentFile e : srcE.listFiles()) {
                            if (find(dstE, e.getName()) != null) continue;
                            DocumentFile target = dstE.createDirectory(e.getName());
                            if (target != null) copyDir(e, target);
                        }
                    }
                }
            }
        }
        log("完成：新增 " + copied + " 个标题，跳过已存在 " + skipped + " 个。");
        log("重启游典即可看到新游戏。");
    }

    private DocumentFile find(DocumentFile dir, String name) {
        if (dir == null) return null;
        for (DocumentFile f : dir.listFiles()) if (name.equals(f.getName())) return f;
        return null;
    }

    private DocumentFile findOrCreate(DocumentFile dir, String name) {
        DocumentFile f = find(dir, name);
        return f != null ? f : dir.createDirectory(name);
    }

    private boolean copyDir(DocumentFile src, DocumentFile dst) {
        for (DocumentFile f : src.listFiles()) {
            if (f.isDirectory()) {
                DocumentFile sub = findOrCreate(dst, f.getName());
                if (sub != null) copyDir(f, sub);
            } else {
                DocumentFile exist = find(dst, f.getName());
                if (exist != null) continue;
                try {
                    DocumentFile out = dst.createFile("application/octet-stream", f.getName());
                    if (out == null) continue;
                    java.io.InputStream in = getContentResolver().openInputStream(f.getUri());
                    java.io.OutputStream os = getContentResolver().openOutputStream(out.getUri());
                    byte[] buf = new byte[1 << 20];
                    int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                    in.close(); os.close();
                } catch (Exception e) {
                    log("  ! " + f.getName() + ": " + e.getMessage());
                }
            }
        }
        return true;
    }
}
