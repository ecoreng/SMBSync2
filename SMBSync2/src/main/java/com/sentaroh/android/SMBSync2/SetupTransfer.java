package com.sentaroh.android.SMBSync2;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Phone-to-phone setup transfer. The old phone serves the (already encrypted) setup file once over a
 * tiny TCP protocol; the QR code carries address, rotating token and the decryption key.
 * Protocol: client "SMBSYNC1 <token>\n"; server "OK <len>\n"+bytes or "ERR <reason>\n".
 */
public class SetupTransfer {
    public static final String SCHEME = "smbsync";
    private static final String PROTO = "SMBSYNC1";
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final SecureRandom RND = new SecureRandom();
    private static final String KEY_ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    public static class Endpoint {
        public final String ip;
        public final int prefix;
        public final String ifName;
        Endpoint(String ip, int prefix, String ifName) { this.ip = ip; this.prefix = prefix; this.ifName = ifName; }
    }

    public static class TransferException extends Exception {
        public TransferException(String m) { super(m); }
    }

    public static List<Endpoint> localEndpoints() {
        List<Endpoint> l = new ArrayList<Endpoint>();
        try {
            for (NetworkInterface ni : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!ni.isUp() || ni.isLoopback()) continue;
                for (InterfaceAddress ia : ni.getInterfaceAddresses()) {
                    InetAddress a = ia.getAddress();
                    if (a instanceof Inet4Address && a.isSiteLocalAddress()) {
                        l.add(new Endpoint(a.getHostAddress(), ia.getNetworkPrefixLength(), ni.getName()));
                    }
                }
            }
        } catch (Exception e) { /* none */ }
        return l;
    }

    /** Wi-Fi/ethernet address if there is one, otherwise null (mobile data interfaces are ignored). */
    public static Endpoint wifiEndpoint() {
        Endpoint other = null;
        for (Endpoint e : localEndpoints()) {
            if (e.ifName.startsWith("wlan") || e.ifName.startsWith("eth") || e.ifName.startsWith("ap")) return e;
            if (other == null && !e.ifName.startsWith("rmnet") && !e.ifName.startsWith("ccmni") && !e.ifName.startsWith("v4-")) other = e;
        }
        return other;
    }

    private static long ipToLong(String ip) {
        String[] p = ip.split("\\.");
        if (p.length != 4) return -1;
        long r = 0;
        for (String s : p) r = (r << 8) | (Integer.parseInt(s.trim()) & 0xff);
        return r;
    }

    public static boolean sameSubnet(String a, String b, int prefix) {
        try {
            long x = ipToLong(a), y = ipToLong(b);
            if (x < 0 || y < 0 || prefix < 8 || prefix > 32) return false;
            long mask = prefix == 32 ? 0xffffffffL : (0xffffffffL << (32 - prefix)) & 0xffffffffL;
            return (x & mask) == (y & mask);
        } catch (Exception e) { return false; }
    }

    public static String randomKey(int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(KEY_ALPHABET.charAt(RND.nextInt(KEY_ALPHABET.length())));
        return sb.toString();
    }

    public static Bitmap qr(String text, int size) throws Exception {
        Map<EncodeHintType, Object> hints = new EnumMap<EncodeHintType, Object>(EncodeHintType.class);
        hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        hints.put(EncodeHintType.MARGIN, 2);
        BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
        int w = m.getWidth(), h = m.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bmp.setPixels(px, 0, w, 0, 0, w, h);
        return bmp;
    }

    public static class Payload {
        public String host, token, key;
        public int port, prefix;

        public static Payload parse(String s) {
            try {
                Uri u = Uri.parse(s.trim());
                if (!SCHEME.equals(u.getScheme())) return null;
                Payload p = new Payload();
                p.host = u.getQueryParameter("h");
                p.token = u.getQueryParameter("t");
                p.key = u.getQueryParameter("k");
                p.port = Integer.parseInt(u.getQueryParameter("p"));
                p.prefix = Integer.parseInt(u.getQueryParameter("n"));
                if (p.host == null || p.token == null || p.key == null || p.port <= 0 || p.port > 65535) return null;
                ipToLong(p.host);
                return p;
            } catch (Exception e) { return null; }
        }
    }

    // ---------------- Sender (old phone) ----------------
    public interface SenderListener {
        void onSent();
        void onStopped(String reason);
    }

    public static class Sender {
        private final File file;
        private final Endpoint ep;
        private final String key;
        private final SenderListener listener;
        private ServerSocket server;
        private volatile String token, prevToken;
        private volatile boolean finished = false;
        private int failures = 0;

        public Sender(File file, Endpoint ep, String key, SenderListener l) {
            this.file = file; this.ep = ep; this.key = key; this.listener = l;
            this.token = randomKey(10);
        }

        public void start() throws IOException {
            server = new ServerSocket(0);
            Thread t = new Thread() {
                @Override
                public void run() { serve(); }
            };
            t.setDaemon(true);
            t.start();
        }

        public synchronized void rotate() { prevToken = token; token = randomKey(10); }

        public String payload() {
            return new Uri.Builder().scheme(SCHEME).authority("s")
                    .appendQueryParameter("h", ep.ip)
                    .appendQueryParameter("p", String.valueOf(server.getLocalPort()))
                    .appendQueryParameter("t", token)
                    .appendQueryParameter("k", key)
                    .appendQueryParameter("n", String.valueOf(ep.prefix)).build().toString();
        }

        public synchronized void stop(String reason) {
            if (finished) return;
            finished = true;
            try { server.close(); } catch (Exception e) { /* ignore */ }
            if (listener != null && reason != null) listener.onStopped(reason);
        }

        private synchronized boolean tokenOk(String t) {
            return t != null && (t.equals(token) || t.equals(prevToken));
        }

        private void serve() {
            while (!finished) {
                Socket s = null;
                try {
                    s = server.accept();
                    s.setSoTimeout(5000);
                    String line = readLine(s.getInputStream());
                    OutputStream os = s.getOutputStream();
                    String[] p = line == null ? new String[0] : line.split(" ");
                    if (p.length == 2 && PROTO.equals(p[0]) && tokenOk(p[1])) {
                        long len = file.length();
                        os.write(("OK " + len + "\n").getBytes("UTF-8"));
                        InputStream in = new FileInputStream(file);
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                        in.close();
                        os.flush();
                        synchronized (this) {
                            if (finished) return;
                            finished = true;
                        }
                        try { server.close(); } catch (Exception e) { /* ignore */ }
                        if (listener != null) listener.onSent();
                        return;
                    } else {
                        os.write("ERR token\n".getBytes("UTF-8"));
                        os.flush();
                        if (++failures >= 10) { stop("Too many wrong attempts, sharing stopped."); return; }
                    }
                } catch (IOException e) {
                    if (finished) return;
                } finally {
                    if (s != null) try { s.close(); } catch (Exception e) { /* ignore */ }
                }
            }
        }
    }

    private static String readLine(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1 && c != '\n') {
            if (b.size() > 128) return null;
            b.write(c);
        }
        return b.toString("UTF-8").trim();
    }

    // ---------------- Receiver (new phone) ----------------
    public static void fetch(Payload p, File dest) throws TransferException {
        Socket s = new Socket();
        try {
            try {
                s.connect(new InetSocketAddress(p.host, p.port), 5000);
            } catch (IOException e) {
                throw new TransferException("Can't reach the other phone (" + p.host + "). Is it still showing the QR code, and is it on the same Wi-Fi? Guest networks often block phone-to-phone traffic.");
            }
            s.setSoTimeout(15000);
            OutputStream os = s.getOutputStream();
            os.write((PROTO + " " + p.token + "\n").getBytes("UTF-8"));
            os.flush();
            InputStream in = s.getInputStream();
            String head = readLine(in);
            if (head == null) throw new TransferException("The other phone sent an unexpected reply.");
            if (head.startsWith("ERR")) throw new TransferException("The QR code has expired. Scan the code currently shown on the other phone.");
            String[] h = head.split(" ");
            if (h.length != 2 || !"OK".equals(h[0])) throw new TransferException("The other phone sent an unexpected reply.");
            long len = Long.parseLong(h[1]);
            if (len <= 0 || len > MAX_BYTES) throw new TransferException("The setup file has an invalid size.");
            FileOutputStream fo = new FileOutputStream(dest);
            byte[] buf = new byte[8192];
            long got = 0;
            while (got < len) {
                int n = in.read(buf, 0, (int) Math.min(buf.length, len - got));
                if (n < 0) break;
                fo.write(buf, 0, n);
                got += n;
            }
            fo.close();
            if (got != len) { dest.delete(); throw new TransferException("The transfer was interrupted. Try again."); }
        } catch (TransferException e) {
            dest.delete();
            throw e;
        } catch (Exception e) {
            dest.delete();
            throw new TransferException("Transfer failed: " + e.getMessage());
        } finally {
            try { s.close(); } catch (Exception e) { /* ignore */ }
        }
    }
}
