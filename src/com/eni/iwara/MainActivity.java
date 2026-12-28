package com.eni.iwara;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.PendingIntent;
import android.app.NotificationManager;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.animation.ValueAnimator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.view.ViewAnimationUtils;
import android.view.animation.DecelerateInterpolator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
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
import android.os.HandlerThread;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.TextureView;
import android.view.Surface;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.graphics.SurfaceTexture;
import android.media.AudioManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.SeekBar;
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
import java.io.RandomAccessFile;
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
    static volatile String[] CF_IPS = BUILTIN_IPS;
    private static volatile String dnsSource = "内置";
    private static volatile long lastResolveAt = 0;
    /** 上次连通的节点，按域名分开记录（曾经把 GitHub 的 IP 当成 Iwara 节点用） */
    private static final java.util.HashMap<String, String> LAST_GOOD =
            new java.util.HashMap<String, String>();

    private static String lastGoodFor(String host) {
        synchronized (LAST_GOOD) { return LAST_GOOD.get(host); }
    }

    private static void markGood(String host, String ip) {
        synchronized (LAST_GOOD) { LAST_GOOD.put(host, ip); }
    }
    /** 系统 DNS 解析缓存：host -> "ip,ip|解出时间" */
    private static final java.util.HashMap<String, String> SYS_DNS = new java.util.HashMap<String, String>();
    private LinearLayout homeView;
    private View settingsView;
    private View accountView;
    private FrameLayout subHost;
    private boolean inSubPage = false;
    private TextView setDirText, setCacheText, setStreamCacheText, setVersionText, setLatestText;
    private LinearLayout histRow;
    private LinearLayout searchRow;
    private android.widget.PopupWindow histPopup;
    private Button updateBtn;
    private volatile String latestTag = null;
    private volatile String latestUrl = null;
    private volatile String updateAssetUrl = null;
    private volatile long updateAssetSize = 0;
    private boolean checkedOnce = false;
    private boolean dark = false;
    // 系统画中画
    private TextureView videoTexture;
    private View appHeader;
    private ImageButton themeBtnRef;
    private FrameLayout mainStage;
    private FrameLayout pipStage;
    private LinearLayout pipBody;
    private ScrollView pipScroll;
    private View pipPage;
    private final Map<View, Integer> pipHidden = new HashMap<View, Integer>();
    // 全屏/画中画之间搬运同一个播放器，避免二次解码
    private static Player KEEP_PLAYER;
    private static String KEEP_PLAYER_ID;


    private static String LAST_STREAM_ID = null;
    private static String LAST_STREAM_URL = null;

    String subKind = null;
    private int curTab = 0;       // 当前主标签
    private int subBackTab = -1;  // 进二级页前所在的标签，用于返回时回到原标签
    private VideoItem currentDetail = null;
    private int inlineSeekStart = 0;

    private LinearLayout accountBox;
    private AccountProvider account;
    int cBg() { return dark ? 0xFF121212 : 0xFFF7F5F2; }
    int cCard() { return dark ? 0xFF1E1E1E : 0xFFFFFFFF; }
    int cText() { return dark ? 0xFFEDEDED : 0xFF1F1D1B; }
    int cText2() { return dark ? 0xFFCFCFCF : 0xFF3B3733; }
    int cMuted() { return dark ? 0xFF9E9E9E : 0xFF7A736C; }
    int cMuted2() { return dark ? 0xFF8F8F8F : 0xFF8A8279; }
    int cAccent() { return dark ? 0xFF7A6E62 : 0xFF8A7F72; }
    private int cPh() { return dark ? 0xFF2A2A2A : 0xFFD8D2CB; }
    private int cSortSel() { return dark ? 0xFF6E6257 : 0xFFBDB3A6; }

    private static final String REPO = "Vanclab/iwara-grab";
    /** 更新检查中转服务（Cloudflare Worker），为空则直连 GitHub */
    private static final String UPDATE_PROXY = "https://iwara-grab-update.fanjiawei411.workers.dev";
    /** 随机推荐候选池（由 GitHub Actions 全量索引生成） */
    private static final String RANDOM_POOL_URL =
            "https://github.com/Vanclab/iwara-grab/releases/download/random-index/pool.json.gz";
    // 本构建来自无登录分支：收藏/关注只存本机；更新走正式版通道
    private static final boolean DEV_CHANNEL = false;
    private static final String REPO_URL = "https://github.com/Vanclab/iwara-grab";
    private View searchView;
    private EditText searchInput;
    private android.widget.AbsListView searchList;
    private SearchAdapter searchAdapter;
    private final List<VideoItem> results = new ArrayList<VideoItem>();
    static final Map<String, Bitmap> searchThumbs = new HashMap<String, Bitmap>();
    // 作者页作品的内存快照：再次进入同一个作者直接复用，不再联网
    static final Map<String, List<VideoItem>> AUTHOR_CACHE = new HashMap<String, List<VideoItem>>();
    final Map<String, Bitmap> avatarThumbs = new HashMap<String, Bitmap>();
    private final List<VideoItem> allResults = new ArrayList<VideoItem>();
    private int pageIndex = 0;
    private Button page1, page2, page3, page4, page5;
    private Button modeBtn;
    private boolean randomMode = false;
    private View randomBar;
    private boolean randomLoading = false;
    private String[] posTags = new String[0];
    private String[] negTags = new String[0];
    private final Set<String> randomShown = new HashSet<String>();
    private List<VideoItem> randomPool;
    private boolean poolDownloading = false;
    private final java.util.Random rnd = new java.util.Random();
    private static final String[][] PRESET_CATS = {
            { "制作软件", "mmdmotion", "koikatsu", "blender", "vam",
                    "honey_select", "daz_3d", "unity", "ray_mmd" },
            { "玩法", "blowjob", "footjob", "paizuri", "handjob", "anal",
                    "creampie", "bondage", "tentacle", "futanari", "yuri" },
            { "身体特征", "big_boobs", "huge_breasts", "small_breasts", "thick_thighs",
                    "dark_skin", "glasses", "long_hair", "short_hair", "ponytail",
                    "blonde_hair", "black_hair", "white_hair", "pink_hair", "blue_hair" },
            { "服装/耳朵", "school_uniform", "maid", "bikini", "lingerie",
                    "stockings", "pantyhose", "fox_ears", "cat_ears", "elf" },
            { "出处", "genshin_impact", "blue_archive", "fate_grand_order",
                    "honkai_star_rail", "azur_lane", "nikke", "arknights",
                    "original_character", "touhou", "vocaloid" }
    };
    private String searchMode = "title";
    private volatile String fetchPath = "videos";
    private volatile int knownTotal = -1;
    private View rankingView;
    private Button winToday, winWeek, metLikes, metViews;
    private ListView rankList;
    private TextView rankStatus, rankEmpty;
    private SearchAdapter rankAdapter;
    private final List<VideoItem> rankResults = new ArrayList<VideoItem>();
    private String rankWindow = "24h";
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
    private TabView tabSearch;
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
    final Handler ui = new Handler(Looper.getMainLooper());
    private final List<File> files = new ArrayList<File>();
    private final Map<String, Bitmap> thumbs = new HashMap<String, Bitmap>();
    private String[] names = new String[0];
    private String[] subs = new String[0];
    private RowAdapter adapter;
    private final LinkedList<String> queue = new LinkedList<String>();
    private LinearLayout dlQueueBox;
    private ScrollView queueScroll;
    private float playSpeed = 1f;
    private final java.util.LinkedHashMap<String, Job> jobs =
            new java.util.LinkedHashMap<String, Job>();
    static volatile MainActivity INSTANCE = null;
    // 日夜切换的径向揭示：原地换色前抓一帧旧界面，盖在顶层收缩揭开
    private boolean themeAnimating;
    private static boolean THEME_IN_ANIM;
    private static Bitmap THEME_SNAP;
    private static int THEME_OX = -1, THEME_OY = -1;
    private boolean serviceRunning = false;
    private Button sortBtn;
    private String searchSort = "relevance";
    private Handler jobTicker = null;
    private final Object workerLock = new Object();
    private int activeWorkers = 0;
    private final Set<String> selectedIds = new HashSet<String>();
    private boolean selecting = false;
    private LinearLayout authorSelectBar;
    private TextView authorSelectCount;
    private SearchAdapter authorAdapter;
    private List<VideoItem> authorItems;
    private LinearLayout selectBar, pagerBar;
    private TextView selectCount;
    private NotificationManager nm = null;
    private static final String CHANNEL = "dl";
    private static volatile ServerSocket proxy = null;
    private static volatile int proxyPort = 0;
    private static final Map<String, String> routes = new java.util.concurrent.ConcurrentHashMap<String, String>();
    private boolean askedStorage = false;
    android.content.SharedPreferences prefs;
    private String dlQ = "Source";
    private String stQ = "540";

    @Override
    protected void onCreate(Bundle b) {
        prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        prefs.edit().remove("stext").remove("tab").apply();
        dark = prefs.getBoolean("dark", false);
        setTheme(dark ? android.R.style.Theme_Material_NoActionBar
                : android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cBg());

        LinearLayout header = new LinearLayout(this);
        appHeader = header;
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(dark ? 0xFF1B1B1B : 0xFFFFFFFF);
        header.setPadding(dp(16), 0, dp(12), 0);
        header.setElevation(dp(2));

        TextView appTitle = new TextView(this);
        appTitle.setText("Iwara 扒片");
        appTitle.setTextSize(22);
        appTitle.setTextColor(cText());
        appTitle.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(appTitle, new LinearLayout.LayoutParams(0, dp(56), 1f));

        ImageButton themeBtn = new ImageButton(this);
        themeBtnRef = themeBtn;
        int icId = getResources().getIdentifier(dark ? "ic_sun" : "ic_moon",
                "drawable", getPackageName());
        if (icId != 0) themeBtn.setImageResource(icId);
        themeBtn.setColorFilter(cText());
        themeBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
        themeBtn.setPadding(dp(11), dp(11), dp(11), dp(11));
        android.graphics.drawable.GradientDrawable tbg = new android.graphics.drawable.GradientDrawable();
        tbg.setColor(0x00000000);
        tbg.setCornerRadius(dp(20));
        themeBtn.setBackground(tbg);
        themeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (themeAnimating) return;
                // 必须在旋转动画开始前截图并记录按钮坐标：旋转后 getLocationOnScreen 会带矩阵误差
                if (inlinePlayer == null) beginThemeSnapshot(root, themeBtn);
                else THEME_SNAP = null;
                themeAnimating = true;
                animateThemeIconOut(themeBtn, new Runnable() {
                    public void run() {
                        themeAnimating = false;
                        THEME_IN_ANIM = true;
                        doThemeSwitch(root, themeBtn);
                    }
                });
            }
        });
        // 实际切换逻辑见 doThemeSwitch()

        FrameLayout content = new FrameLayout(this);

        homeView = new LinearLayout(this);
        homeView.setOrientation(LinearLayout.VERTICAL);
        homeView.setPadding(dp(16), dp(20), dp(16), dp(8));
        homeView.setBackgroundColor(cBg());

        TextView title = new TextView(this);
        title.setText("Iwara 扒片");
        title.setTextSize(22);
        title.setTextColor(cText());
        homeView.addView(title);

        TextView sub = new TextView(this);
        sub.setText("粘贴链接直接下，下面能看到已扒的片");
        sub.setTextSize(12);
        sub.setTextColor(cMuted());
        sub.setPadding(0, dp(3), 0, dp(10));
        homeView.addView(sub);

        input = new EditText(this);
        input.setHint("https://www.iwara.tv/video/…");
        input.setTextSize(14);
        input.setMinLines(2);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setBackgroundColor(cCard());
        input.setPadding(dp(12), dp(8), dp(12), dp(8));
        homeView.addView(input);

        LinearLayout rowBtns = new LinearLayout(this);
        rowBtns.setOrientation(LinearLayout.HORIZONTAL);
        rowBtns.setPadding(0, dp(8), 0, dp(8));

        pasteBtn = new Button(this);
        styleFlat(pasteBtn, "粘贴", 14);
        pasteBtn.setTextColor(cText());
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
        status.setTextColor(cText2());
        status.setPadding(0, dp(6), 0, dp(4));
        status.setText("待机");
        homeView.addView(status);

        dlQueueBox = new LinearLayout(this);
        dlQueueBox.setOrientation(LinearLayout.VERTICAL);
        dlQueueBox.setVisibility(View.GONE);
        queueScroll = new ScrollView(this);
        queueScroll.addView(dlQueueBox, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        queueScroll.setVisibility(View.GONE);
        homeView.addView(queueScroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout listHead = new LinearLayout(this);
        listHead.setOrientation(LinearLayout.HORIZONTAL);
        listHead.setGravity(Gravity.CENTER_VERTICAL);
        listHead.setPadding(0, dp(10), 0, dp(4));

        TextView listTitle = new TextView(this);
        listTitle.setText("已下载");
        listTitle.setTextSize(14);
        listTitle.setTextColor(cText());
        listHead.addView(listTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        folderBtn = new Button(this);
        styleFlat(folderBtn, "打开文件夹", 13);
        folderBtn.setTextColor(cText());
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
        emptyView.setTextColor(cMuted2());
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
        account = new AccountProviderImpl();
        account.init(this);
        accountView = buildAccount();
        accountView.setVisibility(View.GONE);
        content.addView(accountView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        settingsView = buildSettings();
        settingsView.setVisibility(View.GONE);
        content.addView(settingsView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        subHost = new FrameLayout(this);
        subHost.setVisibility(View.GONE);
        content.addView(subHost, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        contentBox = content;
        content.setClipChildren(false);
        content.setClipToPadding(false);
        content.setPadding(0, 0, 0, 0);
        FrameLayout stage = new FrameLayout(this);
        mainStage = stage;
        stage.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        View tabsFloat = buildTabs();
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.BOTTOM;
        stage.addView(tabsFloat, tlp);

        try { header.removeView(themeBtn); } catch (Throwable e) { }
        android.graphics.drawable.GradientDrawable circBg = new android.graphics.drawable.GradientDrawable();
        circBg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circBg.setColor(dark ? 0xFF2A2A2A : 0xFFFFFFFF);
        circBg.setStroke(dp(1), dark ? 0xFF3A3A3A : 0xFFE0D9CF);
        themeBtn.setBackground(circBg);
        themeBtn.setPadding(dp(12), dp(12), dp(12), dp(12));
        FrameLayout.LayoutParams thlp = new FrameLayout.LayoutParams(dp(44), dp(44));
        thlp.gravity = Gravity.TOP | Gravity.END;
        thlp.topMargin = dp(10);
        thlp.rightMargin = dp(12);
        stage.addView(themeBtn, thlp);
        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);

        prefs = getSharedPreferences("cfg", MODE_PRIVATE);
        INSTANCE = this;
        installCrashGuard();
        searchMode = prefs.getString("smode", "title");
        searchSort = prefs.getString("ssort", "relevance");
        loadTagPrefs();
        loadQueue();
        showTab(0);

        try {
            attachScrollCollapse(list);
            attachScrollCollapse(searchList);
            attachScrollCollapse(rankList);
        } catch (Throwable e) { }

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
        INSTANCE = this;
        searchMode = prefs.getString("smode", "title");
        searchSort = prefs.getString("ssort", "relevance");
        loadTagPrefs();
        loadQueue();
        dlQ = prefs.getString("dlQ", "Source");
        stQ = prefs.getString("stQ", "540");
        setLabels();
        prefillFromClipboard();
        resolveCloudflareAsync();
        handleShareIntent(getIntent());
        playThemeReveal(root, themeBtn);
        if (THEME_IN_ANIM) {
            THEME_IN_ANIM = false;
            animateThemeIconIn(themeBtn);
        }
        if (b == null && THEME_SNAP == null) showSplash();
    }

    /** 冷启动动画：图标浮现 + 下载徽标脉冲，约 0.8s 后淡出 */
    private boolean crashGuardInstalled = false;

    /** 后台线程出错时只记录不崩溃；主线程仍走系统默认处理 */
    private void installCrashGuard() {
        if (crashGuardInstalled) return;
        crashGuardInstalled = true;
        final Thread.UncaughtExceptionHandler def = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    android.util.Log.e("iwaraCrash", "thread=" + t.getName(), e);
                } catch (Throwable ig) { }
                if (Looper.getMainLooper() != null && Looper.getMainLooper().getThread() == t) {
                    if (def != null) def.uncaughtException(t, e);
                    else {
                        android.os.Process.killProcess(android.os.Process.myPid());
                        System.exit(10);
                    }
                }
                // 后台线程：吞掉异常，线程结束，进程继续
            }
        });
    }

    private void showSplash() {
        try {
            final FrameLayout host = (FrameLayout) findViewById(android.R.id.content);
            if (host == null) return;
            final SplashView sv = new SplashView(this);
            host.addView(sv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            host.postDelayed(new Runnable() {
                public void run() {
                    try {
                        sv.animate().alpha(0f).setDuration(220)
                                .withEndAction(new Runnable() {
                                    public void run() {
                                        try { host.removeView(sv); } catch (Throwable e) { }
                                    }
                                }).start();
                    } catch (Throwable e) {
                        try { host.removeView(sv); } catch (Throwable e2) { }
                    }
                }
            }, 780);
        } catch (Throwable e) { }
    }

    private class SplashView extends View {
        final Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        final int isz;
        float appear = 0f, pulse = 0f, bob = 0f;
        android.graphics.LinearGradient grad;
        android.graphics.Path play = new android.graphics.Path();

        SplashView(Context c) {
            super(c);
            isz = dp(132);
            setClickable(true);
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(320);
            a.setInterpolator(new DecelerateInterpolator(2f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator an) {
                    appear = (Float) an.getAnimatedValue();
                    invalidate();
                }
            });
            a.start();
            ValueAnimator b2 = ValueAnimator.ofFloat(0f, 1f);
            b2.setDuration(820);
            b2.setRepeatCount(ValueAnimator.INFINITE);
            b2.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator an) {
                    pulse = (Float) an.getAnimatedValue();
                    invalidate();
                }
            });
            b2.start();
            ValueAnimator b3 = ValueAnimator.ofFloat(0f, 1f);
            b3.setDuration(460);
            b3.setRepeatMode(ValueAnimator.REVERSE);
            b3.setRepeatCount(ValueAnimator.INFINITE);
            b3.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            b3.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator an) {
                    bob = (Float) an.getAnimatedValue();
                    invalidate();
                }
            });
            b3.start();
        }

        protected void onDraw(Canvas cv) {
            int w = getWidth(), h = getHeight();
            cv.drawColor(dark ? 0xFF121212 : 0xFFF7F5F2);
            float cx = w / 2f, cy = h / 2f;
            float S = isz / 1024f;

            cv.save();
            cv.translate(cx, cy);
            float sc = 0.92f + 0.08f * appear;
            cv.scale(sc, sc);
            cv.translate(-isz / 2f, -isz / 2f);
            int alpha = (int) (255 * Math.min(1f, appear * 1.3f));

            // 圆角渐变底
            sp.setStyle(Paint.Style.FILL);
            sp.setAlpha(alpha);
            if (grad == null) {
                grad = new android.graphics.LinearGradient(0, 0, isz, isz,
                        0xFF0B7A78, 0xFF9BF285, android.graphics.Shader.TileMode.CLAMP);
            }
            sp.setShader(grad);
            cv.drawRoundRect(new RectF(0, 0, isz, isz), isz * 230f / 1024f, isz * 230f / 1024f, sp);
            sp.setShader(null);

            // 白色播放面板
            sp.setColor(0xFFFFFFFF);
            sp.setAlpha(alpha);
            cv.drawRoundRect(new RectF(222 * S, 268 * S, 802 * S, 672 * S),
                    120 * S, 120 * S, sp);

            // 播放三角
            play.reset();
            play.moveTo(433.8f * S, 420.1f * S);
            play.lineTo(433.8f * S, 521.9f * S);
            play.quadTo(433.8f * S, 561.9f * S, 468.9f * S, 542.7f * S);
            play.lineTo(565.1f * S, 490.2f * S);
            play.quadTo(600.2f * S, 471f * S, 565.1f * S, 451.8f * S);
            play.lineTo(468.9f * S, 399.3f * S);
            play.quadTo(433.8f * S, 380.1f * S, 433.8f * S, 420.1f * S);
            play.close();
            sp.setColor(0xFF0B7A78);
            sp.setAlpha(alpha);
            cv.drawPath(play, sp);

            // 下载徽标：上下浮动 + 呼吸缩放 + 外圈脉冲
            float bx = 726 * S;
            float by = 646 * S + bob * dp(5);
            float br = 112 * S * (1f + 0.05f * bob);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(dp(3));
            sp.setColor(0xFFFF6B6B);
            sp.setAlpha((int) (alpha * 0.42f * (1f - pulse)));
            cv.drawCircle(bx, by, br + isz * 0.26f * pulse, sp);
            sp.setColor(0xFFFF8A8A);
            sp.setAlpha((int) (alpha * 0.28f * (1f - pulse)));
            cv.drawCircle(bx, by, br + isz * 0.15f * pulse, sp);

            sp.setStyle(Paint.Style.FILL);
            sp.setColor(0xFFFF6B6B);
            sp.setAlpha(alpha);
            cv.drawCircle(bx, by, br, sp);
            sp.setStyle(Paint.Style.STROKE);
            sp.setStrokeWidth(20 * S);
            sp.setColor(0xFFFFFFFF);
            sp.setAlpha(alpha);
            cv.drawCircle(bx, by, br, sp);

            // 下载箭头
            sp.setStrokeWidth(30 * S);
            sp.setStrokeCap(Paint.Cap.ROUND);
            cv.drawLine(bx, by - 54 * S, bx, by + 36 * S, sp);
            cv.drawLine(bx - 44 * S, by - 2 * S, bx, by + 42 * S, sp);
            cv.drawLine(bx + 42 * S, by - 2 * S, bx, by + 42 * S, sp);

            cv.restore();
        }
    }

    /** 旧图标快速转出（约 110ms），结束后立即切换，让全屏揭示不受拖慢 */
    private void animateThemeIconOut(final ImageButton btn, final Runnable onDone) {
        int newRes = 0;
        try {
            newRes = getResources().getIdentifier(!dark ? "ic_sun" : "ic_moon",
                    "drawable", getPackageName());
        } catch (Throwable e) { }
        if (btn == null || !btn.isAttachedToWindow()) { if (onDone != null) onDone.run(); return; }
        final int res = newRes;
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(110);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator an) {
                float k = (Float) an.getAnimatedValue();
                btn.setRotation(-90f * k);
                btn.setAlpha(1f - k);
                float sc = 1f - 0.16f * k;
                btn.setScaleX(sc);
                btn.setScaleY(sc);
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator an) {
                try { if (res != 0) btn.setImageResource(res); } catch (Throwable e) { }
                if (onDone != null) onDone.run();
            }
        });
        a.start();
    }

    /** 新图标转入：与全屏揭示同时进行 */
    private void animateThemeIconIn(final ImageButton btn) {
        if (btn == null) return;
        btn.setRotation(90f);
        btn.setAlpha(0f);
        btn.setScaleX(0.84f);
        btn.setScaleY(0.84f);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(300);
        a.setInterpolator(new android.view.animation.OvershootInterpolator(1.5f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            public void onAnimationUpdate(ValueAnimator an) {
                float k = (Float) an.getAnimatedValue();
                btn.setRotation(90f * (1f - k));
                btn.setAlpha(Math.min(1f, k * 1.4f));
                float sc = 0.84f + 0.16f * k;
                btn.setScaleX(sc);
                btn.setScaleY(sc);
            }
        });
        a.addListener(new AnimatorListenerAdapter() {
            public void onAnimationEnd(Animator an) {
                btn.setRotation(0f);
                btn.setAlpha(1f);
                btn.setScaleX(1f);
                btn.setScaleY(1f);
            }
        });
        a.start();
    }

    private void doThemeSwitch(final View rootView, final View themeBtn) {
        if (THEME_SNAP == null) beginThemeSnapshot(rootView, themeBtn);
        dark = !dark;
        prefs.edit().putBoolean("dark", dark).apply();
        THEME_IN_ANIM = false;
        applyThemeInPlace();
        if (themeBtn instanceof ImageButton) {
            ImageButton ib = (ImageButton) themeBtn;
            try { ib.setColorFilter(cText()); } catch (Throwable e) { }
            // 原来靠重建界面把图标转回来，现在不重建了，得自己播回场动画
            ib.post(new Runnable() {
                public void run() {
                    if (themeBtn instanceof ImageButton) animateThemeIconIn((ImageButton) themeBtn);
                }
            });
        }
        if (rootView != null) {
            playThemeReveal(rootView, themeBtn instanceof ImageButton ? (ImageButton) themeBtn : null);
        }
    }

    /** 不重建界面，直接把现有视图的颜色换成新主题 */
    private void applyThemeInPlace() {
        try { getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(cBg())); } catch (Throwable e) { }
        final View content;
        try { content = findViewById(android.R.id.content); } catch (Throwable e) { return; }
        // 先把所有列表的滚动位置记下来，重挂适配器会把它清零
        final java.util.ArrayList<ListView> lists = new java.util.ArrayList<ListView>();
        final java.util.ArrayList<Integer> poss = new java.util.ArrayList<Integer>();
        collectLists(content, lists, poss);
        recolorTree(content);
        // 列表：重新挂一次适配器，丢掉带着旧颜色的复用视图
        for (int i = 0; i < lists.size(); i++) {
            final ListView lv = lists.get(i);
            try {
                android.widget.ListAdapter ad = lv.getAdapter();
                if (ad != null) lv.setAdapter(ad);
            } catch (Throwable e) { }
        }
        final int sz = lists.size();
        if (sz > 0) {
            content.post(new Runnable() {
                public void run() {
                    for (int i = 0; i < sz; i++) {
                        try {
                            int pos = poss.get(i);
                            if (pos > 0) lists.get(i).setSelectionFromTop(pos, 0);
                        } catch (Throwable e) { }
                    }
                }
            });
        }
        try { if (capsule != null) capsule.invalidate(); } catch (Throwable e) { }
    }

    private void collectLists(View v, java.util.List<ListView> out, java.util.List<Integer> poss) {
        if (v == null) return;
        if (v instanceof ListView) {
            try {
                out.add((ListView) v);
                poss.add(((ListView) v).getFirstVisiblePosition());
            } catch (Throwable e) { }
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collectLists(g.getChildAt(i), out, poss);
        }
    }

    private void recolorTree(View v) {
        if (v == null) return;
        try {
            if (v instanceof TextView) {
                TextView t = (TextView) v;
                int c = t.getCurrentTextColor();
                int nc = themeMapColor(c, false);
                if (nc != c) t.setTextColor(nc);
                if (Build.VERSION.SDK_INT >= 24) {
                    try {
                        android.content.res.ColorStateList hs = t.getHintTextColors();
                        if (hs != null) {
                            int hc = hs.getDefaultColor();
                            int nh = themeMapColor(hc, false);
                            if (nh != hc) t.setHintTextColor(nh);
                        }
                    } catch (Throwable e) { }
                }
            }
            Drawable bg = v.getBackground();
            if (bg != null) {
                Drawable nb = recolorDrawable(bg);
                if (nb != null && nb != bg) v.setBackground(nb);
            }
        } catch (Throwable e) { }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) recolorTree(g.getChildAt(i));
        }
    }

    private Drawable recolorDrawable(Drawable d) {
        try {
            if (d instanceof android.graphics.drawable.GradientDrawable || d instanceof android.graphics.drawable.ColorDrawable) {
                android.graphics.drawable.GradientDrawable g = null;
                int c;
                if (d instanceof android.graphics.drawable.GradientDrawable) {
                    g = (android.graphics.drawable.GradientDrawable) d;
                    if (Build.VERSION.SDK_INT < 24) return d;
                    android.content.res.ColorStateList cs = g.getColor();
                    if (cs == null) return d;
                    c = cs.getDefaultColor();
                } else {
                    c = ((android.graphics.drawable.ColorDrawable) d).getColor();
                }
                int nc = themeMapColor(c, true);
                if (nc == c) return d;
                if (g != null) g.setColor(nc);
                else return new android.graphics.drawable.ColorDrawable(nc);
            }
        } catch (Throwable e) { }
        return d;
    }

    private int themeMapColor(int c, boolean isBackground) {
        int[] light = {
                0xFFF7F5F2, 0xFFFFFFFF, 0xFF1F1D1B, 0xFF3B3733, 0xFF7A736C, 0xFF8A8279,
                0xFF8A7F72, 0xFFD8D2CB, 0xFFBDB3A6, 0xFFDAD5CE, 0xFFDFDBD5, 0xFFF1EDE7,
                0xFFE6E0D8, 0xFFE0D9CF, 0xFFDDD6CC, 0xFFB4ADA5
        };
        int[] night = {
                0xFF121212, 0xFF1E1E1E, 0xFFEDEDED, 0xFFCFCFCF, 0xFF9E9E9E, 0xFF8F8F8F,
                0xFF7A6E62, 0xFF2A2A2A, 0xFF6E6257, 0xFF333333, 0xFF3A3A3A, 0xFF2C2C2C,
                0xFF2C2C2C, 0xFF2C2C2C, 0xFF2C2C2C, 0xFF555555
        };
        for (int i = 0; i < light.length; i++) {
            // 白色/深色在文字上要区分对待：黑底条上的白字永远不该被换成深灰
            if (!isBackground && (light[i] == 0xFFFFFFFF || light[i] == 0xFF1E1E1E)) continue;
            if (c == light[i]) return night[i];
            if (c == night[i]) return light[i];
        }
        return c;
    }

    private void beginThemeSnapshot(View rootView, View btn) {
        if (rootView == null || btn == null) return;
        int w = rootView.getWidth(), h = rootView.getHeight();
        if (w <= 0 || h <= 0) return;
        try {
            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bm);
            rootView.draw(c);
            THEME_SNAP = bm;
            // 记屏幕坐标：点击瞬间按钮尚未旋转，getLocationOnScreen 才准确
            int[] b = new int[2];
            btn.getLocationOnScreen(b);
            THEME_OX = b[0] + btn.getWidth() / 2;
            THEME_OY = b[1] + btn.getHeight() / 2;
        } catch (Throwable e) {
            THEME_SNAP = null;
        }
    }

    /** 把旧主题的截图盖在最上层，用圆形裁切从按钮位置收缩揭开新主题 */
    private void playThemeReveal(final View rootView, final ImageButton btn) {
        final Bitmap bm = THEME_SNAP;
        final int ox0 = THEME_OX, oy0 = THEME_OY;
        THEME_SNAP = null;
        THEME_OX = -1;
        THEME_OY = -1;
        if (bm == null) return;
        final FrameLayout host;
        try {
            host = (FrameLayout) findViewById(android.R.id.content);
        } catch (Throwable e) {
            try { bm.recycle(); } catch (Throwable e2) { }
            return;
        }
        if (host == null) { try { bm.recycle(); } catch (Throwable e2) { } return; }

        final ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        iv.setImageBitmap(bm);
        host.addView(iv, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        final int[] tries = { 0 };
        final Runnable reveal = new Runnable() {
            public void run() {
                // 必须等根视图完成布局，否则拿到的是 0 尺寸、坐标会整体偏移一个状态栏高度
                if (rootView == null || rootView.getWidth() <= 0 || rootView.getHeight() <= 0) {
                    if (tries[0]++ < 60) { host.postDelayed(this, 16); return; }
                    try { host.removeView(iv); } catch (Throwable e) { }
                    try { bm.recycle(); } catch (Throwable e) { }
                    return;
                }
                try {
                    // 截图浮层对齐内容根视图：用屏幕坐标差定位，兼容分屏/嵌套容器/强制边到边
                    int rw = rootView.getWidth();
                    int rh = rootView.getHeight();
                    int[] rr = new int[2];
                    rootView.getLocationOnScreen(rr);
                    int[] hh = new int[2];
                    host.getLocationOnScreen(hh);
                    int rl = rr[0] - hh[0];
                    int rt = rr[1] - hh[1];
                    FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(rw, rh);
                    ilp.leftMargin = rl;
                    ilp.topMargin = rt;
                    iv.setLayoutParams(ilp);

                    // 圆心：点击瞬间的屏幕坐标 → 根视图本地坐标（要减根视图的屏幕位置，不是它的 margin）
                    int cx = ox0 - rr[0];
                    int cy = oy0 - rr[1];
                    boolean ok = ox0 >= 0 && oy0 >= 0;
                    if (!ok || cx < 0 || cy < 0 || cx > rw || cy > rh) {
                        if (ok && cx > 0 && cy > 0) {
                            cx = Math.max(dp(8), Math.min(cx, rw - dp(8)));
                            cy = Math.max(dp(8), Math.min(cy, rh - dp(8)));
                        } else {
                            cx = rw - dp(34);
                            cy = dp(80);
                        }
                    }
                    double far = Math.hypot(
                            Math.max(cx, rw - cx),
                            Math.max(cy, rh - cy));
                    // 切到白天：新界面（白）从按钮处向外扩张；切到夜晚：旧截图向内收缩
                    final boolean expandNew = !dark;
                    View target = expandNew ? rootView : iv;
                    float from = expandNew ? 0f : (float) far;
                    float to = expandNew ? (float) far : 0f;
                    if (expandNew) {
                        try { host.removeView(iv); } catch (Throwable e) { }
                        host.addView(iv, 0, ilp);
                        host.bringChildToFront(rootView);
                    }
                    Animator a = ViewAnimationUtils.createCircularReveal(target, cx, cy, from, to);
                    a.setDuration(460);
                    a.setInterpolator(new DecelerateInterpolator(1.6f));
                    a.addListener(new AnimatorListenerAdapter() {
                        public void onAnimationEnd(Animator an) {
                            try { host.removeView(iv); } catch (Throwable e) { }
                            try { bm.recycle(); } catch (Throwable e) { }
                        }
                        public void onAnimationCancel(Animator an) {
                            try { host.removeView(iv); } catch (Throwable e) { }
                            try { bm.recycle(); } catch (Throwable e) { }
                        }
                    });
                    a.start();
                } catch (Throwable e) {
                    try { host.removeView(iv); } catch (Throwable e2) { }
                    try { bm.recycle(); } catch (Throwable e2) { }
                }
            }
        };
        host.postDelayed(reveal, 0);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleShareIntent(intent);
    }

    private void handleShareIntent(Intent it) {
        if (it == null) return;
        String s = null;
        String act = it.getAction();
        if (Intent.ACTION_SEND.equals(act)) {
            s = it.getStringExtra(Intent.EXTRA_TEXT);
            if (s == null) {
                CharSequence cs = it.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (cs != null) s = cs.toString();
            }
        } else if (Intent.ACTION_VIEW.equals(act) && it.getData() != null) {
            s = it.getData().toString();
        }
        if (s == null) return;
        final String id = parseId(s);
        if (id == null) { toast("没识别出 Iwara 视频链接"); return; }
        final String url = "https://www.iwara.tv/video/" + id;
        ui.postDelayed(new Runnable() {
            public void run() {
                try { input.setText(url); } catch (Throwable e) { }
                toast("已识别分享链接，开始下载");
                try { start(); } catch (Throwable e) { }
            }
        }, 350);
    }

    private boolean pipEnabled() {
        try { return prefs.getBoolean("pip", true); } catch (Throwable e) { return true; }
    }

    @Override
    protected void onDestroy() {
        try { if (inlinePlayer != null) inlinePlayer.release(); } catch (Throwable e) { }
        try { if (mpThread != null) mpThread.quitSafely(); } catch (Throwable e) { }
        super.onDestroy();
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        try {
            if (Build.VERSION.SDK_INT < 26) return;
            if (!pipEnabled()) return;
            if (inlinePlayer == null) return;
            if (!inlinePlayer.isPlaying()) return;
            if (pipStage == null) return;
            if (!inSubPage || !"video".equals(subKind)) return;
            android.app.PictureInPictureParams.Builder b = new android.app.PictureInPictureParams.Builder();
            int vw = inlinePlayer.videoW(), vh = inlinePlayer.videoH();
            if (vw <= 0 || vh <= 0) { vw = 16; vh = 9; }
            b.setAspectRatio(new android.util.Rational(vw, vh));
            enterPictureInPictureMode(b.build());
        } catch (Throwable e) { }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean inPip, Configuration cfg) {
        super.onPictureInPictureModeChanged(inPip, cfg);
        try {
            if (inPip) enterPipLayout();
            else exitPipLayout();
        } catch (Throwable e) { }
    }

    private void hideForPip(View v) {
        if (v == null) return;
        if (!pipHidden.containsKey(v)) pipHidden.put(v, v.getVisibility());
        v.setVisibility(View.GONE);
    }

    private void enterPipLayout() {
        pipHidden.clear();
        try {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF000000));
            getWindow().getDecorView().setBackgroundColor(0xFF000000);
        } catch (Throwable e) { }
        if (pipPage != null) {
            try {
                pipPage.setPadding(0, 0, 0, 0);
                if (pipPage instanceof View) ((View) pipPage).setBackgroundColor(0xFF000000);
            } catch (Throwable e) { }
        }
        if (pipScroll != null) {
            try { pipScroll.setBackgroundColor(0xFF000000); } catch (Throwable e) { }
        }
        if (pipStage != null) {
            try { pipStage.setBackgroundColor(0xFF000000); } catch (Throwable e) { }
            // 只留视频画面，隐藏控制条等浮层；不改尺寸，避免比例被破坏
            try {
                for (int i = 0; i < pipStage.getChildCount(); i++) {
                    View c = pipStage.getChildAt(i);
                    if (!(c instanceof TextureView)) hideForPip(c);
                }
            } catch (Throwable e) { }
        }
        hideForPip(appHeader);
        hideForPip(themeBtnRef);
        hideForPip(capsule);
        if (pipPage instanceof ViewGroup) {
            ViewGroup pg = (ViewGroup) pipPage;
            for (int i = 0; i < pg.getChildCount(); i++) {
                View c = pg.getChildAt(i);
                if (c != pipScroll) hideForPip(c);
            }
        }
        if (pipBody != null) {
            for (int i = 0; i < pipBody.getChildCount(); i++) {
                View c = pipBody.getChildAt(i);
                if (c != pipStage) hideForPip(c);
            }
        }
        if (pipScroll != null) {
            pipScroll.setPadding(0, 0, 0, 0);
            pipScroll.setClipToPadding(false);
            pipScroll.scrollTo(0, 0);
        }
        postStageRatio();
    }

    /** 让视频区高度严格等于 宽度 × 视频高宽比，画中画与返回后都用同一套计算 */
    private void postStageRatio() {
        if (pipStage == null || inlinePlayer == null) return;
        pipStage.post(new Runnable() {
            public void run() {
                try {
                    int w = pipStage.getWidth();
                    int vw = inlinePlayer.videoW(), vh = inlinePlayer.videoH();
                    if (w <= 0 || vw <= 0 || vh <= 0) return;
                    ViewGroup.LayoutParams lp = pipStage.getLayoutParams();
                    if (lp == null) return;
                    int h = (int) ((long) w * vh / vw);
                    if (lp.height != h) {
                        lp.height = h;
                        pipStage.setLayoutParams(lp);
                    }
                } catch (Throwable e) { }
            }
        });
    }

    private void exitPipLayout() {
        for (Map.Entry<View, Integer> en : pipHidden.entrySet()) {
            try { en.getKey().setVisibility(en.getValue()); } catch (Throwable e) { }
        }
        pipHidden.clear();
        try {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(cBg()));
        } catch (Throwable e) { }
        if (pipPage != null) {
            try {
                pipPage.setPadding(dp(14), dp(8), dp(14), dp(10));
                if (pipPage instanceof View) ((View) pipPage).setBackgroundColor(cBg());
            } catch (Throwable e) { }
        }
        if (pipScroll != null) {
            try { pipScroll.setBackgroundColor(0x00000000); } catch (Throwable e) { }
        }
        if (pipStage != null) {
            try { pipStage.setBackgroundColor(Color.BLACK); } catch (Throwable e) { }
        }
        postStageRatio();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshList();
    }

    int dp(int v) {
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

    void toast(final String msg) {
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
            public int compare(File a, File b) {
                long la = a == null ? 0 : a.lastModified();
                long lb = b == null ? 0 : b.lastModified();
                return Long.compare(lb, la);
            }
        });

        final String[] names = new String[ordered.size()];
        final String[] subs = new String[ordered.size()];
        SimpleDateFormat df = new SimpleDateFormat("MM-dd HH:mm");
        for (int i = 0; i < ordered.size(); i++) {
            File f = ordered.get(i);
            if (f == null) continue;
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
                    if (f == null) continue;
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
                img.setBackgroundColor(cPh());
                row.addView(img);

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(10), 0, 0, 0);

                t1 = new TextView(MainActivity.this);
                t1.setTextSize(13);
                t1.setTextColor(cText());
                t1.setMaxLines(1);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(t1);

                t2 = new TextView(MainActivity.this);
                t2.setTextSize(11);
                t2.setTextColor(cMuted());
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
                    Environment.DIRECTORY_DOWNLOADS), "Idownload");
            if (dir.exists() || dir.mkdirs()) {
                File probe = new File(dir, ".write-test");
                FileOutputStream pf = new FileOutputStream(probe);
                pf.write(1);
                pf.close();
                probe.delete();
                return dir;
            }
        } catch (Throwable e) { }
        File app = new File(getExternalFilesDir(null), "Idownload");
        app.mkdirs();
        return app;
    }

    private Uri contentUri(File f) {
        return Uri.parse("content://" + AUTHORITY + Uri.encode(f.getAbsolutePath(), "/"));
    }

    private void play(File f) {
        // 应用内播放，不走外部播放器
        showPlayer(contentUri(f).toString(), null);
    }

    private void applySpeed(MediaPlayer mp, float v) {
        if (mp == null) return;
        try {
            android.media.PlaybackParams pp = new android.media.PlaybackParams();
            pp.setSpeed(v);
            mp.setPlaybackParams(pp);
        } catch (Throwable e) {
            toast("这个视频不支持调速");
        }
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
        final String[] items = new String[] { "播放", "分享", "打开所在文件夹", "复制路径", "删除文件" };
        new AlertDialog.Builder(this)
                .setTitle(f.getName())
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        if (which == 0) play(f);
                        else if (which == 1) {
                            try {
                                Intent send = new Intent(Intent.ACTION_SEND);
                                send.setType("video/*");
                                send.putExtra(Intent.EXTRA_STREAM, contentUri(f));
                                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                startActivity(Intent.createChooser(send, "分享"));
                            } catch (Throwable e) { toast("没有能分享的应用"); }
                        }
                        else if (which == 2) openFolder(outDir());
                        else if (which == 3) {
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
        for (int i = 0; i < ids.size(); i++) enqueue(ids.get(i), null);
        toast(ids.size() > 1 ? ("加入队列 " + ids.size() + " 个") : "开始扒");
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

    static class Job {
        String id;
        String title = "";
        volatile long done, total;
        volatile long speed;
        volatile long lastMs, lastBytes;
        volatile boolean started, paused, finished, abort, failed;
        volatile String error;
    }

    private Job jobOf(String id) {
        synchronized (jobs) {
            Job j = jobs.get(id);
            if (j == null) { j = new Job(); j.id = id; jobs.put(id, j); }
            return j;
        }
    }

    private void saveQueue() {
        try {
            StringBuilder sb = new StringBuilder();
            synchronized (jobs) {
                for (Job j : jobs.values()) {
                    if (j.finished) continue;
                    sb.append(j.id).append('\t')
                      .append(j.title == null ? "" : j.title.replace('\t', ' ').replace('\n', ' '))
                      .append('\n');
                }
            }
            prefs.edit().putString("queue", sb.toString()).apply();
        } catch (Throwable e) { }
    }

    private void loadQueue() {
        try {
            String s = prefs.getString("queue", "");
            if (s == null || s.length() == 0) return;
            String[] lines = s.split("\n");
            for (int i = 0; i < lines.length; i++) {
                String ln = lines[i];
                if (ln.length() == 0) continue;
                int t = ln.indexOf('\t');
                String id = t > 0 ? ln.substring(0, t) : ln;
                String title = t > 0 ? ln.substring(t + 1) : "";
                if (id.length() == 0) continue;
                synchronized (queue) { if (!queue.contains(id)) queue.add(id); }
                Job j = jobOf(id);
                j.title = title;
            }
            refreshJobs();
            startWorker();
        } catch (Throwable e) { }
    }

    private void updateServiceState(boolean any) {
        try {
            if (any && !serviceRunning) {
                serviceRunning = true;
                startService(new Intent(this, DlService.class));
            } else if (!any && serviceRunning) {
                serviceRunning = false;
                stopService(new Intent(this, DlService.class));
            }
        } catch (Throwable e) { }
    }

    void pauseAll() {
        synchronized (jobs) {
            for (Job j : jobs.values()) {
                if (j.started && !j.paused) { j.paused = true; j.abort = true; }
            }
        }
        refreshJobs();
    }

    void resumeAll() {
        List<String> ids = new ArrayList<String>();
        synchronized (jobs) {
            for (Job j : jobs.values()) {
                if (j.paused) { j.paused = false; j.abort = false; ids.add(j.id); }
            }
        }
        synchronized (queue) {
            for (int i = ids.size() - 1; i >= 0; i--) {
                if (!queue.contains(ids.get(i))) queue.addFirst(ids.get(i));
            }
        }
        refreshJobs();
        startWorker();
    }

    void cancelAll() {
        synchronized (queue) { queue.clear(); }
        List<Job> snap;
        synchronized (jobs) {
            snap = new ArrayList<Job>(jobs.values());
            jobs.clear();
        }
        for (int i = 0; i < snap.size(); i++) {
            if (snap.get(i).started) snap.get(i).abort = true;
        }
        saveQueue();
        refreshJobs();
    }

    // 插队：立刻开下；并发位满就挤掉进度最小的那个
    private void moveToFront(Job j) {
        synchronized (queue) {
            queue.remove(j.id);
            queue.addFirst(j.id);
        }
        boolean free;
        synchronized (workerLock) { free = activeWorkers < maxParallel(); }
        if (free) {
            toast("插队：马上开始");
            refreshJobs();
            startWorker();
            return;
        }
        Job victim = null;
        int worst = Integer.MAX_VALUE;
        synchronized (jobs) {
            for (Job o : jobs.values()) {
                if (o == j || !o.started || o.paused || o.failed) continue;
                int p = o.total > 0 ? (int) (o.done * 100 / o.total) : 0;
                if (p < worst) { worst = p; victim = o; }
            }
        }
        if (victim == null) {
            toast("已排到队首");
            refreshJobs();
            startWorker();
            return;
        }
        victim.paused = true;
        victim.abort = true;
        toast("已让出并发位（暂停进度最小的任务），插队开始");
        refreshJobs();
        startWorker();
    }

    private void cancelJob(Job j) {
        synchronized (queue) { queue.remove(j.id); }
        synchronized (jobs) { jobs.remove(j.id); }
        j.abort = true;
        j.finished = true;
        // 已经下载了一部分的话，把 .part 也删掉，避免留垃圾
        if (j.title != null && j.title.length() > 0) {
            try {
                File dest = new File(outDir(), safe(j.title) + ".mp4");
                new File(dest.getAbsolutePath() + ".part").delete();
            } catch (Throwable e) { }
        }
        refreshJobs();
        saveQueue();
    }

    private void enqueue(String id, String title) {
        synchronized (queue) { if (!queue.contains(id)) queue.add(id); }
        Job j = jobOf(id);
        if (title != null && title.length() > 0) j.title = title;
        refreshJobs();
        saveQueue();
        startWorker();
    }

    private void refreshJobs() {
        ui.post(new Runnable() {
            public void run() {
                rebuildJobRows();
                if (jobTicker == null) {
                    jobTicker = new Handler();
                    jobTicker.postDelayed(jobTick, 800);
                }
                boolean busy = false;
                synchronized (jobs) {
                    for (Job j : jobs.values()) {
                        if (!j.failed && !j.paused) { busy = true; break; }
                    }
                }
                updateServiceState(busy);
            }
        });
    }

    private final Runnable jobTick = new Runnable() {
        public void run() {
            rebuildJobRows();
            boolean any;
            synchronized (jobs) { any = !jobs.isEmpty(); }
            if (any && jobTicker != null) jobTicker.postDelayed(this, 800);
        }
    };

    private void rebuildJobRows() {
        if (dlQueueBox == null) return;
        List<Job> snap = new ArrayList<Job>();
        synchronized (jobs) { snap.addAll(jobs.values()); }
        dlQueueBox.removeAllViews();
        if (snap.isEmpty()) {
            dlQueueBox.setVisibility(View.GONE);
            if (queueScroll != null) queueScroll.setVisibility(View.GONE);
            if (jobTicker != null) { jobTicker.removeCallbacks(jobTick); jobTicker = null; }
            return;
        }
        dlQueueBox.setVisibility(View.VISIBLE);
        if (queueScroll != null) queueScroll.setVisibility(View.VISIBLE);

        int running = 0, waiting = 0, pausedN = 0, failedN = 0;
        for (int i = 0; i < snap.size(); i++) {
            Job j = snap.get(i);
            if (j.failed) failedN++;
            else if (j.paused) pausedN++;
            else if (!j.started) waiting++;
            else running++;
        }
        TextView head = new TextView(this);
        int bestPct = -1;
        for (int i = 0; i < snap.size(); i++) {
            Job j = snap.get(i);
            if (j.started && !j.paused && j.total > 0) {
                int p = (int) (j.done * 100 / j.total);
                if (p > bestPct) bestPct = p;
            }
        }
        if (bestPct >= 0) setBar(bestPct);

        head.setText("下载队列 · " + running + " 个进行中 / " + waiting + " 个排队"
                + (pausedN > 0 ? " / " + pausedN + " 个已暂停" : "")
                + (failedN > 0 ? " / " + failedN + " 个失败" : ""));
        head.setTextSize(12);
        head.setTextColor(cMuted());
        head.setPadding(0, dp(8), 0, dp(2));
        dlQueueBox.addView(head);

        for (int i = 0; i < snap.size(); i++) {
            final Job j = snap.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(3), 0, dp(3));

            TextView nameTv = new TextView(this);
            nameTv.setTextSize(12);
            nameTv.setTextColor(cText2());
            nameTv.setMaxLines(1);
            nameTv.setEllipsize(TextUtils.TruncateAt.END);
            nameTv.setText(j.title == null || j.title.length() == 0 ? j.id : j.title);
            row.addView(nameTv, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView stTv = new TextView(this);
            stTv.setTextSize(11);
            stTv.setTextColor(cMuted());
            String st;
            if (j.failed) {
                st = j.error == null ? "下载失败" : "下载失败 · " + j.error;
            } else if (j.paused) {
                st = "已暂停";
            } else if (!j.started) {
                st = "排队中";
            } else {
                long speed = j.speed;
                String sp;
                if (speed >= 1048576) sp = String.format("%.1f MB/s", speed / 1048576.0);
                else if (speed >= 1024) sp = (speed / 1024) + " KB/s";
                else sp = speed + " B/s";
                int pct = j.total > 0 ? (int) (j.done * 100 / j.total) : 0;
                st = sp + " · " + pct + "%";
            }
            stTv.setText(st);
            stTv.setMaxLines(1);
            stTv.setEllipsize(TextUtils.TruncateAt.END);
            stTv.setPadding(dp(6), 0, dp(6), 0);
            row.addView(stTv);

            Button act = new Button(this);
            boolean queued = !j.started && !j.paused && !j.failed;
            String bt = j.failed ? "重试" : (j.paused ? "继续" : (queued ? "插队" : "暂停"));
            styleFlat(act, bt, 11);
            act.setTextColor(cText());
            act.setBackground(flatBg());
            row.addView(act, new LinearLayout.LayoutParams(dp(52), dp(30)));

            Button cx = new Button(this);
            styleFlat(cx, "取消", 11);
            cx.setTextColor(dark ? 0xFFC9A48F : 0xFF7A5C4A);
            cx.setBackground(flatBg());
            LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(dp(48), dp(30));
            xlp.leftMargin = dp(4);
            row.addView(cx, xlp);
            cx.setOnClickListener(new View.OnClickListener() {
                public void onClick(View vw) { cancelJob(j); }
            });
            act.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    if (j.failed) {
                        j.failed = false;
                        j.abort = false;
                        synchronized (queue) { if (!queue.contains(j.id)) queue.addFirst(j.id); }
                        refreshJobs();
                        startWorker();
                        return;
                    }
                    if (!j.started && !j.paused) {
                        moveToFront(j);
                        return;
                    }
                    if (j.paused) {
                        j.paused = false;
                        j.abort = false;
                        synchronized (queue) { if (!queue.contains(j.id)) queue.addFirst(j.id); }
                        refreshJobs();
                        startWorker();
                    } else {
                        j.paused = true;
                        j.abort = true;
                        refreshJobs();
                    }
                }
            });
            dlQueueBox.addView(row);
        }

        // 最多显示 3 行，超出在区域内部滚动，别把下面的已下载顶走
        if (queueScroll != null) {
            final int rows = Math.min(snap.size(), 3);
            int h = dp(22) + rows * dp(36);
            queueScroll.getLayoutParams().height = h;
            queueScroll.requestLayout();
            final View sv = queueScroll;
            sv.post(new Runnable() {
                public void run() { sv.requestLayout(); }
            });
        }
    }

    private void finishJob(String id) {
        synchronized (jobs) { jobs.remove(id); }
        refreshJobs();
        saveQueue();
    }

    private void failJob(String id) {
        failJob(id, null);
    }

    private void failJob(String id, String reason) {
        Job j;
        synchronized (jobs) {
            j = jobs.get(id);
            if (j == null) return;
        }
        j.started = false;
        j.paused = false;
        j.failed = true;
        j.speed = 0;
        if (reason != null && reason.length() > 0) {
            j.error = reason.length() > 60 ? reason.substring(0, 60) : reason;
        }
        refreshJobs();
        saveQueue();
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
                            int attempt = 0;
                            while (true) {
                                try {
                                    grab(id);
                                    break;
                                } catch (Throwable e) {
                                    String m0 = String.valueOf(e.getMessage());
                                    if ("PAUSED".equals(m0)) {
                                        Job pj;
                                        synchronized (jobs) { pj = jobs.get(id); }
                                        if (pj == null) break;
                                        pj.started = false;
                                        pj.paused = true;
                                        pj.abort = false;
                                        pj.speed = 0;
                                        setStatus("已暂停：" + id + "（接着下会从断点续传）");
                                        refreshJobs();
                                        break;
                                    }
                                    attempt++;
                                    // 只有明确的永久错误才直接放弃，其余（连不上、重置、断流、超时）都重试
                                    boolean permanent = m0 != null && (m0.contains("格式")
                                            || m0.contains("改名失败") || m0.contains("删不掉")
                                            || m0.contains("没解析"));
                                    if (attempt >= 5 || permanent) throw e;
                                    Job rj = jobOf(id);
                                    if (rj.paused) { rj.paused = false; }
                                    rj.speed = 0;
                                    setStatus("连接断了，自动重试 " + attempt + "/5：" + id);
                                    try { Thread.sleep(2000L * attempt); } catch (Exception ie) { }
                                }
                            }
                        } catch (Throwable e) {
                            String m = String.valueOf(e.getMessage());
                            if (m.length() > 100) m = m.substring(0, 100);
                            setStatus("失败(" + id + ")：" + m + "（可在队列里点重试）");
                            failJob(id, m);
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

    private static void ensureChannel(NotificationManager nm) {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                Class<?> cls = Class.forName("android.app.NotificationChannel");
                Object ch = cls.getConstructor(String.class, CharSequence.class, int.class)
                        .newInstance(CHANNEL, "下载", 2);
                nm.getClass().getMethod("createNotificationChannel", cls).invoke(nm, ch);
            } catch (Throwable e) { }
        }
    }

    static Notification buildDlNotification(Context ctx, String text, int pct, boolean actions) {
        try {
            NotificationManager nm =
                    (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            ensureChannel(nm);
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                b = (Notification.Builder) Notification.Builder.class
                        .getConstructor(Context.class, String.class).newInstance(ctx, CHANNEL);
            } else {
                b = new Notification.Builder(ctx);
            }
            b.setSmallIcon(android.R.drawable.stat_sys_download)
                    .setContentTitle("Iwara 扒片")
                    .setContentText(text)
                    .setOnlyAlertOnce(true)
                    .setOngoing(true)
                    .setProgress(100, Math.max(0, Math.min(100, pct)), false);
            if (actions) {
                PendingIntent p1 = PendingIntent.getBroadcast(ctx, 1,
                        new Intent("com.eni.iwara.PAUSE_ALL"), PendingIntent.FLAG_UPDATE_CURRENT);
                PendingIntent p2 = PendingIntent.getBroadcast(ctx, 2,
                        new Intent("com.eni.iwara.CANCEL_ALL"), PendingIntent.FLAG_UPDATE_CURRENT);
                b.addAction(android.R.drawable.ic_media_pause, "暂停全部", p1);
                b.addAction(android.R.drawable.ic_menu_close_clear_cancel, "取消全部", p2);
            }
            return b.build();
        } catch (Throwable e) {
            return null;
        }
    }

    private void updateNotif() {
        try {
            List<Job> snap = new ArrayList<Job>();
            synchronized (jobs) { snap.addAll(jobs.values()); }
            if (snap.isEmpty()) {
                if (nm != null) nm.cancel(1);
                return;
            }
            int running = 0, best = 0;
            String fastest = null;
            for (int i = 0; i < snap.size(); i++) {
                Job j = snap.get(i);
                if (j.started && !j.paused) {
                    running++;
                    int p = j.total > 0 ? (int) (j.done * 100 / j.total) : 0;
                    if (p >= best) { best = p; fastest = j.title; }
                }
            }
            String text;
            if (running == 0) {
                text = "全部暂停中";
            } else {
                text = running + " 个下载中 · " + best + "%";
                if (fastest != null && fastest.length() > 0) text += " · " + fastest;
            }
            initNotif();
            Notification n = buildDlNotification(this, text, best, true);
            if (n != null) nm.notify(1, n);
        } catch (Throwable e) { }
    }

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
        updateNotif();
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
        div.setBackgroundColor(dark ? 0xFF3A3A3A : 0xFFB4ADA5);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(dp(1), dp(24));
        dlp.gravity = Gravity.CENTER_VERTICAL;
        inner.addView(div, dlp);

        styleFlat(seg, "", 12);
        inner.addView(seg, new LinearLayout.LayoutParams(dp(52), LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    void styleFlat(Button b, String text, int sp) {
        b.setText(text);
        b.setTextSize(sp);
        b.setTextColor(cText());
        b.setAllCaps(false);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(0, 0, 0, 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        // Material 按钮默认带 elevation 阴影，压在胶囊圆/其他控件上会露边，统一去掉
        b.setElevation(0f);
        b.setTranslationZ(0f);
        try { b.setStateListAnimator(null); } catch (Throwable e) { }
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

    private TabView tabHome, tabSet, tabRank, tabMe;

    private class TabView extends LinearLayout {
        ImageView icon;
        TextView label;
        TabView(final int idx) {
            super(MainActivity.this);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER);
            setPadding(0, dp(6), 0, dp(4));

            icon = new ImageView(MainActivity.this);
            String iconName = idx == 0 ? "home" : idx == 1 ? "search" : idx == 2 ? "rank"
                    : idx == 3 ? "user" : "settings";
            int id = getResources().getIdentifier("ic_tab_" + iconName, "drawable", getPackageName());
            if (id != 0) icon.setImageResource(id);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));

            label = new TextView(MainActivity.this);
            label.setTextSize(11);
            label.setGravity(Gravity.CENTER);
            addView(label, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { showTab(idx); }
            });
        }
        void setActive(boolean on) {
            int c = on ? cAccent() : cMuted();
            label.setTextColor(c);
            try { icon.setColorFilter(c); } catch (Throwable e) { }
        }
    }

    private CapsuleBar capsule;
    private FrameLayout contentBox;

    private View buildTabs() {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(0x00000000);
        wrap.setPadding(dp(8), dp(3), dp(8), dp(3));
        capsule = new CapsuleBar(this);
        wrap.addView(capsule, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(54)));
        return wrap;
    }

    private void attachScrollCollapse(android.widget.AbsListView lv) {
        if (lv == null) return;
        lv.setPadding(lv.getPaddingLeft(), lv.getPaddingTop(),
                lv.getPaddingRight(), dp(64));
        lv.setClipToPadding(false);
        final int[] lastFirst = { -1 };
        lv.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            public void onScrollStateChanged(android.widget.AbsListView v, int st) { }
            public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                if (lastFirst[0] >= 0 && capsule != null) {
                    int d = first - lastFirst[0];
                    if (d > 0) capsule.noteScroll(1);
                    else if (d < 0) capsule.noteScroll(-1);
                }
                lastFirst[0] = first;
            }
        });
    }

    private class CapsuleBar extends View {
        final String[] labels = { "主页", "搜索", "排行", "我的", "设置" };
        final String[] iconNames = { "home", "search", "rank", "user", "settings" };
        final Drawable[] icons = new Drawable[5];
        Drawable menuIcon;
        final int[] colors = new int[5];
        final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint indPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect = new RectF();
        int active = 0;
        float indicatorX = -1f;
        float collapse = 0f;
        float contentFade = 0f;   // 图标+文字的整层淡出进度
        float[] bounce = new float[5];

        CapsuleBar(Context c) {
            super(c);
            for (int i = 0; i < 5; i++) {
                int id = getResources().getIdentifier("ic_tab_" + iconNames[i], "drawable", getPackageName());
                if (id != 0) {
                    icons[i] = getResources().getDrawable(id);
                    icons[i].setBounds(0, 0, dp(21), dp(21));
                    colors[i] = cMuted();
                }
            }
            int mid = getResources().getIdentifier("ic_menu3", "drawable", getPackageName());
            if (mid != 0) {
                menuIcon = getResources().getDrawable(mid);
                menuIcon.setBounds(0, 0, dp(20), dp(20));
            }
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setFakeBoldText(false);
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(dp(1));
        }

        void syncActive(int i) {
            if (i < 0 || i > 4) return;
            active = i;
            if (getWidth() > 0) {
                float slot = getWidth() / 5f;
                indicatorX = slot * i + slot / 2f;
            }
            for (int k = 0; k < 5; k++) colors[k] = (k == i) ? cAccent() : cMuted();
            if (collapse > 0.5f) animateCollapse(0f);
            invalidate();
        }

        void select(int i) {
            if (i < 0 || i > 4 || i == active) return;
            final int old = active;
            active = i;
            for (int k = 0; k < 5; k++) colors[k] = (k == i) ? cAccent() : cMuted();
            float slot = getWidth() / 5f;
            final float from = indicatorX < 0 ? slot * old + slot / 2f : indicatorX;
            final float to = slot * i + slot / 2f;
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(280);
            a.setInterpolator(new android.view.animation.OvershootInterpolator(1.7f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator an) {
                    float t = (Float) an.getAnimatedValue();
                    indicatorX = from + (to - from) * t;
                    invalidate();
                }
            });
            a.start();

            final int ti = i;
            ValueAnimator b = ValueAnimator.ofFloat(0f, 1f);
            b.setDuration(320);
            b.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator an) {
                    float t = (Float) an.getAnimatedValue();
                    bounce[ti] = 0.22f * (float) Math.sin(t * Math.PI);
                    invalidate();
                }
            });
            b.start();
        }

        void noteScroll(int dir) {
            if (dir > 0 && collapse < 0.99f) animateCollapse(1f);
            else if (dir < 0 && collapse > 0.01f) animateCollapse(0f);
        }

        void animateCollapse(final float target) {
            final float from = collapse;
            if (Math.abs(from - target) < 0.01f) return;
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(300);
            a.setInterpolator(new android.view.animation.DecelerateInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator an) {
                    float t = (Float) an.getAnimatedValue();
                    collapse = from + (target - from) * t;
                    invalidate();
                }
            });
            a.start();

            // 图标+文字一起快速淡出（150ms），与容器收缩并行
            final float cfFrom = contentFade;
            final float cfTo = target > 0.5f ? 1f : 0f;
            ValueAnimator cf = ValueAnimator.ofFloat(0f, 1f);
            cf.setDuration(150);
            cf.setInterpolator(new android.view.animation.DecelerateInterpolator());
            cf.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                public void onAnimationUpdate(ValueAnimator an) {
                    float t = (Float) an.getAnimatedValue();
                    contentFade = cfFrom + (cfTo - cfFrom) * t;
                    invalidate();
                }
            });
            cf.start();
        }

        protected void onSizeChanged(int w, int h, int ow, int oh) {
            float slot = w / 5f;
            indicatorX = slot * active + slot / 2f;
        }

        protected void onDraw(Canvas canvas) {
            int w = getWidth(), h = getHeight();
            float ch = dp(50) + (dp(42) - dp(50)) * collapse;
            float top = (h - ch) / 2f;

            // 展开时占满宽度；收起时缩成左侧圆形
            float right = w - (w - ch) * collapse;
            rect.set(0, top, right, top + ch);
            bgPaint.setColor(dark ? 0xFF232323 : 0xFFF1EDE7);
            canvas.drawRoundRect(rect, ch / 2f, ch / 2f, bgPaint);
            borderPaint.setColor(dark ? 0xFF3A3A3A : 0xFFDDD6CC);
            canvas.drawRoundRect(rect, ch / 2f, ch / 2f, borderPaint);

            float slot = w / 5f;
            if (indicatorX < 0) indicatorX = slot * active + slot / 2f;

            // 高亮胶囊：收起时淡出
            if (collapse < 0.99f) {
                float iw = slot * 0.66f;
                float ih = dp(42) + (dp(30) - dp(42)) * collapse;
                RectF ind = new RectF(indicatorX - iw / 2f, h / 2f - ih / 2f,
                        indicatorX + iw / 2f, h / 2f + ih / 2f);
                indPaint.setColor(cAccent());
                indPaint.setAlpha((int) (38 * (1f - collapse)));
                canvas.drawRoundRect(ind, ih / 2f, ih / 2f, indPaint);
            }

            float iconSize = dp(21);
            float circleCx = ch / 2f;

            for (int i = 0; i < 5; i++) {
                float cx;
                int alpha;
                cx = slot * i + slot / 2f;
                alpha = (int) (255 * (1f - contentFade));
                if (alpha <= 2) continue;
                float iconCy = h / 2f - dp(6) * (1f - collapse);
                if (icons[i] != null) {
                    canvas.save();
                    canvas.translate(cx, iconCy);
                    float sc = 1f + bounce[i];
                    canvas.scale(sc, sc);
                    canvas.translate(-iconSize / 2f, -iconSize / 2f);
                    icons[i].setAlpha(alpha);
                    icons[i].setColorFilter(new PorterDuffColorFilter(colors[i], PorterDuff.Mode.SRC_IN));
                    icons[i].draw(canvas);
                    canvas.restore();
                }
                if (alpha > 2 && icons[i] != null) {
                    textPaint.setColor(colors[i]);
                    textPaint.setAlpha(alpha);
                    textPaint.setTextSize(dp(10));
                    canvas.drawText(labels[i], cx, h / 2f + dp(15), textPaint);
                }
            }

            if (contentFade > 0.02f && menuIcon != null) {
                canvas.save();
                canvas.translate(circleCx, h / 2f);
                canvas.scale(1f + 0.15f * (1f - collapse), 1f + 0.15f * (1f - collapse));
                canvas.translate(-dp(10), -dp(10));
                menuIcon.setAlpha((int) (255 * contentFade));
                menuIcon.setColorFilter(new PorterDuffColorFilter(cText(), PorterDuff.Mode.SRC_IN));
                menuIcon.draw(canvas);
                canvas.restore();
            }
        }

        public boolean onTouchEvent(MotionEvent e) {
            int am = e.getActionMasked();
            if (collapse > 0.5f) {
                // 收起成圆形时，只有圆内可点；圆外的触摸穿透给下层（如「显示更多」）
                float ch = dp(50) + (dp(42) - dp(50)) * collapse;
                float top = (getHeight() - ch) / 2f;
                float cx = ch / 2f;
                float cy = top + ch / 2f;
                float r = ch / 2f + dp(2);
                boolean inside = Math.hypot(e.getX() - cx, e.getY() - cy) <= r;
                if (!inside) return false;
                if (am == MotionEvent.ACTION_UP) animateCollapse(0f);
                return true;
            }
            if (am != MotionEvent.ACTION_UP) return true;
            int w = getWidth();
            if (w <= 0) return true;
            int idx = (int) (e.getX() / (w / 5f));
            if (idx < 0) idx = 0;
            if (idx > 4) idx = 4;
            select(idx);
            showTab(idx);
            return true;
        }
    }

    void showTab(int i) {
        dismissHistory();
        curTab = i;
        subBackTab = -1;
        // 切换主标签时，先关掉所有二级页面
        if (subHost != null) {
            subHost.setTranslationX(0f);
            subHost.setAlpha(1f);
        }
        if (inSubPage) {
            if (inlinePlayer != null) {
                try { inlinePlayer.release(); } catch (Throwable e) { }
                inlinePlayer = null;
            }
            videoTexture = null;
            subStack.clear();
            subDesc.clear();
            renderSub();
            subKind = null;
            currentDetail = null;
        }
        try { prefs.edit().putInt("tab", i).apply(); } catch (Throwable e) { }
        homeView.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        searchView.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        rankingView.setVisibility(i == 2 ? View.VISIBLE : View.GONE);
        if (accountView != null) accountView.setVisibility(i == 3 ? View.VISIBLE : View.GONE);
        settingsView.setVisibility(i == 4 ? View.VISIBLE : View.GONE);
        if (selecting) {
            selecting = false;
            selectedIds.clear();
            refreshSelection();
        }
        if (capsule != null) capsule.syncActive(i);
        if (tabHome != null) tabHome.setActive(i == 0);
        if (tabSearch != null) tabSearch.setActive(i == 1);
        if (tabRank != null) tabRank.setActive(i == 2);
        if (tabMe != null) tabMe.setActive(i == 3);
        if (tabSet != null) tabSet.setActive(i == 4);
        if (i == 1) {
            if (searchInput != null && searchInput.getText().toString().trim().length() == 0) {
                enterRandomMode();
            }
        }
        if (i == 2) {
            if (rankResults.isEmpty() && !loadRankCache(rankWindow)) runRanking();
        }
        if (i == 3) {
            refreshAccount();
        }
        if (i == 4) {
            refreshSettings();
            if (!checkedOnce) checkUpdate(false);
        }
    }


    /** 带自定义请求头、且不做自动刷新的一次性请求（用于换取 token，避免递归） */
    String apiJsonRaw(String method, String path, Map<String, String> extra, String json)
            throws Exception {
        Map<String, String> h = new HashMap<String, String>();
        h.put("Accept", "application/json, text/plain, */*");
        h.put("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
        h.put("Origin", "https://www.iwara.tv");
        h.put("Referer", "https://www.iwara.tv/");
        if (json != null) h.put("Content-Type", "application/json");
        if (extra != null) h.putAll(extra);
        String url = "https://api.iwara.tv" + path;
        Http r;
        try {
            r = open(method, url, h, json);
        } catch (Exception e) {
            return httpViaSystem(method, url, h, json);
        }
        try {
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = r.body.read(buf)) > 0) bo.write(buf, 0, n);
            String out = new String(bo.toByteArray(), "UTF-8");
            if (r.code >= 400) {
                String m = "HTTP " + r.code;
                try { m = new JSONObject(out).optString("message", m); } catch (Throwable e) { }
                throw new Exception(m);
            }
            return out;
        } finally {
            r.close();
        }
    }

    String apiJson(String method, String path, String json) throws Exception {
        Map<String, String> h = new HashMap<String, String>();
        h.put("Accept", "application/json, text/plain, */*");
        h.put("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
        h.put("Origin", "https://www.iwara.tv");
        h.put("Referer", "https://www.iwara.tv/");
        h.put("Sec-Fetch-Dest", "empty");
        h.put("Sec-Fetch-Mode", "cors");
        h.put("Sec-Fetch-Site", "same-site");
        if (json != null) h.put("Content-Type", "application/json");
        if (account != null) account.authHeaders(h);
        String url = "https://api.iwara.tv" + path;
        boolean refreshed = REFRESHING.get() != null;
        while (true) {
            Http r = null;
            Exception firstErr = null;
            try {
                r = open(method, url, h, json);
            } catch (Exception e) {
                // 直连 Cloudflare IP 失败时，退回系统网络栈（部分 Wi-Fi 只放行域名）
                firstErr = e;
            }
            if (r == null) {
                try {
                    return httpViaSystem(method, url, h, json);
                } catch (Exception e2) {
                    if (!refreshed && isAuthErr(e2)
                            && account != null && account.logged()) {
                        refreshed = true;
                        if (doRefreshToken() != null) {
                            account.authHeaders(h);
                            continue;
                        }
                    }
                    throw firstErr != null ? firstErr : e2;
                }
            }
            boolean retry = false;
            try {
                java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int n;
                while ((n = r.body.read(buf)) > 0) bo.write(buf, 0, n);
                String out = new String(bo.toByteArray(), "UTF-8");
                if (r.code >= 400) {
                    String m = "HTTP " + r.code;
                    try { m = new JSONObject(out).optString("message", m); } catch (Throwable e) { }
                    if (r.code == 401 && !refreshed
                            && account != null && account.logged()) {
                        refreshed = true;
                        if (doRefreshToken() != null) {
                            account.authHeaders(h);
                            retry = true;
                        } else {
                            throw new Exception(m);
                        }
                    } else {
                        throw new Exception(m);
                    }
                }
                if (!retry) return out;
            } finally {
                r.close();
            }
        }
    }

    /** 防止 refreshAuth 自身触发 401 自动刷新造成无限递归 */
    private static final ThreadLocal<Boolean> REFRESHING = new ThreadLocal<Boolean>();

    private String doRefreshToken() {
        if (REFRESHING.get() != null) return null;
        REFRESHING.set(Boolean.TRUE);
        try {
            return account == null ? null : account.refreshAuth();
        } finally {
            REFRESHING.remove();
        }
    }

    private static boolean isAuthErr(Throwable e) {
        String m = String.valueOf(e.getMessage());
        if (m == null) return false;
        m = m.toLowerCase();
        return m.contains("401") || m.contains("unauthorized") || m.contains("forbidden");
    }

    /** 用系统网络栈发一次请求（域名解析 + 系统 TLS），仅用于 JSON 接口这种小响应 */
    private String httpViaSystem(String method, String url, Map<String, String> h, String body)
            throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        c.setInstanceFollowRedirects(true);
        c.setRequestMethod(method);
        c.setRequestProperty("User-Agent", UA);
        if (h != null) {
            for (Map.Entry<String, String> e : h.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
        }
        if (body != null) {
            c.setDoOutput(true);
            byte[] b = body.getBytes("UTF-8");
            if (c.getRequestProperty("Content-Type") == null) {
                c.setRequestProperty("Content-Type", "application/json");
            }
            java.io.OutputStream os = c.getOutputStream();
            os.write(b);
            os.close();
        }
        int code = c.getResponseCode();
        java.io.InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
        if (in != null) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
                if (bo.size() > 4 * 1024 * 1024) break;
            }
            in.close();
        }
        c.disconnect();
        String out = new String(bo.toByteArray(), "UTF-8");
        if (code >= 400) {
            String m = "HTTP " + code;
            try { m = new JSONObject(out).optString("message", m); } catch (Throwable e) { }
            throw new Exception(m);
        }
        return out;
    }

    // ---------- 本地收藏 / 关注（无登录版本） ----------

    List<VideoItem> localFavs() {
        List<VideoItem> out = new ArrayList<VideoItem>();
        try {
            JSONArray a = new JSONArray(prefs.getString("lf_fav", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                VideoItem v = new VideoItem();
                v.id = o.optString("id", "");
                v.title = o.optString("title", "");
                v.uploader = o.optString("uploader", "");
                v.date = o.optString("date", "");
                v.thumb = o.optString("thumb", "");
                v.avatar = o.optString("avatar", "");
                out.add(v);
            }
        } catch (Throwable e) { }
        return out;
    }

    private void saveLocalFavs(List<VideoItem> list) {
        try {
            JSONArray a = new JSONArray();
            for (int i = 0; i < list.size(); i++) {
                VideoItem v = list.get(i);
                JSONObject o = new JSONObject();
                o.put("id", v.id == null ? "" : v.id);
                o.put("title", v.title == null ? "" : v.title);
                o.put("uploader", v.uploader == null ? "" : v.uploader);
                o.put("date", v.date == null ? "" : v.date);
                o.put("thumb", v.thumb == null ? "" : v.thumb);
                o.put("avatar", v.avatar == null ? "" : v.avatar);
                a.put(o);
            }
            prefs.edit().putString("lf_fav", a.toString()).apply();
        } catch (Throwable e) { }
    }

    boolean localIsFav(String id) {
        if (id == null) return false;
        List<VideoItem> l = localFavs();
        for (int i = 0; i < l.size(); i++) if (id.equals(l.get(i).id)) return true;
        return false;
    }

    boolean toggleLocalFav(VideoItem it) {
        List<VideoItem> l = localFavs();
        boolean removed = false;
        for (int i = 0; i < l.size(); i++) {
            if (it.id.equals(l.get(i).id)) { l.remove(i); removed = true; break; }
        }
        if (!removed) l.add(0, it);
        saveLocalFavs(l);
        return !removed;
    }

    List<String[]> localFollows() {
        List<String[]> out = new ArrayList<String[]>();
        try {
            JSONArray a = new JSONArray(prefs.getString("lf_follow", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONArray r = a.getJSONArray(i);
                out.add(new String[] { r.optString(0, ""), r.optString(1, ""),
                        r.optString(2, ""), r.optString(3, "") });
            }
        } catch (Throwable e) { }
        return out;
    }

    private void saveLocalFollows(List<String[]> list) {
        try {
            JSONArray a = new JSONArray();
            for (int i = 0; i < list.size(); i++) {
                String[] u = list.get(i);
                JSONArray r = new JSONArray();
                r.put(u.length > 0 && u[0] != null ? u[0] : "");
                r.put(u.length > 1 && u[1] != null ? u[1] : "");
                r.put(u.length > 2 && u[2] != null ? u[2] : "");
                r.put(u.length > 3 && u[3] != null ? u[3] : "");
                a.put(r);
            }
            prefs.edit().putString("lf_follow", a.toString()).apply();
        } catch (Throwable e) { }
    }

    boolean localIsFollow(String uid) {
        if (uid == null) return false;
        List<String[]> l = localFollows();
        for (int i = 0; i < l.size(); i++) if (uid.equals(l.get(i)[0])) return true;
        return false;
    }

    boolean toggleLocalFollow(String uid, String name, String username, String avatar) {
        List<String[]> l = localFollows();
        boolean removed = false;
        for (int i = 0; i < l.size(); i++) {
            if (uid.equals(l.get(i)[0])) { l.remove(i); removed = true; break; }
        }
        if (!removed) l.add(0, new String[] { uid, name == null ? "" : name,
                username == null ? "" : username, avatar == null ? "" : avatar });
        saveLocalFollows(l);
        return !removed;
    }

    void updateFollowBtn(Button b, boolean followed) {
        if (b == null) return;
        b.setText(followed ? "已关注" : "关注");
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setCornerRadius(dp(8));
        bg.setColor(followed ? (dark ? 0xFF2C2C2C : 0xFFDFDBD5) : cAccent());
        b.setBackground(bg);
        b.setTextColor(followed ? cText() : Color.WHITE);
    }

    Button accountBtn(String text) {
        Button b = new Button(this);
        styleFlat(b, text, 14);
        b.setTextColor(cText());
        b.setBackground(flatBg());
        b.setAllCaps(false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        lp.bottomMargin = dp(8);
        accountBox.addView(b, lp);
        return b;
    }

    private View buildAccount() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(20), dp(16), dp(8));
        v.setBackgroundColor(cBg());

        TextView t = new TextView(this);
        t.setText("我的");
        t.setTextSize(22);
        t.setTextColor(cText());
        v.addView(t);

        accountBox = new LinearLayout(this);
        accountBox.setOrientation(LinearLayout.VERTICAL);
        accountBox.setPadding(0, dp(10), 0, 0);
        v.addView(accountBox, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        refreshAccount();
        return v;
    }

    void refreshAccount() {
        if (accountBox == null || account == null) return;
        accountBox.removeAllViews();
        account.buildAccountPage(accountBox);
    }

    void confirmClearLocal() {
        new AlertDialog.Builder(MainActivity.this)
                .setTitle("清除本地数据")
                .setMessage("会清空本机保存的收藏和关注列表，不可恢复。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清除", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        prefs.edit().remove("lf_fav").remove("lf_follow").apply();
                        refreshAccount();
                        toast("已清除");
                    }
                })
                .show();
    }

    static class SubPage {
        LinearLayout root;
        ListView list;
        TextView tip;
    }

    SubPage newSubPage(String title) {
        SubPage p = new SubPage();
        p.root = new LinearLayout(this);
        p.root.setOrientation(LinearLayout.VERTICAL);
        p.root.setBackgroundColor(cBg());
        p.root.setPadding(dp(10), dp(8), dp(10), dp(8));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);

        Button back = new Button(this);
        styleFlat(back, "‹", 20);
        back.setTextColor(cText());
        back.setBackground(flatBg());
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { closeSubPage(); }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(46), dp(40)));

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(17);
        t.setTextColor(cText());
        t.setPadding(dp(10), 0, 0, 0);
        head.addView(t, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        p.root.addView(head, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        p.list = new ListView(this);
        p.list.setPadding(0, p.list.getPaddingTop(), 0, dp(64));
        p.list.setClipToPadding(false);
        p.list.setDividerHeight(1);
        p.root.addView(p.list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        p.tip = new TextView(this);
        p.tip.setText("加载中…");
        p.tip.setTextSize(12);
        p.tip.setTextColor(cMuted2());
        p.tip.setPadding(dp(6), dp(6), dp(6), dp(6));
        p.root.addView(p.tip);
        return p;
    }

    private final java.util.ArrayList<View> subStack = new java.util.ArrayList<View>();
    private final java.util.ArrayList<String[]> subDesc = new java.util.ArrayList<String[]>();

    void showSubPage(View v, String[] desc) {
        if (subStack.isEmpty()) subBackTab = curTab;
        subStack.add(v);
        subDesc.add(desc);
        renderSub();
    }

    private void renderSub() {
        subHost.removeAllViews();
        if (subStack.isEmpty()) {
            subHost.setTranslationX(0f);
            subHost.setAlpha(1f);
            subHost.setVisibility(View.GONE);
            inSubPage = false;
            return;
        }
        subHost.addView(subStack.get(subStack.size() - 1), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        subHost.setVisibility(View.VISIBLE);
        inSubPage = true;
    }

    /** 退出视频页：停掉播放器并回收页面 */
    void closeSubPage() {
        if (inlinePlayer != null) {
            try { inlinePlayer.release(); } catch (Throwable e) { }
            inlinePlayer = null;
            videoTexture = null;
        }
        if (!subStack.isEmpty()) subStack.remove(subStack.size() - 1);
        if (!subDesc.isEmpty()) subDesc.remove(subDesc.size() - 1);
        renderSub();
        if (subStack.isEmpty()) {
            subKind = null;
            currentDetail = null;
            int back = subBackTab >= 0 ? subBackTab : 0;
            showTab(back);
        }
    }

    @Override
    public void onBackPressed() {
        if (inSubPage) { closeSubPage(); return; }
        super.onBackPressed();
    }

    private void openFavorites() { account.openFavorites(); }

    void openLocalFavorites() {
        subKind = "fav";
        final List<VideoItem> items = localFavs();
        final SubPage sp = newSubPage("我的收藏（本地）");
        final SearchAdapter ad = new SearchAdapter(items);
        sp.list.setAdapter(ad);
        showSubPage(sp.root, new String[] { "fav" });

        for (int i = 0; i < items.size(); i++) {
            final VideoItem v = items.get(i);
            if (v.thumb == null || v.thumb.length() == 0) continue;
            new Thread(new Runnable() {
                public void run() {
                    try {
                        Bitmap bm = fetchBitmap(v.thumb);
                        if (bm != null) {
                            synchronized (searchThumbs) { searchThumbs.put(v.id, bm); }
                            ui.post(new Runnable() { public void run() { ad.notifyDataSetChanged(); } });
                        }
                    } catch (Throwable e) { }
                }
            }).start();
        }
        sp.tip.setText("共 " + items.size() + " 个，长按可移除");

        sp.list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p2, View v, int pos, long id) {
                if (pos < 0 || pos >= items.size()) return;
                showVideoDetail(items.get(pos));
            }
        });
        sp.list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p2, View v, final int pos, long id) {
                if (pos < 0 || pos >= items.size()) return false;
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle("移出收藏？")
                        .setMessage(items.get(pos).title)
                        .setNegativeButton("取消", null)
                        .setPositiveButton("移除", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int w) {
                                List<VideoItem> all = localFavs();
                                for (int i = 0; i < all.size(); i++) {
                                    if (items.get(pos).id.equals(all.get(i).id)) { all.remove(i); break; }
                                }
                                saveLocalFavs(all);
                                closeSubPage();
                                openLocalFavorites();
                                toast("已移除");
                            }
                        })
                        .show();
                return true;
            }
        });
    }

    void openLocalFollowing() {
        subKind = "follow";
        final List<String[]> users = localFollows();
        final SubPage sp = newSubPage("我的关注（本地）");
        final FollowAdapter uad = new FollowAdapter(users);
        sp.list.setAdapter(uad);
        showSubPage(sp.root, new String[] { "follow" });
        sp.tip.setText("共 " + users.size() + " 个，点一下可查看作品或取消关注");
        if (users.isEmpty()) sp.tip.setText("还没有关注作者，在视频页点「关注」即可");

        sp.list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p2, View v, int pos, long id) {
                if (pos < 0 || pos >= users.size()) return;
                final String[] u = users.get(pos);
                new AlertDialog.Builder(MainActivity.this)
                        .setTitle(u[1] + (u[2].length() > 0 ? " (@" + u[2] + ")" : ""))
                        .setItems(new String[] { "查看作品", "取消关注" },
                                new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) {
                                        if (w == 0) {
                                            openAuthor(u[0], u[1], u[3].length() == 0 ? null : u[3], u[2]);
                                        } else {
                                            toggleLocalFollow(u[0], u[1], u[2], u[3]);
                                            closeSubPage();
                                            openLocalFollowing();
                                            toast("已取消关注");
                                        }
                                    }
                                })
                        .show();
            }
        });
    }

    private void openFollowing() { account.openFollowing(); }

    void showVideoDetail(final VideoItem src) {

        subKind = "video";
        currentDetail = src;
        final Player kept = KEEP_PLAYER;
        KEEP_PLAYER = null;
        final boolean reuse = kept != null && src != null && src.id != null
                && src.id.equals(KEEP_PLAYER_ID);
        if (reuse) {
            inlineSeekStart = 0;
        } else {
            // 继续观看：沿用上次播放位置（换主题恢复时已有 inlineSeekStart，优先用它）
            try {
                if (inlineSeekStart <= 0 && src != null && src.id != null) {
                    int saved = prefs.getInt("pos_" + src.id, 0);
                    if (saved > 3000) inlineSeekStart = saved;
                }
            } catch (Throwable e) { }
        }
        final LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(cBg());
        page.setPadding(dp(14), dp(8), dp(14), dp(10));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        Button back = new Button(this);
        styleFlat(back, "‹", 20);
        back.setTextColor(cText());
        back.setBackground(flatBg());
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { closeSubPage(); }
        });
        head.addView(back, new LinearLayout.LayoutParams(dp(46), dp(40)));
        TextView ht = new TextView(this);
        ht.setText("视频");
        ht.setTextSize(17);
        ht.setTextColor(cText());
        ht.setPadding(dp(10), 0, 0, 0);
        head.addView(ht, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        page.addView(head, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46)));

        ScrollView sc = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);

        // ---------- 播放器 ----------
        final FrameLayout stage = new FrameLayout(this);
        pipStage = stage;
        pipBody = body;
        pipScroll = sc;
        pipPage = page;
        stage.setBackgroundColor(Color.BLACK);
        final TextureView tee = new TextureView(this);
        stage.addView(tee, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        final TextView tip = new TextView(this);
        tip.setText("加载中…");
        tip.setTextColor(Color.WHITE);
        tip.setTextSize(13);
        tip.setGravity(Gravity.CENTER);
        stage.addView(tip, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        final TextView flashTv = new TextView(this);
        flashTv.setTextColor(Color.WHITE);
        flashTv.setTextSize(15);
        android.graphics.drawable.GradientDrawable fbg = new android.graphics.drawable.GradientDrawable();
        fbg.setColor(Color.parseColor("#AA000000"));
        fbg.setCornerRadius(dp(12));
        flashTv.setBackground(fbg);
        flashTv.setPadding(dp(14), dp(6), dp(14), dp(6));
        flashTv.setVisibility(View.GONE);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        flp.gravity = Gravity.CENTER;
        stage.addView(flashTv, flp);
        final Flash flash = new Flash(flashTv);

        final FrameLayout bar = new FrameLayout(this);
        bar.setBackgroundColor(Color.parseColor("#99000000"));
        LinearLayout barRow = new LinearLayout(this);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setGravity(Gravity.CENTER_VERTICAL);
        barRow.setPadding(dp(4), 0, dp(4), 0);

        final Button playBtn = new Button(this);
        styleFlat(playBtn, "❚❚", 12);
        playBtn.setTextColor(Color.WHITE);
        playBtn.setBackgroundColor(Color.TRANSPARENT);
        playBtn.setMinWidth(0);
        playBtn.setMinHeight(0);
        barRow.addView(playBtn, new LinearLayout.LayoutParams(dp(40), dp(34)));

        final SeekBar seek = new SeekBar(this);
        android.graphics.drawable.GradientDrawable tbg = new android.graphics.drawable.GradientDrawable();
        tbg.setColor(Color.parseColor("#55FFFFFF"));
        tbg.setCornerRadius(dp(2));
        tbg.setSize(0, dp(3));
        android.graphics.drawable.GradientDrawable tpr = new android.graphics.drawable.GradientDrawable();
        tpr.setColor(Color.parseColor("#FF2FA8A0"));
        tpr.setCornerRadius(dp(2));
        tpr.setSize(0, dp(3));
        android.graphics.drawable.ClipDrawable clip = new android.graphics.drawable.ClipDrawable(
                tpr, Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL);
        android.graphics.drawable.LayerDrawable track = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[] { tbg, clip });
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        seek.setProgressDrawable(track);
        android.graphics.drawable.GradientDrawable thumb = new android.graphics.drawable.GradientDrawable();
        thumb.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        thumb.setColor(Color.parseColor("#FF2FA8A0"));
        thumb.setSize(dp(11), dp(11));
        seek.setThumb(thumb);
        seek.setSplitTrack(false);
        barRow.addView(seek, new LinearLayout.LayoutParams(0, dp(34), 1f));

        final TextView timeTv = new TextView(this);
        timeTv.setTextColor(Color.WHITE);
        timeTv.setTextSize(10);
        timeTv.setPadding(dp(6), 0, dp(6), 0);
        barRow.addView(timeTv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        final Button qBtn = new Button(this);
        styleFlat(qBtn, "540", 11);
        qBtn.setTextColor(Color.WHITE);
        qBtn.setBackgroundColor(Color.TRANSPARENT);
        qBtn.setMinWidth(0);
        qBtn.setMinHeight(0);
        barRow.addView(qBtn, new LinearLayout.LayoutParams(dp(52), dp(34)));

        final Button fullBtn = new Button(this);
        styleFlat(fullBtn, "⛶", 15);
        fullBtn.setTextColor(Color.WHITE);
        fullBtn.setBackgroundColor(Color.TRANSPARENT);
        fullBtn.setMinWidth(0);
        fullBtn.setMinHeight(0);
        barRow.addView(fullBtn, new LinearLayout.LayoutParams(dp(40), dp(34)));

        bar.addView(barRow, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(36)));
        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(36));
        barLp.gravity = Gravity.BOTTOM;
        stage.addView(bar, barLp);

        int stageH = (int) (getResources().getDisplayMetrics().heightPixels * 0.30);
        body.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, stageH));

        final TextView title = new TextView(this);
        title.setText(src.title == null ? "" : src.title);
        title.setTextSize(19);
        title.setTextColor(cText());
        title.setPadding(0, dp(12), 0, dp(4));
        body.addView(title);

        LinearLayout arow = new LinearLayout(this);
        arow.setOrientation(LinearLayout.HORIZONTAL);
        arow.setGravity(Gravity.CENTER_VERTICAL);
        arow.setPadding(0, dp(6), 0, dp(6));

        final ImageView avImg = new ImageView(this);
        avImg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        android.graphics.drawable.GradientDrawable avbg = new android.graphics.drawable.GradientDrawable();
        avbg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        avbg.setColor(dark ? 0xFF333333 : 0xFFDAD5CE);
        avImg.setBackground(avbg);
        arow.addView(avImg, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout acol = new LinearLayout(this);
        acol.setOrientation(LinearLayout.VERTICAL);
        acol.setPadding(dp(10), 0, 0, 0);

        final TextView author = new TextView(this);
        author.setText(src.uploader == null ? "" : src.uploader);
        author.setTextSize(14);
        author.setTextColor(cText2());
        acol.addView(author);

        final TextView authDate = new TextView(this);
        authDate.setText(src.date == null ? "" : src.date.replace("T", " ").replace(".000Z", ""));
        authDate.setTextSize(11);
        authDate.setTextColor(cMuted2());
        acol.addView(authDate);

        arow.addView(acol, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        final Button followBtn = new Button(this);
        styleFlat(followBtn, "关注", 12);
        followBtn.setTextColor(Color.WHITE);
        android.graphics.drawable.GradientDrawable fbg2 = new android.graphics.drawable.GradientDrawable();
        fbg2.setColor(cAccent());
        fbg2.setCornerRadius(dp(8));
        followBtn.setBackground(fbg2);
        followBtn.setAllCaps(false);
        followBtn.setIncludeFontPadding(false);
        followBtn.setPadding(0, 0, 0, 0);
        followBtn.setGravity(Gravity.CENTER);
        followBtn.setTextSize(12);
        followBtn.setMinWidth(0);
        followBtn.setMinimumWidth(0);
        followBtn.setMinHeight(0);
        followBtn.setMinimumHeight(0);
        followBtn.setVisibility(View.VISIBLE);
        arow.addView(followBtn, new LinearLayout.LayoutParams(dp(72), dp(34)));

        body.addView(arow);

        final TextView stats = new TextView(this);
        stats.setText("播放 " + src.views + "  ·  点赞 " + src.likes);
        stats.setTextSize(12);
        stats.setTextColor(cMuted2());
        stats.setPadding(0, dp(4), 0, dp(12));
        body.addView(stats);

        final LinearLayout tagsBox = new LinearLayout(this);
        tagsBox.setOrientation(LinearLayout.VERTICAL);
        tagsBox.setPadding(0, 0, 0, dp(6));
        tagsBox.setVisibility(View.GONE);
        body.addView(tagsBox);

        final Button fav = new Button(this);
        styleFlat(fav, "收藏", 15);
        fav.setTextColor(cText());
        fav.setBackground(flatBg());
        fav.setAllCaps(false);
        LinearLayout.LayoutParams flp2 = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        flp2.bottomMargin = dp(8);
        body.addView(fav, flp2);

        Button dl = new Button(this);
        styleFlat(dl, "下载 ▾", 15);
        dl.setTextColor(cText());
        dl.setBackground(flatBg());
        LinearLayout.LayoutParams dllp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
        dllp.bottomMargin = dp(8);
        body.addView(dl, dllp);

        Button fill = new Button(this);
        styleFlat(fill, "填入主页输入框", 14);
        fill.setTextColor(cText2());
        fill.setBackground(flatBg());
        body.addView(fill, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42)));

        View detTail = new View(this);
        body.addView(detTail, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(78)));
        sc.setClipToPadding(false);
        sc.addView(body);
        page.addView(sc, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        subKind = "video";
        showSubPage(page, new String[] { "video", src.id,
                src.title == null ? "" : src.title,
                src.uploader == null ? "" : src.uploader,
                src.date == null ? "" : src.date,
                src.thumb == null ? "" : src.thumb,
                src.avatar == null ? "" : src.avatar });

        // ---------- 播放逻辑 ----------
        final String[] authorId = { null };
        final String[] authorUser = { null };
        final boolean[] following = { false };
        final String[] authorAva = { null };

        final Player p = reuse ? kept : new Player(tee);
        if (reuse) p.tv = tee;
        inlinePlayer = p;
        videoTexture = tee;
        if (reuse) {
            final Runnable[] sw = new Runnable[1];
            sw[0] = new Runnable() {
                public void run() {
                    try {
                        if (tee.getSurfaceTexture() != null) {
                            tip.setVisibility(View.GONE);
                            p.swapSurface(tee);
                        } else {
                            tee.postDelayed(sw[0], 80);
                        }
                    } catch (Throwable e) { }
                }
            };
            tee.post(sw[0]);
        }
        p.onSized = new Runnable() {
            public void run() {
                try {
                    if (Build.VERSION.SDK_INT >= 26 && isInPictureInPictureMode()) {
                        try {
                            int ow = p.videoW(), oh = p.videoH();
                            if (ow > 0 && oh > 0) {
                                android.app.PictureInPictureParams.Builder pb =
                                        new android.app.PictureInPictureParams.Builder();
                                pb.setAspectRatio(new android.util.Rational(ow, oh));
                                setPictureInPictureParams(pb.build());
                            }
                        } catch (Throwable e) { }
                    }
                    if (p.vw <= 0 || p.vh <= 0) return;
                    int w = stage.getWidth();
                    if (w <= 0) {
                        w = getResources().getDisplayMetrics().widthPixels - dp(28);
                    }
                    ViewGroup.LayoutParams lp = stage.getLayoutParams();
                    if (lp != null) {
                        lp.height = (int) ((long) w * p.vh / p.vw);
                        stage.setLayoutParams(lp);
                    }
                } catch (Throwable e) { }
            }
        };
        final String[] local = { null };
        final int[] wantSeek = { inlineSeekStart };
        final int[] lastSaved = { 0 };
        inlineSeekStart = 0;

        final Runnable resolve = new Runnable() {
            public void run() {
                if (reuse) return;
                final int sk = wantSeek[0];
                // 同一视频刚播过：直接用上次的代理地址，不重新解析
                if (src.id != null && src.id.equals(LAST_STREAM_ID) && LAST_STREAM_URL != null) {
                    local[0] = LAST_STREAM_URL;
                    tip.setVisibility(View.GONE);
                    p.openWhenReady(LAST_STREAM_URL, sk);
                    return;
                }
                tip.setVisibility(View.VISIBLE);
                tip.setText("加载中…");
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            JSONObject v = fetchMeta(src.id);
                            int port = ensureProxy();
                            // 依次尝试：当前画质 → 原画 → 360 → preview，先探活再交给播放器
                            String[] modes = { stQ, "Source", "360", "preview" };
                            String[] pick = null;
                            String u = null;
                            java.util.HashSet<String> tried = new java.util.HashSet<String>();
                            for (int mi = 0; mi < modes.length; mi++) {
                                String mode = modes[mi];
                                if (!tried.add(mode)) continue;
                                final int step = mi;
                                ui.post(new Runnable() {
                                    public void run() {
                                        tip.setVisibility(View.VISIBLE);
                                        tip.setText(step == 0 ? "连接视频源…" : "换一档画质重试…");
                                    }
                                });
                                String[] cand = pickDownload(v, mode);
                                if (cand == null) continue;
                                String token = "d" + System.currentTimeMillis() + "_" + mi;
                                routes.put(token, cand[0]);
                                routeVid.put(token, src.id);
                                String candUrl = "http://127.0.0.1:" + port + "/" + token + ".mp4";
                                if (probeStream(candUrl)) {
                                    pick = cand;
                                    u = candUrl;
                                    break;
                                }
                            }
                            if (pick == null || u == null) {
                                if (v.optString("fileUrl", "").length() == 0) {
                                    if (account == null || !account.logged())
                                        throw new Exception("私人视频需要登录后观看");
                                    throw new Exception("取不到播放地址，登录可能已失效，去「我的」重新登录");
                                }
                                throw new Exception("视频源连不上，稍后再试");
                            }
                            final String q = pick[1];
                            final String streamUrl = u;
                            local[0] = streamUrl;
                            ui.post(new Runnable() {
                                public void run() {
                                    tip.setVisibility(View.GONE);
                                    qBtn.setText("Source".equals(q) ? "原画" : q);
                                    LAST_STREAM_ID = src.id;
                                    LAST_STREAM_URL = streamUrl;
                                    p.openWhenReady(streamUrl, sk);
                                }
                            });
                        } catch (final Throwable e) {
                            final String em = String.valueOf(e.getMessage());
                            ui.post(new Runnable() {
                                public void run() { tip.setText("加载失败：" + em); }
                            });
                        }
                    }
                }).start();
            }
        };

        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable tick = new Runnable() {
            public void run() {
                try {
                    if (stage.getParent() == null) return;
                    int dur = p.getDuration();
                    if (dur > 0) {
                        // 已经在播：清掉残留的加载提示
                        if (tip.getVisibility() == View.VISIBLE) tip.setVisibility(View.GONE);
                        int cp = p.getCurrentPosition();
                        seek.setMax(dur);
                        seek.setProgress(cp);
                        timeTv.setText(fmtShort(cp) + "/" + fmtShort(dur));
                        // 继续观看：每 3 秒记一次进度
                        try {
                            if (src.id != null && Math.abs(cp - lastSaved[0]) >= 3000) {
                                lastSaved[0] = cp;
                                prefs.edit().putInt("pos_" + src.id, cp).apply();
                            }
                        } catch (Throwable e) { }
                    }
                    playBtn.setText(p.isPlaying() ? "❚❚" : "▶");
                } catch (Throwable e) { }
                h.postDelayed(this, 600);
            }
        };
        h.post(tick);

        playBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                if (p.isPlaying()) { p.pause(); flash.show("已暂停", 700); }
                else { p.start(); flash.show("播放", 700); }
            }
        });
        seek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(android.widget.SeekBar sb, int pr, boolean fromUser) { }
            public void onStartTrackingTouch(android.widget.SeekBar sb) { }
            public void onStopTrackingTouch(android.widget.SeekBar sb) { p.seekTo(sb.getProgress()); }
        });

        qBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                final String[] values = { "Source", "540", "360" };
                final String[] labels = { "Source（原画）", "540", "360（最省流）" };
                new AlertDialog.Builder(MainActivity.this).setTitle("在线画质")
                        .setItems(labels, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) {
                                stQ = values[i];
                                prefs.edit().putString("stQ", stQ).apply();
                                setLabels();
                                wantSeek[0] = p.getCurrentPosition();
                                resolve.run();
                            }
                        }).show();
            }
        });

        fullBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                if (local[0] == null) { toast("还没加载好"); return; }
                // 全屏复用同一个播放器，只把输出画面搬过去，避免两路同时解码出声
                showPlayer(local[0], src.id, p, tee);
            }
        });

        // 播放器手势：单点显隐控制条，双击左右快退快进、中间暂停，横滑拖进度
        // 左半屏上下滑 = 亮度，右半屏上下滑 = 音量
        final float[] downX = { 0 };
        final float[] downY = { 0 };
        final float[] baseVal = { 0 };
        final boolean[] vConsumed = { false };
        final long[] lastTap = { 0 };
        final float[] lastX = { 0 };
        stage.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) {
                    downX[0] = e.getX();
                    downY[0] = e.getY();
                    vConsumed[0] = false;
                    int w = Math.max(1, v.getWidth());
                    if (downX[0] < w / 3f) baseVal[0] = currentBrightness();
                    else if (downX[0] > w * 2 / 3f) baseVal[0] = currentVolume();
                    return true;
                }
                if (a == MotionEvent.ACTION_MOVE) {
                    float dy = e.getY() - downY[0];
                    float dx = e.getX() - downX[0];
                    if (Math.abs(dy) > dp(24) && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                        vConsumed[0] = true;
                        int w = Math.max(1, v.getWidth());
                        float ratio = -dy / (v.getHeight() * 0.7f);
                        if (downX[0] < w / 3f) {
                            float v2 = Math.max(0.05f, Math.min(1f, baseVal[0] + ratio));
                            applyBrightness(v2);
                            flash.show("亮度 " + Math.round(v2 * 100) + "%", 500);
                        } else if (downX[0] > w * 2 / 3f) {
                            int vol = applyVolume(baseVal[0] + ratio);
                            flash.show("音量 " + vol + "%", 500);
                        }
                    }
                    return true;
                }
                if (a != MotionEvent.ACTION_UP) return true;
                if (vConsumed[0]) return true;
                float dist = e.getX() - downX[0];
                if (Math.abs(dist) > dp(36)) {
                    int dur = p.getDuration();
                    if (dur > 0) {
                        int np = p.getCurrentPosition()
                                + (int) (dist / Math.max(1, v.getWidth()) * dur * 0.35f);
                        np = Math.max(0, Math.min(dur, np));
                        p.seekTo(np);
                        flash.show(fmtShort(np), 700);
                    }
                    return true;
                }
                long now = System.currentTimeMillis();
                if (now - lastTap[0] < 300 && Math.abs(e.getX() - lastX[0]) < dp(90)) {
                    lastTap[0] = 0;
                    int w = Math.max(1, v.getWidth());
                    int dur = Math.max(0, p.getDuration());
                    if (e.getX() < w / 3f) {
                        int t = Math.max(0, p.getCurrentPosition() - 5000);
                        p.seekTo(t);
                        flash.show("« 5s  " + fmtShort(t), 800);
                    } else if (e.getX() > w * 2 / 3f) {
                        int t = Math.min(dur, p.getCurrentPosition() + 5000);
                        p.seekTo(t);
                        flash.show(fmtShort(t) + "  5s »", 800);
                    } else {
                        if (p.isPlaying()) { p.pause(); flash.show("已暂停", 800); }
                        else { p.start(); flash.show("播放", 800); }
                    }
                    return true;
                }
                lastTap[0] = now;
                lastX[0] = e.getX();
                bar.setVisibility(bar.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                return true;
            }
        });

        dl.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { detailDownload(src); }
        });
        fill.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                input.setText("https://www.iwara.tv/video/" + src.id);
                closeSubPage();
                showTab(0);
            }
        });

        if (src.avatar != null) loadAvatar(avImg, src.avatar);

        account.initFav(fav, src);

        // 拉取详情补全标题/作者/日期/收藏状态
        new Thread(new Runnable() {
            public void run() {
                try {
                    String v = apiJson("GET", "/video/" + src.id, null);
                    final JSONObject o = new JSONObject(v);
                    final JSONObject u = o.optJSONObject("user");
                    final boolean liked = o.optBoolean("liked", false);
                    final long likes = o.optLong("numLikes", src.likes);
                    final long views = o.optLong("numViews", src.views);
                    final String created = o.optString("createdAt", src.date);
                    final String ttl = o.optString("title", src.title);
                    final String nm = u == null ? src.uploader : u.optString("name", src.uploader);
                    ui.post(new Runnable() {
                        public void run() {
                            if (ttl != null && ttl.length() > 0) title.setText(ttl);
                            if (nm != null) author.setText(nm);
                            if (created != null) authDate.setText(
                                    created.replace("T", " ").replace(".000Z", ""));
                            String avu = avatarUrlOf(o);
                            if (avu != null) loadAvatar(avImg, avu);
                            if (u != null) {
                                authorId[0] = u.optString("id", null);
                                authorUser[0] = u.optString("username", null);
                                authorAva[0] = avu;
                                following[0] = u.optBoolean("following", false);
                                final String aid = authorId[0];
                                final String auser = authorUser[0];
                                final String nmFinal = nm;
                                if (aid != null) {
                                    account.initFollow(followBtn, following, aid, nmFinal, auser, authorAva[0]);
                                    arow.setOnClickListener(new View.OnClickListener() {
                                        public void onClick(View x) {
                                            openAuthor(aid, nmFinal, authorAva[0], auser);
                                        }
                                    });
                                    arow.setOnLongClickListener(new View.OnLongClickListener() {
                                        public boolean onLongClick(View x) {
                                            String link = "https://www.iwara.tv/profile/"
                                                    + (auser == null ? "" : auser);
                                            try {
                                                ClipboardManager cm2 = (ClipboardManager)
                                                        getSystemService(Context.CLIPBOARD_SERVICE);
                                                cm2.setPrimaryClip(ClipData.newPlainText("link", link));
                                                toast("已复制：" + link);
                                            } catch (Throwable e) {
                                                toast(link);
                                            }
                                            return true;
                                        }
                                    });
                                }
                            }
                            stats.setText("播放 " + views + "  ·  点赞 " + likes);
                            renderTags(tagsBox, o.optJSONArray("tags"), false);
                        }
                    });
                } catch (Throwable e) { }
            }
        }).start();

        resolve.run();

        // 起播看门狗：12 秒没准备好就换一条新连接重试；两次还不行给手动重试
        final Handler wdog = new Handler(Looper.getMainLooper());
        final int[] wTries = { 0 };
        final boolean[] wDone = { false };
        final Runnable wCheck = new Runnable() {
            public void run() {
                try {
                    if (reuse || wDone[0] || stage.getParent() == null) return;
                    if (p.getDuration() > 0 || p.isPlaying()) { wDone[0] = true; return; }
                    if (wTries[0] >= 2) {
                        tip.setVisibility(View.VISIBLE);
                        tip.setText("加载超时，点这里重试");
                        return;
                    }
                    wTries[0]++;
                    tip.setVisibility(View.VISIBLE);
                    tip.setText(wTries[0] == 1 ? "网络较慢，正在重试…" : "再试一次…");
                    LAST_STREAM_ID = null;
                    LAST_STREAM_URL = null;
                    resolve.run();
                } catch (Throwable e) { }
                wdog.postDelayed(this, 12000);
            }
        };
        wdog.postDelayed(wCheck, 12000);
        tip.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                wTries[0] = 0;
                wDone[0] = false;
                LAST_STREAM_ID = null;
                LAST_STREAM_URL = null;
                tip.setVisibility(View.VISIBLE);
                tip.setText("加载中…");
                resolve.run();
            }
        });
    }

    private Player inlinePlayer;

    private float currentBrightness() {
        try {
            float b = getWindow().getAttributes().screenBrightness;
            return b < 0 ? 0.5f : b;
        } catch (Throwable e) {
            return 0.5f;
        }
    }

    private void applyBrightness(float frac) {
        try {
            android.view.WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.screenBrightness = Math.max(0.01f, Math.min(1f, frac));
            getWindow().setAttributes(lp);
        } catch (Throwable e) { }
    }

    private int currentVolume() {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            if (max <= 0) return 50;
            return Math.round(am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / max);
        } catch (Throwable e) {
            return 50;
        }
    }

    private int applyVolume(float frac) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            int v = Math.max(0, Math.min(max, Math.round(frac * max)));
            am.setStreamVolume(AudioManager.STREAM_MUSIC, v, 0);
            return max == 0 ? 0 : Math.round(v * 100f / max);
        } catch (Throwable e) {
            return 0;
        }
    }


    private static String fmtShort(int ms) {
        int s = Math.max(0, ms / 1000);
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static String avatarUrlOf(JSONObject o) {
        try {
            JSONObject u = o.optJSONObject("user");
            if (u == null) return null;
            JSONObject av = u.optJSONObject("avatar");
            if (av == null) return null;
            String id = av.optString("id", "");
            if (id.length() == 0) return null;
            return "https://files.iwara.tv/image/thumbnail/" + id + "/thumbnail-00.jpg";
        } catch (Throwable e) {
            return null;
        }
    }

    private void loadAvatar(final ImageView iv, final String url) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    final Bitmap bm = fetchBitmapIn(url, "avatar_net");
                    if (bm == null) return;
                    final Bitmap c = circleCrop(bm);
                    synchronized (avatarThumbs) { avatarThumbs.put(url, c); }
                    ui.post(new Runnable() {
                        public void run() { iv.setImageBitmap(c); }
                    });
                } catch (Throwable e) { }
            }
        }).start();
    }

    private static Bitmap circleCrop(Bitmap src) {
        int s = Math.min(src.getWidth(), src.getHeight());
        if (s <= 0) return src;
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        android.graphics.Canvas c = new android.graphics.Canvas(out);
        android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        pt.setShader(new android.graphics.BitmapShader(src,
                android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
        float r = s / 2f;
        c.drawCircle(r, r, r, pt);
        return out;
    }

    private void detailDownload(final VideoItem it) {
        final String[] values = { "Source", "540", "360" };
        final String[] labels = { "Source（原画）", "540", "360（最省流）" };
        new AlertDialog.Builder(this)
                .setTitle("下载画质")
                .setItems(labels, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int i) {
                        dlQ = values[i];
                        prefs.edit().putString("dlQ", dlQ).apply();
                        enqueue(it.id, it.title);
                        closeSubPage();
                        showTab(0);
                    }
                })
                .show();
    }

    class FollowAdapter extends BaseAdapter {
        private final List<String[]> data;
        FollowAdapter(List<String[]> d) { data = d; }
        public int getCount() { return data.size(); }
        public Object getItem(int i) {
            try { return data.get(i); } catch (Throwable e) { return null; }
        }
        public long getItemId(int i) { return i; }

        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout row;
            ImageView av;
            TextView t1, t2;
            if (convert == null) {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(4), dp(7), dp(4), dp(7));

                av = new ImageView(MainActivity.this);
                av.setScaleType(ImageView.ScaleType.CENTER_CROP);
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                bg.setColor(dark ? 0xFF333333 : 0xFFDAD5CE);
                av.setBackground(bg);
                row.addView(av, new LinearLayout.LayoutParams(dp(42), dp(42)));

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(10), 0, 0, 0);

                t1 = new TextView(MainActivity.this);
                t1.setTextSize(14);
                t1.setTextColor(cText());
                t1.setMaxLines(1);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(t1);

                t2 = new TextView(MainActivity.this);
                t2.setTextSize(11);
                t2.setTextColor(cMuted());
                t2.setMaxLines(1);
                col.addView(t2);

                row.addView(col, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
                row.setTag(new Object[] { av, t1, t2 });
            } else {
                row = (LinearLayout) convert;
                Object[] tags = (Object[]) row.getTag();
                av = (ImageView) tags[0];
                t1 = (TextView) tags[1];
                t2 = (TextView) tags[2];
            }

            String[] u;
            try { u = data.get(pos); } catch (Throwable e) { return row; }
            if (u == null) return row;
            t1.setText(u[1]);
            t2.setText("@" + u[2]);
            String au = u.length > 3 ? u[3] : null;
            if (au != null) {
                Bitmap bm = avatarThumbs.get(au);
                if (bm != null) {
                    av.setImageBitmap(bm);
                } else {
                    av.setImageDrawable(null);
                    loadAvatarInto(av, au, this);
                }
            }
            return row;
        }
    }

    private void loadAvatarInto(final ImageView iv, final String url, final BaseAdapter ad) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    final Bitmap raw = fetchBitmapIn(url, "avatar_net");
                    if (raw == null) return;
                    final Bitmap c = circleCrop(raw);
                    synchronized (avatarThumbs) { avatarThumbs.put(url, c); }
                    ui.post(new Runnable() {
                        public void run() {
                            try {
                                iv.setImageBitmap(c);
                                ad.notifyDataSetChanged();
                            } catch (Throwable e) { }
                        }
                    });
                } catch (Throwable e) { }
            }
        }).start();
    }

    private String lastAuthorId, lastAuthorName, lastAuthorAvatar;

    void openAuthor(final String uid, final String name, final String avatar) {
        openAuthor(uid, name, avatar, null);
    }

    void openAuthor(final String uid, final String name, final String avatar, final String username) {
        subKind = "author";
        lastAuthorId = uid;
        lastAuthorName = name;
        lastAuthorAvatar = avatar;
        final SubPage sp = newSubPage(name);
        final List<VideoItem> items = new ArrayList<VideoItem>();
        authorItems = items;
        final SearchAdapter ad = new SearchAdapter(items);
        authorAdapter = ad;
        selecting = false;
        selectedIds.clear();

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(4), 0, dp(4));
        final Button bDate = new Button(this);
        final Button bLikes = new Button(this);
        styleChip(bDate, true);
        styleChip(bLikes, false);
        bDate.setText("最新");
        bLikes.setText("最多收藏");
        Button[] cbs = new Button[] { bDate, bLikes };
        for (int i = 0; i < cbs.length; i++) {
            cbs[i].setAllCaps(false);
            cbs[i].setIncludeFontPadding(false);
            cbs[i].setPadding(0, 0, 0, 0);
            cbs[i].setGravity(Gravity.CENTER);
            cbs[i].setTextSize(13);
            cbs[i].setMinHeight(0);
            cbs[i].setMinimumHeight(0);
        }
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        c1.rightMargin = dp(6);
        chips.addView(bDate, c1);
        chips.addView(bLikes, new LinearLayout.LayoutParams(0, dp(40), 1f));
        sp.root.addView(chips, 1, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        if (avatar != null) {
            LinearLayout arow = new LinearLayout(this);
            arow.setOrientation(LinearLayout.HORIZONTAL);
            arow.setGravity(Gravity.CENTER_VERTICAL);
            arow.setPadding(0, 0, 0, dp(4));
            final ImageView av = new ImageView(this);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            android.graphics.drawable.GradientDrawable abg = new android.graphics.drawable.GradientDrawable();
            abg.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            abg.setColor(dark ? 0xFF333333 : 0xFFDAD5CE);
            av.setBackground(abg);
            arow.addView(av, new LinearLayout.LayoutParams(dp(40), dp(40)));
            TextView nm = new TextView(this);
            nm.setText(name);
            nm.setTextSize(14);
            nm.setTextColor(cText2());
            nm.setPadding(dp(10), 0, 0, 0);
            arow.addView(nm, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            final Button afollow = new Button(this);
            styleFlat(afollow, "关注", 12);
            afollow.setTextColor(Color.WHITE);
            android.graphics.drawable.GradientDrawable ab = new android.graphics.drawable.GradientDrawable();
            ab.setColor(cAccent());
            ab.setCornerRadius(dp(8));
            afollow.setBackground(ab);
            afollow.setAllCaps(false);
            afollow.setIncludeFontPadding(false);
            afollow.setPadding(0, 0, 0, 0);
            afollow.setGravity(Gravity.CENTER);
            afollow.setMinWidth(0);
            afollow.setMinimumWidth(0);
            afollow.setMinHeight(0);
            afollow.setMinimumHeight(0);
            arow.addView(afollow, new LinearLayout.LayoutParams(dp(72), dp(32)));

            final boolean[] af = { false };
            account.initFollow(afollow, af, uid, name, username, avatar);
            sp.root.addView(arow, 1, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            Bitmap hit = avatarThumbs.get(avatar);
            if (hit != null) av.setImageBitmap(hit);
            else loadAvatarInto(av, avatar, ad);
        }

        sp.list.setAdapter(ad);
        authorSelectBar = buildSelectBar(items, "author");
        sp.list.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            public boolean onItemLongClick(AdapterView<?> p2, View v, int pos, long id) {
                if (pos < 0 || pos >= items.size()) return false;
                selecting = true;
                selScope = "author";
                String vid = items.get(pos).id;
                if (selectedIds.contains(vid)) selectedIds.remove(vid);
                else selectedIds.add(vid);
                refreshSelection();
                return true;
            }
        });
        subKind = "author";
        showSubPage(sp.root, new String[] { "author", uid, name == null ? "" : name,
                avatar == null ? "" : avatar, username == null ? "" : username });

        final String[] sort = { "date" };
        final int[] page = { 0 };
        final boolean[] busy = { false };
        final boolean[] done = { false };

        final Runnable loadMore = new Runnable() {
            public void run() {
                if (busy[0] || done[0]) return;
                busy[0] = true;
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            String r = apiJson("GET", "/videos?user=" + uid + "&page=" + page[0]
                                    + "&limit=36&sort=" + sort[0], null);
                            JSONArray arr = new JSONObject(r).optJSONArray("results");
                            final List<VideoItem> got = parseItems(arr == null ? new JSONArray() : arr);
                            if (got.isEmpty()) done[0] = true;
                            page[0]++;
                            ui.post(new Runnable() {
                                public void run() {
                                    for (int i = 0; i < got.size(); i++) {
                                        final VideoItem v = got.get(i);
                                        items.add(v);
                                        ad.notifyDataSetChanged();
                                        new Thread(new Runnable() {
                                            public void run() {
                                                if (v.thumb == null) return;
                                                try {
                                                    Bitmap bm = fetchBitmap(v.thumb);
                                                    if (bm != null) {
                                                        synchronized (searchThumbs) { searchThumbs.put(v.id, bm); }
                                                        ui.post(new Runnable() {
                                                            public void run() { ad.notifyDataSetChanged(); }
                                                        });
                                                    }
                                                } catch (Throwable e) { }
                                            }
                                        }).start();
                                    }
                                    try {
                                        AUTHOR_CACHE.put(uid + "|" + sort[0],
                                                new ArrayList<VideoItem>(items));
                                    } catch (Throwable e) { }
                                    sp.tip.setText(done[0] ? "共 " + items.size() + " 个作品"
                                            : "共 " + items.size() + " 个，滚到底继续加载");
                                }
                            });
                        } catch (final Throwable e) {
                            ui.post(new Runnable() {
                                public void run() { sp.tip.setText("加载失败：" + String.valueOf(e.getMessage())); }
                            });
                        } finally {
                            busy[0] = false;
                        }
                    }
                }).start();
            }
        };

        final Runnable reset = new Runnable() {
            public void run() {
                items.clear();
                ad.notifyDataSetChanged();
                page[0] = 0;
                done[0] = false;
                sp.tip.setText("加载中…");
                loadMore.run();
            }
        };

        bDate.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                sort[0] = "date";
                styleChip(bDate, true);
                styleChip(bLikes, false);
                reset.run();
            }
        });
        bLikes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                sort[0] = "likes";
                styleChip(bDate, false);
                styleChip(bLikes, true);
                reset.run();
            }
        });

        sp.list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            public void onScrollStateChanged(android.widget.AbsListView v, int st) { }
            public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                if (first + visible >= total - 3) loadMore.run();
            }
        });
        sp.list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p2, View v, int pos, long id) {
                if (pos < 0 || pos >= items.size()) return;
                if (selecting && "author".equals(selScope)) {
                    String vid = items.get(pos).id;
                    if (selectedIds.contains(vid)) selectedIds.remove(vid);
                    else selectedIds.add(vid);
                    if (selectedIds.isEmpty()) selecting = false;
                    refreshSelection();
                    return;
                }
                showVideoDetail(items.get(pos));
            }
        });
        final String ck = uid + "|date";
        List<VideoItem> cached = AUTHOR_CACHE.get(ck);
        if (cached != null && !cached.isEmpty()) {
            items.addAll(cached);
            ad.notifyDataSetChanged();
            done[0] = true;
            page[0] = (cached.size() + 35) / 36;
            sp.tip.setText("共 " + items.size() + " 个作品");
        } else {
            loadMore.run();
        }
    }

    // ---------- 设置页 ----------

    private TextView sectionLabel(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(cMuted2());
        t.setPadding(0, dp(18), 0, dp(4));
        return t;
    }

    private TextView bodyLabel(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(13);
        t.setTextColor(cText2());
        t.setPadding(0, 0, 0, dp(6));
        return t;
    }

    android.graphics.drawable.GradientDrawable flatBg() {
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(dark ? 0xFF2C2C2C : 0xFFDFDBD5);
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
        b.setTextColor(cText());
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(dark ? 0xFF2C2C2C : 0xFFDFDBD5);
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
        v.setBackgroundColor(cBg());

        TextView title = new TextView(this);
        title.setText("设置");
        title.setTextSize(22);
        title.setTextColor(cText());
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
        setStreamCacheText = bodyLabel("");
        v.addView(setStreamCacheText);
        addRow(v, flatButton("清除缓存", new View.OnClickListener() {
            public void onClick(View x) {
                clearCacheDialog();
            }
        }));
        addRow(v, flatButton("清理在线视频缓存", new View.OnClickListener() {
            public void onClick(View x) {
                clearStreamCache();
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

        v.addView(sectionLabel("播放"));
        final TextView pipText = bodyLabel(pipEnabled() ? "画中画：已开启（播放时按 Home 缩成系统小窗）" : "画中画：已关闭");
        v.addView(pipText);
        addRow(v, flatButton("播放时允许画中画", new View.OnClickListener() {
            public void onClick(View x) {
                boolean on = !prefs.getBoolean("pip", true);
                prefs.edit().putBoolean("pip", on).apply();
                pipText.setText(on ? "画中画：已开启（播放时按 Home 缩成系统小窗）" : "画中画：已关闭");
                toast(on ? "已开启画中画" : "已关闭画中画");
            }
        }));

        v.addView(sectionLabel("数据"));
        addRow(v, flatButton("导出收藏与关注", new View.OnClickListener() {
            public void onClick(View x) { exportFavorites(); }
        }));
        addRow(v, flatButton("从备份导入", new View.OnClickListener() {
            public void onClick(View x) { importFavorites(); }
        }));

        v.addView(sectionLabel("网络"));
        addRow(v, flatButton("网络诊断", new View.OnClickListener() {
            public void onClick(View x) { networkDiagnose(); }
        }));
        addRow(v, flatButton("重新解析加速节点", new View.OnClickListener() {
            public void onClick(View x) {
                toast("正在重新解析…");
                new Thread(new Runnable() {
                    public void run() {
                        boolean ok = resolveCloudflare();
                        toast(ok ? "解析完成，共 " + CF_IPS.length + " 个节点" : "解析失败，继续用内置节点");
                    }
                }).start();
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

        // 底部留白，最后几行不被胶囊导航挡住
        View tail = new View(this);
        v.addView(tail, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(78)));
        sc.setClipToPadding(false);
        sc.setPadding(0, 0, 0, 0);

        sc.addView(v);
        return sc;
    }

    private void refreshSettings() {
        if (setDirText == null) return;
        setDirText.setText(outDir().getAbsolutePath());
        setCacheText.setText("总缓存：" + human(dirSize(getCacheDir())));
        if (setStreamCacheText != null) {
            setStreamCacheText.setText("在线视频缓存：" + human(streamCacheBytes()));
        }
        setVersionText.setText("当前版本 v" + versionName());
        if (latestTag != null) setLatestText.setText("仓库最新 " + latestTag);
    }

    // ---------- 在线缓存 ----------

    private long streamCacheBytes() {
        long sum = 0;
        try {
            File[] fs = getCacheDir().listFiles();
            if (fs != null) {
                for (int i = 0; i < fs.length; i++) {
                    if (fs[i].getName().startsWith("stream_") && fs[i].isFile()) sum += fs[i].length();
                }
            }
        } catch (Throwable e) { }
        return sum;
    }

    private void clearStreamCache() {
        try {
            final long before = streamCacheBytes();
            File[] fs = getCacheDir().listFiles();
            int n = 0;
            if (fs != null) {
                for (int i = 0; i < fs.length; i++) {
                    if (fs[i].getName().startsWith("stream_") && fs[i].isFile()) {
                        if (fs[i].delete()) n++;
                    }
                }
            }
            refreshSettings();
            toast("已清理 " + n + " 个缓存文件，释放 " + human(before));
        } catch (Throwable e) {
            toast("清理失败：" + String.valueOf(e.getMessage()));
        }
    }

    // ---------- 收藏 / 关注备份 ----------

    private void exportFavorites() {
        try {
            JSONObject o = new JSONObject();
            o.put("app", "iwara-grab");
            o.put("fav", new JSONArray(prefs.getString("lf_fav", "[]")));
            o.put("follow", new JSONArray(prefs.getString("lf_follow", "[]")));
            o.put("exportedAt", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new java.util.Date()));
            File dir = outDir();
            File f = new File(dir, "iwara-fav-" + new SimpleDateFormat("yyyyMMdd-HHmm").format(new java.util.Date()) + ".json");
            FileOutputStream fo = new FileOutputStream(f);
            fo.write(o.toString(2).getBytes("UTF-8"));
            fo.flush();
            fo.close();
            toast("已导出到 " + f.getAbsolutePath());
        } catch (Throwable e) {
            toast("导出失败：" + String.valueOf(e.getMessage()));
        }
    }

    private void importFavorites() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, REQ_IMPORT);
        } catch (Throwable e) {
            toast("系统没有文件选择器");
        }
    }

    private void doImportFavorites(Uri uri) {
        try {
            InputStream in = getContentResolver().openInputStream(uri);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int r;
            while ((r = in.read(buf)) > 0) bos.write(buf, 0, r);
            in.close();
            String txt = new String(bos.toByteArray(), "UTF-8");
            JSONObject o = new JSONObject(txt);
            int nf = mergeJsonArray("lf_fav", o.optJSONArray("fav"));
            int nw = mergeJsonArray("lf_follow", o.optJSONArray("follow"));
            toast("导入完成：收藏 +" + nf + "，关注 +" + nw);
            refreshSettings();
        } catch (Throwable e) {
            toast("导入失败：" + String.valueOf(e.getMessage()));
        }
    }

    private int mergeJsonArray(String key, JSONArray add) {
        if (add == null) return 0;
        try {
            JSONArray cur = new JSONArray(prefs.getString(key, "[]"));
            java.util.Set<String> ids = new java.util.HashSet<String>();
            for (int i = 0; i < cur.length(); i++) {
                JSONObject o = cur.optJSONObject(i);
                if (o != null) ids.add(o.optString("id", ""));
            }
            int added = 0;
            for (int i = 0; i < add.length(); i++) {
                JSONObject o = add.optJSONObject(i);
                if (o == null) continue;
                String id = o.optString("id", "");
                if (id.length() == 0 || ids.contains(id)) continue;
                ids.add(id);
                cur.put(o);
                added++;
            }
            prefs.edit().putString(key, cur.toString()).apply();
            return added;
        } catch (Throwable e) {
            return 0;
        }
    }

    // ---------- 网络诊断 ----------

    private String shortMsg(Throwable e) {
        String m = String.valueOf(e.getMessage());
        if (m == null) m = e.getClass().getSimpleName();
        return m.length() > 60 ? m.substring(0, 60) : m;
    }

    private void networkDiagnose() {
        toast("测试中…");
        new Thread(new Runnable() {
            public void run() {
                StringBuilder sb = new StringBuilder();
                sb.append("DNS 来源：").append(dnsSource == null ? "内置" : dnsSource).append("\n");
                String lg = lastGoodFor("api.iwara.tv");
                sb.append("最近可用 IP：").append(lg == null ? "未记录" : lg).append("\n");
                sb.append("候选节点：").append(CF_IPS.length).append(" 个\n");
                sb.append("—— 实测 ——\n");
                int okCount = 0;
                for (int i = 0; i < CF_IPS.length && i < 6 && okCount < 3; i++) {
                    String res = testHandshake(CF_IPS[i], 443);
                    if (res.startsWith("OK")) okCount++;
                    sb.append(CF_IPS[i]).append(":443  ").append(res).append("\n");
                }
                if (okCount == 0) {
                    for (int i = 0; i < CF_IPS.length && i < 2; i++) {
                        for (int pI = 1; pI < PORTS.length; pI++) {
                            String res = testHandshake(CF_IPS[i], PORTS[pI]);
                            if (res.startsWith("OK")) okCount++;
                            sb.append(CF_IPS[i]).append(":").append(PORTS[pI]).append("  ").append(res).append("\n");
                        }
                    }
                }
                // 真实 API 请求（握手成功不代表 HTTP 通）
                sb.append("—— API ——\n");
                try {
                    long t0 = System.currentTimeMillis();
                    Map<String, String> h = new HashMap<String, String>();
                    h.put("Accept", "application/json, text/plain, */*");
                    Http r = open("GET", "https://api.iwara.tv/user", h, null);
                    String c = String.valueOf(r.code);
                    try { r.body.close(); } catch (Throwable e) { }
                    r.close();
                    sb.append("GET /user → ").append(c)
                            .append("  ").append(System.currentTimeMillis() - t0).append("ms\n");
                } catch (Throwable e) {
                    sb.append("GET /user → 失败：").append(shortMsg(e)).append("\n");
                }
                try {
                    long t0 = System.currentTimeMillis();
                    Map<String, String> h = new HashMap<String, String>();
                    h.put("Accept", "application/json, text/plain, */*");
                    h.put("Content-Type", "application/json");
                    h.put("Origin", "https://www.iwara.tv");
                    h.put("Referer", "https://www.iwara.tv/");
                    Http r = open("POST", "https://api.iwara.tv/user/login", h,
                            "{\"email\":\"diag@example.com\",\"password\":\"x\"}");
                    String c = String.valueOf(r.code);
                    String body = "";
                    try {
                        java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                        byte[] buf = new byte[2048];
                        int n;
                        while ((n = r.body.read(buf)) > 0) bo.write(buf, 0, n);
                        body = new String(bo.toByteArray(), "UTF-8");
                    } catch (Throwable e) { }
                    r.close();
                    sb.append("POST /user/login → ").append(c)
                            .append("  ").append(System.currentTimeMillis() - t0).append("ms")
                            .append(body.length() > 0 ? "  " + (body.length() > 60 ? body.substring(0, 60) : body) : "")
                            .append("\n");
                } catch (Throwable e) {
                    sb.append("POST /user/login → 失败：").append(shortMsg(e)).append("\n");
                }
                sb.append(okCount > 0 ? "结论：节点可用" : "结论：节点全部失败，点重新解析");
                final String msg = sb.toString();
                ui.post(new Runnable() {
                    public void run() {
                        new AlertDialog.Builder(MainActivity.this)
                                .setTitle("网络诊断")
                                .setMessage(msg)
                                .setPositiveButton("好", null)
                                .show();
                    }
                });
            }
        }).start();
    }

    private String testHandshake(String ip, int port) {
        Socket t = null;
        try {
            long t0 = System.currentTimeMillis();
            t = new Socket();
            t.connect(new java.net.InetSocketAddress(ip, port), 1500);
            SSLSocket st = (SSLSocket) ((javax.net.ssl.SSLSocketFactory)
                    javax.net.ssl.SSLSocketFactory.getDefault()).createSocket(t, "www.iwara.tv", port, true);
            st.startHandshake();
            long ms = System.currentTimeMillis() - t0;
            st.close();
            return "OK " + ms + "ms";
        } catch (Throwable e) {
            String m = String.valueOf(e.getMessage());
            if (m.length() > 40) m = m.substring(0, 40);
            return "失败 " + m;
        } finally {
            if (t != null) { try { t.close(); } catch (Throwable e) { } }
        }
    }

    private static final int REQ_DIR = 42;
    private static final int REQ_IMPORT = 43;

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
        if (req == REQ_IMPORT) {
            if (res == RESULT_OK && data != null && data.getData() != null) {
                doImportFavorites(data.getData());
            }
            return;
        }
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
                    boolean ok = false;
                    // 先走 Cloudflare Worker（国内访问 GitHub 时通时不通），失败再直连 GitHub
                    if (UPDATE_PROXY.length() > 0) {
                        try {
                            String ch = DEV_CHANNEL ? "login" : "stable";
                            String body = httpText(UPDATE_PROXY + "/update?channel=" + ch, null);
                            JSONObject w = new JSONObject(body);
                            String tag = w.optString("tag", "");
                            if (tag.length() > 0) {
                                latestTag = tag;
                                latestUrl = w.optString("html_url", REPO_URL);
                                updateAssetUrl = w.optString("apk_url", "");
                                if (updateAssetUrl.length() == 0) updateAssetUrl = null;
                                updateAssetSize = w.optLong("apk_size", 0);
                                ok = true;
                            }
                        } catch (Throwable e) {
                            android.util.Log.w("iwaraUpdate", "proxy fail " + e);
                        }
                    }
                    if (!ok) {
                        Map<String, String> h = new HashMap<String, String>();
                        h.put("Accept", "application/vnd.github+json");
                        h.put("User-Agent", "iwara-grab");
                        String body = httpText("https://api.github.com/repos/" + REPO + "/releases?per_page=30", h);
                        JSONArray rels = new JSONArray(body);
                        JSONObject o = null;
                        for (int i = 0; i < rels.length(); i++) {
                            JSONObject r = rels.getJSONObject(i);
                            boolean pre = r.optBoolean("prerelease", false);
                            if (pre == DEV_CHANNEL) { o = r; break; }
                        }
                        if (o == null) throw new Exception(DEV_CHANNEL ? "没有预发布版本" : "没有正式版本");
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

    private void clearCacheDialog() {
        final String[] names = { "封面缩略图", "作者头像", "排行列表", "收藏列表", "关注列表", "下载临时文件" };
        final boolean[] checked = { true, true, true, true, true, true };
        new AlertDialog.Builder(this)
                .setTitle("清除范围")
                .setMultiChoiceItems(names, checked, new DialogInterface.OnMultiChoiceClickListener() {
                    public void onClick(DialogInterface d, int which, boolean isChecked) {
                        checked[which] = isChecked;
                    }
                })
                .setNegativeButton("取消", null)
                .setPositiveButton("清除", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        clearSelected(checked);
                        refreshSettings();
                        toast("已按选择清除");
                    }
                })
                .show();
    }

    private void clearSelected(boolean[] c) {
        try {
            if (c[0]) {
                deleteRec(new File(getCacheDir(), "thumbs_net"));
                synchronized (searchThumbs) { searchThumbs.clear(); }
            }
            if (c[1]) {
                deleteRec(new File(getCacheDir(), "avatar_net"));
                synchronized (avatarThumbs) { avatarThumbs.clear(); }
            }
            if (c[2]) {
                deleteRec(rankCacheFile("24h"));
                deleteRec(rankCacheFile("7d"));
                deleteRec(rankCacheFile("today"));
                deleteRec(rankCacheFile("week"));
                deleteRec(rankCacheFile("year"));
                rankResults.clear();
            }
            if (c[3]) prefs.edit().remove("lf_fav").apply();
            if (c[4]) prefs.edit().remove("lf_follow").apply();
            if (c[5]) {
                File cd = getCacheDir();
                File[] kids = cd.listFiles();
                if (kids != null) {
                    for (int i = 0; i < kids.length; i++) {
                        String nm = kids[i].getName();
                        if (nm.startsWith("stream_")) deleteRec(kids[i]);
                    }
                }
            }
            ui.post(new Runnable() {
                public void run() {
                    try { adapter.notifyDataSetChanged(); } catch (Throwable e) { }
                    try { searchAdapter.notifyDataSetChanged(); } catch (Throwable e) { }
                    try { if (rankAdapter != null) rankAdapter.notifyDataSetChanged(); } catch (Throwable e) { }
                    refreshAccount();
                }
            });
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
        String id, title, uploader, thumb, date, avatar;
        String tags = "";
        long likes, views;
    }

    private View buildSearch() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(20), dp(16), dp(8));
        v.setBackgroundColor(cBg());

        TextView t = new TextView(this);
        t.setText("搜索");
        t.setTextSize(22);
        t.setTextColor(cText());
        v.addView(t);

        TextView hint = new TextView(this);
        hint.setText("标题关键词 / Tag / @作者名 / 作者主页链接");
        hint.setTextSize(12);
        hint.setTextColor(cMuted());
        hint.setPadding(0, dp(3), 0, dp(8));
        v.addView(hint);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        searchInput = new EditText(this);
        searchInput.setText(prefs.getString("stext", ""));
        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            public void onTextChanged(CharSequence c, int a, int b, int d) { }
            public void afterTextChanged(android.text.Editable ed) {
                try { prefs.edit().putString("stext", ed.toString()).apply(); } catch (Throwable e) { }
                if (ed.toString().trim().length() == 0 && curTab == 1
                        && searchAdapter != null && searchView != null
                        && searchView.getVisibility() == View.VISIBLE) {
                    enterRandomMode();
                }
            }
        });
        searchInput.setTextSize(14);
        searchInput.setSingleLine(true);
        searchInput.setBackgroundColor(cCard());
        searchInput.setTextColor(cText());
        searchInput.setHintTextColor(cMuted2());
        searchInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp1.rightMargin = dp(8);
        row.addView(searchInput, lp1);

        Button go = new Button(this);
        styleFlat(go, "搜索", 14);
        go.setTextColor(cText());
        go.setBackground(flatBg());
        row.addView(go, new LinearLayout.LayoutParams(dp(76), dp(40)));
        v.addView(row);
        searchRow = row;

        // 点搜索框弹出历史（类似浏览器的下拉建议）
        searchInput.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { showHistoryPopup(); }
        });
        searchInput.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            public void onFocusChange(View vw, boolean has) {
                if (has) showHistoryPopup();
                else dismissHistory();
            }
        });

        // 搜索模式 + 排序：两个并排的下拉按钮
        LinearLayout switchRow = new LinearLayout(this);
        switchRow.setOrientation(LinearLayout.HORIZONTAL);
        switchRow.setPadding(0, dp(8), 0, 0);

        modeBtn = new Button(this);
        sortBtn = new Button(this);
        styleFlat(modeBtn, "标题  ▼", 13);
        styleFlat(sortBtn, "相关  ▼", 13);
        modeBtn.setTextColor(cText());
        sortBtn.setTextColor(cText());
        modeBtn.setBackground(flatBg());
        sortBtn.setBackground(flatBg());
        LinearLayout.LayoutParams sw1 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        sw1.rightMargin = dp(6);
        switchRow.addView(modeBtn, sw1);
        switchRow.addView(sortBtn, new LinearLayout.LayoutParams(0, dp(34), 1f));
        v.addView(switchRow);

        modeBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                if (randomMode) { showTagDialog(true); return; }
                showChooser("搜索模式", new String[] { "标题", "Tag", "作者名", "作者链接" },
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dd, int w) {
                                String[] keys = new String[] { "title", "tag", "author", "link" };
                                if (w >= 0 && w < keys.length) {
                                    searchMode = keys[w];
                                    applyModeStyle();
                                }
                            }
                        });
            }
        });
        sortBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                if (randomMode) { showTagDialog(false); return; }
                showChooser("排序", new String[] { "相关", "最新", "播放", "点赞" },
                        new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface dd, int w) {
                                String[] keys = new String[] { "relevance", "date", "views", "likes" };
                                if (w >= 0 && w < keys.length) setSort(keys[w]);
                            }
                        });
            }
        });

        randomBar = new LinearLayout(this);
        ((LinearLayout) randomBar).setOrientation(LinearLayout.HORIZONTAL);
        ((LinearLayout) randomBar).setGravity(Gravity.CENTER_VERTICAL);
        ((LinearLayout) randomBar).setPadding(0, dp(8), 0, 0);
        TextView rl = new TextView(this);
        rl.setText("随机推荐");
        rl.setTextSize(13);
        rl.setTextColor(cMuted());
        ((LinearLayout) randomBar).addView(rl, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button moreBtn = new Button(this);
        styleFlat(moreBtn, "换一批", 13);
        moreBtn.setTextColor(cText());
        moreBtn.setBackground(flatBg());
        ((LinearLayout) randomBar).addView(moreBtn,
                new LinearLayout.LayoutParams(dp(88), dp(34)));
        moreBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { loadRandomFeed(); }
        });
        randomBar.setVisibility(View.GONE);
        v.addView(randomBar);
        applySortStyle();
        applyModeStyle();

        go.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { doSearch(searchInput.getText().toString(), false); }
        });

        loadingText = new TextView(this);
        loadingText.setText("加载中…");
        loadingText.setTextSize(12);
        loadingText.setTextColor(cMuted2());
        loadingText.setPadding(0, dp(4), 0, dp(4));
        loadingText.setVisibility(View.GONE);
        v.addView(loadingText);

        View gridGap = new View(this);
        v.addView(gridGap, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(10)));

        searchAdapter = new SearchAdapter();
        android.widget.GridView grid = new android.widget.GridView(this);
        grid.setNumColumns(2);
        grid.setHorizontalSpacing(dp(8));
        grid.setVerticalSpacing(dp(10));
        grid.setStretchMode(android.widget.GridView.STRETCH_COLUMN_WIDTH);
        grid.setSelector(new android.graphics.drawable.ColorDrawable(0x00000000));
        grid.setClipToPadding(false);
        grid.setScrollingCacheEnabled(false);
        grid.setAdapter(searchAdapter);
        searchList = grid;
        v.addView(searchList, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout pager = new LinearLayout(this);
        pager.setOrientation(LinearLayout.HORIZONTAL);
        // 左侧只让出胶囊圆钮的宽度，尽量靠左；底部补 5dp 让中心线和底部栏对齐
        pager.setPadding(dp(38), dp(8), 0, dp(5));
        pager.setGravity(Gravity.CENTER_VERTICAL);

        Button prev = new Button(this);
        styleFlat(prev, "‹", 16);
        prev.setTextColor(cText());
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
        styleFlat(next, "›", 16);
        next.setTextColor(cText());
        next.setBackground(flatBg());

        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(38), dp(34));
        alp.rightMargin = dp(3);
        pager.addView(prev, alp);
        for (int i = 0; i < nums.length; i++) {
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            nlp.leftMargin = dp(3);
            nlp.rightMargin = dp(3);
            pager.addView(nums[i], nlp);
        }
        LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(dp(38), dp(34));
        xlp.leftMargin = dp(3);
        pager.addView(next, xlp);
        pagerBar = pager;
        pager.setVisibility(View.GONE);
        v.addView(pager);

        selectBar = buildSelectBar(results, "search");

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
                showVideoDetail(results.get(pos));
            }
        });
        return v;
    }

    private String lastFilter = "";
    private String lastLabel = "";

    // ---------- 排行 ----------

    private void styleChip(Button b, boolean on) {
        android.graphics.drawable.GradientDrawable bg = flatBg();
        if (on) bg.setColor(cAccent());
        b.setBackground(bg);
        b.setTextColor(on ? Color.WHITE : cText());
    }

    private void applyRankChips() {
        if (winToday == null) return;
        styleChip(winToday, "24h".equals(rankWindow));
        styleChip(winWeek, "7d".equals(rankWindow));
        styleChip(metLikes, "likes".equals(rankMetric));
        styleChip(metViews, "views".equals(rankMetric));
    }

    private static String windowLabel(String w) {
        if ("7d".equals(w)) return "热门 7 天";
        return "热门 24 小时";
    }

    private View buildRanking() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        // 底部 9dp + 「显示更多」42dp（=收起时圆形悬浮按钮直径），与圆上下顶点对齐
        v.setPadding(dp(16), dp(20), dp(16), dp(9));
        v.setBackgroundColor(cBg());

        TextView t = new TextView(this);
        t.setText("排行");
        t.setTextSize(22);
        t.setTextColor(cText());
        v.addView(t);

        TextView sub = new TextView(this);
        sub.setText("站内热门榜，服务端每 3 小时预计算：24 小时取 300 条、7 天取 1000 条，再按窗口过滤排序");
        sub.setTextSize(11);
        sub.setTextColor(cMuted2());
        sub.setPadding(0, dp(3), 0, dp(8));
        v.addView(sub);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        winToday = new Button(this);
        winWeek = new Button(this);
        styleFlat(winToday, "热门 24 小时", 13);
        styleFlat(winWeek, "热门 7 天", 13);
        LinearLayout.LayoutParams c1 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        c1.rightMargin = dp(6);
        row1.addView(winToday, c1);
        row1.addView(winWeek, new LinearLayout.LayoutParams(0, dp(34), 1f));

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
        styleFlat(refresh, "刷新榜单", 13);
        refresh.setTextColor(Color.parseColor("#FFFFFF"));
        android.graphics.drawable.GradientDrawable rbg2 = flatBg();
        rbg2.setColor(cAccent());
        refresh.setBackground(rbg2);
        row3.addView(refresh, new LinearLayout.LayoutParams(0, dp(36), 1f));
        v.addView(row3);

        rankStatus = new TextView(this);
        rankStatus.setTextSize(11);
        rankStatus.setTextColor(cMuted());
        rankStatus.setPadding(0, 0, 0, dp(4));
        rankStatus.setText("");
        v.addView(rankStatus);

        rankEmpty = new TextView(this);
        rankEmpty.setTextSize(12);
        rankEmpty.setTextColor(cMuted2());
        rankEmpty.setGravity(Gravity.CENTER);
        rankEmpty.setPadding(dp(20), dp(24), dp(20), dp(24));
        rankEmpty.setVisibility(View.GONE);
        v.addView(rankEmpty);

        rankAdapter = new SearchAdapter(rankResults);
        rankList = new ListView(this);
        rankList.setAdapter(rankAdapter);
        rankList.setDividerHeight(1);
        v.addView(rankList, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        rankMore = new Button(this);
        styleFlat(rankMore, "加载更多", 13);
        rankMore.setTextColor(cText());
        rankMore.setBackground(flatBg());
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        mlp.topMargin = dp(6);
        v.addView(rankMore, mlp);
        rankMore.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { showMoreRanking(); }
        });

        rankSelectBar = buildSelectBar(rankResults, "rank");

        winToday.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { switchWindow("24h"); }
        });
        winWeek.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { switchWindow("7d"); }
        });
        metLikes.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { switchMetric("likes"); }
        });
        metViews.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { switchMetric("views"); }
        });
        refresh.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { runRanking(); }
        });

        rankList.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            public void onScrollStateChanged(android.widget.AbsListView v, int state) {
                if (state == android.widget.AbsListView.OnScrollListener.SCROLL_STATE_IDLE) {
                    loadVisibleRankThumbs();
                }
            }

            public void onScroll(android.widget.AbsListView v, int first, int visible, int total) { }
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
                showVideoDetail(rankResults.get(pos));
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

    /** 服务器预计算的榜单（GitHub Actions 定时生成，CDN 分发） */
    private volatile boolean staticRankAbandoned = false;

    private static String staticRankFile(String w) {
        return "7d".equals(w) ? "rank_7d.json" : "rank_24h.json";
    }

    private static String staticRankUrl(int which, String w) {
        String f = staticRankFile(w);
        if (which == 0) {
            return "https://github.com/Vanclab/iwara-grab/releases/download/rank-data/" + f;
        }
        return "https://github.com/Vanclab/iwara-grab/releases/download/rank-data/" + f + "?t="
                + (System.currentTimeMillis() / 3600000);
    }

    private File rankThumbDir(String w) {
        File d = new File(getCacheDir(), "rankthumbs_" + w);
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** 一次性把整份封面压缩包拉下来解压，省掉几百次单图请求 */
    /** 静态榜单最多等 7 秒，超时就放弃，别让 CDN 卡住整个排行榜 */
    private boolean loadStaticRank() {
        staticRankAbandoned = false;
        final java.util.concurrent.atomic.AtomicBoolean ok =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        Thread t = new Thread(new Runnable() {
            public void run() { ok.set(loadStaticRankBlocking()); }
        });
        t.setDaemon(true);
        t.start();
        try { t.join(7000); } catch (InterruptedException e) { }
        if (t.isAlive()) {
            staticRankAbandoned = true;
            android.util.Log.w("iwaraRank", "static timeout");
            return false;
        }
        return ok.get();
    }

    private boolean loadStaticRankBlocking() {
        for (int u = 0; u < 2 && !staticRankAbandoned; u++) {
            final String url = staticRankUrl(u, rankWindow);
            try {
                JSONObject o = new JSONObject(httpText(url, null));
                JSONArray a = o.optJSONArray("items");
                if (a == null || a.length() < 20) continue;
                List<VideoItem> got = new ArrayList<VideoItem>();
                for (int i = 0; i < a.length(); i++) {
                    JSONObject x = a.getJSONObject(i);
                    VideoItem it = new VideoItem();
                    it.id = x.optString("id");
                    it.title = x.optString("t");
                    it.uploader = x.optString("u");
                    it.date = x.optString("d");
                    it.likes = x.optLong("l", 0);
                    it.views = x.optLong("v", 0);
                    String th = x.optString("th");
                    it.thumb = th.length() == 0 ? null : th;
                    got.add(it);
                }
                if (staticRankAbandoned) return false;
                synchronized (rankFetched) {
                    rankFetched.clear();
                    rankFetched.addAll(got);
                }
                rankPagesFetched = Math.max(1, got.size() / 50);
                android.util.Log.i("iwaraRank", "static ok " + got.size() + " from " + url);
                return true;
            } catch (Throwable e) {
                android.util.Log.w("iwaraRank", "static fail " + url + " " + e);
            }
        }
        return false;
    }

    private File rankCacheFile(String w) {
        return new File(getFilesDir(), "rank_" + w + ".json");
    }

    private void saveRankCache(final String w) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject o = new JSONObject();
                    o.put("at", System.currentTimeMillis());
                    o.put("pages", rankPagesFetched);
                    JSONArray a = new JSONArray();
                    synchronized (rankFetched) {
                        for (int i = 0; i < rankFetched.size(); i++) {
                            VideoItem it = rankFetched.get(i);
                            JSONObject x = new JSONObject();
                            x.put("id", it.id == null ? "" : it.id);
                            x.put("t", it.title == null ? "" : it.title);
                            x.put("u", it.uploader == null ? "" : it.uploader);
                            x.put("d", it.date == null ? "" : it.date);
                            x.put("l", it.likes);
                            x.put("v", it.views);
                            x.put("th", it.thumb == null ? "" : it.thumb);
                            a.put(x);
                        }
                    }
                    o.put("items", a);
                    FileOutputStream fos = new FileOutputStream(rankCacheFile(w));
                    fos.write(o.toString().getBytes("UTF-8"));
                    fos.close();
                } catch (Throwable e) { }
            }
        }).start();
    }

    private boolean loadRankCache(String w) {
        try {
            File f = rankCacheFile(w);
            if (!f.exists() || f.length() == 0) return false;
            java.io.FileInputStream fis = new java.io.FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int off = 0, n;
            while (off < buf.length && (n = fis.read(buf, off, buf.length - off)) > 0) off += n;
            fis.close();
            JSONObject o = new JSONObject(new String(buf, 0, off, "UTF-8"));
            long at = o.optLong("at", 0);
            if (at < cutoffMillis(w)) return false;
            JSONArray a = o.optJSONArray("items");
            if (a == null || a.length() == 0) return false;
            List<VideoItem> got = new ArrayList<VideoItem>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.getJSONObject(i);
                VideoItem it = new VideoItem();
                it.id = x.optString("id");
                it.title = x.optString("t");
                it.uploader = x.optString("u");
                it.date = x.optString("d");
                it.likes = x.optLong("l", 0);
                it.views = x.optLong("v", 0);
                String th = x.optString("th");
                it.thumb = th.length() == 0 ? null : th;
                got.add(it);
            }
            synchronized (rankFetched) {
                rankFetched.clear();
                rankFetched.addAll(got);
            }
            rankPagesFetched = o.optInt("pages", (rankFetched.size() + 49) / 50);
            rebuildRank(true);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private void switchMetric(String m) {
        rankMetric = m;
        applyRankChips();
        boolean empty;
        synchronized (rankFetched) { empty = rankFetched.isEmpty(); }
        if (empty) {
            if (!loadRankCache(rankWindow)) runRanking();
            return;
        }
        rebuildRank(true);
    }

    private void switchWindow(String w) {
        rankWindow = w;
        applyRankChips();
        rankResults.clear();
        synchronized (rankAll) { rankAll.clear(); }
        synchronized (rankFetched) { rankFetched.clear(); }
        rankPagesFetched = 0;
        rankRunning = false;
        if (rankAdapter != null) rankAdapter.notifyDataSetChanged();
        if (rankStatus != null) rankStatus.setText("");
        if (!loadRankCache(w)) runRanking();
    }

    private static long cutoffMillis(String w) {
        long now = System.currentTimeMillis();
        if ("7d".equals(w)) return now - 7L * 24 * 3600 * 1000;
        return now - 24L * 3600 * 1000;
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

    /** 图床最近一次连不上的时间；短时间内不再反复尝试，免得每张图都卡住 */
    private static volatile long thumbHostDownAt = 0;
    /** 连续失败到一定次数才判定图床不可用，避免一张图失败就整批放弃 */
    private static final java.util.concurrent.atomic.AtomicInteger thumbFailStreak =
            new java.util.concurrent.atomic.AtomicInteger(0);

    /** 复用同一条 TLS 连接连续取图：单张图的瓶颈是握手（1 秒多），不是图片本身（8KB） */
    static class ThumbConn {
        private java.net.Socket raw;
        private javax.net.ssl.SSLSocket ssl;
        private java.io.InputStream in;
        private java.io.OutputStream out;
        private String host;

        void close() {
            try { if (ssl != null) ssl.close(); } catch (Throwable e) { }
            try { if (raw != null) raw.close(); } catch (Throwable e) { }
            ssl = null; raw = null; in = null; out = null;
        }

        boolean isOpen() {
            return ssl != null && !ssl.isClosed() && in != null && out != null;
        }

        boolean connect(String h) {
            close();
            String[] ips;
            if (h.endsWith("iwara.tv")) {
                ips = CF_IPS;
                String lg2 = lastGoodFor(h);
                if (lg2 != null && ips.length > 1 && !lg2.equals(ips[0])) {
                    String[] re = new String[ips.length];
                    re[0] = lg2;
                    int w = 1;
                    for (int i = 0; i < ips.length && w < re.length; i++) {
                        if (!ips[i].equals(lg2)) re[w++] = ips[i];
                    }
                    ips = re;
                }
            } else {
                try {
                    ips = new String[] { java.net.InetAddress.getByName(h).getHostAddress() };
                } catch (Throwable e) {
                    return false;
                }
            }
            int[] ports = { 443 };
            for (int pi = 0; pi < ports.length; pi++) {
                for (int k = 0; k < ips.length && k < 2; k++) {
                    java.net.Socket t = null;
                    try {
                        t = new java.net.Socket();
                        t.connect(new java.net.InetSocketAddress(ips[k], ports[pi]), 2500);
                        t.setSoTimeout(20000);
                        String sni = h.startsWith("files.") ? "api.iwara.tv" : h;
                        javax.net.ssl.SSLSocket st = (javax.net.ssl.SSLSocket)
                                ((javax.net.ssl.SSLSocketFactory) javax.net.ssl.SSLSocketFactory.getDefault())
                                        .createSocket(t, sni, ports[pi], true);
                        st.startHandshake();
                        if (h.endsWith("iwara.tv") && !certMatches(st, sni)) {
                            throw new Exception("cert");
                        }
                        raw = t;
                        ssl = st;
                        in = st.getInputStream();
                        out = st.getOutputStream();
                        host = h;
                        markGood(h, ips[k]);
                        return true;
                    } catch (Throwable e) {
                        if (t != null) { try { t.close(); } catch (Throwable ex) { } }
                    }
                }
            }
            return false;
        }

        private static String readLine(java.io.InputStream is) throws Exception {
            StringBuilder sb = new StringBuilder();
            int c;
            while ((c = is.read()) >= 0) {
                if (c == '\n') break;
                if (c != '\r') sb.append((char) c);
                if (sb.length() > 4096) break;
            }
            if (c < 0 && sb.length() == 0) return null;
            return sb.toString();
        }

        private static void readFully(java.io.InputStream is, byte[] buf, int len) throws Exception {
            int off = 0;
            while (off < len) {
                int n = is.read(buf, off, len - off);
                if (n < 0) throw new java.io.IOException("eof");
                off += n;
            }
        }

        byte[] get(String path) throws Exception {
            String rq = "GET " + path + " HTTP/1.1\r\n"
                    + "Host: " + host + "\r\n"
                    + "User-Agent: " + UA + "\r\n"
                    + "Referer: https://www.iwara.tv/\r\n"
                    + "Accept: image/*,*/*\r\n"
                    + "Connection: keep-alive\r\n\r\n";
            out.write(rq.getBytes("UTF-8"));
            out.flush();
            String status = readLine(in);
            if (status == null) throw new java.io.IOException("no status");
            int sp = status.indexOf(' ');
            int code = 0;
            if (sp > 0 && status.length() > sp + 3) {
                try { code = Integer.parseInt(status.substring(sp + 1, sp + 4)); } catch (Throwable e) { }
            }
            int len = -1;
            boolean chunked = false;
            boolean closeAfter = false;
            String line;
            while ((line = readLine(in)) != null && line.length() > 0) {
                int c = line.indexOf(':');
                if (c <= 0) continue;
                String k = line.substring(0, c).trim().toLowerCase();
                String v = line.substring(c + 1).trim();
                if ("content-length".equals(k)) {
                    try { len = Integer.parseInt(v); } catch (Throwable e) { }
                } else if ("transfer-encoding".equals(k) && v.toLowerCase().contains("chunked")) {
                    chunked = true;
                } else if ("connection".equals(k) && v.toLowerCase().contains("close")) {
                    closeAfter = true;
                }
            }
            if (code != 200 || chunked || len < 0) {
                close();
                throw new java.io.IOException("bad response " + code);
            }
            byte[] body = new byte[len];
            readFully(in, body, len);
            if (closeAfter) close();
            return body;
        }
    }

    private void loadVisibleRankThumbs() {
        if (rankList == null || rankResults.isEmpty()) return;
        int first = rankList.getFirstVisiblePosition();
        int last = rankList.getLastVisiblePosition();
        if (first < 0) first = 0;
        if (last < first) last = first + 8;
        int from = Math.max(0, first - 16);
        int to = Math.min(rankResults.size(), last + 17);
        if (to <= from) return;
        List<VideoItem> window = new ArrayList<VideoItem>(rankResults.subList(from, to));
        loadThumbsFor(window);
    }

    private static final java.util.concurrent.LinkedBlockingQueue<VideoItem> thumbQ =
            new java.util.concurrent.LinkedBlockingQueue<VideoItem>();
    private static final java.util.Set<String> thumbPending =
            java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    private static volatile boolean thumbWorkersUp = false;

    private void loadThumbsFor(final List<VideoItem> list) {
        requestThumbs(list);
    }

    /** 队列式按需加载：可见行一绑定就入队，滚动到哪抓到哪 */
    private void requestThumb(VideoItem it) {
        if (it == null || it.id == null || it.thumb == null) return;
        if (searchThumbs.containsKey(it.id)) return;
        if (!thumbPending.add(it.id)) return;
        thumbQ.offer(it);
        ensureThumbWorkers();
    }

    private void requestThumbs(List<VideoItem> list) {
        if (list == null) return;
        for (int i = 0; i < list.size(); i++) requestThumb(list.get(i));
    }

    private void ensureThumbWorkers() {
        if (thumbWorkersUp) return;
        synchronized (MainActivity.class) {
            if (thumbWorkersUp) return;
            thumbWorkersUp = true;
            for (int w = 0; w < 4; w++) {
                Thread t = new Thread(new Runnable() {
                    public void run() { thumbWorker(); }
                });
                t.setDaemon(true);
                t.start();
            }
        }
    }

    private void thumbWorker() {
        ThumbConn conn = new ThumbConn();
        while (true) {
            VideoItem it;
            try {
                it = thumbQ.poll(5, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                break;
            }
            if (it == null) break;   // 空闲一会就退出，下次有任务再启动
            final String vitId = it.id;
            try {
                final File localDir = rankThumbDir(rankWindow);
                Bitmap bm = null;
                File f = new File(localDir, vitId + ".jpg");
                if (f.exists()) bm = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (bm == null && System.currentTimeMillis() - thumbHostDownAt >= 60000) {
                    java.net.URL u = new java.net.URL(it.thumb);
                    String host = u.getHost();
                    String path = u.getFile();
                    for (int attempt = 0; attempt < 2 && bm == null; attempt++) {
                        try {
                            if (!conn.isOpen() && !conn.connect(host)) {
                                throw new java.io.IOException("connect fail");
                            }
                            byte[] data = conn.get(path);
                            bm = BitmapFactory.decodeByteArray(data, 0, data.length);
                        } catch (Throwable e) {
                            conn.close();
                        }
                    }
                    if (bm == null) {
                        try { bm = fetchBitmap(it.thumb); } catch (Throwable e2) { }
                    }
                }
                if (bm != null) {
                    thumbFailStreak.set(0);
                    synchronized (searchThumbs) { searchThumbs.put(vitId, bm); }
                    ui.post(new Runnable() {
                        public void run() {
                            if (rankAdapter != null) rankAdapter.notifyDataSetChanged();
                            if (searchAdapter != null) searchAdapter.notifyDataSetChanged();
                        }
                    });
                } else if (thumbFailStreak.incrementAndGet() >= 10) {
                    thumbHostDownAt = System.currentTimeMillis();
                    thumbFailStreak.set(0);
                }
            } catch (Throwable e) {
                android.util.Log.w("iwaraRank", "thumb fail " + vitId + " " + e);
            } finally {
                thumbPending.remove(vitId);
            }
        }
        conn.close();
        synchronized (MainActivity.class) {
            if (thumbQ.isEmpty()) thumbWorkersUp = false;
        }
    }

    private void fetchRankPages(int pages) throws Exception {
        for (int i = 0; i < pages; i++) {
            JSONObject d = new JSONObject(httpText(
                    "https://api.iwara.tv/videos?sort=trending&page=" + rankPagesFetched
                            + "&limit=50", null));
            JSONArray arr = d.optJSONArray("results");
            if (arr == null || arr.length() == 0) break;
            List<VideoItem> page = parseItems(arr);
            java.util.HashSet<String> have = new java.util.HashSet<String>();
            for (int k = 0; k < rankFetched.size(); k++) have.add(rankFetched.get(k).id);
            for (int k = 0; k < page.size(); k++) {
                VideoItem it = page.get(k);
                if (it.id != null && have.add(it.id)) rankFetched.add(it);
            }
            rankPagesFetched++;
            final int got = rankFetched.size();
            ui.post(new Runnable() {
                public void run() {
                    if (rankStatus != null) rankStatus.setText("已抓 " + got + " 条…");
                    rebuildRank(true);
                }
            });
            if (arr.length() < 50) break;
        }
    }

    private void rebuildRank(final boolean first) {
        long cutoff = cutoffMillis(rankWindow);
        List<VideoItem> filtered = new ArrayList<VideoItem>();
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
                if (rankAdapter != null) rankAdapter.notifyDataSetChanged();
                rankRunning = false;
                updateRankStatus();
                loadVisibleRankThumbs();
            }
        });
    }

    private void updateRankStatus() {
        if (rankStatus == null) return;
        boolean byLikes = "likes".equals(rankMetric);
        String winLabel = windowLabel(rankWindow);
        rankStatus.setText(winLabel + " · "
                + (byLikes ? "按点赞" : "按播放") + " · 显示 " + rankResults.size()
                + " / " + rankAll.size() + "（已抓 " + rankFetched.size() + " 条）");
        boolean empty = rankResults.isEmpty();
        if (rankEmpty != null) {
            if (empty && !rankRunning) {
                String hint;
                if ("7d".equals(rankWindow)) {
                    hint = "最近 7 天没有符合的内容\n点「刷新榜单」重新抓取，或看看「热门 24 小时」";
                } else {
                    hint = "最近 24 小时没有符合的内容\n点「刷新榜单」重新抓取，或看看「热门 7 天」";
                }
                rankEmpty.setText(hint);
                rankEmpty.setVisibility(View.VISIBLE);
            } else {
                rankEmpty.setVisibility(View.GONE);
            }
        }
        if (rankMore != null) {
            boolean more = rankResults.size() < rankAll.size() || rankPagesFetched < 20;
            rankMore.setVisibility(more && !empty ? View.VISIBLE : View.GONE);
        }
    }

    private void runRanking() {
        if (rankRunning) return;
        rankRunning = true;
        final int initial = "7d".equals(rankWindow) ? 20 : 4;
        rankStatus.setText("抓取中（" + (initial * 50) + " 条以内）…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    synchronized (rankFetched) {
                        rankFetched.clear();
                        rankPagesFetched = 0;
                    }
                    if (!loadStaticRank()) fetchRankPages(initial);
                    ui.post(new Runnable() {
                        public void run() { rebuildRank(true); }
                    });
                    saveRankCache(rankWindow);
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
                    saveRankCache(rankWindow);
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

    private void refreshHistory() {
        // 只在弹窗打开时实时刷新内容
        if (histPopup != null && histPopup.isShowing()) showHistoryPopup();
    }

    private void dismissHistory() {
        try {
            if (histPopup != null && histPopup.isShowing()) histPopup.dismiss();
        } catch (Throwable e) { }
    }

    /** 搜索框下方的历史记录下拉（像浏览器地址栏那样） */
    private void showHistoryPopup() {
        try {
            dismissHistory();
            if (searchRow == null || searchInput == null) return;
            JSONArray a = new JSONArray(prefs.getString("shist", "[]"));
            if (a.length() == 0) return;

            LinearLayout panel = new LinearLayout(this);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackgroundColor(cCard());
            panel.setPadding(dp(2), dp(4), dp(2), dp(4));

            final android.widget.ScrollView sc = new android.widget.ScrollView(this);
            sc.setVerticalScrollBarEnabled(true);
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            int rows = 0;
            for (int i = 0; i < a.length(); i++) {
                final String q = a.optString(i, "");
                if (q.length() == 0) continue;
                rows++;
                LinearLayout item = new LinearLayout(this);
                item.setOrientation(LinearLayout.HORIZONTAL);
                item.setGravity(Gravity.CENTER_VERTICAL);
                item.setPadding(dp(12), dp(9), dp(12), dp(9));

                TextView clock = new TextView(this);
                clock.setText("↻");
                clock.setTextSize(14);
                clock.setTextColor(cMuted());
                item.addView(clock);

                TextView tv = new TextView(this);
                tv.setText(q);
                tv.setTextSize(14);
                tv.setTextColor(cText());
                tv.setSingleLine(true);
                tv.setEllipsize(TextUtils.TruncateAt.END);
                tv.setPadding(dp(10), 0, 0, 0);
                item.addView(tv, new LinearLayout.LayoutParams(0,
                        LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                TextView arrow = new TextView(this);
                arrow.setText("↖");
                arrow.setTextSize(14);
                arrow.setTextColor(cMuted());
                item.addView(arrow);

                item.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View x) {
                        dismissHistory();
                        if (searchInput != null) searchInput.setText(q);
                        doSearch(q, false);
                    }
                });
                list.addView(item, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT));
            }
            if (rows == 0) return;

            // 底部清空
            TextView clear = new TextView(this);
            clear.setText("清空搜索历史");
            clear.setTextSize(12);
            clear.setTextColor(cAccent());
            clear.setGravity(Gravity.CENTER);
            clear.setPadding(0, dp(9), 0, dp(9));
            clear.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    prefs.edit().remove("shist").apply();
                    dismissHistory();
                }
            });
            list.addView(clear, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));

            sc.addView(list);
            int h = Math.min(dp(22 + rows * 44), dp(360));
            panel.addView(sc, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, h));

            int w = Math.max(searchRow.getWidth(),
                    Math.max(dp(220), searchInput.getWidth()));
            if (w <= 0) w = getResources().getDisplayMetrics().widthPixels - dp(32);
            android.widget.PopupWindow pw = new android.widget.PopupWindow(
                    panel, w, LinearLayout.LayoutParams.WRAP_CONTENT, false);
            pw.setOutsideTouchable(true);
            pw.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            pw.setTouchInterceptor(new View.OnTouchListener() {
                public boolean onTouch(View vv, android.view.MotionEvent ev) {
                    if (ev.getAction() == android.view.MotionEvent.ACTION_OUTSIDE) {
                        dismissHistory();
                        return true;
                    }
                    return false;
                }
            });
            pw.showAsDropDown(searchRow, 0, dp(6));
            histPopup = pw;
        } catch (Throwable e) { }
    }

    private void addHistory(String q) {
        if (q == null) return;
        q = q.trim();
        if (q.length() == 0) return;
        try {
            JSONArray old = new JSONArray(prefs.getString("shist", "[]"));
            JSONArray a = new JSONArray();
            a.put(q);
            for (int i = 0; i < old.length() && a.length() < 30; i++) {
                String v = old.optString(i, "");
                if (v.length() == 0 || v.equals(q)) continue;
                a.put(v);
            }
            prefs.edit().putString("shist", a.toString()).apply();
            refreshHistory();
        } catch (Throwable e) { }
    }

    // ---------- 随机推荐（搜索框为空时） ----------

    private void loadTagPrefs() {
        posTags = splitTags(prefs.getString("rtag_pos", ""));
        negTags = splitTags(prefs.getString("rtag_neg", ""));
    }

    private static String normTag(String t) {
        if (t == null) return "";
        t = t.trim().toLowerCase();
        while (t.startsWith("#")) t = t.substring(1);
        t = t.replaceAll("\\s+", "_");
        return t;
    }

    private static String[] splitTags(String raw) {
        if (raw == null) return new String[0];
        String[] parts = raw.split("[,，\\s]+");
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < parts.length; i++) {
            String t = normTag(parts[i]);
            if (t.length() == 0 || out.contains(t)) continue;
            out.add(t);
            if (out.size() >= 10) break;
        }
        return out.toArray(new String[0]);
    }

    private static String joinTags(String[] tags) {
        if (tags == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tags.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(tags[i]);
        }
        return sb.toString();
    }

    private static String tagLabel(String prefix, String[] tags) {
        if (tags == null || tags.length == 0) return prefix + "标签  ▼";
        String s = joinTags(tags);
        if (s.length() > 14) s = s.substring(0, 14) + "…";
        return prefix + ": " + s + " ▼";
    }

    private void showTagDialog(final boolean positive) {
        final String[] cur = positive ? posTags : negTags;
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(10), dp(18), dp(4));

        final EditText et = new EditText(this);
        et.setText(joinTags(cur));
        et.setHint("多个标签用逗号或空格分隔");
        et.setTextSize(14);
        et.setSingleLine(false);
        box.addView(et);

        TextView hint = new TextView(this);
        hint.setText("点下面标签开关，也可以在上面手动输入");
        hint.setTextSize(11);
        hint.setTextColor(cMuted());
        hint.setPadding(0, dp(6), 0, dp(6));
        box.addView(hint);

        final LinearLayout chipsBox = new LinearLayout(this);
        chipsBox.setOrientation(LinearLayout.VERTICAL);
        android.widget.ScrollView sc = new android.widget.ScrollView(this);
        sc.setVerticalScrollBarEnabled(true);
        sc.addView(chipsBox);
        box.addView(sc, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(300)));

        final java.util.Set<String> chosen = new java.util.LinkedHashSet<String>();
        for (String t : splitTags(et.getText().toString())) chosen.add(t);

        fillTagChips(chipsBox, chosen, et);

        new AlertDialog.Builder(this)
                .setTitle(positive ? "正向标签（更倾向）" : "负向标签（排除）")
                .setMessage(positive ? "命中的视频更容易被随机到" : "带这些标签的视频不会出现")
                .setView(box)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        String[] tags = splitTags(et.getText().toString());
                        if (positive) posTags = tags;
                        else negTags = tags;
                        prefs.edit().putString(positive ? "rtag_pos" : "rtag_neg",
                                joinTags(tags)).apply();
                        applyModeStyle();
                        applySortStyle();
                        if (randomMode) loadRandomFeed();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    /** 分类预设 chip + 当前已选 chip；点一下加入，再点移除 */
    private void fillTagChips(final LinearLayout box, final java.util.Set<String> chosen,
                              final EditText et) {
        box.removeAllViews();
        java.util.Set<String> listed = new java.util.HashSet<String>();
        for (int c = 0; c < PRESET_CATS.length; c++) {
            String[] cat = PRESET_CATS[c];
            java.util.List<String> tags = new ArrayList<String>();
            for (int i = 1; i < cat.length; i++) {
                if (listed.add(cat[i])) tags.add(cat[i]);
            }
            if (tags.isEmpty()) continue;
            TextView head = new TextView(this);
            head.setText(cat[0]);
            head.setTextSize(11);
            head.setTextColor(cMuted());
            head.setPadding(0, dp(8), 0, dp(2));
            box.addView(head);
            addChipFlow(box, tags, chosen, et);
        }
        java.util.List<String> extra = new ArrayList<String>();
        for (String t : chosen) if (!listed.contains(t)) extra.add(t);
        if (!extra.isEmpty()) {
            TextView head = new TextView(this);
            head.setText("已选 / 自定义");
            head.setTextSize(11);
            head.setTextColor(cMuted());
            head.setPadding(0, dp(8), 0, dp(2));
            box.addView(head);
            addChipFlow(box, extra, chosen, et);
        }
    }

    /** 把一组标签按宽度换行排成 chips */
    private void addChipFlow(final LinearLayout box, final java.util.List<String> tags,
                             final java.util.Set<String> chosen, final EditText et) {
        int maxW = getResources().getDisplayMetrics().widthPixels - dp(72);
        LinearLayout row = null;
        int used = 0;
        int gap = dp(6);
        boolean first = true;
        for (final String tag : tags) {
            boolean on = chosen.contains(tag);
            TextView chip = new TextView(this);
            chip.setText(tag);
            chip.setTextSize(12);
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setIncludeFontPadding(false);
            chip.setPadding(dp(10), dp(5), dp(10), dp(5));
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(dp(13));
            bg.setColor(on ? 0xFF9E9E9E : cCard());
            chip.setBackground(bg);
            chip.setTextColor(on ? 0xFFFFFFFF : cText());
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    if (chosen.contains(tag)) chosen.remove(tag);
                    else if (chosen.size() < 10) chosen.add(tag);
                    et.setText(joinTags(chosen.toArray(new String[0])));
                    fillTagChips(box, chosen, et);
                }
            });
            int chipW = dp(tag.length() * 7 + 24);
            if (row == null || used + chipW + gap > maxW) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                if (!first) row.setPadding(0, gap, 0, 0);
                first = false;
                box.addView(row);
                used = 0;
            } else {
                used += gap;
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(28));
            lp.rightMargin = gap;
            row.addView(chip, lp);
            used += chipW;
        }
    }

    private static boolean hasTag(String[] tags, String tag) {
        if (tags == null || tag == null) return false;
        for (int i = 0; i < tags.length; i++) if (tag.equals(tags[i])) return true;
        return false;
    }

    private static String[] addTag(String[] tags, String tag) {
        if (hasTag(tags, tag)) return tags;
        int n = tags == null ? 0 : tags.length;
        if (n >= 10) return tags;
        String[] out = new String[n + 1];
        if (n > 0) System.arraycopy(tags, 0, out, 0, n);
        out[n] = tag;
        return out;
    }

    private static String[] removeTag(String[] tags, String tag) {
        if (tags == null || !hasTag(tags, tag)) return tags;
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < tags.length; i++) if (!tag.equals(tags[i])) out.add(tags[i]);
        return out.toArray(new String[0]);
    }

    /** 详情页长按标签：加入/移出 正向/负向标签 */
    private void showTagAction(final String id) {
        final String tag = normTag(id);
        if (tag.length() == 0) return;
        final boolean inPos = hasTag(posTags, tag);
        final boolean inNeg = hasTag(negTags, tag);
        final String[] items = new String[] {
                inPos ? "移出正向标签" : "加入正向标签",
                inNeg ? "移出负向标签" : "加入负向标签"
        };
        new AlertDialog.Builder(this)
                .setTitle("#" + tag)
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        if (w == 0) {
                            if (inPos) posTags = removeTag(posTags, tag);
                            else {
                                posTags = addTag(posTags, tag);
                                negTags = removeTag(negTags, tag);
                            }
                        } else {
                            if (inNeg) negTags = removeTag(negTags, tag);
                            else {
                                negTags = addTag(negTags, tag);
                                posTags = removeTag(posTags, tag);
                            }
                        }
                        prefs.edit().putString("rtag_pos", joinTags(posTags))
                                .putString("rtag_neg", joinTags(negTags)).apply();
                        applyModeStyle();
                        applySortStyle();
                        if (randomMode) loadRandomFeed();
                        toast(w == 0 ? (inPos ? "已移出正向：" : "已加入正向：") + tag
                                : (inNeg ? "已移出负向：" : "已加入负向：") + tag);
                    }
                })
                .show();
    }

    private void enterRandomMode() {
        if (randomMode || searchAdapter == null) return;
        randomMode = true;
        if (randomBar != null) randomBar.setVisibility(View.VISIBLE);
        if (pagerBar != null) pagerBar.setVisibility(View.GONE);
        applyModeStyle();
        applySortStyle();
        loadRandomFeed();
    }

    private void exitRandomMode() {
        if (!randomMode) return;
        randomMode = false;
        if (randomBar != null) randomBar.setVisibility(View.GONE);
        applyModeStyle();
        applySortStyle();
    }

    private double ageDays(String date) {
        try {
            java.text.SimpleDateFormat f = new java.text.SimpleDateFormat(
                    "yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            java.util.Date d = f.parse(date);
            return (System.currentTimeMillis() - d.getTime()) / 86400000.0;
        } catch (Throwable e) {
            return 30;
        }
    }

    /** 基础分（新鲜度/播放/点赞）+ 正标签加分，命中负标签直接 0 */
    private double scoreVideo(VideoItem it, String[] pos, String[] neg) {
        if (it == null) return 0;
        double days = ageDays(it.date);
        double F = 0.30 + 0.70 * Math.exp(-Math.max(0, days) / 90.0);
        double P = Math.min(1.0, Math.log10(1 + Math.max(0, it.views)) / 6.0);
        double L = Math.min(1.0, Math.log10(1 + Math.max(0, it.likes)) / 5.0);
        double s = 0.35 * F + 0.35 * P + 0.30 * L;
        String tags = "," + (it.tags == null ? "" : it.tags) + ",";
        if (neg != null) {
            for (int i = 0; i < neg.length; i++) {
                if (neg[i].length() > 0 && tags.contains("," + neg[i] + ",")) return 0;
            }
        }
        int hit = 0;
        if (pos != null) {
            for (int i = 0; i < pos.length; i++) {
                if (pos[i].length() > 0 && tags.contains("," + pos[i] + ",")) hit++;
            }
        }
        s += Math.min(0.45, 0.15 * hit);
        return s;
    }

    private List<VideoItem> weightedSample(List<VideoItem> pool, int want,
                                           String[] pos, String[] neg) {
        List<VideoItem> cand = new ArrayList<VideoItem>();
        List<Double> w = new ArrayList<Double>();
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < pool.size(); i++) {
            VideoItem it = pool.get(i);
            if (it == null || it.id == null || it.id.length() == 0) continue;
            if (!seen.add(it.id)) continue;
            if (randomShown.contains(it.id)) continue;
            double sc = scoreVideo(it, pos, neg);
            if (sc <= 0) continue;
            cand.add(it);
            w.add(Math.pow(sc, 3));
        }
        List<VideoItem> out = new ArrayList<VideoItem>();
        Map<String, Integer> perAuthor = new HashMap<String, Integer>();
        while (out.size() < want && !cand.isEmpty()) {
            double total = 0;
            for (int i = 0; i < w.size(); i++) total += w.get(i);
            if (total <= 0) break;
            double r = rnd.nextDouble() * total;
            int idx = 0;
            while (idx < w.size() - 1 && r > w.get(idx)) {
                r -= w.get(idx);
                idx++;
            }
            VideoItem pick = cand.get(idx);
            String au = pick.uploader == null ? "" : pick.uploader;
            Integer c = perAuthor.get(au);
            if (c != null && c >= 2) {
                cand.remove(idx);
                w.remove(idx);
                continue;
            }
            perAuthor.put(au, c == null ? 1 : c + 1);
            out.add(pick);
            cand.remove(idx);
            w.remove(idx);
        }
        for (int i = 0; i < out.size(); i++) randomShown.add(out.get(i).id);
        if (randomShown.size() > 400) randomShown.clear();
        return out;
    }

    /** 读取本地候选池（首次会从 Release 下载） */
    private boolean ensurePoolLocal() {
        if (randomPool != null && randomPool.size() > 100) return true;
        try {
            File f = new File(getFilesDir(), "random_pool.gz");
            if (!f.exists() || f.length() < 1000) return false;
            java.io.InputStream in = new java.util.zip.GZIPInputStream(
                    new java.io.BufferedInputStream(new java.io.FileInputStream(f)));
            java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONObject o = new JSONObject(new String(bo.toByteArray(), "UTF-8"));
            JSONArray arr = o.optJSONArray("items");
            if (arr == null || arr.length() < 100) return false;
            List<VideoItem> list = parseItems(arr);
            if (list.size() < 100) return false;
            randomPool = list;
            return true;
        } catch (Throwable e) {
            android.util.Log.w("iwaraRand", "pool load fail " + e);
            return false;
        }
    }

    /** 池子超过 6 小时就在后台更新一次 */
    private void maybeRefreshPool() {
        try {
            File f = new File(getFilesDir(), "random_pool.gz");
            long now = System.currentTimeMillis();
            if (f.exists() && f.length() > 1000 && now - f.lastModified() < 6 * 3600000L) return;
            if (poolDownloading) return;
            poolDownloading = true;
            new Thread(new Runnable() {
                public void run() {
                    Http r = null;
                    try {
                        r = open(RANDOM_POOL_URL, null);
                        if (r.code == 200) {
                            File tmp = new File(getFilesDir(), "random_pool.gz.tmp");
                            java.io.FileOutputStream fos = new java.io.FileOutputStream(tmp);
                            byte[] buf = new byte[16384];
                            int n;
                            while ((n = r.body.read(buf)) > 0) fos.write(buf, 0, n);
                            fos.close();
                            File dst = new File(getFilesDir(), "random_pool.gz");
                            if (dst.exists()) dst.delete();
                            tmp.renameTo(dst);
                            randomPool = null;
                            android.util.Log.i("iwaraRand", "pool updated " + dst.length());
                        }
                    } catch (Throwable e) {
                        android.util.Log.w("iwaraRand", "pool download fail " + e);
                    } finally {
                        try { if (r != null) r.close(); } catch (Throwable e) { }
                        poolDownloading = false;
                    }
                }
            }).start();
        } catch (Throwable e) { }
    }

    private void loadRandomFeed() {
        if (randomLoading) return;
        randomLoading = true;
        if (loadingText != null) {
            loadingText.setVisibility(View.VISIBLE);
            loadingText.setText("随机挑选中…");
        }
        final String[] pos = posTags;
        final String[] neg = negTags;
        new Thread(new Runnable() {
            public void run() {
                List<VideoItem> got = new ArrayList<VideoItem>();
                String err = null;
                try {
                    // 1) 本地候选池（全历史索引，秒出）
                    if (ensurePoolLocal() && randomPool != null) {
                        got = weightedSample(randomPool, 30, pos, neg);
                        if (got.size() < 6) {
                            randomShown.clear();
                            got = weightedSample(randomPool, 30, pos, neg);
                        }
                    }
                    // 2) 没有池子时回退：随机翻页
                    if (got.isEmpty()) {
                        List<VideoItem> pool = new ArrayList<VideoItem>();
                        int tries = 0;
                        while (pool.size() < 100 && tries < 4) {
                            tries++;
                            try {
                                int page = rnd.nextInt(600);
                                String body = apiJson("GET",
                                        "/videos?limit=50&sort=date&page=" + page, null);
                                JSONObject j = new JSONObject(body);
                                JSONArray arr = j.optJSONArray("results");
                                if (arr == null) continue;
                                pool.addAll(parseItems(arr));
                            } catch (Throwable e) {
                                android.util.Log.w("iwaraRand", "page fail " + e);
                            }
                        }
                        got = weightedSample(pool, 30, pos, neg);
                    }
                } catch (Throwable e) {
                    err = String.valueOf(e.getMessage());
                }
                maybeRefreshPool();
                final List<VideoItem> fin = got;
                final String ferr = err;
                ui.post(new Runnable() {
                    public void run() {
                        randomLoading = false;
                        if (!randomMode) return;
                        if (loadingText != null) loadingText.setVisibility(View.GONE);
                        if (fin.isEmpty()) {
                            toast(ferr != null ? ("加载失败：" + ferr) : "没有符合条件的视频，换个标签试试");
                            return;
                        }
                        selecting = false;
                        selectedIds.clear();
                        refreshSelection();
                        results.clear();
                        allResults.clear();
                        results.addAll(fin);
                        allResults.addAll(fin);
                        if (searchAdapter != null) searchAdapter.notifyDataSetChanged();
                        if (pagerBar != null) pagerBar.setVisibility(View.GONE);
                        loadSearchThumbs();
                    }
                });
            }
        }).start();
    }

    private void doSearch(final String text, final boolean more) {
        if (more) { loadVideos(lastFilter, lastLabel, true); return; }
        dismissHistory();
        exitRandomMode();
        final String q = text == null ? "" : text.trim();
        if (q.length() == 0) { toast("先输入点东西"); return; }
        lastQuery = q;
        addHistory(q);
        toast("搜索中…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    String enc = URLEncoder.encode(q, "UTF-8").replace("+", "%20");

                    if ("title".equals(searchMode)) {
                        fetchPath = "search";
                        knownTotal = -1;
                        loadVideos("query=" + enc + "&type=videos&sort=" + searchSort,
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
                "https://api.iwara.tv/search?query=" + enc + "&type=users&limit=8", null));
        JSONArray ur = users.optJSONArray("results");
        List<String[]> out = new ArrayList<String[]>();
        if (ur == null) return out;

        // 服务端已过滤封禁账号，这里再兜一层；最多检查 4 个候选
        List<JSONObject> cands = new ArrayList<JSONObject>();
        for (int i = 0; i < ur.length() && cands.size() < 4; i++) {
            JSONObject u = ur.getJSONObject(i);
            if (u.optString("id", "").length() == 0) continue;
            if ("banned".equalsIgnoreCase(u.optString("status", ""))) continue;
            cands.add(u);
        }
        if (cands.isEmpty()) return out;

        // 并行检查作品数，总耗时≈最慢的一个
        java.util.concurrent.ExecutorService pool =
                java.util.concurrent.Executors.newFixedThreadPool(Math.min(4, cands.size()));
        List<java.util.concurrent.Future<Boolean>> fs =
                new ArrayList<java.util.concurrent.Future<Boolean>>();
        for (int i = 0; i < cands.size(); i++) {
            final String uid = cands.get(i).optString("id");
            fs.add(pool.submit(new java.util.concurrent.Callable<Boolean>() {
                public Boolean call() { return hasWorks(uid); }
            }));
        }
        for (int i = 0; i < cands.size(); i++) {
            boolean ok;
            try { ok = Boolean.TRUE.equals(fs.get(i).get()); } catch (Throwable e) { ok = false; }
            if (!ok) continue;
            JSONObject u = cands.get(i);
            out.add(new String[] { "user", u.optString("id"),
                    "作者：" + u.optString("name") + " (@" + u.optString("username") + ")" });
        }
        pool.shutdown();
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

    /** 标签胶囊：按类型淡色区分，超过 3 行折叠成 +N */
    private void renderTags(final LinearLayout box, JSONArray tags, boolean expanded) {
        if (box == null) return;
        if (tags == null || tags.length() == 0) {
            box.setVisibility(View.GONE);
            return;
        }
        box.removeAllViews();
        box.setVisibility(View.VISIBLE);
        final int maxW = getResources().getDisplayMetrics().widthPixels - dp(32);
        LinearLayout row = null;
        int used = 0;
        int rows = 0;
        int shown = 0;
        final int total = tags.length();
        for (int i = 0; i < total; i++) {
            JSONObject t = tags.optJSONObject(i);
            if (t == null) continue;
            final String id = t.optString("id", "");
            if (id.length() == 0) continue;
            String type = t.optString("type", "general");
            TextView chip = new TextView(this);
            chip.setText(id);
            chip.setTextSize(11);
            chip.setSingleLine(true);
            chip.setGravity(Gravity.CENTER);
            chip.setIncludeFontPadding(false);
            chip.setPadding(dp(10), dp(5), dp(10), dp(5));
            int[] colors = tagColors(type);
            android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
            bg.setCornerRadius(dp(13));
            bg.setColor(colors[0]);
            chip.setBackground(bg);
            chip.setTextColor(colors[1]);
            chip.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { searchTag(id); }
            });
            chip.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    showTagAction(id);
                    return true;
                }
            });
            int chipW = dp(id.length() * 7 + 22);
            int gap = dp(6);
            if (rows >= 3 && !expanded) break;
            if (row == null || used + chipW + gap > maxW) {
                if (rows == 3 && !expanded) break;
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                if (rows > 0) row.setPadding(0, gap, 0, 0);
                box.addView(row);
                rows++;
                used = 0;
            } else {
                used += gap;
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(26));
            lp.rightMargin = gap;
            row.addView(chip, lp);
            used += chipW;
            shown++;
        }
        if (shown < total) {
            final int rest = total - shown;
            TextView more = new TextView(this);
            more.setText("+" + rest);
            more.setTextSize(11);
            more.setGravity(Gravity.CENTER);
            more.setIncludeFontPadding(false);
            more.setPadding(dp(10), dp(5), dp(10), dp(5));
            int[] mc = tagColors("general");
            android.graphics.drawable.GradientDrawable mbg = new android.graphics.drawable.GradientDrawable();
            mbg.setCornerRadius(dp(13));
            mbg.setColor(mc[0]);
            more.setBackground(mbg);
            more.setTextColor(mc[1]);
            more.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { renderTags(box, tags, true); }
            });
            if (row == null) {
                row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                box.addView(row);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, dp(26));
            lp.rightMargin = dp(6);
            row.addView(more, lp);
        }
    }

    /** 分类/角色/普通标签各用一档淡色，避免抢标题 */
    private int[] tagColors(String type) {
        int fg;
        if ("category".equals(type)) fg = cAccent();
        else if ("character".equals(type)) fg = 0xFFB07A4E;
        else if ("copyright".equals(type)) fg = 0xFF6E8FA6;
        else fg = cText2();
        int bg = mixColor(fg, cBg(), 0.16f);
        return new int[] { bg, fg };
    }

    private static int mixColor(int fg, int bg, float ratio) {
        int r = (int) (Color.red(fg) * ratio + Color.red(bg) * (1 - ratio));
        int g = (int) (Color.green(fg) * ratio + Color.green(bg) * (1 - ratio));
        int b = (int) (Color.blue(fg) * ratio + Color.blue(bg) * (1 - ratio));
        return Color.rgb(r, g, b);
    }

    /** 点标签：切到搜索页、模式设为 Tag、直接搜 */
    private void searchTag(final String tag) {
        searchMode = "tag";
        try { applyModeStyle(); } catch (Throwable e) { }
        if (searchInput != null) {
            searchInput.setText(tag);
            try { prefs.edit().putString("stext", tag).apply(); } catch (Throwable e) { }
        }
        try { showTab(1); } catch (Throwable e) { }
        loadVideos("tags=" + tag + "&sort=date", "标签 " + tag, false);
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

    private void setSort(String s) {
        searchSort = s;
        applySortStyle();
        if ("title".equals(searchMode) && lastQuery.length() > 0) doSearch(lastQuery, false);
    }

    private void applySortStyle() {
        try { prefs.edit().putString("ssort", searchSort).apply(); } catch (Throwable e) { }
        if (sortBtn == null) return;
        if (randomMode) {
            sortBtn.setText(tagLabel("－负", negTags));
            return;
        }
        String label = "相关";
        if ("date".equals(searchSort)) label = "最新";
        else if ("views".equals(searchSort)) label = "播放";
        else if ("likes".equals(searchSort)) label = "点赞";
        sortBtn.setText(label + "  ▼");
    }

    private void applyModeStyle() {
        try { prefs.edit().putString("smode", searchMode).apply(); } catch (Throwable e) { }
        if (modeBtn == null) return;
        if (randomMode) {
            modeBtn.setText(tagLabel("＋正", posTags));
            return;
        }
        String label = "标题";
        if ("tag".equals(searchMode)) label = "Tag";
        else if ("author".equals(searchMode)) label = "作者名";
        else if ("link".equals(searchMode)) label = "作者链接";
        modeBtn.setText(label + "  ▼");
    }

    /**
     * 选择栏作为浮层挂在 contentBox 上，不占页面布局空间（不会把「显示更多」顶上去）。
     * anchor 为页面底部按钮（显示更多 / 分页），浮层贴在它上方，二者不重叠。
     */
    private void showSelectBar(final LinearLayout bar, final View anchor) {
        if (bar == null) return;
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        lp.leftMargin = dp(8);
        lp.rightMargin = dp(8);
        lp.bottomMargin = dp(70);
        if (bar.getParent() != contentBox) {
            if (bar.getParent() instanceof ViewGroup) {
                try { ((ViewGroup) bar.getParent()).removeView(bar); } catch (Throwable e) { }
            }
            contentBox.addView(bar, lp);
        } else {
            bar.setLayoutParams(lp);
        }
        bar.setVisibility(View.VISIBLE);
        try { contentBox.bringChildToFront(bar); } catch (Throwable e) { }
        if (anchor == null) return;
        contentBox.post(new Runnable() {
            public void run() {
                try {
                    if (bar.getVisibility() != View.VISIBLE) return;
                    if (anchor.getVisibility() != View.VISIBLE) return;
                    int[] cb = new int[2];
                    contentBox.getLocationOnScreen(cb);
                    int[] ab = new int[2];
                    anchor.getLocationOnScreen(ab);
                    int anchorTop = ab[1] - cb[1];
                    FrameLayout.LayoutParams p2 = (FrameLayout.LayoutParams) bar.getLayoutParams();
                    if (p2 == null) return;
                    int m = contentBox.getHeight() - anchorTop + dp(12);
                    p2.bottomMargin = Math.max(dp(70), m);
                    bar.setLayoutParams(p2);
                } catch (Throwable e) { }
            }
        });
    }

    private LinearLayout buildSelectBar(final List<VideoItem> data, final String scope) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setVisibility(View.GONE);
        // 浮在胶囊导航之上，留出胶囊高度，避免被胶囊遮住点不到
        android.graphics.drawable.GradientDrawable sbbg = new android.graphics.drawable.GradientDrawable();
        sbbg.setCornerRadius(dp(16));
        sbbg.setColor(cCard());
        sbbg.setStroke(dp(1), dark ? 0xFF3A3A3A : 0xFFE6E0D8);
        bar.setBackground(sbbg);
        bar.setElevation(dp(6));
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setClipChildren(false);
        bar.setClipToPadding(false);
        bar.setPadding(dp(6), dp(7), dp(6), dp(7));
        bar.setMinimumHeight(dp(54));

        final TextView count = new TextView(this);
        count.setTextSize(13);
        count.setTextColor(cText2());
        count.setGravity(Gravity.CENTER_VERTICAL);
        count.setSingleLine(true);
        count.setPadding(dp(10), 0, 0, 0);
        bar.addView(count, new LinearLayout.LayoutParams(0, dp(38), 1f));

        Button all = new Button(this);
        styleFlat(all, "全选", 13);
        all.setTextColor(cText());
        all.setBackground(flatBg());
        bar.addView(all, new LinearLayout.LayoutParams(dp(56), dp(38)));

        Button dl = new Button(this);
        styleFlat(dl, "下载", 13);
        dl.setTextColor(Color.parseColor("#FFFFFF"));
        android.graphics.drawable.GradientDrawable dlbg = flatBg();
        dlbg.setColor(cAccent());
        dl.setBackground(dlbg);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(56), dp(38));
        slp.leftMargin = dp(6);
        bar.addView(dl, slp);

        Button cancel = new Button(this);
        styleFlat(cancel, "取消", 13);
        cancel.setTextColor(cText());
        cancel.setBackground(flatBg());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(56), dp(38));
        clp.leftMargin = dp(6);
        bar.addView(cancel, clp);

        if ("search".equals(scope)) { selectCount = count; selectBar = bar; }
        else if ("rank".equals(scope)) { rankSelectCount = count; rankSelectBar = bar; }
        else { authorSelectCount = count; authorSelectBar = bar; }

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
                        enqueue(id, data.get(i).title);
                        n++;
                    }
                }
                selectedIds.clear();
                selecting = false;
                refreshSelection();
                toast("已加入队列 " + n + " 个");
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

    private void setSelCountText(TextView tv) {
        if (tv == null) return;
        String n = String.valueOf(selectedIds.size());
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder();
        sb.append("已选 ");
        int st = sb.length();
        sb.append(n);
        sb.setSpan(new android.text.style.ForegroundColorSpan(cAccent()), st, sb.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new android.text.style.RelativeSizeSpan(1.35f), st, sb.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), st, sb.length(),
                android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(" 个");
        tv.setText(sb);
    }

    private void refreshSelection() {
        setSelCountText(selectCount);
        setSelCountText(rankSelectCount);
        setSelCountText(authorSelectCount);
        boolean searchSel = selecting && "search".equals(selScope);
        boolean rankSel = selecting && "rank".equals(selScope);
        boolean authorSel = selecting && "author".equals(selScope);
        if (selectBar != null) selectBar.setVisibility(searchSel ? View.VISIBLE : View.GONE);
        if (rankSelectBar != null) rankSelectBar.setVisibility(rankSel ? View.VISIBLE : View.GONE);
        if (authorSelectBar != null) authorSelectBar.setVisibility(authorSel ? View.VISIBLE : View.GONE);
        boolean moreShown = rankMore != null && rankMore.getVisibility() == View.VISIBLE;
        boolean pagerShown = pagerBar != null && pagerBar.getVisibility() == View.VISIBLE;
        if (rankSel) showSelectBar(rankSelectBar, moreShown ? rankMore : null);
        else if (searchSel) showSelectBar(selectBar, pagerShown ? pagerBar : null);
        else if (authorSel) showSelectBar(authorSelectBar, null);
        if (authorAdapter != null) authorAdapter.notifyDataSetChanged();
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
                nums[i].setTextColor(cur ? Color.WHITE : cText());
                android.graphics.drawable.GradientDrawable bg = flatBg();
                if (cur) bg.setColor(cAccent());
                nums[i].setBackground(bg);
                nums[i].setEnabled(true);
            } else {
                nums[i].setText("");
                nums[i].setVisibility(View.INVISIBLE);
            }
        }
    }

    List<VideoItem> parseItems(JSONArray arr) throws Exception {
        List<VideoItem> out = new ArrayList<VideoItem>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            JSONObject inner = o.optJSONObject("video");
            if (inner == null) inner = o.optJSONObject("image");
            if (inner == null) inner = o.optJSONObject("post");
            if (inner != null) o = inner;
            VideoItem it = new VideoItem();
            it.id = o.optString("id");
            it.title = o.optString("title");
            Object u = o.opt("user");
            if (u instanceof JSONObject) {
                it.uploader = ((JSONObject) u).optString("name");
                JSONObject av = ((JSONObject) u).optJSONObject("avatar");
                if (av != null) {
                    String avid = av.optString("id", "");
                    if (avid.length() > 0) {
                        it.avatar = "https://files.iwara.tv/image/thumbnail/" + avid + "/thumbnail-00.jpg";
                    }
                }
            }
            it.date = o.optString("createdAt");
            it.likes = o.optLong("numLikes", 0);
            it.views = o.optLong("numViews", 0);
            JSONArray ta = o.optJSONArray("tags");
            if (ta != null) {
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < ta.length(); j++) {
                    JSONObject t = ta.optJSONObject(j);
                    if (t == null) continue;
                    String tid = t.optString("id", "");
                    if (tid.length() == 0) continue;
                    if (sb.length() > 0) sb.append(',');
                    sb.append(tid.toLowerCase());
                }
                it.tags = sb.toString();
            }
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
        requestThumbs(new ArrayList<VideoItem>(results));
    }

    Bitmap fetchBitmap(String url) throws Exception {
        return fetchBitmapIn(url, "thumbs_net");
    }

    private Bitmap fetchBitmapIn(String url, String dirName) throws Exception {
        // 先查本地封面缓存，重开 App 也不用重新下载
        File dir = new File(getCacheDir(), dirName);
        dir.mkdirs();
        File cache = new File(dir, sha1(url).substring(0, 32) + ".jpg");
        if (cache.exists() && cache.length() > 0) {
            Bitmap hit = BitmapFactory.decodeFile(cache.getAbsolutePath());
            if (hit != null) return hit;
        }
        Http r = open(url, null);
        try {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = r.body.read(buf)) > 0) bos.write(buf, 0, n);
            byte[] data = bos.toByteArray();
            Bitmap bm = BitmapFactory.decodeByteArray(data, 0, data.length);
            if (bm == null) return null;
            int w = 192;
            int h = Math.max(1, bm.getHeight() * w / bm.getWidth());
            Bitmap small = Bitmap.createScaledBitmap(bm, w, h, true);
            try {
                FileOutputStream fo = new FileOutputStream(cache);
                small.compress(Bitmap.CompressFormat.JPEG, 80, fo);
                fo.close();
            } catch (Throwable e) { }
            return small;
        } finally {
            r.close();
        }
    }

    class SearchAdapter extends BaseAdapter {
        private final List<VideoItem> data;
        private boolean grid = false;
        SearchAdapter() { data = results; grid = true; }
        SearchAdapter(List<VideoItem> d) { data = d; }
        public int getCount() { return data.size(); }
        public Object getItem(int i) {
            try { return data.get(i); } catch (Throwable e) { return null; }
        }
        public long getItemId(int i) { return i; }

        public View getView(int pos, View convert, ViewGroup parent) {
            if (grid) return getGridView(pos, convert);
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
                img.setBackgroundColor(cPh());
                row.addView(img);

                LinearLayout col = new LinearLayout(MainActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(10), 0, 0, 0);

                t1 = new TextView(MainActivity.this);
                t1.setTextSize(13);
                t1.setTextColor(cText());
                t1.setMaxLines(2);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                col.addView(t1);

                t2 = new TextView(MainActivity.this);
                t2.setTextSize(11);
                t2.setTextColor(cMuted());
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

            VideoItem it;
            try {
                it = data.get(pos);
            } catch (Throwable e) {
                return row;   // 列表正在刷新，跳过这一格，避免越界崩溃
            }
            if (it == null) return row;
            t1.setText(it.title);
            String d = it.date == null ? "" : it.date.replace("T", " ").replace(".000Z", "");
            if (d.length() > 16) d = d.substring(0, 16);
            t2.setText((it.uploader == null ? "" : it.uploader) + "  ·  " + d);
            Bitmap bm = searchThumbs.get(it.id);
            if (bm != null) img.setImageBitmap(bm);
            else {
                img.setImageDrawable(null);
                requestThumb(it);
            }
            boolean showCb = selecting && (data == rankResults
                    ? "rank".equals(selScope)
                    : (data == authorItems ? "author".equals(selScope) : "search".equals(selScope)));
            cb.setVisibility(showCb ? View.VISIBLE : View.GONE);
            cb.setChecked(selectedIds.contains(it.id));
            return row;
        }
        private int gridCoverHeight() {
            try {
                int w = getResources().getDisplayMetrics().widthPixels;
                int cell = (w - dp(32) - dp(8)) / 2;
                return Math.max(1, cell * 9 / 16);
            } catch (Throwable e) {
                return dp(96);
            }
        }

        /** 两列卡片：封面 + 播放/点赞叠字 + 标题 + 作者 */
        private View getGridView(int pos, View convert) {
            LinearLayout card;
            ImageView img;
            TextView stat, t1, t2;
            CheckBox cb;
            if (convert == null) {
                card = new LinearLayout(MainActivity.this);
                card.setOrientation(LinearLayout.VERTICAL);
                android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
                bg.setColor(cCard());
                bg.setCornerRadius(dp(10));
                card.setBackground(bg);
                card.setClipChildren(true);

                FrameLayout cover = new FrameLayout(MainActivity.this);
                img = new ImageView(MainActivity.this);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                img.setBackgroundColor(cPh());
                cover.addView(img, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));

                stat = new TextView(MainActivity.this);
                stat.setTextSize(10);
                stat.setTextColor(0xFFFFFFFF);
                stat.setBackgroundColor(0x99000000);
                stat.setPadding(dp(5), dp(2), dp(5), dp(2));
                FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT);
                slp.gravity = Gravity.BOTTOM | Gravity.START;
                slp.leftMargin = dp(6);
                slp.bottomMargin = dp(6);
                cover.addView(stat, slp);

                cb = new CheckBox(MainActivity.this);
                cb.setClickable(false);
                cb.setFocusable(false);
                cb.setVisibility(View.GONE);
                FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT,
                        FrameLayout.LayoutParams.WRAP_CONTENT);
                clp.gravity = Gravity.TOP | Gravity.START;
                clp.leftMargin = dp(2);
                clp.topMargin = dp(2);
                cover.addView(cb, clp);

                card.addView(cover, new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, gridCoverHeight()));

                t1 = new TextView(MainActivity.this);
                t1.setTextSize(13);
                t1.setTextColor(cText());
                t1.setMaxLines(2);
                t1.setEllipsize(TextUtils.TruncateAt.END);
                t1.setPadding(dp(8), dp(5), dp(8), 0);
                card.addView(t1);

                t2 = new TextView(MainActivity.this);
                t2.setTextSize(11);
                t2.setTextColor(cMuted());
                t2.setMaxLines(1);
                t2.setEllipsize(TextUtils.TruncateAt.END);
                t2.setPadding(dp(8), dp(4), dp(8), dp(8));
                card.addView(t2);

                card.setTag(new Object[] { cb, img, stat, t1, t2 });
            } else {
                card = (LinearLayout) convert;
                Object[] tags = (Object[]) card.getTag();
                cb = (CheckBox) tags[0];
                img = (ImageView) tags[1];
                stat = (TextView) tags[2];
                t1 = (TextView) tags[3];
                t2 = (TextView) tags[4];
            }

            VideoItem it;
            try {
                it = data.get(pos);
            } catch (Throwable e) {
                return card;
            }
            if (it == null) return card;
            t1.setText(it.title);
            t2.setText(it.uploader == null ? "" : it.uploader);
            stat.setText("▶ " + fmtCount(it.views) + "   ♥ " + fmtCount(it.likes));
            Bitmap bm = searchThumbs.get(it.id);
            if (bm != null) img.setImageBitmap(bm);
            else {
                img.setImageDrawable(null);
                requestThumb(it);
            }
            boolean showCb = selecting && "search".equals(selScope);
            cb.setVisibility(showCb ? View.VISIBLE : View.GONE);
            cb.setChecked(selectedIds.contains(it.id));
            return card;
        }

        private String fmtCount(long n) {
            if (n <= 0) return "0";
            if (n >= 100000000L) return String.format("%.1f亿", n / 100000000.0);
            if (n >= 10000L) return String.format("%.1f万", n / 10000.0);
            if (n >= 1000L) return String.format("%.1fk", n / 1000.0);
            return String.valueOf(n);
        }

    }

    // ---------- 元数据 / 选档 ----------

    private JSONObject fetchMeta(String id) throws Exception {
        JSONObject v = new JSONObject(
                apiJson("GET", "/video/" + id, null));
        if (v.has("message") && v.optString("message").length() > 0) {
            throw new Exception("Iwara 说：" + v.optString("message"));
        }
        // 私人/好友可见视频：未授权时不返回 fileUrl，多半是 access token 过期
        if (v.optString("fileUrl", "").length() == 0
                && account != null && account.logged()) {
            if (account.refreshAuth() != null) {
                JSONObject v2 = new JSONObject(apiJson("GET", "/video/" + id, null));
                if (v2.optString("fileUrl", "").length() > 0) return v2;
            }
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
        if (account != null) account.authHeaders(h);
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

    private Player openPlayer;

    private void playWhenReady(final String local) {
        ui.post(new Runnable() {
            public void run() {
                if (openPlayer != null) {
                    int sk = pendingSeek;
                    pendingSeek = 0;
                    openPlayer.openWhenReady(local, sk);
                }
            }
        });
    }

    private void startOnlineId(String idv) {
        final String id = idv;
        // 立刻弹出播放器（带加载提示），解析放到后台
        ui.post(new Runnable() {
            public void run() { showPlayer(null, id); }
        });
        setStatus("解析在线地址…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject v = fetchMeta(id);
                    String title = v.optString("title", id).trim();
                    String[] pick = pickDownload(v, stQ);
                    if (pick == null) { setStatus("没有可播放的格式"); return; }
                    int port = ensureProxy();
                    String token = "t" + System.currentTimeMillis();
                    routes.put(token, pick[0]);
                    routeVid.put(token, id);
                    final String local = "http://127.0.0.1:" + port + "/" + token + ".mp4";
                    setStatus("在线播放：" + title + "（" + pick[1] + "）");
                    playWhenReady(local);
                } catch (Throwable e) {
                    setStatus("在线解析失败：" + String.valueOf(e.getMessage()));
                }
            }
        }).start();
    }

    private boolean rotated = false;
    private FrameLayout activeChrome;
    private TextureView activeTee;
    private Player activePlayer;
    private int prevOrientation = -100;
    /** 0=竖屏 1=横屏 2=跟随系统 */
    private int rotMode = -1;
    private int pendingSeek = 0;

    private void layoutVideo(FrameLayout chrome, View tee, int vw, int vh, boolean rot) {
        if (vw <= 0 || vh <= 0) return;
        int sw = getResources().getDisplayMetrics().widthPixels;
        int sh = getResources().getDisplayMetrics().heightPixels;
        double va = (double) vw / (double) vh;

        int cw = rot ? sh : sw;
        int ch = rot ? sw : sh;
        FrameLayout.LayoutParams clp = (FrameLayout.LayoutParams) chrome.getLayoutParams();
        clp.width = cw;
        clp.height = ch;
        clp.gravity = Gravity.CENTER;
        chrome.setLayoutParams(clp);
        chrome.setPivotX(cw / 2f);
        chrome.setPivotY(ch / 2f);
        chrome.setRotation(rot ? 90f : 0f);

        int tw, th;
        if (rot) {
            // 旋转后：tee 的高 = 视觉宽(≤屏幕宽)，tee 的宽 = 视觉高(≤屏幕高)
            th = (int) Math.min(sw, Math.round(sh / va));
            tw = (int) Math.round(th * va);
            if (tw > sh) {
                tw = sh;
                th = (int) Math.round(tw / va);
            }
        } else {
            tw = sw;
            th = (int) Math.round(sw / va);
            if (th > sh) {
                th = sh;
                tw = (int) Math.round(sh * va);
            }
        }
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(tw, th);
        tlp.gravity = Gravity.CENTER;
        tee.setLayoutParams(tlp);
        chrome.requestLayout();
    }

    // TextureView 才能真旋转：SurfaceView 的画面是独立图层，setRotation 对它无效
    // ---- 所有 MediaPlayer 调用都排到这条独立线程，主线程永不阻塞在 mediaserver ----
    private HandlerThread mpThread;
    private Handler mpHandler;

    Handler mp() {
        if (mpHandler == null) {
            mpThread = new HandlerThread("iwara-mp");
            mpThread.start();
            mpHandler = new Handler(mpThread.getLooper());
        }
        return mpHandler;
    }

    private class Player implements MediaController.MediaPlayerControl {
        volatile TextureView tv;
        volatile MediaPlayer mp;      // 只在媒体线程上操作
        volatile int vw, vh;
        volatile int cPos, cDur;
        volatile boolean cPlaying;
        volatile boolean completed;
        Runnable onSized;
        Runnable onOpen;
        String lastUrl;
        int lastSeek;
        int errCount;
        long openedAt;
        volatile int lastPos = -1;
        volatile long lastPosTime;
        private boolean polling;

        Player(TextureView t) { tv = t; }

        void openWhenReady(final String url, final int seekTo) {
            try {
                if (tv.getSurfaceTexture() != null) { open(url, seekTo); return; }
            } catch (Throwable e) { }
            tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                    open(url, seekTo);
                }
                public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
                public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
                public void onSurfaceTextureUpdated(SurfaceTexture st) { }
            });
        }

        void swapSurface(final TextureView t) {
            mp().post(new Runnable() {
                public void run() {
                    try {
                        MediaPlayer m = mp;
                        boolean ok = m != null && t.getSurfaceTexture() != null;
                        if (ok) m.setSurface(new Surface(t.getSurfaceTexture()));
                    } catch (Throwable e) {
                        android.util.Log.i("iwaraMini", "swapSurface err " + e);
                    }
                }
            });
        }

        int videoW() { return vw; }

        int videoH() { return vh; }

        void open(final String url, final int seekTo) {
            lastUrl = url;
            lastSeek = seekTo;
            completed = false;
            openedAt = System.currentTimeMillis();
            cPos = seekTo > 0 ? seekTo : 0;
            cDur = 0;
            cPlaying = false;
            if (onOpen != null) onOpen.run();
            mp().post(new Runnable() {
                public void run() { openOnMedia(url, seekTo); }
            });
        }

        private void openOnMedia(String url, int seekTo) {
            releaseOnMedia();
            try {
                final SurfaceTexture st = tv.getSurfaceTexture();
                if (st == null) return;
                MediaPlayer m = new MediaPlayer();
                m.setAudioStreamType(AudioManager.STREAM_MUSIC);
                m.setSurface(new Surface(st));
                m.setDataSource(MainActivity.this, Uri.parse(url));
                final int wantSeek = seekTo;
                m.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                    public void onPrepared(MediaPlayer m2) {
                        mp = m2;
                        vw = m2.getVideoWidth();
                        vh = m2.getVideoHeight();
                        cDur = safeDuration(m2);
                        if (wantSeek > 0) {
                            try { m2.seekTo(wantSeek); } catch (Throwable e) { }
                        }
                        try { m2.start(); cPlaying = true; } catch (Throwable e) { }
                        if (playSpeed != 1f) applySpeed(m2, playSpeed);
                        final Runnable sized = onSized;
                        if (sized != null) ui.post(sized);
                        startPoll();
                    }
                });
                m.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                    public void onCompletion(MediaPlayer m2) { completed = true; cPlaying = false; }
                });
                m.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                    public boolean onError(MediaPlayer m2, final int what, final int extra) {
                        // -38：在线转发链路的一次瞬时中断，画面通常还在继续，忽略
                        if (what == -38 || extra == -38) return true;
                        long age = System.currentTimeMillis() - openedAt;
                        if (age < 1500) return true;
                        final String u = lastUrl;
                        final int back = cPos > 0 ? cPos : lastSeek;
                        if (errCount < 1 && u != null) {
                            errCount++;
                            new Handler(mpThread.getLooper()).postDelayed(new Runnable() {
                                public void run() { open(u, back); }
                            }, 500);
                        } else {
                            ui.post(new Runnable() {
                                public void run() { toast("播放器报错 " + what + "/" + extra); }
                            });
                        }
                        return true;
                    }
                });
                m.prepareAsync();
                mp = m;
            } catch (final Throwable e) {
                ui.post(new Runnable() {
                    public void run() { toast("放不起来：" + String.valueOf(e.getMessage())); }
                });
            }
        }

        private int safeDuration(MediaPlayer m) {
            try { return m.getDuration(); } catch (Throwable e) { return 0; }
        }

        private void startPoll() {
            if (polling) return;
            polling = true;
            mp().postDelayed(new Runnable() {
                public void run() {
                    MediaPlayer m = mp;
                    if (m == null) { polling = false; return; }
                    try {
                        cDur = m.getDuration();
                        cPos = m.getCurrentPosition();
                        cPlaying = m.isPlaying();
                    } catch (Throwable e) { }
                    if (mp != null) mp().postDelayed(this, 500);
                    else polling = false;
                }
            }, 300);
        }

        void release() {
            mp().post(new Runnable() { public void run() { releaseOnMedia(); } });
        }

        private void releaseOnMedia() {
            MediaPlayer m = mp;
            mp = null;
            cPlaying = false;
            if (m != null) {
                try { m.release(); } catch (Throwable e) { }
            }
        }

        public void start() {
            mp().post(new Runnable() {
                public void run() { try { if (mp != null) { mp.start(); cPlaying = true; } } catch (Throwable e) { } }
            });
        }

        public void pause() {
            mp().post(new Runnable() {
                public void run() {
                    try { if (mp != null) { mp.pause(); cPlaying = false; } } catch (Throwable e) { }
                }
            });
        }

        String caller() {
            StackTraceElement[] st = new Throwable().getStackTrace();
            StringBuilder sb = new StringBuilder();
            for (int i = 3; i < st.length && i < 7; i++) {
                sb.append(st[i].getClassName()).append('.').append(st[i].getMethodName()).append(' ');
            }
            return sb.toString();
        }

        public int getDuration() { return cDur; }

        public int getCurrentPosition() { return cPos; }

        void setSpeed(final float v) {
            mp().post(new Runnable() {
                public void run() { try { if (mp != null) applySpeed(mp, v); } catch (Throwable e) { } }
            });
        }

        public void seekTo(final int pos) {
            cPos = pos;
            mp().post(new Runnable() {
                public void run() { try { if (mp != null) mp.seekTo(pos); } catch (Throwable e) { } }
            });
        }

        public boolean isPlaying() { return cPlaying; }

        public int getBufferPercentage() { return 0; }

        public boolean canPause() { return true; }

        public boolean canSeekBackward() { return true; }

        public boolean canSeekForward() { return true; }

        public int getAudioSessionId() { return 0; }
    }

    private void switchQuality(final String vid, final String mode, final int pos, final Player p) {
        toast("切换到 " + mode + "…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject v = fetchMeta(vid);
                    String[] pick = pickDownload(v, mode);
                    if (pick == null) { postToast("没有这个画质"); return; }
                    int port = ensureProxy();
                    String token = "t" + System.currentTimeMillis();
                    routes.put(token, pick[0]);
                    routeVid.put(token, vid + "_" + mode);
                    final String local = "http://127.0.0.1:" + port + "/" + token + ".mp4";
                    ui.post(new Runnable() {
                        public void run() { p.open(local, pos); }
                    });
                    postToast("已切到 " + pick[1]);
                } catch (Throwable e) {
                    postToast("切换失败：" + String.valueOf(e.getMessage()));
                }
            }
        }).start();
    }

    private static class Flash {
        final TextView tv;
        final Handler h = new Handler(Looper.getMainLooper());
        final Runnable hide;
        Flash(TextView t) {
            tv = t;
            hide = new Runnable() { public void run() { tv.setVisibility(View.GONE); } };
        }
        void show(String s, int ms) {
            tv.setText(s);
            tv.setVisibility(View.VISIBLE);
            h.removeCallbacks(hide);
            h.postDelayed(hide, ms);
        }

        /** 常驻提示：不自动消失，直到 hideNow() */
        void sticky(String s) {
            h.removeCallbacks(hide);
            tv.setText(s);
            tv.setVisibility(View.VISIBLE);
        }

        void hideNow() {
            h.removeCallbacks(hide);
            tv.setVisibility(View.GONE);
        }
    }

    private void buzz(int ms) {
        try {
            android.os.Vibrator v = (android.os.Vibrator)
                    getSystemService(VIBRATOR_SERVICE);
            if (v == null || !v.hasVibrator()) return;
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                v.vibrate(android.os.VibrationEffect.createOneShot(
                        ms, android.os.VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                v.vibrate(ms);
            }
        } catch (Throwable e) { }
    }

    private static String fmtTime(int ms) {
        if (ms < 0) ms = 0;
        int sec = ms / 1000;
        int m = sec / 60;
        int ss = sec % 60;
        return String.format("%02d:%02d", m, ss);
    }

    // 播放器里的选择弹窗：系统 AlertDialog 是独立窗口转不了，这里自绘一个
    private void showChooser(String title, final String[] items,
                             final DialogInterface.OnClickListener cb) {
        final Dialog dlg = new Dialog(this,
                android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#88000000"));
        root.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { dlg.dismiss(); }
        });

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(cBg());
        card.setPadding(dp(18), dp(12), dp(18), dp(12));
        card.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { }
        });

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextSize(15);
        t.setTextColor(cText());
        t.setPadding(0, 0, 0, dp(6));
        card.addView(t);

        for (int i = 0; i < items.length; i++) {
            final int idx = i;
            TextView row = new TextView(this);
            row.setText(items[i]);
            row.setTextSize(15);
            row.setTextColor(cText2());
            row.setPadding(0, dp(11), 0, dp(11));
            row.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    dlg.dismiss();
                    cb.onClick(dlg, idx);
                }
            });
            card.addView(row);
        }

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(230), LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        root.addView(card, lp);
        if (rotated) card.setRotation(90f);

        dlg.setContentView(root);
        dlg.show();
    }

    private void showPlayer(final String url, final String vid) {
        showPlayer(url, vid, null, null);
    }

    private void showPlayer(final String url, final String vid, final Player reuse, final TextureView backTo) {
        try {
            final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen) {
                public void onBackPressed() { dismiss(); }
            };
            d.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
                public void onDismiss(android.content.DialogInterface di) { }
            });
            final FrameLayout root = new FrameLayout(this);
            root.setBackgroundColor(Color.BLACK);

            // chrome 跟着画面一起转，里面的控制条和按钮才会和视频同向
            final FrameLayout chrome = new FrameLayout(this);
            FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            clp.gravity = Gravity.CENTER;
            root.addView(chrome, clp);

            final TextureView tee = new TextureView(this);
            chrome.addView(tee, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT));

            final boolean reuseMode = reuse != null;
            final Player p = reuseMode ? reuse : new Player(tee);
            final Runnable prevOnSized = reuseMode ? p.onSized : null;
            final Runnable prevOnOpen = reuseMode ? p.onOpen : null;
            if (!reuseMode) openPlayer = p;
            activeChrome = chrome;
            activeTee = tee;
            activePlayer = p;
            final Runnable fitVideo = new Runnable() {
                public void run() { layoutVideo(chrome, tee, p.vw, p.vh, false); }
            };
            p.onSized = fitVideo;
            if (reuseMode) {
                // 复用时不会再收到 onPrepared，得主动排一次画面比例
                chrome.post(fitVideo);
            }

            final LinearLayout ctl = new LinearLayout(this);
            ctl.setOrientation(LinearLayout.HORIZONTAL);
            ctl.setGravity(Gravity.CENTER_VERTICAL);
            ctl.setBackgroundColor(Color.parseColor("#99000000"));
            ctl.setPadding(dp(6), dp(2), dp(6), dp(2));

            final Button playBtn = new Button(this);
            styleFlat(playBtn, "❚❚", 12);
            playBtn.setTextColor(Color.WHITE);
            playBtn.setBackgroundColor(Color.TRANSPARENT);
            playBtn.setMinWidth(0);
            playBtn.setMinHeight(0);
            ctl.addView(playBtn, new LinearLayout.LayoutParams(dp(42), dp(32)));

            final SeekBar seek = new SeekBar(this);
            android.graphics.drawable.GradientDrawable trackBg =
                    new android.graphics.drawable.GradientDrawable();
            trackBg.setColor(Color.parseColor("#55FFFFFF"));
            trackBg.setCornerRadius(dp(2));
            trackBg.setSize(0, dp(4));
            android.graphics.drawable.GradientDrawable trackPr =
                    new android.graphics.drawable.GradientDrawable();
            trackPr.setColor(Color.parseColor("#FF2FA8A0"));
            trackPr.setCornerRadius(dp(2));
            trackPr.setSize(0, dp(4));
            android.graphics.drawable.ClipDrawable clipPr =
                    new android.graphics.drawable.ClipDrawable(
                            trackPr, Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL);
            android.graphics.drawable.LayerDrawable track =
                    new android.graphics.drawable.LayerDrawable(
                            new android.graphics.drawable.Drawable[] { trackBg, clipPr });
            track.setId(0, android.R.id.background);
            track.setId(1, android.R.id.progress);
            seek.setProgressDrawable(track);
            android.graphics.drawable.GradientDrawable thumb =
                    new android.graphics.drawable.GradientDrawable();
            thumb.setShape(android.graphics.drawable.GradientDrawable.OVAL);
            thumb.setColor(Color.parseColor("#FF2FA8A0"));
            thumb.setSize(dp(14), dp(14));
            seek.setThumb(thumb);
            seek.setSplitTrack(false);
            ctl.addView(seek, new LinearLayout.LayoutParams(0, dp(32), 1f));

            final TextView timeTv = new TextView(this);
            timeTv.setTextColor(Color.WHITE);
            timeTv.setTextSize(11);
            timeTv.setText("00:00 / 00:00");
            ctl.addView(timeTv);

            FrameLayout.LayoutParams ctllp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, dp(38));
            ctllp.gravity = Gravity.BOTTOM;
            chrome.addView(ctl, ctllp);

            final ImageButton rotBtn = new ImageButton(this);
            rotBtn.setImageResource(android.R.drawable.ic_menu_rotate);
            android.graphics.drawable.GradientDrawable rbg = new android.graphics.drawable.GradientDrawable();
            rbg.setColor(Color.parseColor("#77000000"));
            rbg.setCornerRadius(dp(22));
            rotBtn.setBackground(rbg);
            rotBtn.setPadding(dp(9), dp(9), dp(9), dp(9));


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


            final String[] spdLabels = new String[] { "0.5x", "0.75x", "1.0x", "1.25x", "1.5x", "2.0x" };
            final float[] spdVals = new float[] { 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f };
            final Button spdBtn = new Button(this);
            spdBtn.setText(String.format("%.1fx", playSpeed));
            spdBtn.setTextSize(12);
            spdBtn.setTextColor(Color.WHITE);
            android.graphics.drawable.GradientDrawable sbg = new android.graphics.drawable.GradientDrawable();
            sbg.setColor(Color.parseColor("#77000000"));
            sbg.setCornerRadius(dp(18));
            spdBtn.setBackground(sbg);
            spdBtn.setMinWidth(0);
            spdBtn.setMinHeight(0);
            spdBtn.setPadding(0, 0, 0, 0);
            LinearLayout btnRow = new LinearLayout(this);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            btnRow.setGravity(Gravity.CENTER_VERTICAL);
            FrameLayout.LayoutParams brp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            brp.gravity = Gravity.BOTTOM | Gravity.END;
            brp.bottomMargin = dp(44);
            brp.rightMargin = dp(8);
            chrome.addView(btnRow, brp);

            final ImageButton lockBtn = new ImageButton(this);
            int lkId = getResources().getIdentifier("ic_unlock", "drawable", getPackageName());
            if (lkId != 0) lockBtn.setImageResource(lkId);
            lockBtn.setColorFilter(Color.WHITE);
            android.graphics.drawable.GradientDrawable lk2 = new android.graphics.drawable.GradientDrawable();
            lk2.setColor(Color.parseColor("#2E000000"));
            lk2.setCornerRadius(dp(22));
            lockBtn.setBackground(lk2);
            lockBtn.setPadding(dp(9), dp(9), dp(9), dp(9));
            FrameLayout.LayoutParams lockLp = new FrameLayout.LayoutParams(dp(44), dp(44));
            lockLp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            lockLp.leftMargin = dp(12);
            chrome.addView(lockBtn, lockLp);

            LinearLayout.LayoutParams qb = new LinearLayout.LayoutParams(dp(52), dp(34));
            qb.rightMargin = dp(6);
            btnRow.addView(qBtn, qb);
            LinearLayout.LayoutParams sb2 = new LinearLayout.LayoutParams(dp(52), dp(34));
            sb2.rightMargin = dp(6);
            btnRow.addView(spdBtn, sb2);
            btnRow.addView(rotBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));

            final boolean[] shown = new boolean[] { true };
            final boolean[] locked = new boolean[] { false };
            final Runnable applyVis = new Runnable() {
                public void run() {
                    int v = (!locked[0] && shown[0]) ? View.VISIBLE : View.GONE;
                    ctl.setVisibility(v);
                    rotBtn.setVisibility(v);
                    spdBtn.setVisibility(v);
                    lockBtn.setVisibility(v);
                    qBtn.setVisibility(!locked[0] && shown[0] && vid != null ? View.VISIBLE : View.GONE);
                }
            };

            final boolean[] longFired = new boolean[] { false };

            final TextView seekHint = new TextView(this);
            seekHint.setTextColor(Color.WHITE);
            seekHint.setTextSize(16);
            android.graphics.drawable.GradientDrawable shbg = new android.graphics.drawable.GradientDrawable();
            shbg.setColor(Color.parseColor("#AA000000"));
            shbg.setCornerRadius(dp(10));
            seekHint.setBackground(shbg);
            seekHint.setPadding(dp(14), dp(6), dp(14), dp(6));
            seekHint.setVisibility(View.GONE);
            FrameLayout.LayoutParams shlp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            shlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            shlp.topMargin = dp(18);
            chrome.addView(seekHint, shlp);

            final TextView flashTv = new TextView(this);
            flashTv.setTextColor(Color.WHITE);
            flashTv.setTextSize(16);
            android.graphics.drawable.GradientDrawable fbg = new android.graphics.drawable.GradientDrawable();
            fbg.setColor(Color.parseColor("#AA000000"));
            fbg.setCornerRadius(dp(12));
            flashTv.setBackground(fbg);
            flashTv.setPadding(dp(18), dp(8), dp(18), dp(8));
            flashTv.setVisibility(View.GONE);
            FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            flp.gravity = Gravity.CENTER;
            chrome.addView(flashTv, flp);
            final Flash flash = new Flash(flashTv);

            // 倍速提示：顶部居中、小字、半透明
            final TextView speedTv = new TextView(this);
            speedTv.setTextColor(Color.parseColor("#EEFFFFFF"));
            speedTv.setTextSize(11);
            android.graphics.drawable.GradientDrawable spd = new android.graphics.drawable.GradientDrawable();
            spd.setColor(Color.parseColor("#3D000000"));
            spd.setCornerRadius(dp(9));
            speedTv.setBackground(spd);
            speedTv.setPadding(dp(8), dp(3), dp(8), dp(3));
            speedTv.setVisibility(View.GONE);
            FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            slp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            slp.topMargin = dp(8);
            chrome.addView(speedTv, slp);
            final Flash speedHint = new Flash(speedTv);

            final ImageButton lockShow = new ImageButton(this);
            int ukId = getResources().getIdentifier("ic_lock", "drawable", getPackageName());
            if (ukId != 0) lockShow.setImageResource(ukId);
            lockShow.setColorFilter(Color.WHITE);
            android.graphics.drawable.GradientDrawable lkbg = new android.graphics.drawable.GradientDrawable();
            lkbg.setColor(Color.parseColor("#2E000000"));
            lkbg.setCornerRadius(dp(22));
            lockShow.setBackground(lkbg);
            lockShow.setPadding(dp(9), dp(9), dp(9), dp(9));
            lockShow.setVisibility(View.GONE);
            FrameLayout.LayoutParams lklp = new FrameLayout.LayoutParams(dp(44), dp(44));
            lklp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            lklp.leftMargin = dp(12);
            chrome.addView(lockShow, lklp);

            lockBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    locked[0] = true;
                    shown[0] = false;
                    applyVis.run();
                    lockBtn.setVisibility(View.GONE);
                    lockShow.setVisibility(View.VISIBLE);
                    flash.show("已锁定", 700);
                }
            });
            lockShow.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    locked[0] = false;
                    lockShow.setVisibility(View.GONE);
                    shown[0] = true;
                    locked[0] = false;
                    applyVis.run();
                    lockBtn.setVisibility(View.VISIBLE);
                    flash.show("已解锁", 700);
                }
            });

            final long[] lastTapTime = new long[] { 0 };
            final float[] lastTapX = new float[] { 0 };
            final Runnable singleTap = new Runnable() {
                public void run() { shown[0] = !shown[0]; applyVis.run(); }
            };

            final float[] downX = new float[] { 0 };
            final float[] downY = new float[] { 0 };
            final int[] basePos = new int[] { 0 };
            final boolean[] swSeek = new boolean[] { false };
            final boolean[] vAdj = new boolean[] { false };
            final float[] baseAdj = new float[] { 0f };
            final int[] targetPos = new int[] { 0 };

            // 手势：左右滑 = 调进度，长按 = 3 倍速，轻点 = 显示/隐藏控制条
            final Handler lpHandler = new Handler(Looper.getMainLooper());
            final Runnable longPress = new Runnable() {
                public void run() {
                    try {
                        longFired[0] = true;
                        p.setSpeed(3f);
                        speedHint.sticky("3× 倍速播放中");
                        buzz(18);
                    } catch (Throwable e) { }
                }
            };
            final class Dbl {
                void fire(float x) {
                    int w = Math.max(1, chrome.getWidth());
                    if (x < w / 3f) {
                        int t = Math.max(0, p.getCurrentPosition() - 5000);
                        p.seekTo(t);
                        flash.show("« 5s   " + fmtTime(t), 800);
                    } else if (x > w * 2 / 3f) {
                        int dur = Math.max(0, p.getDuration());
                        int t = Math.min(dur, p.getCurrentPosition() + 5000);
                        p.seekTo(t);
                        flash.show(fmtTime(t) + "   5s »", 800);
                    } else {
                        if (p.isPlaying()) { p.pause(); flash.show("已暂停", 800); }
                        else { p.start(); flash.show("播放中", 800); }
                    }
                }
            }
            final Dbl dbl = new Dbl();

            chrome.setOnTouchListener(new View.OnTouchListener() {
                public boolean onTouch(View v, MotionEvent e) {
                    int action = e.getActionMasked();
                    if (locked[0]) {
                        if (action == MotionEvent.ACTION_UP) {
                            lockShow.setVisibility(
                                    lockShow.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                        }
                        return true;
                    }
                    if (action == MotionEvent.ACTION_DOWN) {
                        longFired[0] = false;
                        swSeek[0] = false;
                        vAdj[0] = false;
                        downX[0] = e.getX();
                        downY[0] = e.getY();
                        basePos[0] = p.getCurrentPosition();
                        int w0 = Math.max(1, chrome.getWidth());
                        if (downX[0] < w0 / 3f) baseAdj[0] = currentBrightness();
                        else if (downX[0] > w0 * 2 / 3f) baseAdj[0] = currentVolume();
                        lpHandler.postDelayed(longPress, 500);
                        return true;
                    } else if (action == MotionEvent.ACTION_MOVE) {
                        float dx = e.getX() - downX[0];
                        float dy = e.getY() - downY[0];
                        if (!vAdj[0] && !swSeek[0] && !longFired[0]
                                && Math.abs(dy) > dp(26) && Math.abs(dy) > Math.abs(dx) * 1.2f) {
                            vAdj[0] = true;
                            lpHandler.removeCallbacks(longPress);
                        }
                        if (vAdj[0]) {
                            float ratio = -dy / (Math.max(1, chrome.getHeight()) * 0.7f);
                            int w2 = Math.max(1, chrome.getWidth());
                            if (downX[0] < w2 / 3f) {
                                float b = Math.max(0.05f, Math.min(1f, baseAdj[0] + ratio));
                                applyBrightness(b);
                                flash.show("亮度 " + Math.round(b * 100) + "%", 500);
                            } else if (downX[0] > w2 * 2 / 3f) {
                                int vol = applyVolume(baseAdj[0] + ratio);
                                flash.show("音量 " + vol + "%", 500);
                            }
                            return true;
                        }
                        if (!swSeek[0] && !longFired[0]
                                && Math.abs(dx) > dp(24) && Math.abs(dx) > Math.abs(dy)) {
                            swSeek[0] = true;
                            lpHandler.removeCallbacks(longPress);
                            p.setSpeed(playSpeed);
                            speedHint.hideNow();
                        }
                        if (swSeek[0]) {
                            int dur = Math.max(1, p.getDuration());
                            int span = Math.min(dur, 300000);
                            int delta = (int) (dx / (float) Math.max(1, chrome.getWidth()) * span);
                            int t = basePos[0] + delta;
                            if (t < 0) t = 0;
                            if (t > dur) t = dur;
                            targetPos[0] = t;
                            seekHint.setText(fmtTime(t) + " / " + fmtTime(dur));
                            seekHint.setVisibility(View.VISIBLE);
                            seek.setMax(dur);
                            seek.setProgress(t);
                            timeTv.setText(fmtTime(t) + " / " + fmtTime(dur));
                        }
                        return true;
                    } else if (action == MotionEvent.ACTION_UP) {
                        lpHandler.removeCallbacks(longPress);
                        if (vAdj[0]) {
                            vAdj[0] = false;
                            return true;
                        }
                        if (swSeek[0]) {
                            swSeek[0] = false;
                            seekHint.setVisibility(View.GONE);
                            final boolean wasPlaying = p.isPlaying();
                            p.seekTo(targetPos[0]);
                            if (wasPlaying) {
                                new Handler().postDelayed(new Runnable() {
                                    public void run() { p.start(); }
                                }, 150);
                            }
                            return true;
                        }
                        if (longFired[0]) {
                            longFired[0] = false;
                            p.setSpeed(playSpeed);
                            speedHint.hideNow();
                        } else {
                            long now = System.currentTimeMillis();
                            if (now - lastTapTime[0] < 300
                                    && Math.abs(e.getX() - lastTapX[0]) < dp(90)) {
                                lastTapTime[0] = 0;
                                lpHandler.removeCallbacks(singleTap);
                                dbl.fire(e.getX());
                            } else {
                                lastTapTime[0] = now;
                                lastTapX[0] = e.getX();
                                lpHandler.postDelayed(singleTap, 280);
                            }
                        }
                        return true;
                    } else if (action == MotionEvent.ACTION_CANCEL) {
                        lpHandler.removeCallbacks(longPress);
                        lpHandler.removeCallbacks(singleTap);
                        if (swSeek[0]) {
                            swSeek[0] = false;
                            seekHint.setVisibility(View.GONE);
                        }
                        if (longFired[0]) {
                            longFired[0] = false;
                            p.setSpeed(playSpeed);
                            speedHint.hideNow();
                        }
                        return true;
                    }
                    return true;
                }
            });

            final boolean[] barSeek = new boolean[] { false };
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) { }
                public void onStartTrackingTouch(SeekBar sb) { barSeek[0] = true; }
                public void onStopTrackingTouch(SeekBar sb) {
                    barSeek[0] = false;
                    final boolean wasPlaying = p.isPlaying();
                    p.seekTo(sb.getProgress());
                    if (wasPlaying) {
                        new Handler().postDelayed(new Runnable() {
                            public void run() { p.start(); }
                        }, 150);
                    }
                }
            });
            playBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    if (p.isPlaying()) {
                        p.pause();
                    } else {
                        if (p.completed) { p.seekTo(0); p.completed = false; }
                        p.start();
                    }
                }
            });

            rotBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    try {
                        if (prevOrientation == -100) {
                            prevOrientation = getRequestedOrientation();
                        }
                        if (rotMode < 0) {
                            int cur = getResources().getConfiguration().orientation;
                            rotMode = cur == Configuration.ORIENTATION_LANDSCAPE ? 1 : 0;
                        }
                        rotMode = (rotMode + 1) % 3;
                        if (rotMode == 0) {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
                            flash.show("竖屏", 800);
                        } else if (rotMode == 1) {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                            flash.show("横屏", 800);
                        } else {
                            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_USER);
                            flash.show("跟随系统方向", 900);
                        }
                    } catch (Throwable e) { }
                }
            });
            qBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    final int pos = p.getCurrentPosition();
                    final String[] opts = new String[] { "Source", "540", "360" };
                    showChooser("画质", opts, new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dd, int w) {
                            switchQuality(vid, opts[w], pos, p);
                        }
                    });
                }
            });
            spdBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) {
                    showChooser("播放速度", spdLabels, new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface dd, int w) {
                            playSpeed = spdVals[w];
                            spdBtn.setText(spdLabels[w]);
                            p.setSpeed(playSpeed);
                        }
                    });
                }
            });

            final Handler poll = new Handler(Looper.getMainLooper());
            final Runnable tick = new Runnable() {
                public void run() {
                    try {
                        int dur = p.getDuration();
                        int cur = p.getCurrentPosition();
                        if (dur > 0) {
                            seek.setMax(dur);
                            if (!barSeek[0] && !swSeek[0]) seek.setProgress(cur);
                            timeTv.setText(fmtTime(cur) + " / " + fmtTime(dur));
                        }
                        playBtn.setText(p.isPlaying() ? "❚❚" : "▶");
                        if (p.isPlaying()) {
                            int cp = p.getCurrentPosition();
                            if (cp == p.lastPos) {
                                if (System.currentTimeMillis() - p.lastPosTime > 3500) {
                                    p.lastPosTime = System.currentTimeMillis();
                                    p.pause();
                                    new Handler().postDelayed(new Runnable() {
                                        public void run() { p.start(); }
                                    }, 150);
                                }
                            } else {
                                p.lastPos = cp;
                                p.lastPosTime = System.currentTimeMillis();
                            }
                        }
                    } catch (Throwable e) { }
                    poll.postDelayed(this, 500);
                }
            };
            poll.post(tick);

            final TextView loading = new TextView(this);
            loading.setText("加载中…");
            loading.setTextColor(Color.WHITE);
            loading.setTextSize(14);
            FrameLayout.LayoutParams ldp = new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
            ldp.gravity = Gravity.CENTER;
            chrome.addView(loading, ldp);
            p.onOpen = new Runnable() {
                public void run() {
                    ui.post(new Runnable() {
                        public void run() { loading.setVisibility(View.GONE); }
                    });
                }
            };
            if (url != null) loading.setVisibility(View.GONE);

            tee.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
                public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                    if (reuseMode) {
                        loading.setVisibility(View.GONE);
                        p.tv = tee;
                        p.swapSurface(tee);
                        return;
                    }
                    if (url != null) {
                        loading.setVisibility(View.GONE);
                        p.open(url, 0);
                    }
                }
                public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
                public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
                public void onSurfaceTextureUpdated(SurfaceTexture st) { }
            });

            d.setContentView(root);
            d.setOnDismissListener(new DialogInterface.OnDismissListener() {
                public void onDismiss(DialogInterface di) {
                    poll.removeCallbacks(tick);
                    if (reuseMode) {
                        p.onSized = prevOnSized;
                        p.onOpen = prevOnOpen;
                        p.tv = backTo;
                        if (backTo != null) p.swapSurface(backTo);
                    } else {
                        p.release();
                        openPlayer = null;
                    }
                    activeChrome = null;
                    activeTee = null;
                    activePlayer = null;
                    if (prevOrientation != -100) {
                        try { setRequestedOrientation(prevOrientation); } catch (Throwable e) { }
                        prevOrientation = -100;
                    }
                    rotMode = -1;
                }
            });
            d.show();
            applyVis.run();
            chrome.postDelayed(fitVideo, 120);
            chrome.postDelayed(fitVideo, 400);
        } catch (Throwable e) {
            toast("放不起来：" + String.valueOf(e.getMessage()));
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        new Handler().postDelayed(new Runnable() {
            public void run() {
                try {
                    if (activeChrome != null && activePlayer != null) {
                        layoutVideo(activeChrome, activeTee, activePlayer.vw, activePlayer.vh, false);
                    }
                } catch (Throwable e) { }
            }
        }, 200);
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

    static class Stream {
        String url;
        File file;
        long startOffset;
        volatile long filled;
        volatile long total = -1;
        volatile boolean complete;
        volatile boolean failed;
        long lastUsed;
        final Object lock = new Object();
    }

    private static final Map<String, Stream> streams = new HashMap<String, Stream>();
    private static final Map<String, String> routeVid = new HashMap<String, String>();
    private static final int STREAM_CACHE_MAX = 3;

    private static String safeKey(String k) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < k.length() && i < 64; i++) {
            char c = k.charAt(i);
            if ((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9') || c == '-' || c == '_') sb.append(c);
        }
        return sb.length() == 0 ? "x" : sb.toString();
    }

    private void evictStreams() {
        while (streams.size() > STREAM_CACHE_MAX) {
            String oldestKey = null;
            long oldestTime = Long.MAX_VALUE;
            for (Map.Entry<String, Stream> e : streams.entrySet()) {
                if (e.getValue().lastUsed < oldestTime) {
                    oldestTime = e.getValue().lastUsed;
                    oldestKey = e.getKey();
                }
            }
            if (oldestKey == null) break;
            Stream old = streams.remove(oldestKey);
            if (old != null) {
                old.failed = true;
                try { old.file.delete(); } catch (Throwable ex) { }
            }
        }
    }

    /** 先探一下本地代理有没有可用数据，避免把播放器挂在死链上 */
    private boolean probeStream(String url) {
        java.net.Socket sk = null;
        try {
            java.net.URL u = new java.net.URL(url);
            sk = new java.net.Socket();
            sk.connect(new java.net.InetSocketAddress("127.0.0.1", u.getPort()), 3000);
            sk.setSoTimeout(15000);
            String req = "GET " + u.getPath() + " HTTP/1.1\r\nHost: 127.0.0.1\r\n"
                    + "Range: bytes=0-1\r\nConnection: close\r\n\r\n";
            sk.getOutputStream().write(req.getBytes("UTF-8"));
            String line = readLine(sk.getInputStream());
            return line != null && (line.contains(" 200 ") || line.contains(" 206 "));
        } catch (Throwable e) {
            return false;
        } finally {
            try { if (sk != null) sk.close(); } catch (Throwable e) { }
        }
    }

    private void startStream(final Stream st) {
        Thread t = new Thread(new Runnable() {
            public void run() {
                int attempt = 0;
                while (true) {
                    try {
                        long offset = st.startOffset + st.filled;
                        Map<String, String> extra = null;
                        if (offset > 0) {
                            extra = new HashMap<String, String>();
                            extra.put("Range", "bytes=" + offset + "-");
                        }
                        Http r = open(st.url, extra);
                        if (st.total <= 0) {
                            long tot = -1;
                            if (r.code == 206) {
                                String cr = r.header("content-range");
                                if (cr != null) {
                                    int sl = cr.lastIndexOf('/');
                                    if (sl > 0) {
                                        try { tot = Long.parseLong(cr.substring(sl + 1).trim()); } catch (Exception e) { }
                                    }
                                }
                            } else {
                                String cl = r.header("content-length");
                                if (cl != null) {
                                    try { tot = Long.parseLong(cl.trim()) + st.startOffset; } catch (Exception e) { }
                                }
                            }
                            synchronized (st.lock) { st.total = tot; st.lock.notifyAll(); }
                        }
                        RandomAccessFile raf = new RandomAccessFile(st.file, "rw");
                        raf.seek(st.filled);
                        byte[] buf = new byte[65536];
                        int n;
                        while ((n = r.body.read(buf)) > 0) {
                            raf.write(buf, 0, n);
                            synchronized (st.lock) { st.filled += n; st.lock.notifyAll(); }
                        }
                        raf.close();
                        r.close();
                        synchronized (st.lock) { st.complete = true; st.lock.notifyAll(); }
                        return;
                    } catch (Throwable e) {
                        attempt++;
                        synchronized (st.lock) { st.lock.notifyAll(); }
                        if (attempt >= 4) {
                            synchronized (st.lock) { st.failed = true; st.lock.notifyAll(); }
                            return;
                        }
                        try { Thread.sleep(600L * attempt); } catch (Exception ie) { }
                    }
                }
            }
        });
        t.setDaemon(true);
        t.start();
    }

    private void serveStream(OutputStream out, String token, String cacheKey, String upstream,
                             String range, boolean headOnly) throws Exception {
        long reqStart = 0;
        if (range != null) {
            String rg = range.toLowerCase().replace("bytes=", "").trim();
            int dash = rg.indexOf('-');
            if (dash > 0) {
                try { reqStart = Long.parseLong(rg.substring(0, dash).trim()); } catch (Exception e) { reqStart = 0; }
            }
        }

        Stream st;
        synchronized (streams) {
            st = streams.get(cacheKey);
            boolean restart = st == null;
            if (!restart) {
                if (reqStart < st.startOffset) restart = true;
                else if (!st.complete && reqStart > st.startOffset + st.filled) restart = true;
            }
            if (restart) {
                if (st != null) {
                    st.failed = true;
                    try { st.file.delete(); } catch (Throwable e) { }
                }
                st = new Stream();
                st.url = upstream;
                st.file = new File(getCacheDir(), "stream_" + safeKey(cacheKey) + ".dat");
                st.startOffset = reqStart;
                st.lastUsed = System.currentTimeMillis();
                synchronized (streams) {
                    streams.put(cacheKey, st);
                    evictStreams();
                }
                startStream(st);
            }
        }

        long waited = 0;
        while (waited < 25000) {
            synchronized (st.lock) {
                if (st.total > 0 || st.failed) break;
            }
            Thread.sleep(50);
            waited += 50;
        }
        long total;
        boolean failed;
        synchronized (st.lock) {
            total = st.total;
            failed = st.failed;
            st.lastUsed = System.currentTimeMillis();
        }
        if (total <= 0 && (failed || waited >= 25000)) {
            // 上游 6 秒内没给出有效响应：直接让播放器报错走重试，别让它一直转圈
            String msg = "HTTP/1.1 504 Gateway Timeout\r\nContent-Length: 0\r\nConnection: close\r\n\r\n";
            out.write(msg.getBytes("UTF-8"));
            out.flush();
            return;
        }

        long rel = reqStart - st.startOffset;
        boolean partial = reqStart > 0;
        StringBuilder head = new StringBuilder();
        head.append("HTTP/1.1 ").append(partial ? "206 Partial Content" : "200 OK").append("\r\n");
        head.append("Content-Type: video/mp4\r\n");
        head.append("Accept-Ranges: bytes\r\n");
        if (partial && total > 0) {
            head.append("Content-Range: bytes ").append(reqStart).append("-")
                    .append(total - 1).append("/").append(total).append("\r\n");
        }
        if (total > 0) {
            head.append("Content-Length: ").append(Math.max(0, total - reqStart)).append("\r\n");
        }
        head.append("Connection: close\r\n\r\n");
        out.write(head.toString().getBytes("UTF-8"));
        out.flush();
        if (headOnly) return;

        RandomAccessFile raf = new RandomAccessFile(st.file, "r");
        long pos = 0;
        byte[] buf = new byte[65536];
        while (true) {
            synchronized (st.lock) {
                while (st.filled <= pos && !st.complete && !st.failed) {
                    try { st.lock.wait(500); } catch (Exception e) { }
                }
                if (st.filled <= pos) break;
            }
            int want = (int) Math.min(buf.length, st.filled - pos);
            raf.seek(rel + pos);
            int n = raf.read(buf, 0, want);
            if (n <= 0) {
                try { Thread.sleep(30); } catch (Exception e) { }
                continue;
            }
            out.write(buf, 0, n);
            out.flush();
            pos += n;
        }
        raf.close();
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

            String vid = routeVid.get(token);
            serveStream(out, token, vid == null ? token : vid, upstream, range,
                    "HEAD".equalsIgnoreCase(method));
            try { c.close(); } catch (Throwable e) { }
        } catch (Throwable e) {
            try { c.close(); } catch (Throwable ex) { }
        }
    }

    private void grab(String id) throws Exception {
        final Job job = jobOf(id);
        job.started = true;
        job.paused = false;
        job.abort = false;
        job.failed = false;
        job.error = null;
        refreshJobs();
        setStatus("取元数据…");
        JSONObject v = fetchMeta(id);
        String title = v.optString("title", id).trim();
        job.title = title;
        refreshJobs();
        String[] pick = pickDownload(v, dlQ);
        if (pick == null) {
            if (v.optString("fileUrl", "").length() == 0) {
                setStatus(account != null && account.logged()
                        ? "私人视频取不到下载地址，登录可能已失效"
                        : "私人视频需要登录后才能下载");
            } else {
                setStatus("没解析到可下载格式");
            }
            finishJob(id);
            return;
        }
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
            finishJob(id);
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

        job.total = total;
        job.done = have;
        job.lastMs = System.currentTimeMillis();
        job.lastBytes = have;
        FileOutputStream fos = new FileOutputStream(part, have > 0);
        InputStream in = r.body;
        byte[] buf = new byte[131072];
        long done = have;
        int lastPct = -1;
        int n;
        try {
            while ((n = in.read(buf)) > 0) {
                if (job.abort) throw new Exception("PAUSED");
                fos.write(buf, 0, n);
                done += n;
                job.done = done;
                long nowMs = System.currentTimeMillis();
                if (nowMs - job.lastMs >= 500) {
                    job.speed = (done - job.lastBytes) * 1000L / Math.max(1L, nowMs - job.lastMs);
                    job.lastMs = nowMs;
                    job.lastBytes = done;
                }
                if (total > 0) {
                    int pct = (int) (done * 100 / total);
                    if (pct != lastPct) {
                        lastPct = pct;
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
        finishJob(id);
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

    /** 系统 DNS 能解析出公网 IPv4 就用（很多 Wi-Fi 下反而不被污染）；结果缓存 5 分钟 */
    private String[] sysIps(String host) {
        synchronized (SYS_DNS) {
            String c = SYS_DNS.get(host);
            if (c != null) {
                int bar = c.indexOf('|');
                try {
                    long at = Long.parseLong(c.substring(bar + 1));
                    if (System.currentTimeMillis() - at < 300000) {
                        String[] parts = c.substring(0, bar).split(",");
                        if (parts.length > 0 && parts[0].length() > 0) return parts;
                        return new String[0];
                    }
                } catch (Throwable e) { }
                SYS_DNS.remove(host);
            }
        }
        try {
            java.net.InetAddress[] all = java.net.InetAddress.getAllByName(host);
            List<String> out = new ArrayList<String>();
            for (int i = 0; i < all.length && out.size() < 4; i++) {
                if (all[i] instanceof java.net.Inet4Address) {
                    String a = all[i].getHostAddress();
                    if (!a.startsWith("127.") && !a.startsWith("0.")) out.add(a);
                }
            }
            String[] res = out.toArray(new String[0]);
            synchronized (SYS_DNS) {
                SYS_DNS.put(host, joinIps(res) + "|" + System.currentTimeMillis());
            }
            return res;
        } catch (Throwable e) {
            synchronized (SYS_DNS) {
                SYS_DNS.put(host, "|" + System.currentTimeMillis());
            }
            return new String[0];
        }
    }

    /** TLS 握手后核对证书域名，防止连到被投毒/劫持的 IP 上还以为通了 */
    private static boolean certMatches(javax.net.ssl.SSLSocket st, String wantHost) {
        try {
            java.security.cert.Certificate[] cs = st.getSession().getPeerCertificates();
            if (cs == null || cs.length == 0) return false;
            java.security.cert.X509Certificate x = (java.security.cert.X509Certificate) cs[0];
            String want = wantHost.toLowerCase();
            try {
                java.util.Collection<java.util.List<?>> sans = x.getSubjectAlternativeNames();
                if (sans != null) {
                    for (java.util.List<?> e : sans) {
                        if (e == null || e.size() < 2) continue;
                        Object v = e.get(1);
                        if (!(v instanceof String)) continue;
                        String d = ((String) v).toLowerCase();
                        if (d.startsWith("*.")) {
                            String suf = d.substring(1);
                            if (want.endsWith(suf)) return true;
                        } else if (d.equals(want)) {
                            return true;
                        }
                    }
                }
            } catch (Throwable e) { }
            return x.getSubjectX500Principal().getName().toLowerCase().contains("iwara.tv");
        } catch (Throwable e) {
            return false;
        }
    }

    private static String joinIps(String[] a) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < a.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(a[i]);
        }
        return sb.toString();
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
        return open("GET", url, extra, null);
    }

    private Http open(String method, String url, Map<String, String> extra, String body) throws Exception {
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
                // 优先系统 DNS（不少 Wi-Fi 能正常解析，比硬编码节点快很多），再上一次成功的节点，最后内置列表
                List<String> cand = new ArrayList<String>();
                String[] sys = sysIps(host);
                for (int i = 0; i < sys.length; i++) if (!cand.contains(sys[i])) cand.add(sys[i]);
                String[] base = CF_IPS;
                String lg = lastGoodFor(host);
                if (lg != null && !cand.contains(lg)) cand.add(lg);
                for (int i = 0; i < base.length; i++) {
                    if (!cand.contains(base[i])) cand.add(base[i]);
                    if (cand.size() >= 10) break;
                }
                ips = cand.toArray(new String[0]);
            } else {
                ips = new String[] { java.net.InetAddress.getByName(host).getHostAddress() };
            }

            Socket raw = null;
            SSLSocket ssl = null;
            Exception lastErr = null;
            int tried = 0;
            for (int attempt = 0; attempt < 2 && ssl == null; attempt++) {
                if (attempt == 1 && iwara) resolveCloudflare();
                String[] use = ips;
                long deadline = System.currentTimeMillis() + (iwara ? 10000 : 20000);
                for (int pi = 0; pi < PORTS.length && ssl == null; pi++) {
                    for (int k = 0; k < use.length && ssl == null; k++) {
                        if (System.currentTimeMillis() > deadline) break;
                        Socket t = null;
                        try {
                            t = new Socket();
                            t.connect(new InetSocketAddress(use[k], PORTS[pi]), 2500);
                            t.setSoTimeout(15000);
                            String sniHost = host.startsWith("files.") ? "api.iwara.tv" : host;
                            SSLSocket st = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                                    .createSocket(t, sniHost, PORTS[pi], true);
                            st.startHandshake();
                            if (iwara && !certMatches(st, sniHost)) {
                                throw new Exception("证书不匹配");
                            }
                            raw = t;
                            ssl = st;
                            markGood(host, use[k]);
                        } catch (Exception e) {
                            lastErr = e;
                            tried++;
                            if (t != null) { try { t.close(); } catch (Exception ex) { } }
                        }
                    }
                }
            }
            if (ssl == null) {
                String msg = lastErr == null ? "" : String.valueOf(lastErr.getMessage());
                if (msg == null) msg = "";
                if (msg.contains("reset") || msg.contains("Reset")) {
                    throw new Exception("连接被重置（试了 " + tried + " 个节点和端口）");
                }
                if (msg.contains("timed out") || msg.contains("timeout") || msg.contains("ETIMEDOUT")
                        || msg.contains("SocketTimeout")) {
                    throw new Exception("连接超时（试了 " + tried + " 个节点，网络可能拦截了 Cloudflare）");
                }
                throw lastErr != null ? lastErr : new Exception("连不上 Iwara");
            }

            StringBuilder rq = new StringBuilder();
            rq.append(method).append(" ").append(path).append(" HTTP/1.1\r\n");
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
            byte[] bodyBytes = body == null ? null : body.getBytes("UTF-8");
            if (bodyBytes != null) {
                boolean hasLen = false;
                if (extra != null) {
                    for (String k : extra.keySet()) {
                        if ("content-length".equalsIgnoreCase(k)) { hasLen = true; break; }
                    }
                }
                if (!hasLen) rq.append("Content-Length: ").append(bodyBytes.length).append("\r\n");
            }
            rq.append("\r\n");
            OutputStream os = ssl.getOutputStream();
            os.write(rq.toString().getBytes("UTF-8"));
            if (bodyBytes != null) os.write(bodyBytes);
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

            InputStream bodyStream = in;
            String te = resp.header("transfer-encoding");
            if (te != null && te.toLowerCase().contains("chunked")) bodyStream = new ChunkedInputStream(in);
            String ce = resp.header("content-encoding");
            if (ce != null && ce.toLowerCase().contains("gzip")) bodyStream = new java.util.zip.GZIPInputStream(bodyStream);
            resp.body = bodyStream;
            return resp;
        }
        throw new Exception("跳转太多");
    }

    private String httpText(String url, Map<String, String> extra) throws Exception {
        int last = 0;
        for (int attempt = 0; attempt < 3; attempt++) {
            Http r = open(url, extra);
            try {
                if (r.code >= 500 && attempt < 2) {
                    last = r.code;
                    android.util.Log.w("iwaraHttp", "code=" + r.code + " retry=" + (attempt + 1) + " url=" + url);
                    continue;
                }
                return httpBody(r, url);
            } finally {
                r.close();
            }
        }
        throw new Exception("HTTP " + last);
    }

    private String httpBody(Http r, String url) throws Exception {
        try {
            if (r.code != 200) {
                android.util.Log.w("iwaraHttp", "code=" + r.code + " url=" + url);
                throw new Exception("HTTP " + r.code);
            }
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
