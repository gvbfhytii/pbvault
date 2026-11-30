package com.wangzhenhua.pbvault;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int REQ_PICK = 1, REQ_ENC_OUT = 2, REQ_DEC_OUT = 3;

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGIT = "23456789";
    private static final String SYMBOL = "!@#$%^&*()-_=+[]{};:,.?/";
    private static final String ALL = UPPER + LOWER + DIGIT + SYMBOL;

    private final SecureRandom rnd = new SecureRandom();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private float dp;
    private EditText password;
    private StrengthView strength;
    private TextView fileName, fileMeta, log;
    private ProgressBar progress;
    private Button pickBtn, encBtn, decBtn, openBtn, eye;
    private GlassCard fileCard, pwCard, actCard, runCard, doneCard;

    private Uri picked, pendingOut;
    private String pickedName = "";
    private long pickedSize = 0;
    private boolean busy = false, reveal = false, isEncrypt = true;
    private final StringBuilder history = new StringBuilder();

    /** 崩溃时把堆栈写到 Download/pbvault/crash-*.txt，方便无 ADB 时排查 */
    private static void installCrashHandler(final android.app.Activity act) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                java.io.StringWriter sw = new java.io.StringWriter();
                e.printStackTrace(new java.io.PrintWriter(sw));
                String body = "thread=" + t.getName() + "\n" + sw;
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    android.content.ContentValues cv = new android.content.ContentValues();
                    cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME,
                            "crash-" + System.currentTimeMillis() + ".txt");
                    cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain");
                    cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/pbvault");
                    android.net.Uri uri = act.getContentResolver().insert(
                            android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        java.io.OutputStream os = act.getContentResolver().openOutputStream(uri, "wt");
                        if (os != null) { os.write(body.getBytes("UTF-8")); os.close(); }
                    }
                } else {
                    java.io.File dir = new java.io.File("/sdcard/Download/pbvault");
                    dir.mkdirs();
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(
                            new java.io.File(dir, "crash-" + System.currentTimeMillis() + ".txt"));
                    fos.write(body.getBytes("UTF-8"));
                    fos.close();
                }
            } catch (Throwable ignored) {}
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    @Override
    protected void onCreate(Bundle b) {
        installCrashHandler(this);
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        dp = getResources().getDisplayMetrics().density;

        FrameLayout root = new FrameLayout(this);
        root.addView(new AuroraView(this), new FrameLayout.LayoutParams(-1, -1));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(i(18), i(46), i(18), i(36));
        scroll.addView(col, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("pbvault");
        title.setTextSize(34);
        title.setTextColor(0xFFF4F6FA);
        title.setTypeface(android.graphics.Typeface.create("sans-serif-light", 0));
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView langBtn = new TextView(this);
        langBtn.setText("🌐 " + Lang.NAMES[Lang.index(this)]);
        langBtn.setTextSize(12);
        langBtn.setTextColor(0xDDDDE2EC);
        langBtn.setPadding(i(10), i(6), i(10), i(6));
        android.graphics.drawable.GradientDrawable lb = new android.graphics.drawable.GradientDrawable();
        lb.setColor(0x22FFFFFF);
        lb.setCornerRadius(i(14));
        lb.setStroke(i(1), 0x33FFFFFF);
        langBtn.setBackground(lb);
        langBtn.setOnClickListener(v -> chooseLanguage(langBtn));
        titleRow.addView(langBtn);
        col.addView(titleRow);

        TextView author = new TextView(this);
        author.setText(Lang.t(this,"author"));
        author.setTextSize(12);
        author.setTextColor(0x99A8B0C4);
        author.setPadding(0, i(2), 0, 0);
        col.addView(author);

        TextView sub = new TextView(this);
        sub.setText("Argon2id · XChaCha20 · AES-256-GCM");
        sub.setTextSize(12);
        sub.setTextColor(0xCC9AA1B2);
        sub.setPadding(0, i(4), 0, i(20));
        col.addView(sub);

        // ---- 文件卡 ----
        fileCard = new GlassCard(this, dp);
        pad(fileCard, 18, 16);
        fileCard.addView(label(Lang.t(this,"sec_file")));
        pickBtn = pill(0x33FFFFFF, 0xFFF0F2F7);
        pickBtn.setText(Lang.t(this,"pick_file"));
        pickBtn.setOnClickListener(v -> pickFile());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, i(44));
        plp.topMargin = i(10);
        fileCard.addView(pickBtn, plp);

        fileName = new TextView(this);
        fileName.setText(Lang.t(this,"no_file"));
        fileName.setTextSize(15);
        fileName.setTextColor(0xFFE7EAF2);
        fileName.setPadding(0, i(12), 0, 0);
        fileCard.addView(fileName);

        fileMeta = new TextView(this);
        fileMeta.setText(Lang.t(this,"hint_choose"));
        fileMeta.setTextSize(12);
        fileMeta.setTextColor(0xAA9AA1B2);
        fileMeta.setPadding(0, i(2), 0, 0);
        fileCard.addView(fileMeta);
        col.addView(fileCard, cardLp());

        // ---- 密码卡 ----
        pwCard = new GlassCard(this, dp);
        pad(pwCard, 18, 16);
        pwCard.addView(label(Lang.t(this,"sec_password")));

        LinearLayout pwRow = new LinearLayout(this);
        pwRow.setOrientation(LinearLayout.HORIZONTAL);
        pwRow.setGravity(Gravity.CENTER_VERTICAL);
        pwRow.setPadding(0, i(8), 0, 0);

        GradientDrawable box = new GradientDrawable();
        box.setColor(0x33000000);
        box.setCornerRadius(i(14));
        box.setStroke(i(1), 0x33FFFFFF);

        password = new EditText(this);
        password.setHint(Lang.t(this,"pw_hint"));
        password.setSingleLine(true);
        password.setTextSize(17);
        password.setTextColor(0xFFF4F6FA);
        password.setHintTextColor(0x77FFFFFF);
        password.setBackground(box);
        password.setPadding(i(14), i(10), i(14), i(10));
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setPrivateImeOptions("nm");
        pwRow.addView(password, new LinearLayout.LayoutParams(0, -2, 1f));

        eye = pill(0x00000000, 0xFFD9DCE6);
        eye.setText("👁");
        eye.setOnClickListener(v -> toggleReveal());
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(i(44), i(40));
        elp.leftMargin = i(6);
        pwRow.addView(eye, elp);
        pwCard.addView(pwRow);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setPadding(0, i(10), 0, 0);
        Button gen = pill(0x2BFFFFFF, 0xFFDDE2EC);
        gen.setText(Lang.t(this,"gen_strong"));
        gen.setOnClickListener(v -> {
            String p = generatePassword(20);
            password.setText(p);
            password.setSelection(p.length());
            addLog(Lang.t(this,"pw_generated"));
        });
        tools.addView(gen, new LinearLayout.LayoutParams(0, i(40), 1f));
        pwCard.addView(tools);

        strength = new StrengthView(this);
        pwCard.addView(strength, new LinearLayout.LayoutParams(-1, i(40)));
        col.addView(pwCard, cardLp());

        // ---- 操作卡 ----
        actCard = new GlassCard(this, dp);
        pad(actCard, 18, 16);
        actCard.addView(label(Lang.t(this,"sec_ops")));

        encBtn = pill(0xFF7C6CF5, Color.WHITE);
        encBtn.setText(Lang.t(this,"btn_encrypt"));
        encBtn.setEnabled(false);
        encBtn.setAlpha(0.4f);
        encBtn.setOnClickListener(v -> startPicker(true));
        LinearLayout.LayoutParams e1 = new LinearLayout.LayoutParams(-1, i(48));
        e1.topMargin = i(10);
        actCard.addView(encBtn, e1);

        decBtn = pill(0x26FFFFFF, 0xFFDDE2EC);
        decBtn.setText(Lang.t(this,"btn_decrypt"));
        decBtn.setEnabled(false);
        decBtn.setAlpha(0.4f);
        decBtn.setOnClickListener(v -> startPicker(false));
        LinearLayout.LayoutParams e2 = new LinearLayout.LayoutParams(-1, i(48));
        e2.topMargin = i(10);
        actCard.addView(decBtn, e2);
        col.addView(actCard, cardLp());

        // ---- 运行卡 ----
        runCard = new GlassCard(this, dp);
        pad(runCard, 18, 16);
        runCard.addView(label(Lang.t(this,"sec_progress")));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(1000);
        progress.setProgress(0);
        LinearLayout.LayoutParams pr = new LinearLayout.LayoutParams(-1, i(10));
        pr.topMargin = i(10);
        runCard.addView(progress, pr);

        log = new TextView(this);
        log.setTextSize(11);
        log.setTextColor(0xCC9AA1B2);
        log.setTypeface(android.graphics.Typeface.MONOSPACE);
        log.setPadding(0, i(10), 0, 0);
        runCard.addView(log);
        runCard.setVisibility(View.GONE);
        col.addView(runCard, cardLp());

        // ---- 完成卡 ----
        doneCard = new GlassCard(this, dp);
        pad(doneCard, 18, 16);
        TextView okTip = label(Lang.t(this,"done_open"));
        doneCard.addView(okTip);
        openBtn = pill(0xFF2ED3A8, 0xFF06251C);
        openBtn.setText(Lang.t(this,"open_file"));
        openBtn.setOnClickListener(v -> openOutput());
        LinearLayout.LayoutParams ol = new LinearLayout.LayoutParams(-1, i(46));
        ol.topMargin = i(10);
        doneCard.addView(openBtn, ol);
        doneCard.setVisibility(View.GONE);
        col.addView(doneCard, cardLp());

        setContentView(root);

        password.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) {
                updateStrength(s.toString());
                refreshButtons();
            }
        });
        updateStrength("");
    }

    // ---------- 控件构造 ----------

    private void chooseLanguage(TextView btn) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(Lang.t(this, "lang_title"))
                .setItems(Lang.NAMES, (d, w) -> {
                    Lang.set(this, Lang.CODES[w]);
                    recreate();
                })
                .show();
    }

    private void pad(View v, int h, int vv) {
        v.setPadding(i(h), i(vv), i(h), i(vv));
    }

    private LinearLayout.LayoutParams cardLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = i(14);
        return lp;
    }

    private TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12);
        t.setTextColor(0xBB9AA1B2);
        return t;
    }

    private Button pill(int bg, int fg) {
        Button b = new Button(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(bg);
        g.setCornerRadius(i(22));
        b.setBackground(g);
        b.setTextColor(fg);
        b.setTextSize(15);
        b.setAllCaps(false);
        b.setStateListAnimator(null);
        b.setPadding(i(14), 0, i(14), 0);
        return b;
    }

    private int i(int v) { return (int) (v * dp); }

    // ---------- 密码 ----------

    private void toggleReveal() {
        reveal = !reveal;
        int pos = password.getSelectionEnd();
        password.setInputType(reveal
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setSelection(Math.max(0, Math.min(pos, password.getText().length())));
        eye.setText(reveal ? "🙈" : "👁");
    }

    private void updateStrength(String p) {
        double bits = entropy(p);
        int color;
        String label;
        if (bits >= 100) { color = 0xFF2ED3A8; label = Lang.t(this,"str_very_strong"); }
        else if (bits >= 75) { color = 0xFF7C6CF5; label = Lang.t(this,"str_strong"); }
        else if (bits >= 55) { color = 0xFFFFC15E; label = Lang.t(this,"str_medium"); }
        else { color = 0xFFFF6B6B; label = Lang.t(this,"str_weak"); }
        strength.setStrength(bits, label, color);
    }

    private double entropy(String p) {
        int set = 0;
        if (p.matches(".*[A-Z].*")) set += 25;
        if (p.matches(".*[a-z].*")) set += 25;
        if (p.matches(".*[0-9].*")) set += 8;
        if (p.matches(".*[^A-Za-z0-9].*")) set += 14;
        if (p.isEmpty() || set == 0) return 0;
        return p.length() * (Math.log(set) / Math.log(2));
    }

    private String generatePassword(int len) {
        StringBuilder sb = new StringBuilder(len);
        sb.append(pick(UPPER)).append(pick(LOWER)).append(pick(DIGIT)).append(pick(SYMBOL));
        while (sb.length() < len) sb.append(pick(ALL));
        for (int k = sb.length() - 1; k > 0; k--) {
            int j = uniform(k + 1);
            char t = sb.charAt(k);
            sb.setCharAt(k, sb.charAt(j));
            sb.setCharAt(j, t);
        }
        return sb.toString();
    }

    private char pick(String set) { return set.charAt(uniform(set.length())); }

    /** 拒绝采样，避免取模偏差 */
    private int uniform(int n) {
        int limit = Integer.MAX_VALUE - (Integer.MAX_VALUE % n);
        while (true) {
            int v = rnd.nextInt() & Integer.MAX_VALUE;
            if (v < limit) return v % n;
        }
    }

    // ---------- 流程 ----------

    private void refreshButtons() {
        boolean can = picked != null && password.getText().length() >= 8 && !busy;
        encBtn.setEnabled(can);
        decBtn.setEnabled(can);
        encBtn.setAlpha(can ? 1f : 0.4f);
        decBtn.setAlpha(can ? 1f : 0.4f);
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startActivityForResult(i, REQ_PICK);
    }

    /** 选完文件后，点加密/解密才开始。 */
    private void startPicker(boolean encrypt) {
        if (picked == null) { pickFile(); return; }
        isEncrypt = encrypt;
        String base = pickedName.endsWith(".pbe1") ? pickedName.substring(0, pickedName.length() - 5) : pickedName;
        String outName = encrypt ? base + ".pbe1" : base + ".out";
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_TITLE, outName);
        startActivityForResult(i, encrypt ? REQ_ENC_OUT : REQ_DEC_OUT);
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_PICK) {
            picked = uri;
            queryMeta(uri);
            fileName.setText(pickedName);
            fileMeta.setText(humanSize(pickedSize) + " · "+Lang.t(this,"ready"));
            addLog(Lang.t(this,"selected") + pickedName);
            refreshButtons();
        } else if (req == REQ_ENC_OUT || req == REQ_DEC_OUT) {
            pendingOut = uri;
            runJob(isEncrypt, picked, uri);
        }
    }

    private void queryMeta(Uri uri) {
        pickedName = Lang.t(this,"sec_file");
        pickedSize = 0;
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                int si = c.getColumnIndex(OpenableColumns.SIZE);
                if (ni >= 0) pickedName = c.getString(ni);
                if (si >= 0 && !c.isNull(si)) pickedSize = c.getLong(si);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
    }

    private String humanSize(long b) {
        if (b <= 0) return Lang.t(this,"size_unknown");
        if (b < 1024) return b + " B";
        if (b < 1048576) return String.format(Locale.US, "%.1f KiB", b / 1024.0);
        if (b < 1073741824L) return String.format(Locale.US, "%.1f MiB", b / 1048576.0);
        return String.format(Locale.US, "%.2f GiB", b / 1073741824.0);
    }

    private void runJob(boolean encrypt, Uri in, Uri out) {
        busy = true;
        refreshButtons();
        runCard.setVisibility(View.VISIBLE);
        doneCard.setVisibility(View.GONE);
        progress.setProgress(0);
        final String pwd = password.getText().toString();
        addLog(encrypt ? Lang.t(this,"start_encrypt") : Lang.t(this,"start_decrypt"));
        final long t0 = System.nanoTime();

        new Thread(() -> {
            java.io.File cache = new java.io.File(getCacheDir(), "pbvault-out.tmp");
            ParcelFileDescriptor pin = null, pout = null;
            int rc;
            long produced = 0;
            try {
                // 输入：直接拿 provider 的 fd（只读）
                pin = getContentResolver().openFileDescriptor(in, "r");
                if (pin == null) {
                    ui.post(() -> finish(false, -9, Lang.t(this,"err_io"), 0));
                    return;
                }
                long len = pickedSize;
                if (encrypt && len <= 0) {
                    java.io.File tmp = new java.io.File(getCacheDir(), "pbvault-in.tmp");
                    copyStream(getContentResolver().openInputStream(in), new java.io.FileOutputStream(tmp));
                    pin.close();
                    pin = ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY);
                    len = tmp.length();
                }

                // 输出：先写缓存文件（不走 provider 的 fd）
                pout = ParcelFileDescriptor.open(cache,
                        ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_READ_WRITE
                                | ParcelFileDescriptor.MODE_TRUNCATE);
                rc = encrypt
                        ? Vault.encryptFd(pin.getFd(), pout.getFd(), pwd, len, 64 * 1024, 3)
                        : Vault.decryptFd(pin.getFd(), pout.getFd(), pwd);
                pout.close();
                pout = null;

                if (rc == 0) {
                    produced = cache.length();
                    try (java.io.OutputStream os = getContentResolver().openOutputStream(out, "wt")) {
                        if (os == null) throw new java.io.IOException("openOutputStream null");
                        copyStream(new java.io.FileInputStream(cache), os);
                        os.flush();
                    }
                }
            } catch (Exception e) {
                try { if (pout != null) pout.close(); } catch (Exception ignored) {}
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                ui.post(() -> finish(false, -9, msg, 0));
                return;
            } finally {
                try { if (pin != null) pin.close(); } catch (Exception ignored) {}
                //noinspection ResultOfMethodCallIgnored
                cache.delete();
            }
            double ms = (System.nanoTime() - t0) / 1e6;
            String err = Vault.lastError();
            final boolean ok = rc == 0;
            final long bytes = produced;
            ui.post(() -> {
                if (!ok) {
                    finish(false, rc, Lang.error(this, rc), ms);
                } else if (bytes <= 0) {
                    finish(false, -10, Lang.t(this,"err_empty"), ms);
                } else {
                    finish(true, 0, "", ms);
                }
            });
        }, "vault").start();

        ui.postDelayed(new Runnable() {
            public void run() {
                if (!busy) return;
                long done = Vault.progress();
                if (pickedSize > 0) progress.setProgress((int) Math.min(1000, done * 1000 / pickedSize));
                ui.postDelayed(this, 200);
            }
        }, 200);
    }

    private static void copyStream(java.io.InputStream in, java.io.OutputStream out) throws java.io.IOException {
        byte[] buf = new byte[1 << 16];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        out.flush();
    }

    private void finish(boolean ok, int rc, String msg, double ms) {
        busy = false;
        refreshButtons();
        if (ok) {
            progress.setProgress(1000);
            addLog(String.format(Lang.t(this,"done_time"), ms / 1000));
            doneCard.setVisibility(View.VISIBLE);
            Toast.makeText(this, Lang.t(this,"done"), Toast.LENGTH_SHORT).show();
        } else {
            addLog(Lang.t(this,"failed") + msg + "（" + rc + "）");
            Toast.makeText(this, Lang.t(this,"failed") + msg, Toast.LENGTH_LONG).show();
        }
    }

    private void openOutput() {
        if (pendingOut == null) return;
        Intent v = new Intent(Intent.ACTION_VIEW);
        v.setDataAndType(pendingOut, "*/*");
        v.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivity(Intent.createChooser(v, Lang.t(this,"choose_app")));
        } catch (Exception e) {
            Toast.makeText(this, Lang.t(this,"no_app"), Toast.LENGTH_SHORT).show();
        }
    }

    private void addLog(String line) {
        history.insert(0, clock.format(new Date()) + "  " + line + "\n");
        if (history.length() > 3000) history.setLength(3000);
        log.setText(history.toString().trim());
    }
}
