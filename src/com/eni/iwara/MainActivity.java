package com.eni.iwara;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.os.Bundle;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.MediaController;
import android.widget.VideoView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URLEncoder;
import java.net.Socket;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

public class MainActivity extends Activity {

    private static final String[] BUILTIN_IPS = {
            "104.20.28.232", "172.66.170.170", "104.16.132.229", "104.17.1.1",
            "104.26.0.1", "162.159.0.1", "104.21.1.1"
    };
    // Cloudflare 除了 443，还接受这些 HTTPS 端口
    private static final int[] PORTS = { 443, 2053, 8443 };
    private static volatile String[] CF_IPS = BUILTIN_IPS;
    private static volatile String dnsSource = "内置";
    private static volatile long lastResolveAt = 0;
    private static volatile String lastGoodIp = null;
    private LinearLayout homeView;
    private View settingsView;
    private TextView setDirText, setCacheText, setVersionText, setLatestText;
    private Button updateBtn;
    private volatile String latestTag = null;
    private volatile String latestUrl = null;
    private volatile String updateAssetUrl = null;
    private volatile long updateAssetSize = 0;
    private boolean checkedOnce = false;
    private static final String REPO = "Vanclab/iwara-grab";
    private static final String REPO_URL = "https://github.com/Vanclab/iwara-grab";
    private View searchView;
    private EditText searchInput;
    private ListView searchList;
    private SearchAdapter searchAdapter;
    private final List<VideoItem> results = new ArrayList<VideoItem>();
    private final Map<String, Bitmap> searchThumbs = new HashMap<String, Bitmap>();
    private int searchPage = 0;
    private final List<VideoItem> allResults = new ArrayList<VideoItem>();
    private int pageIndex = 0;
    private int totalPages = 1;
    private Button page1, page2, page3, page4, page5;
    private Button modeTitle, modeTag, modeAuthor, modeLink;
    private String searchMode = "title";
    private volatile String fetchPath = "videos";
    private volatile int knownTotal = -1;
    private View rankingView;
    private Button tabRank, winToday, winWeek, winYear, metLikes, metViews;
    private ListView rankList;
    private TextView rankStatus;
    private SearchAdapter rankAdapter;
    private final List<VideoItem> rankResults = new ArrayList<VideoItem>();
    private String rankWindow = "today";
    private String rankMetric = "likes";
    private LinearLayout rankSelectBar;
    private TextView rankSelectCount;
    private Button rankMore;
    private String selScope = "search";
    private final List<VideoItem> rankAll = new ArrayList<VideoItem>();
    private final List<VideoItem> rankFetched = new ArrayList<VideoItem>();
    private int rankPagesFetched = 0;
    private boolean rankRunning = false;
    private int pageStart = 0;
    private boolean hasMore = false;
    private int fetchPage = 0;
    private TextView loadingText;
    private static final int PAGE_SIZE = 10;
    private String lastQuery = "";
    private Button tabSearch;
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final String SALT = "mSvL05GfEmeEmsEYfGCnVpEjYgTJraJN";
    private static final String AUTHORITY = "com.eni.iwara.files";
    private static final Pattern ID_IN_URL = Pattern.compile("iwara\\.tv/video/([A-Za-z0-9]+)");
    private static final Pattern BARE_ID = Pattern.compile("^[A-Za-z0-9]{12,16}$");

    private EditText input;
    private Button pasteBtn, dlBtn, onlineBtn, folderBtn, dlSeg, stSeg;
    private ProgressBar bar;
    private TextView status, emptyView;
    private ListView list;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final List<File> files = new ArrayList<File>();
    private final Map<String, Bitmap> thumbs = new HashMap<String, Bitmap>();
    private String[] names = new String[0];
    private String[] subs = new String[0];
    private RowAdapter adapter;
    private final LinkedList<String> queue = new LinkedList<String>();
    private final Object workerLock = new Object();
    private int activeWorkers = 0;
    private final Set<String> selectedIds = new HashSet<String>();
    private boolean selecting = false;
    private LinearLayout selectBar, pagerBar;
    private TextView selectCount;
    private NotificationManager nm = null;
    private static final String CHANNEL = "dl";
    private volatile ServerSocket proxy = null;
    private volatile int proxyPort = 0;
    private final Map<String, String> routes = new java.util.concurrent.ConcurrentHashMap<String, String>();
    private boolean askedStorage = false;
    private android.content.SharedPreferences prefs;
    private String dlQ = "Source";
    private String stQ = "540";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F7F5F2"));

        FrameLayout content = new FrameLayout(this);

        homeView = new LinearLayout(this);
        homeView.setOrientation(LinearLayout.VERTICAL);
        homeView.setPadding(dp(16), dp(20), dp(16), dp(8));
        homeView.setBackgroundColor(Color.parseColor("#F7F5F2"));

        TextView title = new TextView(this);
        title.setText("Iwara 扒片");
        title.setTextSize(22);
        title.setTextColor(Color.parseColor("#1F1D1B"));
        homeView.addView(title);

        TextView sub = new TextView(this);
        sub.setText("粘贴链接直接下，下面能看到已扒的片");
        sub.setTextSize(12);
        sub.setTextColor(Color.parseColor("#7A736C"));
        sub.setPadding(0, dp(3), 0, dp(10));
        homeView.addView(sub);

        input = new EditText(this);
        input.setHint("https://www.iwara.tv/video/…");
        input.setTextSize(14);
        input.setMinLines(2);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setBackgroundColor(Color.WHITE);
        input.setPadding(dp(12), dp(8), dp(12), dp(8));
        homeView.addView(input);

        LinearLayout rowBtns = new LinearLayout(this);
        rowBtns.setOrientation(LinearLayout.HORIZONTAL);
        rowBtns.setPadding(0, dp(8), 0, dp(8));

        pasteBtn = new Button(this);
        styleFlat(pasteBtn, "粘贴", 14);
        pasteBtn.setTextColor(Color.parseColor("#1F1D1B"));
        pasteBtn.setBackground(flatBg());
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp1.rightMargin = dp(8);
        rowBtns.addView(pasteBtn, lp1);

        dlBtn = new Button(this);
        dlSeg = new Button(this);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp2.rightMargin = dp(8);
        rowBtns.addView(splitButton(dlBtn, "开始扒", dlSeg, LinearLayout.LayoutParams.WRAP_CONTENT), lp2);

        onlineBtn = new Button(this);
        stSeg = new Button(this);
        rowBtns.addView(splitButton(onlineBtn, "在线看", stSeg, LinearLayout.LayoutParams.WRAP_CONTENT),
                new LinearLayout.LayoutParams(0, dp(40), 1f));
        homeView.addView(rowBtns);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgress(0);
        homeView.addView(bar);

        status = new TextView(this);
        status.setTextSize(12);
        status.setTextColor(Color.parseColor("#3B3733"));
        status.setPadding(0, dp(6), 0, dp(4));
        status.setText("待机");
        homeView.addView(status);

        LinearLayout listHead = new LinearLayout(this);
        listHead.setOrientation(LinearLayout.HORIZONTAL);
        listHead.setGravity(Gravity.CENTER_VERTICAL);
        listHead.setPadding(0, dp(10), 0, dp(4));

        TextView listTitle = new TextView(this);
        listTitle.setText("已下载");
        listTitle.setTextSize(14);
        listTitle.setTextColor(Color.parseColor("#1F1D1B"));
        listHead.addView(listTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        folderBtn = new Button(this);
        styleFlat(folderBtn, "打开文件夹", 13);
        folderBtn.setTextColor(Color.parseColor("#1F1D1B"));
        folderBtn.setBackground(flatBg());
        listHead.addView(folderBtn, new LinearLayout.LayoutParams(dp(96), dp(34)));
        homeView.addView(listHead);

        adapter = new RowAdapter();
        list = new ListView(this);
        list.setAdapter(adapter);
        list.setDividerHeight(1);
        homeView.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        emptyView = new TextView(this);
        emptyView.setText("还没有下载，上面贴个链接试试");
        emptyView.setTextSize(12);
        emptyView.setTextColor(Color.parseColor("#9A938C"));
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(0, dp(24), 0, 0);
        homeView.addView(emptyView);

        content.addView(homeView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        searchView = buildSearch();
        searchView.setVisibility(View.GONE);
        content.addView(searchView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        searchView = buildSearch();
        searchView.setVisibility(View.GONE);
        content.addView(searchView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        rankingView = buildRanking();
        rankingView.setVisibility(View.GONE);
        content.addView(rankingView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        settingsView = buildSettings();
        settingsView.setVisibility(View.GONE);
        content.addView(settingsView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        root.addView(content, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(buildTabs());
        setContentView(root);
        prefs = getSharedPreferences("cfg", MODE_PRIVATE);

        pasteBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { pasteFromClipboard(); }
        });
        dlBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { start(); }
        });
        onlineBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startOnline(); }
        });
        dlSeg.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { qualityDialog(true); }
        });
        stSeg.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { qualityDialog(false); }
        });
        folderBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openFolder(outDir()); }
        });
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos >= 0 && pos < files.size()) play(files.get(pos));
            }
        });
        list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos >= 0 && pos < files.size()) rowMenu(files.get(pos));
                return true;
            }
        });

        prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        dlQ = prefs.getString("dlQ", "Source");
        stQ = prefs.getString("stQ", "540");
        setLabels();
        prefillFromClipboard();
        resolveCloudflareAsync();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    // ---------- 剪贴板 ----------

    private String clipboardText() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null || !cm.hasPrimaryClip()) return null;
            ClipData cd = cm.getPrimaryClip();
            if (cd == null || cd.getItemCount() == 0) return null;
            CharSequence t = cd.getItemAt(0).coerceToText(this);
            return t == null ? null : t.toString();
        } catch (Throwable e) {
            return null;
        }
    }

    private void pasteFromClipboard() {
        String t = clipboardText();
        if (t == null || t.trim().length() == 0) { toast("剪贴板里没有文字"); return; }
        input.setText(t.trim());
    }

    private void prefillFromClipboard() {
        String t = clipboardText();
        if (t != null && parseId(t) != null) input.setText(t.trim());
    }

    private String parseId(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        Matcher m = ID_IN_URL.matcher(s);
        if (m.find()) return m.group(1);
        if (BARE_ID.matcher(s).find()) return s;
        return null;
    }

    // ---------- UI 小工具 ----------

    private void toast(final String msg) {
        ui.post(new Runnable() {
            public void run() { Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show(); }
        });
    }

    private void setStatus(final String msg) {
        ui.post(new Runnable() {
            public void run() { status.setText(msg); }
        });
    }

    private void setBar(final int pct) {
        ui.post(new Runnable() {
            public void run() { bar.setProgress(pct * 10); }
        });
    }

    // ---------- 文件列表 ----------

    private void refreshList() {
        File dir = outDir();
        File[] all = dir != null ? dir.listFiles() : null;
        final List<File> found = new ArrayList<File>();
        if (all != null) {
            for (int i = 0; i < all.length; i++) {
                File f = all[i];
                if (!f.isFile()) continue;
                String n = f.getName().toLowerCase();
                if (!(n.endsWith(".mp4") || n.endsWith(".webm") || n.endsWith(".mov") || n.endsWith(".mkv")))
                    continue;
                found.add(f);
            }
        }
        final List<File> ordered = new ArrayList<File>(found);
        java.util.Collections.sort(ordered, new java.util.Comparator<File>() {
            public int compare(File a, File b) { return Long.compare(b.lastModified(), a.lastModified()); }
        });

        final String[] names = new String[ordered.size()];
        final String[] subs = new String[ordered.size()];
        SimpleDateFormat df = new SimpleDateFormat("MM-dd HH:mm");
        for (int i = 0; i < ordered.size(); i++) {
            File f = ordered.get(i);
            names[i] = f.getName();
            subs[i] = (f.length() / 1048576) + " MB · " + df.format(new Date(f.lastModified()));
        }

        ui.post(new Runnable() {
            public void run() {
                files.clear();
                files.addAll(ordered);
                MainActivity.this.names = names;
                MainActivity.this.subs = subs;
                adapter.notifyDataSetChanged();
                boolean has = !files.isEmpty();
                list.setVisibility(has ? View.VISIBLE : View.GONE);
                emptyView.setVisibility(has ? View.GONE : View.VISIBLE);
            }
        });
        loadThumbs();
    }

    // ---------- 封面 ----------

    private void loadThumbs() {
        final File[] snapshot = files.toArray(new File[0]);
        new Thread(new Runnable() {
            public void run() {
                for (int i = 0; i < snapshot.length; i++) {
                    final File f = snapshot[i];
                    final String key = f.getAbsolutePath();
                    if (thumbs.containsKey(key)) continue;
                    final Bitmap bm = loadThumb(f);
                    if (bm == null) continue;
                    synchronized (thumbs) { thumbs.put(key, bm); }
                    ui.post(new Runnable() {
                        public void run() { adapter.notifyDataSetChanged(); }
                    });
                }
            }
        }).start();
    }

    private Bitmap loadThumb(File f) {
        try {
            File cacheDir = new File(getCacheDir(), "thumbs");
            cacheDir.mkdirs();
            File cache = new File(cacheDir, f.getName() + "." + f.length() + ".jpg");
            if (cache.exists()) {
                Bitmap cached = BitmapFactory.decodeFile(cache.getAbsolutePath());
                if (cached != null) return cached;
            }
            MediaMetadataRetriever r = new MediaMetadataRetriever();
            r.setDataSource(f.getAbsolutePath());
            Bitmap full = r.getFrameAtTime(2000000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            if (full == null) full = r.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC);
            r.release();
            if (full == null) return null;
            int w = 192;
            int h = Math.max(1, full.getHeight() * w / full.getWidth());
            Bitmap small = Bitmap.createScaledBitmap(full, w, h, true);
            try {
                FileOutputStream fo = new FileOutputStream(cache);
                small.compress(Bitmap.CompressFormat.JPEG, 80, fo);
                fo.close();
            } catch (Throwable e) { }
            return small;
        } catch (Throwable e) {
            return null;
        }
    }

    private class RowAdapter extends BaseAdapter {
        public int getCount() { return files.size(); }
        public Object getItem(int i) { return files.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            ImageView img;
            TextView t1, t2;
            CheckBox cb;
            if (convert == null) {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(4), dp(6), dp(4), dp(6));

                cb = new CheckBox(MainActivity.this);
                cb.setClickable(false);
                cb.setFocusable(false);
                cb.setVisibility(View.GONE);
                row.addView(cb, new LinearLayout.LayoutParams(dp(34), dp(34)));

                img = new ImageView(MainActivity.this);
                img.setLayoutParams(new LinearLayout.LayoutParams(dp(66), dp(38)));
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setBackgroundColor(Color.parseColor("#D8D2CB"));
                row.addView(img);

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(10), 0, 0, 0);

                t1 = new TextView(MainActivity.this);
                t1.setTextSize(13);
                t1.setTextColor(Color.parseColor("#1F1D1B"));
                t1.setMaxLines(1);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(t1);

                t2 = new TextView(MainActivity.this);
                t2.setTextSize(11);
                t2.setTextColor(Color.parseColor("#7A736C"));
                t2.setMaxLines(1);
                col.addView(t2);

                row.addView(col, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.setTag(new Object[] { img, t1, t2 });
            } else {
                row = (LinearLayout) convert;
                Object[] tags = (Object[]) row.getTag();
                img = (ImageView) tags[0];
                t1 = (TextView) tags[1];
                t2 = (TextView) tags[2];
            }

            File f = files.get(pos);
            t1.setText(pos < names.length ? names[pos] : f.getName());
            t2.setText(pos < subs.length ? subs[pos] : "");
            Bitmap bm = thumbs.get(f.getAbsolutePath());
            if (bm != null) img.setImageBitmap(bm);
            else img.setImageDrawable(null);
            return row;
        }
    }

    // ---------- 打开 / 播放 ----------

    private File outDir() {
        String custom = getCustomDir();
        if (custom.length() > 1) {
            try {
                File d = new File(custom);
                if (d.exists() || d.mkdirs()) {
                    File probe = new File(d, ".write-test");
                    FileOutputStream pf = new FileOutputStream(probe);
                    pf.write(1);
                    pf.close();
                    probe.delete();
                    return d;
                }
            } catch (Throwable e) { }
        }
        try {
            File dir = new File(Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS), "DSH-Go");
            if (dir.exists() || dir.mkdirs()) {
                File probe = new File(dir, ".write-test");
                FileOutputStream pf = new FileOutputStream(probe);
                pf.write(1);
                pf.close();
                probe.delete();
                return dir;
            }
        } catch (Throwable e) { }
        File app = new File(getExternalFilesDir(null), "DSH-Go");
        app.mkdirs();
        return app;
    }

    private Uri contentUri(File f) {
        return Uri.parse("content://" + AUTHORITY + Uri.encode(f.getAbsolutePath(), "/"));
    }

    private void play(File f) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(contentUri(f), mimeOf(f));
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable e) {
            toast("没有能播这个的播放器");
        }
    }

    private String mimeOf(File f) {
        String n = f.getName().toLowerCase();
        if (n.endsWith(".webm")) return "video/webm";
        if (n.endsWith(".mkv")) return "video/x-matroska";
        if (n.endsWith(".mov")) return "video/quicktime";
        return "video/mp4";
    }

    private void openFolder(File dir) {
        String root = Environment.getExternalStorageDirectory().getAbsolutePath();
        String full = dir.getAbsolutePath();
        String rel = full.startsWith(root) ? full.substring(root.length()) : full;
        while (rel.startsWith("/")) rel = rel.substring(1);
        try {
            Uri u = Uri.parse("content://com.android.externalstorage.documents/document/"
                    + Uri.encode("primary:" + rel));
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "vnd.android.document/directory");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return;
        } catch (Throwable e) { }
        try {
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(Uri.parse("content://com.android.externalstorage.documents/root/primary"),
                    "vnd.android.document/root");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            return;
        } catch (Throwable e2) { }
        toast("没找到文件管理器，目录是 " + full);
    }

    private void rowMenu(final File f) {
        final String[] items = new String[] { "播放", "打开所在文件夹", "复制路径", "删除文件" };
        new AlertDialog.Builder(this)
                .setTitle(f.getName())
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) play(f);
                        else if (which == 1) openFolder(outDir());
                        else if (which == 2) {
                            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                            cm.setPrimaryClip(ClipData.newPlainText("path", f.getAbsolutePath()));
                            toast("路径已复制");
                        } else {
                            if (f.delete()) { toast("删掉了"); refreshList(); }
                            else toast("删不掉");
                        }
                    }
                })
                .show();
    }

    // ---------- 下载 ----------

    private void start() {
        List<String> ids = parseIds(input.getText().toString());
        if (ids.isEmpty()) { toast("没找到 iwara 链接"); return; }
        if (!askedStorage && Build.VERSION.SDK_INT <= 32
                && checkSelfPermission("android.permission.WRITE_EXTERNAL_STORAGE")
                != PackageManager.PERMISSION_GRANTED) {
            askedStorage = true;
            requestPermissions(new String[] { "android.permission.WRITE_EXTERNAL_STORAGE" }, 1);
            return;
        }
        askedStorage = true;
        synchronized (queue) { queue.addAll(ids); }
        toast(ids.size() > 1 ? ("加入队列 " + ids.size() + " 个") : "开始扒");
        startWorker();
    }

    private List<String> parseIds(String text) {
        List<String> out = new ArrayList<String>();
        if (text == null) return out;
        String[] parts = text.split("[\\s,，;；]+");
        for (int i = 0; i < parts.length; i++) {
            String id = parseId(parts[i]);
            if (id != null && !out.contains(id)) out.add(id);
        }
        return out;
    }

    private int maxParallel() {
        if (prefs == null) prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        int n = prefs.getInt("parallel", 3);
        if (n < 1) n = 1;
        if (n > 5) n = 5;
        return n;
    }

    private void startWorker() {
        synchronized (workerLock) {
            while (activeWorkers < maxParallel()) {
                final String id;
                synchronized (queue) { id = queue.poll(); }
                if (id == null) break;
                activeWorkers++;
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            grab(id);
                        } catch (Throwable e) {
                            String m = String.valueOf(e.getMessage());
                            if (m.length() > 100) m = m.substring(0, 100);
                            setStatus("失败(" + id + ")：" + m);
                        } finally {
                            synchronized (workerLock) { activeWorkers--; }
                            startWorker();
                            if (activeWorkers == 0) refreshList();
                        }
                    }
                }).start();
            }
        }
    }

    // ---------- 通知条 ----------

    private void initNotif() {
        if (nm != null) return;
        nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Class<?> cls = Class.forName("android.app.NotificationChannel");
                Object ch = cls.getConstructor(String.class, CharSequence.class, int.class)
                        .newInstance(CHANNEL, "下载", 2);
                nm.getClass().getMethod("createNotificationChannel", cls).invoke(nm, ch);
            } catch (Throwable e) { }
        }
    }

    @SuppressWarnings("deprecation")
    private Notification.Builder newBuilder() {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                return (Notification.Builder) Notification.Builder.class
                        .getConstructor(Context.class, String.class).newInstance(this, CHANNEL);
            } catch (Throwable e) { }
        }
        return new Notification.Builder(this);
    }

    private void notifyProgress(String name, int pct) {
        try {
            initNotif();
            Notification.Builder b = newBuilder()
                    .setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle("Iwara 扒片")
                    .setContentText(name + "  " + pct + "%")
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .setProgress(100, Math.max(0, Math.min(100, pct)), false);
            nm.notify(1, b.build());
        } catch (Throwable e) { }
    }

    private void notifyDone(String name) {
        try {
            initNotif();
            Notification.Builder b = newBuilder()
                    .setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("Iwara 扒片")
                    .setContentText("已存好：" + name)
                    .setAutoCancel(true)
                    .setOngoing(false);
            nm.notify(2, b.build());
            nm.cancel(1);
        } catch (Throwable e) { }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == 1) start();
    }

    private LinearLayout splitButton(Button main, String mainText, Button seg, int segWidth) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout inner = new LinearLayout(this);
        inner.setOrientation(LinearLayout.HORIZONTAL);
        inner.setBackground(flatBg());
        box.addView(inner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));

        styleFlat(main, mainText, 14);
        inner.addView(main, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        View div = new View(this);
        div.setBackgroundColor(Color.parseColor("#B4ADA5"));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(1), dp(24));
        dlp.gravity = Gravity.CENTER_VERTICAL;
        inner.addView(div, dlp);

        styleFlat(seg, "", 12);
        inner.addView(seg, new LinearLayout.LayoutParams(dp(52), LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    private void styleFlat(Button b, String text, int sp) {
        b.setText(text);
        b.setTextSize(sp);
        b.setTextColor(Color.parseColor("#1F1D1B"));
        b.setAllCaps(false);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
    }

    private void setLabels() {
        if (dlSeg != null) dlSeg.setText(("Source".equals(dlQ) ? "原画" : dlQ) + " ▾");
        if (stSeg != null) stSeg.setText(("Source".equals(stQ) ? "原画" : stQ) + " ▾");
    }

    private void qualityDialog(final boolean forDownload) {
        final String[] values = forDownload
                ? new String[] { "Source", "540", "360" }
                : new String[] { "540", "360", "Source" };
        final String[] labels = forDownload
                ? new String[] { "Source（原画，默认）", "540", "360（最省流）" }
                : new String[] { "540（默认）", "360（最省流）", "Source（原画）" };
        new AlertDialog.Builder(this)
                .setTitle(forDownload ? "下载画质" : "在线画质")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int i) {
                        if (forDownload) { dlQ = values[i]; prefs.edit().putString("dlQ", dlQ).apply(); }
                        else { stQ = values[i]; prefs.edit().putString("stQ", stQ).apply(); }
                        setLabels();
                        toast("已设为 " + ("Source".equals(values[i]) ? "原画" : values[i]));
                    }
                })
                .show();
    }

    // ---------- 底部 Tab ----------

    private Button tabHome, tabSet;

    private View buildTabs() {
        LinearLayout tabBar = new LinearLayout(this);
        tabBar.setOrientation(LinearLayout.HORIZONTAL);
        tabBar.setBackgroundColor(Color.parseColor("#E9E5DF"));

        tabHome = new Button(this);
        tabSearch = new Button(this);
        tabRank = new Button(this);
        tabSet = new Button(this);
        styleFlat(tabHome, "主页", 14);
        styleFlat(tabSearch, "搜索", 14);
        styleFlat(tabRank, "排行", 14);
        styleFlat(tabSet, "设置", 14);
        tabHome.setTextColor(Color.parseColor("#1F1D1B"));
        tabSearch.setTextColor(Color.parseColor("#7A736C"));
        tabRank.setTextColor(Color.parseColor("#7A736C"));
        tabSet.setTextColor(Color.parseColor("#7A736C"));
        tabBar.addView(tabHome, new LinearLayout.LayoutParams(0, dp(48), 1f));
        tabBar.addView(tabSearch, new LinearLayout.LayoutParams(0, dp(48), 1f));
        tabBar.addView(tabRank, new LinearLayout.LayoutParams(0, dp(48), 1f));
        tabBar.addView(tabSet, new LinearLayout.LayoutParams(0, dp(48), 1f));

        tabHome.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTab(0); }
        });
        tabSearch.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTab(1); }
        });
        tabRank.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTab(2); }
        });
        tabSet.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { showTab(3); }
        });
        return tabBar;
    }

    private void showTab(int i) {
        homeView.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        searchView.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        rankingView.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        settingsView.setVisibility(i == 3 ? View.VISIBLE : View.GONE);
        tabHome.setTextColor(Color.parseColor(i == 0 ? "#1F1D1B" : "#7A736C"));
        tabSearch.setTextColor(Color.parseColor(i == 1 ? "#1F1D1B" : "#7A736C"));
        tabRank.setTextColor(Color.parseColor(i == 2 ? "#1F1D1B" : "#7A736C"));
        tabSet.setTextColor(Color.parseColor(i == 3 ? "#1F1D1B" : "#7A736C"));
        if (i == 2) {
            if (rankResults.isEmpty()) runRanking();
        }
        if (i == 3) {
            refreshSettings();
            if (!checkedOnce) checkUpdate(false);
        }
    }

    // ---------- 设置页 ----------

    private TextView sectionLabel(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(Color.parseColor("#8A8279"));
        t.setPadding(0, dp(18), 0, dp(4));
        return t;
    }

    private TextView bodyLabel(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(Color.parseColor("#3B3733"));
        t.setPadding(0, 0, 0, dp(6));
        return t;
    }

    private android.graphics.drawable.GradientDrawable flatBg() {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.parseColor("#DFDBD5"));
        bg.setCornerRadius(dp(10));
        return bg;
    }

    private void addRow(LinearLayout parent, Button b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        lp.bottomMargin = dp(8);
        parent.addView(b, lp);
    }

    private Button flatButton(String text, View.OnClickListener l) {
        Button b = new Button(this);
        styleFlat(b, text, 14);
        b.setTextColor(Color.parseColor("#1F1D1B"));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(Color.parseColor("#DFDBD5"));
        bg.setCornerRadius(dp(10));
        b.setBackground(bg);
        b.setOnClickListener(l);
        return b;
    }

    private View buildSettings() {
        ScrollView sc = new ScrollView(this);
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(20), dp(16), dp(24));
        v.setBackgroundColor(Color.parseColor("#F7F5F2"));

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextSize(22);
        title.setTextColor(Color.parseColor("#1F1D1B"));
        v.addView(title);

        v.addView(sectionLabel("下载地址"));
        setDirText = bodyLabel("");
        setDirText.setTextSize(12);
        v.addView(setDirText);
        Button pickBtn = flatButton("选择目录", new View.OnClickListener() {
            public void onClick(View x) { pickDir(); }
        });
        pickBtn.setOnLongClickListener(new View.OnLongClickListener() {
            public boolean onLongClick(View x) { chooseDirDialog(); return true; }
        });
        addRow(v, pickBtn);

        v.addView(sectionLabel("缓存"));
        setCacheText = bodyLabel("");
        v.addView(setCacheText);
        addRow(v, flatButton("清除缓存", new View.OnClickListener() {
            public void onClick(View x) {
                clearCache();
                refreshSettings();
                toast("缓存已清");
            }
        }));

        v.addView(sectionLabel("下载"));
        final TextView par = bodyLabel("同时下载：" + maxParallel());
        v.addView(par);
        addRow(v, flatButton("同时下载数", new View.OnClickListener() {
            public void onClick(View x) {
                final String[] items = new String[] { "1", "2", "3", "4", "5" };
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("同时下载数")
                        .setItems(items, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int which) {
                                prefs.edit().putInt("parallel", which + 1).apply();
                                par.setText("同时下载：" + (which + 1));
                                toast("已设为 " + (which + 1));
                            }
                        })
                        .show();
            }
        }));

        v.addView(sectionLabel("版本与更新"));
        setVersionText = bodyLabel("");
        v.addView(setVersionText);
        setLatestText = bodyLabel("");
        v.addView(setLatestText);

        updateBtn = flatButton("检查更新", new View.OnClickListener() {
            public void onClick(View x) {
                if (latestUrl != null && compareVer(stripV(latestTag), versionName()) > 0) {
                    if (updateAssetUrl != null) downloadAndInstall();
                    else openUrl(latestUrl);
                } else {
                    checkUpdate(true);
                }
            }
        });
        addRow(v, updateBtn);

        addRow(v, flatButton("打开 GitHub 仓库", new View.OnClickListener() {
            public void onClick(View x) { openUrl(REPO_URL); }
        }));

        sc.addView(v);
        return sc;
    }

    private void refreshSettings() {
        if (setDirText == null) return;
        setDirText.setText(outDir().getAbsolutePath());
        setCacheText.setText(human(dirSize(getCacheDir())));
        setVersionText.setText("当前版本 v" + versionName());
        if (latestTag != null) setLatestText.setText("仓库最新 " + latestTag);
    }

    private static final int REQ_DIR = 42;

    private void pickDir() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                    | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_DIR);
        } catch (Throwable e) {
            toast("系统没有文件选择器，长按手动输入");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_DIR) return;
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        String path = treeToPath(data.getData());
        if (path == null) { toast("这个位置拿不到真实路径，换一个目录"); return; }
        File dir = new File(path);
        try {
            if (!dir.exists() && !dir.mkdirs()) { toast("目录建不出来"); return; }
            File probe = new File(dir, ".write-test");
            FileOutputStream pf = new FileOutputStream(probe);
            pf.write(1);
            pf.close();
            probe.delete();
        } catch (Throwable e) {
            toast("这个目录写不进去");
            return;
        }
        prefs.edit().putString("dlDir", path).apply();
        refreshSettings();
        refreshList();
        toast("已设为 " + path);
    }

    private String treeToPath(Uri uri) {
        try {
            String docId = android.provider.DocumentsContract.getTreeDocumentId(uri);
            if (docId == null) return null;
            int colon = docId.indexOf(':');
            if (colon < 0) return null;
            String vol = docId.substring(0, colon);
            String rel = docId.substring(colon + 1);
            String base;
            if ("primary".equalsIgnoreCase(vol)) {
                base = Environment.getExternalStorageDirectory().getAbsolutePath();
            } else {
                base = "/storage/" + vol;
            }
            if (rel.length() == 0) return base;
            return base + "/" + rel;
        } catch (Throwable e) {
            return null;
        }
    }

    private void chooseDirDialog() {
        final EditText e = new EditText(this);
        e.setSingleLine(false);
        String custom = getCustomDir();
        e.setText(custom.length() > 0 ? custom : outDir().getAbsolutePath());
        new AlertDialog.Builder(this)
                .setTitle("下载目录（绝对路径）")
                .setView(e)
                .setPositiveButton("保存", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String path = e.getText().toString().trim();
                        if (!path.startsWith("/")) { toast("要填绝对路径"); return; }
                        prefs.edit().putString("dlDir", path).apply();
                        File dir = new File(path);
                        if (!dir.exists() && !dir.mkdirs()) { toast("目录建不出来"); return; }
                        refreshSettings();
                        refreshList();
                        toast("已保存");
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private String getCustomDir() {
        if (prefs == null) prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        String d = prefs.getString("dlDir", "");
        return d == null ? "" : d.trim();
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "0";
        }
    }

    private static String stripV(String tag) {
        if (tag == null) return "0";
        String t = tag.trim();
        if (t.startsWith("v") || t.startsWith("V")) t = t.substring(1);
        return t;
    }

    private static int compareVer(String a, String b) {
        String[] x = a.split("[^0-9]+");
        String[] y = b.split("[^0-9]+");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = 0, yi = 0;
            try { if (i < x.length && x[i].length() > 0) xi = Integer.parseInt(x[i]); } catch (Exception e) { }
            try { if (i < y.length && y[i].length() > 0) yi = Integer.parseInt(y[i]); } catch (Exception e) { }
            if (xi != yi) return xi > yi ? 1 : -1;
        }
        return 0;
    }

    private void checkUpdate(final boolean manual) {
        checkedOnce = true;
        if (setLatestText != null) setLatestText.setText("正在检查…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    Map<String, String> h = new HashMap<String, String>();
                    h.put("Accept", "application/vnd.github+json");
                    h.put("User-Agent", "iwara-grab");
                    String body = httpText("https://api.github.com/repos/" + REPO + "/releases/latest", h);
                    JSONObject o = new JSONObject(body);
                    latestTag = o.optString("tag_name", "");
                    latestUrl = o.optString("html_url", REPO_URL);
                    updateAssetUrl = null;
                    updateAssetSize = 0;
                    JSONArray assets = o.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject a = assets.getJSONObject(i);
                            if (a.optString("name", "").endsWith(".apk")) {
                                updateAssetUrl = a.optString("browser_download_url", "");
                                updateAssetSize = a.optLong("size", 0);
                                break;
                            }
                        }
                    }
                    final boolean newer = compareVer(stripV(latestTag), versionName()) > 0;
                    ui.post(new Runnable() {
                        public void run() {
                            if (setLatestText != null) setLatestText.setText("仓库最新 " + latestTag);
                            if (updateBtn != null) updateBtn.setText(newer ? ("更新到 " + latestTag) : "检查更新");
                            if (manual) toast(newer ? ("发现新版本 " + latestTag) : "已经是最新");
                        }
                    });
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        public void run() {
                            if (setLatestText != null) setLatestText.setText("检查失败：" + String.valueOf(e.getMessage()));
                            if (updateBtn != null) updateBtn.setText("检查更新");
                            if (manual) toast("检查失败");
                        }
                    });
                }
            }
        }).start();
    }

    private void downloadAndInstall() {
        if (updateAssetUrl == null) { openUrl(latestUrl); return; }
        if (setLatestText != null) setLatestText.setText("开始下载…");
        if (updateBtn != null) updateBtn.setEnabled(false);
        new Thread(new Runnable() {
            public void run() {
                try {
                    Http r = open(updateAssetUrl, null);
                    File dir = getCacheDir();
                    File tmp = new File(dir, "update.apk.tmp");
                    File out = new File(dir, "update.apk");
                    FileOutputStream fos = new FileOutputStream(tmp);
                    byte[] buf = new byte[65536];
                    final long[] total = new long[] { 0 };
                    int n;
                    int lastPct = -10;
                    while ((n = r.body.read(buf)) > 0) {
                        fos.write(buf, 0, n);
                        total[0] += n;
                        if (updateAssetSize > 0) {
                            int pct = (int) (total[0] * 100 / updateAssetSize);
                            if (pct - lastPct >= 5) {
                                lastPct = pct;
                                final int p = pct;
                                final long got = total[0];
                                ui.post(new Runnable() {
                                    public void run() {
                                        if (setLatestText != null) setLatestText.setText(
                                                "下载中 " + p + "%（" + human(got) + "）");
                                    }
                                });
                            }
                        }
                    }
                    fos.close();
                    r.close();
                    if (updateAssetSize > 0 && total[0] != updateAssetSize) {
                        throw new Exception("大小不符 " + total[0] + "/" + updateAssetSize);
                    }
                    if (out.exists()) out.delete();
                    if (!tmp.renameTo(out)) throw new Exception("写文件失败");
                    ui.post(new Runnable() {
                        public void run() {
                            if (updateBtn != null) updateBtn.setEnabled(true);
                            if (setLatestText != null) setLatestText.setText("下载完成，调起安装…");
                            installApk();
                        }
                    });
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        public void run() {
                            if (updateBtn != null) updateBtn.setEnabled(true);
                            if (setLatestText != null) setLatestText.setText(
                                    "下载失败：" + String.valueOf(e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private void installApk() {
        try {
            boolean canInstall = true;
            if (Build.VERSION.SDK_INT >= 26) {
                try {
                    Object r = getPackageManager().getClass()
                            .getMethod("canRequestPackageInstalls").invoke(getPackageManager());
                    canInstall = Boolean.TRUE.equals(r);
                } catch (Throwable e) { canInstall = true; }
            }
            if (!canInstall) {
                toast("请先允许本应用安装未知应用");
                Intent st = new Intent("android.settings.MANAGE_UNKNOWN_APP_SOURCES",
                        Uri.parse("package:" + getPackageName()));
                st.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(st);
                return;
            }
            File apk = new File(getCacheDir(), "update.apk");
            if (!apk.exists()) { toast("安装包不见了"); return; }
            Uri uri = Uri.parse("content://com.eni.iwara.files" + apk.getAbsolutePath());
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
            toast("已调起安装器");
        } catch (Throwable e) {
            toast("安装器启动失败：" + String.valueOf(e.getMessage()));
        }
    }

    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Throwable e) {
            toast("没有能打开链接的应用");
        }
    }

    private static String human(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1048576) return String.format("%.0f KB", bytes / 1024.0);
        return String.format("%.1f MB", bytes / 1048576.0);
    }

    private static long dirSize(File f) {
        if (f == null || !f.exists()) return 0;
        if (f.isFile()) return f.length();
        long total = 0;
        File[] kids = f.listFiles();
        if (kids != null) for (int i = 0; i < kids.length; i++) total += dirSize(kids[i]);
        return total;
    }

    private void clearCache() {
        try {
            File cd = getCacheDir();
            File[] kids = cd.listFiles();
            if (kids != null) for (int i = 0; i < kids.length; i++) deleteRec(kids[i]);
            synchronized (thumbs) { thumbs.clear(); }
            ui.post(new Runnable() { public void run() { adapter.notifyDataSetChanged(); } });
        } catch (Throwable e) { }
    }

    private static void deleteRec(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (int i = 0; i < kids.length; i++) deleteRec(kids[i]);
        }
        f.delete();
    }

    // ---------- 搜索 ----------

    static class VideoItem {
        String id, title, uploader, thumb, date;
        long likes, views;
    }

    private View buildSearch() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(20), dp(16), dp(8));
        v.setBackgroundColor(Color.parseColor("#F7F5F2"));

        TextView t = new TextView(this);
        t.setText("搜索");
        t.setTextSize(22);
        t.setTextColor(Color.parseColor("#1F1D1B"));
        v.addView(t);

        TextView hint = new TextView(this);
        hint.setText("标题关键词 / Tag / @作者名 / 作者主页链接");
        hint.setTextSize(12);
        hint.setTextColor(Color.parseColor("#7A736C"));
        hint.setPadding(0, dp(3), 0, dp(8));
        v.addView(hint);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        searchInput = new EditText(this);
        searchInput.setTextSize(14);
        searchInput.setSingleLine(true);
        searchInput.setBackgroundColor(Color.WHITE);
        searchInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp1.rightMargin = dp(8);
        row.addView(searchInput, lp1);

        Button go = new Button(this);
        styleFlat(go, "搜索", 14);
        go.setTextColor(Color.parseColor("#1F1D1B"));
        go.setBackground(flatBg());
        row.addView(go, new LinearLayout.LayoutParams(dp(76), dp(40)));
        v.addView(row);

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        modeRow.setPadding(0, dp(8), 0, 0);

        modeTitle = new Button(this);
        modeTag = new Button(this);
        modeAuthor = new Button(this);
        modeLink = new Button(this);
        styleFlat(modeTitle, "标题", 13);
        styleFlat(modeTag, "Tag", 13);
        styleFlat(modeAuthor, "作者名", 13);
        styleFlat(modeLink, "作者链接", 13);
        LinearLayout.LayoutParams m0 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        m0.rightMargin = dp(6);
        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        m1.rightMargin = dp(6);
        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        m2.rightMargin = dp(6);
        modeRow.addView(modeTitle, m0);
        modeRow.addView(modeTag, m1);
        modeRow.addView(modeAuthor, m2);
        modeRow.addView(modeLink, new LinearLayout.LayoutParams(0, dp(34), 1f));
        v.addView(modeRow);

        modeTitle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { searchMode = "title"; applyModeStyle(); }
        });
        modeTag.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { searchMode = "tag"; applyModeStyle(); }
        });
        modeAuthor.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { searchMode = "author"; applyModeStyle(); }
        });
        modeLink.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { searchMode = "link"; applyModeStyle(); }
        });
        applyModeStyle();

        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { doSearch(searchInput.getText().toString(), false); }
        });

        loadingText = new TextView(this);
        loadingText.setText("加载中…");
        loadingText.setTextSize(12);
        loadingText.setTextColor(Color.parseColor("#8A8279"));
        loadingText.setPadding(0, dp(4), 0, dp(4));
        loadingText.setVisibility(View.GONE);
        v.addView(loadingText);

        searchAdapter = new SearchAdapter();
        searchList = new ListView(this);
        searchList.setAdapter(searchAdapter);
        searchList.setDividerHeight(1);
        v.addView(searchList, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout pager = new LinearLayout(this);
        pager.setOrientation(LinearLayout.HORIZONTAL);
        pager.setPadding(0, dp(8), 0, 0);
        pager.setGravity(Gravity.CENTER_VERTICAL);

        Button prev = new Button(this);
        styleFlat(prev, "←", 15);
        prev.setTextColor(Color.parseColor("#1F1D1B"));
        prev.setBackground(flatBg());

        page1 = new Button(this);
        page2 = new Button(this);
        page3 = new Button(this);
        page4 = new Button(this);
        page5 = new Button(this);
        Button[] nums = new Button[] { page1, page2, page3, page4, page5 };
        for (int i = 0; i < nums.length; i++) {
            styleFlat(nums[i], "", 13);
            nums[i].setBackground(flatBg());
            final int slot = i;
            nums[i].setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) { showPage(pageStart + slot); }
            });
        }

        Button next = new Button(this);
        styleFlat(next, "→", 15);
        next.setTextColor(Color.parseColor("#1F1D1B"));
        next.setBackground(flatBg());

        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(46), dp(38));
        pager.addView(prev, alp);
        for (int i = 0; i < nums.length; i++) {
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, dp(38), 1f);
            nlp.leftMargin = dp(3);
            nlp.rightMargin = dp(3);
            pager.addView(nums[i], nlp);
        }
        pager.addView(next, new LinearLayout.LayoutParams(dp(46), dp(38)));
        pagerBar = pager;
        pager.setVisibility(View.GONE);
        v.addView(pager);

        selectBar = buildSelectBar(results, "search");
        v.addView(selectBar);

        prev.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { showPage(pageIndex - 1); }
        });
        next.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { showPage(pageIndex + 1); }
        });

        searchList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos < 0 || pos >= results.size()) return false;
                selScope = "search";
                selecting = true;
                selectedIds.add(results.get(pos).id);
                refreshSelection();
                return true;
            }
        });

        searchList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos < 0 || pos >= results.size()) return;
                if (selecting) {
                    String vid = results.get(pos).id;
                    if (selectedIds.contains(vid)) selectedIds.remove(vid);
                    else selectedIds.add(vid);
                    if (selectedIds.isEmpty()) selecting = false;
                    refreshSelection();
                    return;
                }
                final VideoItem it = results.get(pos);
                String[] ops = new String[] { "下载到本地", "在线看", "填入主页输入框" };
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(it.title)
                        .setItems(ops, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                if (w == 0) {
                                    synchronized (queue) { queue.add(it.id); }
                                    startWorker();
                                    showTab(0);
                                } else if (w == 1) {
                                    startOnlineId(it.id);
                                } else {
                                    input.setText("https://www.iwara.tv/video/" + it.id);
                                    showTab(0);
                                }
                            }
                        })
                        .show();
            }
        });
        return v;
    }

    private String lastFilter = "";
    private String lastLabel = "";

    // ---------- 排行 ----------

    private void styleChip(Button b, boolean on) {
        android.graphics.drawable.GradientDrawable bg = flatBg();
        if (on) bg.setColor(Color.parseColor("#8A7F72"));
        b.setBackground(bg);
        b.setTextColor(Color.parseColor(on ? "#FFFFFF" : "#1F1D1B"));
    }

    private void applyRankChips() {
        if (winToday == null) return;
        styleChip(winToday, "today".equals(rankWindow));
        styleChip(winWeek, "week".equals(rankWindow));
        styleChip(winYear, "year".equals(rankWindow));
        styleChip(metLikes, "likes".equals(rankMetric));
        styleChip(metViews, "views".equals(rankMetric));
    }

    private static String windowLabel(String w) {
        if ("week".equals(w)) return "本周";
        if ("year".equals(w)) return "今年";
        return "今日";
    }

    private View buildRanking() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(20), dp(16), dp(8));
        v.setBackgroundColor(Color.parseColor("#F7F5F2"));

        TextView t = new TextView(this);
        t.setText("排行");
        t.setTextSize(22);
        t.setTextColor(Color.parseColor("#1F1D1B"));
        v.addView(t);

        TextView sub = new TextView(this);
        sub.setText("取站内热门：今日/本周取 200 条，今年取 1000 条，过滤后排序");
        sub.setTextSize(11);
        sub.setTextColor(Color.parseColor("#8A8279"));
        sub.setPadding(0, dp(3), 0, dp(8));
        v.addView(sub);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        winToday = new Button(this);
        winWeek = new Button(this);
        winYear = new Button(this);
        styleFlat(winToday, "今日", 13);
        styleFlat(winWeek, "本周", 13);
        styleFlat(winYear, "今年", 13);
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        c1.rightMargin = dp(6);
        LinearLayout.LayoutParams c2 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        c2.rightMargin = dp(6);
        row1.addView(winToday, c1);
        row1.addView(winWeek, c2);
        row1.addView(winYear, new LinearLayout.LayoutParams(0, dp(34), 1f));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, dp(6), 0, 0);
        metLikes = new Button(this);
        metViews = new Button(this);
        styleFlat(metLikes, "按点赞", 13);
        styleFlat(metViews, "按播放", 13);
        LinearLayout.LayoutParams c3 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        c3.rightMargin = dp(6);
        row2.addView(metLikes, c3);
        row2.addView(metViews, new LinearLayout.LayoutParams(0, dp(34), 1f));

        v.addView(row1);
        v.addView(row2);

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        row3.setPadding(0, dp(8), 0, dp(4));
        Button refresh = new Button(this);
        styleFlat(refresh, "生成榜单", 13);
        refresh.setTextColor(Color.parseColor("#FFFFFF"));
        android.graphics.drawable.GradientDrawable rbg2 = flatBg();
        rbg2.setColor(Color.parseColor("#8A7F72"));
        refresh.setBackground(rbg2);
        row3.addView(refresh, new LinearLayout.LayoutParams(0, dp(36), 1f));
        v.addView(row3);

        rankStatus = new TextView(this);
        rankStatus.setTextSize(11);
        rankStatus.setTextColor(Color.parseColor("#7A736C"));
        rankStatus.setPadding(0, 0, 0, dp(4));
        rankStatus.setText("");
        v.addView(rankStatus);

        rankAdapter = new SearchAdapter(rankResults);
        rankList = new ListView(this);
        rankList.setAdapter(rankAdapter);
        rankList.setDividerHeight(1);
        v.addView(rankList, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        rankMore = new Button(this);
        styleFlat(rankMore, "显示更多", 13);
        rankMore.setTextColor(Color.parseColor("#1F1D1B"));
        rankMore.setBackground(flatBg());
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        mlp.topMargin = dp(6);
        v.addView(rankMore, mlp);
        rankMore.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { showMoreRanking(); }
        });

        rankSelectBar = buildSelectBar(rankResults, "rank");
        v.addView(rankSelectBar);

        winToday.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { rankWindow = "today"; applyRankChips(); }
        });
        winWeek.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { rankWindow = "week"; applyRankChips(); }
        });
        winYear.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { rankWindow = "year"; applyRankChips(); }
        });
        metLikes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { rankMetric = "likes"; applyRankChips(); }
        });
        metViews.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { rankMetric = "views"; applyRankChips(); }
        });
        refresh.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { runRanking(); }
        });

        rankList.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View vw, int pos, long id) {
                if (pos < 0 || pos >= rankResults.size()) return;
                if (selecting && "rank".equals(selScope)) {
                    String vid = rankResults.get(pos).id;
                    if (selectedIds.contains(vid)) selectedIds.remove(vid);
                    else selectedIds.add(vid);
                    if (selectedIds.isEmpty()) selecting = false;
                    refreshSelection();
                    return;
                }
                final VideoItem it = rankResults.get(pos);
                String[] ops = new String[] { "下载到本地", "在线看", "填入主页输入框" };
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(it.title)
                        .setItems(ops, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dd, int w) {
                                if (w == 0) {
                                    synchronized (queue) { queue.add(it.id); }
                                    startWorker();
                                    showTab(0);
                                } else if (w == 1) {
                                    startOnlineId(it.id);
                                } else {
                                    input.setText("https://www.iwara.tv/video/" + it.id);
                                    showTab(0);
                                }
                            }
                        })
                        .show();
            }
        });

        rankList.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p, View vw, int pos, long id) {
                if (pos < 0 || pos >= rankResults.size()) return false;
                selScope = "rank";
                selecting = true;
                selectedIds.add(rankResults.get(pos).id);
                refreshSelection();
                return true;
            }
        });

        applyRankChips();
        return v;
    }

    private static long cutoffMillis(String w) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long today = c.getTimeInMillis();
        if ("today".equals(w)) return today;
        if ("week".equals(w)) {
            int dow = c.get(Calendar.DAY_OF_WEEK);
            int diff = (dow + 6) % 7;
            return today - diff * 86400000L;
        }
        c.set(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis();
    }

    private static long parseTime(String iso) {
        if (iso == null || iso.length() < 19) return 0;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            return f.parse(iso.substring(0, 19)).getTime();
        } catch (Throwable e) {
            return 0;
        }
    }

    private void loadThumbsFor(final List<VideoItem> list) {
        new Thread(new Runnable() {
            public void run() {
                for (int i = 0; i < list.size(); i++) {
                    final VideoItem it = list.get(i);
                    if (it.thumb == null || searchThumbs.containsKey(it.id)) continue;
                    try {
                        Bitmap bm = fetchBitmap(it.thumb);
                        if (bm == null) continue;
                        synchronized (searchThumbs) { searchThumbs.put(it.id, bm); }
                        ui.post(new Runnable() {
                            public void run() { rankAdapter.notifyDataSetChanged(); }
                        });
                    } catch (Throwable e) { }
                }
            }
        }).start();
    }

    private void fetchRankPages(int pages) throws Exception {
        for (int i = 0; i < pages; i++) {
            JSONObject d = new JSONObject(httpText(
                    "https://api.iwara.tv/videos?sort=trending&page=" + rankPagesFetched
                            + "&limit=50", null));
            JSONArray arr = d.optJSONArray("results");
            if (arr == null || arr.length() == 0) break;
            rankFetched.addAll(parseItems(arr));
            rankPagesFetched++;
            final int got = rankFetched.size();
            ui.post(new Runnable() {
                public void run() {
                    if (rankStatus != null) rankStatus.setText("已抓 " + got + " 条…");
                }
            });
            if (arr.length() < 50) break;
        }
    }

    private void rebuildRank(final boolean first) {
        long cutoff = cutoffMillis(rankWindow);
        final List<VideoItem> filtered = new ArrayList<VideoItem>();
        for (int i = 0; i < rankFetched.size(); i++) {
            VideoItem it = rankFetched.get(i);
            long tt = parseTime(it.date);
            if (tt <= 0 || tt >= cutoff) filtered.add(it);
        }
        final boolean byLikes = "likes".equals(rankMetric);
        java.util.Collections.sort(filtered, new java.util.Comparator<VideoItem>() {
            public int compare(VideoItem a, VideoItem b) {
                long x = byLikes ? a.likes : a.views;
                long y = byLikes ? b.likes : b.views;
                return x == y ? 0 : (x < y ? 1 : -1);
            }
        });
        synchronized (rankAll) {
            rankAll.clear();
            rankAll.addAll(filtered);
        }
        final int target = first ? 50 : rankResults.size() + 50;
        ui.post(new Runnable() {
            public void run() {
                rankResults.clear();
                int take = Math.min(target, rankAll.size());
                if (take > 0) rankResults.addAll(rankAll.subList(0, take));
                rankRunning = false;
                updateRankStatus();
                loadThumbsFor(rankResults);
            }
        });
    }

    private void updateRankStatus() {
        if (rankStatus == null) return;
        boolean byLikes = "likes".equals(rankMetric);
        rankStatus.setText(windowLabel(rankWindow) + " · "
                + (byLikes ? "按点赞" : "按播放") + " · 显示 " + rankResults.size()
                + " / " + rankAll.size() + "（已抓 " + rankFetched.size() + " 条）");
        if (rankMore != null) {
            boolean more = rankResults.size() < rankAll.size() || rankPagesFetched < 20;
            rankMore.setVisibility(more ? View.VISIBLE : View.GONE);
        }
    }

    private void runRanking() {
        if (rankRunning) return;
        rankRunning = true;
        final int initial = "year".equals(rankWindow) ? 20 : 4;
        rankStatus.setText("抓取中（" + (initial * 50) + " 条以内）…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    synchronized (rankFetched) {
                        rankFetched.clear();
                        rankPagesFetched = 0;
                    }
                    fetchRankPages(initial);
                    rebuildRank(true);
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        public void run() {
                            rankRunning = false;
                            rankStatus.setText("失败：" + String.valueOf(e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private void showMoreRanking() {
        if (rankRunning) return;
        if (rankResults.size() < rankAll.size()) {
            int from = rankResults.size();
            int to = Math.min(from + 50, rankAll.size());
            rankResults.addAll(rankAll.subList(from, to));
            rankAdapter.notifyDataSetChanged();
            updateRankStatus();
            loadThumbsFor(rankResults);
            return;
        }
        if (rankPagesFetched >= 20) { toast("已经到底了"); return; }
        rankRunning = true;
        rankStatus.setText("继续抓取…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    fetchRankPages(4);
                    rebuildRank(false);
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        public void run() {
                            rankRunning = false;
                            rankStatus.setText("失败：" + String.valueOf(e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private void postToast(final String msg) {
        ui.post(new Runnable() { public void run() { toast(msg); } });
    }

    private void doSearch(final String text, final boolean more) {
        if (more) { loadVideos(lastFilter, lastLabel, true); return; }
        final String q = text == null ? "" : text.trim();
        if (q.length() == 0) { toast("先输入点东西"); return; }
        toast("搜索中…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    String enc = URLEncoder.encode(q, "UTF-8").replace("+", "%20");

                    if ("title".equals(searchMode)) {
                        fetchPath = "search";
                        knownTotal = -1;
                        loadVideos("query=" + enc + "&type=videos&sort=relevance",
                                "标题「" + q + "」", false);
                        return;
                    }

                    if ("link".equals(searchMode)) {
                        String name = profileNameOf(q);
                        if (name == null) { postToast("链接里没解析出作者名"); return; }
                        loadProfile(name);
                        return;
                    }

                    if ("author".equals(searchMode)) {
                        List<String[]> users = userCandidates(enc);
                        if (users.isEmpty()) { postToast("没找到有作品的作者"); return; }
                        if (users.size() == 1) { applyChoice(users.get(0)); return; }
                        final List<String[]> uc = users;
                        ui.post(new Runnable() { public void run() { showChooser(uc); } });
                        return;
                    }

                    List<String[]> tags = tagCandidates(enc);
                    if (tags.isEmpty()) { postToast("没找到相关标签"); return; }
                    if (tags.size() == 1) { applyChoice(tags.get(0)); return; }
                    final List<String[]> tc = tags;
                    ui.post(new Runnable() { public void run() { showChooser(tc); } });
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        public void run() {
                            String m = String.valueOf(e.getMessage());
                            toast("搜索失败：" + (m.length() > 60 ? m.substring(0, 60) : m));
                        }
                    });
                }
            }
        }).start();
    }

    private String profileNameOf(String q) {
        String name;
        int idx = q.indexOf("iwara.tv/profile/");
        if (idx >= 0) {
            name = q.substring(idx + 16);
            for (int i = 0; i < name.length(); i++) {
                char c = name.charAt(i);
                if (c == '/' || c == '?' || c == '#' || c == ' ' || c == '\n') {
                    name = name.substring(0, i);
                    break;
                }
            }
        } else if (q.startsWith("@")) {
            name = q.substring(1).trim();
        } else {
            name = q.trim();
        }
        if (name.length() == 0 || name.indexOf(' ') >= 0) return null;
        return name;
    }

    private void loadProfile(String name) {
        fetchPath = "videos";
        knownTotal = -1;
        try {
            String pn = URLEncoder.encode(name, "UTF-8").replace("+", "%20");
            JSONObject p = new JSONObject(httpText("https://api.iwara.tv/profile/" + pn, null));
            JSONObject u = p.optJSONObject("user");
            if (u == null) { postToast("没找到这个作者"); return; }
            loadVideos("user=" + u.optString("id") + "&sort=date",
                    "作者 " + u.optString("name"), false);
        } catch (Throwable e) {
            postToast("查作者失败：" + String.valueOf(e.getMessage()));
        }
    }

    private List<String[]> userCandidates(String enc) throws Exception {
        JSONObject users = new JSONObject(httpText(
                "https://api.iwara.tv/autocomplete/users?query=" + enc, null));
        JSONArray ur = users.optJSONArray("results");
        List<String[]> out = new ArrayList<String[]>();
        if (ur == null) return out;
        int checked = 0;
        for (int i = 0; i < ur.length() && checked < 8; i++) {
            JSONObject u = ur.getJSONObject(i);
            String uid = u.optString("id", "");
            String st = u.optString("status", "");
            if (uid.length() == 0) continue;
            if ("banned".equalsIgnoreCase(st)) continue;
            checked++;
            if (!hasWorks(uid)) continue;
            out.add(new String[] { "user", uid,
                    "作者：" + u.optString("name") + " (@" + u.optString("username") + ")" });
        }
        return out;
    }

    private boolean hasWorks(String uid) {
        try {
            JSONObject r = new JSONObject(httpText(
                    "https://api.iwara.tv/videos?user=" + uid + "&page=0&limit=1", null));
            JSONArray a = r.optJSONArray("results");
            return a != null && a.length() > 0;
        } catch (Throwable e) {
            return false;
        }
    }

    private List<String[]> tagCandidates(String enc) throws Exception {
        List<String[]> out = new ArrayList<String[]>();
        JSONObject tags = new JSONObject(httpText(
                "https://api.iwara.tv/autocomplete/tags?query=" + enc, null));
        JSONArray tr = tags.optJSONArray("results");
        if (tr != null) {
            for (int i = 0; i < tr.length() && i < 6; i++) {
                JSONObject t = tr.getJSONObject(i);
                out.add(new String[] { "tag", t.optString("id"), "标签：" + t.optString("id") });
            }
        }
        return out;
    }

    private void showChooser(final List<String[]> choices) {
        String[] labels = new String[choices.size()];
        for (int i = 0; i < choices.size(); i++) labels[i] = choices.get(i)[2];
        new AlertDialog.Builder(this)
                .setTitle("按哪个搜？")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { applyChoice(choices.get(w)); }
                })
                .show();
    }

    private void applyChoice(String[] c) {
        if ("tag".equals(c[0])) {
            loadVideos("tags=" + c[1] + "&sort=date", "标签 " + c[1], false);
        } else {
            loadVideos("user=" + c[1] + "&sort=date", "作者 " + c[2].replace("作者：", ""), false);
        }
    }

    private void setLoading(final boolean on) {
        ui.post(new Runnable() {
            public void run() {
                if (loadingText != null) loadingText.setVisibility(on ? View.VISIBLE : View.GONE);
            }
        });
    }

    private void loadVideos(final String filter, final String label, final boolean ignored) {
        lastFilter = filter;
        lastLabel = label;
        synchronized (allResults) { allResults.clear(); }
        fetchPage = 0;
        hasMore = true;
        ui.post(new Runnable() {
            public void run() {
                results.clear();
                searchAdapter.notifyDataSetChanged();
                if (pagerBar != null) pagerBar.setVisibility(View.GONE);
            }
        });
        fetchBatch(true, 0);
    }

    // 每次抓 50 条；first=false 时抓完回到 targetPage
    private void fetchBatch(final boolean first, final int targetPage) {
        setLoading(true);
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject d = new JSONObject(httpText(
                            "https://api.iwara.tv/" + fetchPath + "?" + lastFilter
                                    + "&page=" + fetchPage + "&limit=50", null));
                    int cnt = d.optInt("count", -1);
                    if (cnt >= 0) knownTotal = cnt;
                    JSONArray arr = d.optJSONArray("results");
                    List<VideoItem> part = arr == null ? new ArrayList<VideoItem>()
                            : parseItems(arr);
                    int got = part.size();
                    synchronized (allResults) { allResults.addAll(part); }
                    hasMore = got >= 50
                            && (knownTotal < 0 || (fetchPage + 1) * 50 < knownTotal);
                    fetchPage++;
                    ui.post(new Runnable() {
                        public void run() {
                            setLoading(false);
                            if (first) showPage(0);
                            else showPage(targetPage);
                            if (got == 0) toast("没有更多了");
                        }
                    });
                    loadSearchThumbs();
                } catch (final Throwable e) {
                    ui.post(new Runnable() {
                        public void run() {
                            setLoading(false);
                            toast("失败：" + String.valueOf(e.getMessage()));
                        }
                    });
                }
            }
        }).start();
    }

    private int pageCount() {
        if (knownTotal > 0) {
            return Math.max(1, (knownTotal + PAGE_SIZE - 1) / PAGE_SIZE);
        }
        int n = allResults.size();
        int pages = Math.max(1, (n + PAGE_SIZE - 1) / PAGE_SIZE);
        if (hasMore) pages++;
        return pages;
    }

    private void showPage(int idx) {
        if (allResults.isEmpty() && !hasMore) {
            results.clear();
            searchAdapter.notifyDataSetChanged();
            updatePager(0, 0);
            if (pagerBar != null) pagerBar.setVisibility(View.GONE);
            return;
        }
        if (idx < 0) idx = 0;
        if (idx * PAGE_SIZE >= allResults.size() && hasMore) {
            fetchBatch(false, idx);
            return;
        }
        int pages = pageCount();
        if (idx >= pages) idx = pages - 1;
        pageIndex = idx;
        int from = idx * PAGE_SIZE;
        int to = Math.min(from + PAGE_SIZE, allResults.size());
        results.clear();
        if (from < to) results.addAll(allResults.subList(from, to));
        searchAdapter.notifyDataSetChanged();
        try { searchList.setSelection(0); } catch (Throwable e) { }
        updatePager(idx, pages);
        if (pagerBar != null) pagerBar.setVisibility(View.VISIBLE);
        loadSearchThumbs();
    }

    private void applyModeStyle() {
        if (modeTag == null) return;
        Button[] all = new Button[] { modeTitle, modeTag, modeAuthor, modeLink };
        String[] keys = new String[] { "title", "tag", "author", "link" };
        for (int i = 0; i < all.length; i++) {
            boolean on = keys[i].equals(searchMode);
            android.graphics.drawable.GradientDrawable bg = flatBg();
            if (on) bg.setColor(Color.parseColor("#8A7F72"));
            all[i].setBackground(bg);
            all[i].setTextColor(Color.parseColor(on ? "#FFFFFF" : "#1F1D1B"));
        }
    }

    private LinearLayout buildSelectBar(final List<VideoItem> data, final String scope) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setVisibility(View.GONE);
        bar.setPadding(0, dp(6), 0, 0);

        final TextView count = new TextView(this);
        count.setTextSize(12);
        count.setTextColor(Color.parseColor("#3B3733"));
        count.setGravity(Gravity.CENTER_VERTICAL);
        bar.addView(count, new LinearLayout.LayoutParams(0, dp(38), 1f));

        Button all = new Button(this);
        styleFlat(all, "全选", 13);
        all.setTextColor(Color.parseColor("#1F1D1B"));
        all.setBackground(flatBg());
        bar.addView(all, new LinearLayout.LayoutParams(dp(56), dp(38)));

        Button dl = new Button(this);
        styleFlat(dl, "下载", 13);
        dl.setTextColor(Color.parseColor("#FFFFFF"));
        android.graphics.drawable.GradientDrawable dlbg = flatBg();
        dlbg.setColor(Color.parseColor("#8A7F72"));
        dl.setBackground(dlbg);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(56), dp(38));
        slp.leftMargin = dp(6);
        bar.addView(dl, slp);

        Button cancel = new Button(this);
        styleFlat(cancel, "取消", 13);
        cancel.setTextColor(Color.parseColor("#1F1D1B"));
        cancel.setBackground(flatBg());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(56), dp(38));
        clp.leftMargin = dp(6);
        bar.addView(cancel, clp);

        if ("search".equals(scope)) { selectCount = count; selectBar = bar; }
        else { rankSelectCount = count; rankSelectBar = bar; }

        all.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                for (int i = 0; i < data.size(); i++) selectedIds.add(data.get(i).id);
                refreshSelection();
            }
        });
        dl.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                if (selectedIds.isEmpty()) { toast("先选几个"); return; }
                int n = 0;
                for (int i = 0; i < data.size(); i++) {
                    String id = data.get(i).id;
                    if (selectedIds.contains(id)) {
                        synchronized (queue) { queue.add(id); }
                        n++;
                    }
                }
                selectedIds.clear();
                selecting = false;
                refreshSelection();
                toast("已加入队列 " + n + " 个");
                startWorker();
            }
        });
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                selectedIds.clear();
                selecting = false;
                refreshSelection();
            }
        });
        return bar;
    }

    private void refreshSelection() {
        String t = "已选 " + selectedIds.size() + " 个";
        if (selectCount != null) selectCount.setText(t);
        if (rankSelectCount != null) rankSelectCount.setText(t);
        if (selectBar != null) selectBar.setVisibility(
                selecting && "search".equals(selScope) ? View.VISIBLE : View.GONE);
        if (rankSelectBar != null) rankSelectBar.setVisibility(
                selecting && "rank".equals(selScope) ? View.VISIBLE : View.GONE);
        if (searchAdapter != null) searchAdapter.notifyDataSetChanged();
        if (rankAdapter != null) rankAdapter.notifyDataSetChanged();
    }

    private void updatePager(int idx, int pages) {
        if (page1 == null) return;
        Button[] nums = new Button[] { page1, page2, page3, page4, page5 };
        int start = idx - 2;
        if (start < 0) start = 0;
        if (pages > 0 && start > pages - 5) start = Math.max(0, pages - 5);
        pageStart = start;
        for (int i = 0; i < nums.length; i++) {
            int p = start + i;
            if (p < pages) {
                nums[i].setText(String.valueOf(p + 1));
                nums[i].setVisibility(View.VISIBLE);
                boolean cur = (p == idx);
                nums[i].setTextColor(Color.parseColor(cur ? "#FFFFFF" : "#1F1D1B"));
                android.graphics.drawable.GradientDrawable bg = flatBg();
                if (cur) bg.setColor(Color.parseColor("#8A7F72"));
                nums[i].setBackground(bg);
                nums[i].setEnabled(true);
            } else {
                nums[i].setText("");
                nums[i].setVisibility(View.INVISIBLE);
            }
        }
    }

    private List<VideoItem> parseItems(JSONArray arr) throws Exception {
        List<VideoItem> out = new ArrayList<VideoItem>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            VideoItem it = new VideoItem();
            it.id = o.optString("id");
            it.title = o.optString("title");
            Object u = o.opt("user");
            if (u instanceof JSONObject) it.uploader = ((JSONObject) u).optString("name");
            it.date = o.optString("createdAt");
            it.likes = o.optLong("numLikes", 0);
            it.views = o.optLong("numViews", 0);
            Object f = o.opt("file");
            if (f instanceof JSONObject) {
                String fid = ((JSONObject) f).optString("id");
                if (fid.length() > 0) {
                    it.thumb = "https://files.iwara.tv/image/thumbnail/" + fid + "/thumbnail-00.jpg";
                }
            }
            out.add(it);
        }
        return out;
    }

    private void loadSearchThumbs() {
        new Thread(new Runnable() {
            public void run() {
                for (int i = 0; i < results.size(); i++) {
                    final VideoItem it = results.get(i);
                    if (it.thumb == null || searchThumbs.containsKey(it.id)) continue;
                    try {
                        Bitmap bm = fetchBitmap(it.thumb);
                        if (bm == null) continue;
                        synchronized (searchThumbs) { searchThumbs.put(it.id, bm); }
                        ui.post(new Runnable() {
                            public void run() { searchAdapter.notifyDataSetChanged(); }
                        });
                    } catch (Throwable e) { }
                }
            }
        }).start();
    }

    private Bitmap fetchBitmap(String url) throws Exception {
        Http r = open(url, null);
        try {
            Bitmap bm = BitmapFactory.decodeStream(r.body);
            if (bm == null) return null;
            int w = 192;
            int h = Math.max(1, bm.getHeight() * w / bm.getWidth());
            return Bitmap.createScaledBitmap(bm, w, h, true);
        } finally {
            r.close();
        }
    }

    private class SearchAdapter extends BaseAdapter {
        private final List<VideoItem> data;
        SearchAdapter() { data = results; }
        SearchAdapter(List<VideoItem> d) { data = d; }
        public int getCount() { return data.size(); }
        public Object getItem(int i) { return data.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            ImageView img;
            TextView t1, t2;
            CheckBox cb;
            if (convert == null) {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(4), dp(6), dp(4), dp(6));

                cb = new CheckBox(MainActivity.this);
                cb.setClickable(false);
                cb.setFocusable(false);
                cb.setVisibility(View.GONE);
                row.addView(cb, new LinearLayout.LayoutParams(dp(34), dp(34)));

                img = new ImageView(MainActivity.this);
                img.setLayoutParams(new LinearLayout.LayoutParams(dp(66), dp(38)));
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setBackgroundColor(Color.parseColor("#D8D2CB"));
                row.addView(img);

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(10), 0, 0, 0);

                t1 = new TextView(MainActivity.this);
                t1.setTextSize(13);
                t1.setTextColor(Color.parseColor("#1F1D1B"));
                t1.setMaxLines(2);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(t1);

                t2 = new TextView(MainActivity.this);
                t2.setTextSize(11);
                t2.setTextColor(Color.parseColor("#7A736C"));
                t2.setMaxLines(1);
                col.addView(t2);

                row.addView(col, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.setTag(new Object[] { cb, img, t1, t2 });
            } else {
                row = (LinearLayout) convert;
                Object[] tags = (Object[]) row.getTag();
                cb = (CheckBox) tags[0];
                img = (ImageView) tags[1];
                t1 = (TextView) tags[2];
                t2 = (TextView) tags[3];
            }

            VideoItem it = data.get(pos);
            t1.setText(it.title);
            String d = it.date == null ? "" : it.date.replace("T", " ").replace(".000Z", "");
            if (d.length() > 16) d = d.substring(0, 16);
            t2.setText((it.uploader == null ? "" : it.uploader) + "  ·  " + d);
            Bitmap bm = searchThumbs.get(it.id);
            if (bm != null) img.setImageBitmap(bm); else img.setImageDrawable(null);
            boolean showCb = selecting && (data == rankResults
                    ? "rank".equals(selScope) : "search".equals(selScope));
            cb.setVisibility(showCb ? View.VISIBLE : View.GONE);
            cb.setChecked(selectedIds.contains(it.id));
            return row;
        }
    }

    // ---------- 元数据 / 选档 ----------

    private JSONObject fetchMeta(String id) throws Exception {
        JSONObject v = new JSONObject(httpText("https://api.iwara.tv/video/" + id, null));
        if (v.has("message") && v.optString("message").length() > 0) {
            throw new Exception("Iwara 说：" + v.optString("message"));
        }
        return v;
    }

    private static int rankOf(String name) {
        String n = name == null ? "" : name.toLowerCase();
        if ("source".equals(n)) return 100;
        if ("720".equals(n)) return 70;
        if ("540".equals(n)) return 50;
        if ("360".equals(n)) return 30;
        if ("preview".equals(n)) return 10;
        return 0;
    }

    // 返回 { 直链, 画质名 }，没有可播的返回 null
    private String[] pickDownload(JSONObject v, String mode) throws Exception {
        String fileUrl = v.optString("fileUrl", "");
        if (fileUrl.length() == 0) return null;
        String uuid = fileUrl;
        int slash = fileUrl.lastIndexOf('/');
        if (slash >= 0) uuid = fileUrl.substring(slash + 1);
        int qm = uuid.indexOf('?');
        if (qm >= 0) uuid = uuid.substring(0, qm);
        String expires = "";
        Matcher em = Pattern.compile("expires=([0-9]+)").matcher(fileUrl);
        if (em.find()) expires = em.group(1);

        Map<String, String> h = new HashMap<String, String>();
        h.put("X-Version", sha1(uuid + "_" + expires + "_" + SALT));
        JSONArray arr = new JSONArray(httpText(fileUrl, h));

        int want = rankOf(mode);
        JSONObject pick = null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject f = arr.getJSONObject(i);
            if (f.optString("name", "").equalsIgnoreCase(mode)) { pick = f; break; }
        }
        int best = -1;
        if (pick == null) {
            // 向下退一档：选不超过所选档次里最接近的
            for (int i = 0; i < arr.length(); i++) {
                JSONObject f = arr.getJSONObject(i);
                int q = rankOf(f.optString("name", ""));
                if (q <= want && q > best) { best = q; pick = f; }
            }
        }
        if (pick == null) {
            // 全都没有更低的，就取最高
            for (int i = 0; i < arr.length(); i++) {
                JSONObject f = arr.getJSONObject(i);
                int q = rankOf(f.optString("name", ""));
                if (q > best) { best = q; pick = f; }
            }
        }
        if (pick == null) return null;
        best = rankOf(pick.optString("name", ""));
        JSONObject src = pick.getJSONObject("src");
        String dl = src.optString("download", "");
        if (dl.length() == 0) dl = src.optString("view", "");
        if (dl.startsWith("//")) dl = "https:" + dl;
        return new String[] { dl, pick.optString("name", ""), String.valueOf(best) };
    }

    // ---------- 在线看 ----------

    private void startOnline() {
        String id = parseId(input.getText().toString());
        if (id == null) { toast("没找到 iwara 链接"); return; }
        startOnlineId(id);
    }

    private void startOnlineId(String idv) {
        final String id = idv;
        setStatus("解析在线地址…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject v = fetchMeta(id);
                    String title = v.optString("title", id).trim();
                    String[] pick = pickDownload(v, stQ);
                    if (pick == null) { setStatus("没有可播放的格式"); return; }
                    int p = ensureProxy();
                    String token = "t" + System.currentTimeMillis();
                    routes.put(token, pick[0]);
                    final String local = "http://127.0.0.1:" + p + "/" + token + ".mp4";
                    setStatus("在线播放：" + title + "（" + pick[1] + "）");
                    ui.post(new Runnable() {
                        public void run() { showPlayer(local, id); }
                    });
                } catch (Throwable e) {
                    setStatus("在线解析失败：" + String.valueOf(e.getMessage()));
                }
            }
        }).start();
    }

    private boolean rotated = false;
    private int pendingSeek = 0;

    private void layoutVideo(View vv, int vw, int vh, boolean rot) {
        if (vw <= 0 || vh <= 0) return;
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        double aspect = (double) vw / (double) vh;
        if (rot) aspect = 1.0 / aspect;
        int dw = sw;
        int dh = (int) Math.round(sw / aspect);
        if (dh > sh) {
            dh = sh;
            dw = (int) Math.round(sh * aspect);
        }
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) vv.getLayoutParams();
        if (rot) {
            lp.width = dh;
            lp.height = dw;
            vv.setRotation(90f);
        } else {
            lp.width = dw;
            lp.height = dh;
            vv.setRotation(0f);
        }
        vv.setLayoutParams(lp);
        vv.requestLayout();
    }

    private void switchQuality(final String vid, final String mode, final int pos,
                               final VideoView vv) {
        toast("切换到 " + mode + "…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject v = fetchMeta(vid);
                    String[] pick = pickDownload(v, mode);
                    if (pick == null) { postToast("没有这个画质"); return; }
                    int p = ensureProxy();
                    String token = "t" + System.currentTimeMillis();
                    routes.put(token, pick[0]);
                    final String local = "http://127.0.0.1:" + p + "/" + token + ".mp4";
                    pendingSeek = pos;
                    ui.post(new Runnable() {
                        public void run() {
                            try { vv.stopPlayback(); } catch (Throwable e) { }
                            vv.setVideoURI(Uri.parse(local));
                        }
                    });
                    postToast("已切到 " + pick[1]);
                } catch (Throwable e) {
                    postToast("切换失败：" + String.valueOf(e.getMessage()));
                }
            }
        }).start();
    }

    private void showPlayer(final String url, final String vid) {
        try {
            final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
            final FrameLayout root = new FrameLayout(this);
            root.setBackgroundColor(Color.BLACK);

            final VideoView vv = new VideoView(this);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            lp.gravity = Gravity.CENTER;
            root.addView(vv, lp);

            final MediaController mc = new MediaController(this);
            mc.setAnchorView(vv);
            vv.setMediaController(mc);

            final ImageButton rotBtn = new ImageButton(this);
            rotBtn.setImageResource(android.R.drawable.ic_menu_rotate);
            android.graphics.drawable.GradientDrawable rbg = new android.graphics.drawable.GradientDrawable();
            rbg.setColor(Color.parseColor("#77000000"));
            rbg.setCornerRadius(dp(22));
            rotBtn.setBackground(rbg);
            rotBtn.setPadding(dp(9), dp(9), dp(9), dp(9));
            rotBtn.setVisibility(View.GONE);
            FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(dp(44), dp(44));
            rlp.gravity = Gravity.BOTTOM | Gravity.END;
            rlp.bottomMargin = dp(112);
            rlp.rightMargin = dp(16);
            root.addView(rotBtn, rlp);

            final Button qBtn = new Button(this);
            qBtn.setText("画质");
            qBtn.setTextSize(12);
            qBtn.setTextColor(Color.WHITE);
            android.graphics.drawable.GradientDrawable qbg = new android.graphics.drawable.GradientDrawable();
            qbg.setColor(Color.parseColor("#77000000"));
            qbg.setCornerRadius(dp(18));
            qBtn.setBackground(qbg);
            qBtn.setMinWidth(0);
            qBtn.setMinHeight(0);
            qBtn.setPadding(0, 0, 0, 0);
            qBtn.setVisibility(View.GONE);
            FrameLayout.LayoutParams qlp = new FrameLayout.LayoutParams(dp(52), dp(36));
            qlp.gravity = Gravity.BOTTOM | Gravity.END;
            qlp.bottomMargin = dp(116);
            qlp.rightMargin = dp(68);
            root.addView(qBtn, qlp);

            final int[] vs = new int[] { 0, 0 };
            vv.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                public void onPrepared(MediaPlayer mp) {
                    vs[0] = mp.getVideoWidth();
                    vs[1] = mp.getVideoHeight();
                    layoutVideo(vv, vs[0], vs[1], rotated);
                    if (pendingSeek > 0) {
                        try { vv.seekTo(pendingSeek); } catch (Throwable e) { }
                        pendingSeek = 0;
                    }
                    vv.start();
                }
            });
            vv.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    toast("播放器报错 " + what + "/" + extra);
                    return true;
                }
            });

            rotBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    rotated = !rotated;
                    layoutVideo(vv, vs[0], vs[1], rotated);
                    mc.show(0);
                }
            });
            qBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    final int pos = vv.getCurrentPosition();
                    final String[] opts = new String[] { "Source", "540", "360" };
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("画质")
                            .setItems(opts, new DialogInterface.OnClickListener() {
                                public void onClick(DialogInterface dd, int w) {
                                    switchQuality(vid, opts[w], pos, vv);
                                }
                            })
                            .show();
                }
            });

            final Handler poll = new Handler(Looper.getMainLooper());
            final Runnable tick = new Runnable() {
                public void run() {
                    boolean show = mc.isShowing();
                    int vis = show ? View.VISIBLE : View.GONE;
                    rotBtn.setVisibility(vis);
                    qBtn.setVisibility(vis);
                    poll.postDelayed(this, 300);
                }
            };
            poll.post(tick);

            vv.setVideoURI(Uri.parse(url));
            d.setContentView(root);
            d.setOnDismissListener(new DialogInterface.OnDismissListener() {
                public void onDismiss(DialogInterface di) {
                    poll.removeCallbacks(tick);
                    try { vv.stopPlayback(); } catch (Throwable e) { }
                }
            });
            d.show();
        } catch (Throwable e) {
            toast("放不起来：" + String.valueOf(e.getMessage()));
        }
    }

    // ---------- 本地转发 ----------

    private int ensureProxy() throws IOException {
        if (proxyPort > 0) return proxyPort;
        ServerSocket ss = new ServerSocket(0, 16, java.net.InetAddress.getByName("127.0.0.1"));
        proxy = ss;
        proxyPort = ss.getLocalPort();
        Thread t = new Thread(new Runnable() {
            public void run() { acceptLoop(proxy); }
        });
        t.setDaemon(true);
        t.start();
        return proxyPort;
    }

    private void acceptLoop(ServerSocket ss) {
        while (true) {
            try {
                final Socket c = ss.accept();
                Thread t = new Thread(new Runnable() {
                    public void run() { serve(c); }
                });
                t.setDaemon(true);
                t.start();
            } catch (Throwable e) {
                try { Thread.sleep(200); } catch (Exception ex) { }
                if (proxyPort == 0) return;
            }
        }
    }

    private void serve(Socket c) {
        try {
            c.setSoTimeout(30000);
            BufferedInputStream in = new BufferedInputStream(c.getInputStream(), 8192);
            OutputStream out = c.getOutputStream();
            String reqLine = readLine(in);
            if (reqLine == null) { c.close(); return; }
            String[] parts = reqLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "GET";
            String path = parts.length > 1 ? parts[1] : "/";
            String range = null;
            String line;
            while ((line = readLine(in)) != null && line.length() > 0) {
                int idx = line.indexOf(':');
                if (idx > 0) {
                    String k = line.substring(0, idx).trim().toLowerCase();
                    if (k.equals("range")) range = line.substring(idx + 1).trim();
                }
            }
            String token = path;
            int q = token.indexOf('?');
            if (q >= 0) token = token.substring(0, q);
            if (token.startsWith("/")) token = token.substring(1);
            int dot = token.indexOf('.');
            if (dot >= 0) token = token.substring(0, dot);

            String upstream = routes.get(token);
            if (upstream == null) {
                out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes("UTF-8"));
                out.flush();
                c.close();
                return;
            }

            Map<String, String> extra = null;
            if (range != null && range.length() > 0) {
                extra = new HashMap<String, String>();
                extra.put("Range", range);
            }
            Http up = open(upstream, extra);
            StringBuilder head = new StringBuilder();
            head.append("HTTP/1.1 ").append(up.code == 206 ? "206 Partial Content" : "200 OK").append("\r\n");
            head.append("Content-Type: video/mp4\r\n");
            String cl = up.header("content-length");
            if (cl != null) head.append("Content-Length: ").append(cl).append("\r\n");
            String cr = up.header("content-range");
            if (cr != null) head.append("Content-Range: ").append(cr).append("\r\n");
            head.append("Accept-Ranges: bytes\r\n");
            head.append("Connection: close\r\n\r\n");
            out.write(head.toString().getBytes("UTF-8"));
            out.flush();

            if (!"HEAD".equalsIgnoreCase(method)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = up.body.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                out.flush();
            }
            try { up.close(); } catch (Throwable e) { }
            try { c.close(); } catch (Throwable e) { }
        } catch (Throwable e) {
            try { c.close(); } catch (Throwable ex) { }
        }
    }

    private void grab(String id) throws Exception {
        setStatus("取元数据…");
        JSONObject v = fetchMeta(id);
        String title = v.optString("title", id).trim();
        String[] pick = pickDownload(v, dlQ);
        if (pick == null) { setStatus("没解析到可下载格式"); return; }
        String dl = pick[0];
        String quality = pick[1];
        int best = 0;
        try { best = Integer.parseInt(pick[2]); } catch (Exception e) { }
        if (best == 0) best = rankOf(quality);

        File dir = outDir();
        File dest = new File(dir, safe(title) + ".mp4");
        File part = new File(dest.getAbsolutePath() + ".part");

        long expected = -1;
        try { expected = v.getJSONObject("file").optLong("size", -1); } catch (Exception e) { }
        if (dest.exists() && expected > 0 && dest.length() == expected) {
            setStatus("已经有了：" + dest.getName());
            return;
        }

        long have = part.exists() ? part.length() : 0;
        Map<String, String> extra = null;
        if (have > 0) {
            extra = new HashMap<String, String>();
            extra.put("Range", "bytes=" + have + "-");
        }
        Http r = open(dl, extra);

        long total = -1;
        if (r.code == 206) {
            String cr = r.header("content-range");
            if (cr != null) {
                int slash = cr.lastIndexOf('/');
                if (slash > 0) {
                    try { total = Long.parseLong(cr.substring(slash + 1).trim()); } catch (Exception e) { }
                }
            }
        } else {
            have = 0;
        }
        if (total <= 0) {
            String cl = r.header("content-length");
            if (cl != null) {
                try { total = Long.parseLong(cl.trim()) + have; } catch (Exception e) { }
            }
        }
        if (total <= 0) total = expected;

        setStatus((have > 0 ? "续传 " : "下载 ") + quality + " → " + dest.getName()
                + (have > 0 ? ("（已有 " + (have / 1048576) + " MB）") : ""));
        notifyProgress(dest.getName(), (int) (have * 100 / (total > 0 ? total : have + 1)));

        FileOutputStream fos = new FileOutputStream(part, have > 0);
        InputStream in = r.body;
        byte[] buf = new byte[131072];
        long done = have;
        int lastPct = -1;
        int n;
        try {
            while ((n = in.read(buf)) > 0) {
                fos.write(buf, 0, n);
                done += n;
                if (total > 0) {
                    int pct = (int) (done * 100 / total);
                    if (pct != lastPct) {
                        lastPct = pct;
                        setBar(pct);
                        notifyProgress(dest.getName(), pct);
                    }
                }
            }
            fos.flush();
        } finally {
            try { fos.close(); } catch (Exception e) { }
            r.close();
        }

        if (total > 0 && done != total) {
            throw new Exception("只拿到 " + done + "/" + total + " 字节，下次点会续传");
        }

        if (dest.exists() && !dest.delete()) throw new Exception("旧文件删不掉");
        if (!part.renameTo(dest)) throw new Exception("改名失败");
        setBar(100);
        setStatus("已存好：" + dest.getAbsolutePath() + "\n" + (done / 1048576) + " MB");
        notifyDone(dest.getName());
        refreshList();
    }

    private static String safe(String name) {
        String s = name.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", "_");
        s = s.replaceAll("\\s+", " ").trim();
        if (s.length() > 140) s = s.substring(0, 140);
        return s;
    }

    private static String sha1(String s) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        byte[] d = md.digest(s.getBytes("UTF-8"));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < d.length; i++) sb.append(String.format("%02x", d[i]));
        return sb.toString();
    }

    // ---------- 裸 HTTPS ----------

    static class Http {
        int code;
        Map<String, String> headers = new HashMap<String, String>();
        InputStream body;
        SSLSocket sock;
        String header(String k) { return headers.get(k.toLowerCase()); }
        void close() {
            try { if (body != null) body.close(); } catch (Exception e) { }
            try { if (sock != null) sock.close(); } catch (Exception e) { }
        }
    }

    // 启动时用 DoH 拿真实 IP，失败就用内置的两个兜底
    private void resolveCloudflareAsync() {
        new Thread(new Runnable() {
            public void run() { resolveCloudflare(); }
        }).start();
    }

    private synchronized boolean resolveCloudflare() {
        String[] providers = { "https://doh.pub/dns-query" };
        String[] names = { "www.iwara.tv", "api.iwara.tv" };
        List<String> found = new ArrayList<String>();
        String via = "";
        for (int p = 0; p < providers.length && found.isEmpty(); p++) {
            for (int n = 0; n < names.length; n++) {
                try {
                    Map<String, String> hd = new HashMap<String, String>();
                    hd.put("Accept", "application/dns-json");
                    String body = httpText(providers[p] + "?name=" + names[n] + "&type=A", hd);
                    Matcher m = Pattern.compile("\"data\":\"([0-9]{1,3}(?:\\.[0-9]{1,3}){3})\"").matcher(body);
                    while (m.find()) {
                        String ip = m.group(1);
                        if (!found.contains(ip)) found.add(ip);
                    }
                    if (!found.isEmpty() && via.length() == 0) via = providers[p];
                } catch (Throwable e) { }
            }
        }
        if (!found.isEmpty()) {
            for (int i = 0; i < BUILTIN_IPS.length; i++) {
                if (!found.contains(BUILTIN_IPS[i])) found.add(BUILTIN_IPS[i]);
            }
            CF_IPS = found.toArray(new String[0]);
            lastResolveAt = System.currentTimeMillis();
            try {
                java.net.URL u = new java.net.URL(via);
                dnsSource = u.getHost();
            } catch (Throwable e) { }
            return true;
        }
        return false;
    }

    private Http open(String url, Map<String, String> extra) throws Exception {
        String cur = url;
        for (int hop = 0; hop < 6; hop++) {
            java.net.URL u = new java.net.URL(cur);
            String host = u.getHost();
            String path = u.getFile();
            if (path == null || path.length() == 0) path = "/";
            boolean iwara = host.endsWith("iwara.tv");
            if (iwara && System.currentTimeMillis() - lastResolveAt > 300000) {
                resolveCloudflare();
            }
            String[] ips;
            if (iwara) {
                ips = CF_IPS;
                if (lastGoodIp != null && ips.length > 1 && !lastGoodIp.equals(ips[0])) {
                    String[] re = new String[ips.length];
                    re[0] = lastGoodIp;
                    int w = 1;
                    for (int i = 0; i < ips.length && w < re.length; i++) {
                        if (!ips[i].equals(lastGoodIp)) re[w++] = ips[i];
                    }
                    ips = re;
                }
            } else {
                ips = new String[] { java.net.InetAddress.getByName(host).getHostAddress() };
            }

            Socket raw = null;
            SSLSocket ssl = null;
            Exception lastErr = null;
            int tried = 0;
            for (int attempt = 0; attempt < 2 && ssl == null; attempt++) {
                if (attempt == 1 && iwara) resolveCloudflare();
                String[] use = iwara ? CF_IPS : ips;
                long deadline = System.currentTimeMillis() + 45000;
                for (int pi = 0; pi < PORTS.length && ssl == null; pi++) {
                    for (int k = 0; k < use.length && ssl == null; k++) {
                        if (System.currentTimeMillis() > deadline) break;
                        Socket t = null;
                        try {
                            t = new Socket();
                            t.connect(new InetSocketAddress(use[k], PORTS[pi]), 3000);
                            t.setSoTimeout(60000);
                            SSLSocket st = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                                    .createSocket(t, host, PORTS[pi], true);
                            st.startHandshake();
                            raw = t;
                            ssl = st;
                            lastGoodIp = use[k];
                        } catch (Exception e) {
                            lastErr = e;
                            tried++;
                            if (t != null) { try { t.close(); } catch (Exception ex) { } }
                        }
                    }
                }
            }
            if (ssl == null) {
                String msg = lastErr == null ? "连不上" : String.valueOf(lastErr.getMessage());
                if (msg == null || msg.contains("reset") || msg.contains("Reset")) {
                    throw new Exception("连接被重置（试了 " + tried + " 个节点和端口）");
                }
                throw lastErr != null ? lastErr : new Exception("连不上");
            }

            StringBuilder rq = new StringBuilder();
            rq.append("GET ").append(path).append(" HTTP/1.1\r\n");
            rq.append("Host: ").append(host).append("\r\n");
            rq.append("User-Agent: ").append(UA).append("\r\n");
            boolean hasAccept = false;
            if (extra != null) {
                for (String k : extra.keySet()) {
                    if ("accept".equalsIgnoreCase(k)) { hasAccept = true; break; }
                }
            }
            if (!hasAccept) rq.append("Accept: */*\r\n");
            rq.append("Connection: close\r\n");
            if (extra != null) {
                for (Map.Entry<String, String> e : extra.entrySet()) {
                    rq.append(e.getKey()).append(": ").append(e.getValue()).append("\r\n");
                }
            }
            rq.append("\r\n");
            OutputStream os = ssl.getOutputStream();
            os.write(rq.toString().getBytes("UTF-8"));
            os.flush();

            BufferedInputStream in = new BufferedInputStream(ssl.getInputStream(), 65536);
            String statusLine = readLine(in);
            if (statusLine == null) throw new Exception("没有响应");
            String[] parts = statusLine.split(" ");
            int code = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;

            Http resp = new Http();
            resp.code = code;
            resp.sock = ssl;
            String line;
            while ((line = readLine(in)) != null && line.length() > 0) {
                int c = line.indexOf(':');
                if (c > 0) resp.headers.put(line.substring(0, c).trim().toLowerCase(),
                        line.substring(c + 1).trim());
            }

            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = resp.header("location");
                try { ssl.close(); } catch (Exception e) { }
                if (loc == null) throw new Exception("跳转没有地址");
                if (loc.startsWith("//")) loc = "https:" + loc;
                else if (loc.startsWith("/")) loc = "https://" + host + loc;
                cur = loc;
                continue;
            }

            InputStream body = in;
            String te = resp.header("transfer-encoding");
            if (te != null && te.toLowerCase().contains("chunked")) body = new ChunkedInputStream(in);
            String ce = resp.header("content-encoding");
            if (ce != null && ce.toLowerCase().contains("gzip")) body = new java.util.zip.GZIPInputStream(body);
            resp.body = body;
            return resp;
        }
        throw new Exception("跳转太多");
    }

    private String httpText(String url, Map<String, String> extra) throws Exception {
        Http r = open(url, extra);
        try {
            if (r.code != 200) throw new Exception("HTTP " + r.code);
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = r.body.read(buf)) > 0) bo.write(buf, 0, n);
            return new String(bo.toByteArray(), "UTF-8");
        } finally {
            r.close();
        }
    }

    static class ChunkedInputStream extends InputStream {
        private final InputStream in;
        private long remain = 0;
        private boolean done = false;

        ChunkedInputStream(InputStream in) { this.in = in; }

        public int read() throws IOException {
            byte[] b = new byte[1];
            int n = read(b, 0, 1);
            return n < 0 ? -1 : (b[0] & 0xff);
        }

        public int read(byte[] b, int off, int len) throws IOException {
            if (done) return -1;
            if (remain == 0) {
                String line = chunkLine();
                if (line == null) { done = true; return -1; }
                if (line.length() == 0) { line = chunkLine(); if (line == null) { done = true; return -1; } }
                int semi = line.indexOf(';');
                if (semi >= 0) line = line.substring(0, semi);
                line = line.trim();
                try { remain = Long.parseLong(line, 16); } catch (Exception e) { done = true; return -1; }
                if (remain == 0) { done = true; return -1; }
            }
            int want = (int) Math.min(len, remain);
            int n = in.read(b, off, want);
            if (n < 0) { done = true; return -1; }
            remain -= n;
            if (remain == 0) chunkLine();
            return n;
        }

        private String chunkLine() throws IOException {
            StringBuilder sb = new StringBuilder();
            int c;
            while ((c = in.read()) != -1) {
                if (c == '\n') return sb.toString().replace("\r", "");
                sb.append((char) c);
                if (sb.length() > 64) return sb.toString();
            }
            return null;
        }
    }

    private static String readLine(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') return sb.toString().replace("\r", "");
            sb.append((char) c);
            if (sb.length() > 8192) break;
        }
        return sb.length() == 0 ? null : sb.toString();
    }
}
