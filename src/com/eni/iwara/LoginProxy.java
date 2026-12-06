package com.eni.iwara;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * 给 WebView 用的本地 CONNECT 代理。
 * 只做一件事：把 *.iwara.tv 的连接目标钉到可用的 Cloudflare IP 上，
 * 这样即使系统 DNS 被投毒（解析到假地址）也能正常打开 iwara.tv。
 * TLS 仍然是 WebView 和服务器端到端完成，所以 Cloudflare 的校验看到的是真浏览器。
 */
class LoginProxy {
    private ServerSocket ss;
    private volatile boolean running;
    private final String[] cfIps;
    private Thread acceptThread;

    LoginProxy(String[] cfIps) {
        this.cfIps = cfIps == null || cfIps.length == 0
                ? new String[] { "104.20.28.232", "172.66.170.170" }
                : cfIps;
    }

    int start() throws IOException {
        ss = new ServerSocket(0, 24, InetAddress.getByName("127.0.0.1"));
        running = true;
        acceptThread = new Thread(new Runnable() {
            public void run() { loop(); }
        }, "login-proxy");
        acceptThread.setDaemon(true);
        acceptThread.start();
        return ss.getLocalPort();
    }

    void stop() {
        running = false;
        try { if (ss != null) ss.close(); } catch (Throwable e) { }
        ss = null;
    }

    private void loop() {
        while (running) {
            Socket c;
            try {
                c = ss.accept();
            } catch (Throwable e) {
                if (!running) return;
                continue;
            }
            final Socket cc = c;
            Thread t = new Thread(new Runnable() {
                public void run() { handle(cc); }
            }, "login-proxy-conn");
            t.setDaemon(true);
            t.start();
        }
    }

    private void handle(Socket c) {
        Socket up = null;
        try {
            c.setSoTimeout(15000);
            String head = readHead(c.getInputStream());
            if (head == null) { c.close(); return; }
            String first = head;
            int eol = first.indexOf("\r\n");
            if (eol > 0) first = first.substring(0, eol);
            if (!first.toUpperCase().startsWith("CONNECT ")) {
                c.getOutputStream().write("HTTP/1.1 405 Only CONNECT\r\n\r\n".getBytes());
                c.close();
                return;
            }
            String hostPort = first.substring(8).trim();
            int idx = hostPort.lastIndexOf(':');
            String host = idx > 0 ? hostPort.substring(0, idx) : hostPort;
            int port = 443;
            if (idx > 0) {
                try { port = Integer.parseInt(hostPort.substring(idx + 1)); } catch (Throwable e) { }
            }
            up = connectUp(host, port);
            if (up == null) {
                c.getOutputStream().write("HTTP/1.1 502 Bad Gateway\r\n\r\n".getBytes());
                c.close();
                return;
            }
            c.setSoTimeout(0);
            OutputStream co = c.getOutputStream();
            co.write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes());
            co.flush();
            pipe(c, up);
        } catch (Throwable e) {
            try { c.close(); } catch (Throwable x) { }
        } finally {
            try { if (up != null) up.close(); } catch (Throwable e) { }
        }
    }

    private Socket connectUp(String host, int port) {
        if (host != null && host.endsWith("iwara.tv")) {
            for (int k = 0; k < cfIps.length && k < 4; k++) {
                try {
                    Socket s = new Socket();
                    s.connect(new InetSocketAddress(cfIps[k], 443), 4000);
                    s.setSoTimeout(0);
                    return s;
                } catch (Throwable e) { }
            }
            return null;
        }
        try {
            Socket s = new Socket();
            s.connect(new InetSocketAddress(host, port), 8000);
            s.setSoTimeout(0);
            return s;
        } catch (Throwable e) {
            return null;
        }
    }

    private void pipe(final Socket a, final Socket b) {
        Thread t1 = new Thread(new Runnable() {
            public void run() { copy(a, b); }
        });
        Thread t2 = new Thread(new Runnable() {
            public void run() { copy(b, a); }
        });
        t1.setDaemon(true);
        t2.setDaemon(true);
        t1.start();
        t2.start();
        try { t1.join(); } catch (Throwable e) { }
        try { t2.join(); } catch (Throwable e) { }
        try { a.close(); } catch (Throwable e) { }
        try { b.close(); } catch (Throwable e) { }
    }

    private void copy(Socket from, Socket to) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                out.flush();
            }
        } catch (Throwable e) {
            // 连接结束
        } finally {
            try { from.close(); } catch (Throwable e) { }
            try { to.close(); } catch (Throwable e) { }
        }
    }

    private String readHead(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int prev3 = 0, prev2 = 0, prev1 = 0;
        int c;
        while ((c = in.read()) >= 0) {
            sb.append((char) c);
            if (prev3 == '\r' && prev2 == '\n' && prev1 == '\r' && c == '\n') break;
            prev3 = prev2;
            prev2 = prev1;
            prev1 = c;
            if (sb.length() > 16384) break;
        }
        if (sb.length() == 0) return null;
        return sb.toString();
    }
}
