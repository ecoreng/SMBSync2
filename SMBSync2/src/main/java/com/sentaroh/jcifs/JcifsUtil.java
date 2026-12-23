package com.sentaroh.jcifs;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.regex.Pattern;

import jcifs.NetbiosAddress;

public class JcifsUtil {
    private static final Pattern IPV4 = Pattern.compile("^((25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}(25[0-5]|2[0-4]\\d|1?\\d?\\d)$");

    public static final boolean isValidIpAddress(String addr) {
        if (addr == null) return false;
        if (IPV4.matcher(addr).matches()) return true;
        return addr.contains(":") && addr.matches("^[0-9a-fA-F:.%]+$");
    }

    public static final boolean isIpAddressAndPortConnected(String addr, int port, int timeoutMs) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(addr, port), timeoutMs);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static jcifs.CIFSContext ctx(int level) {
        return new JcifsAuth(level, "", "", "").getContext();
    }

    public static final String getSmbHostIpAddressByHostName(int level, String hostName) {
        try {
            return InetAddress.getByName(hostName).getHostAddress();
        } catch (Exception e) {
            try {
                return ctx(level).getNameServiceClient().getByName(hostName).getHostAddress();
            } catch (Exception e2) {
                return null;
            }
        }
    }

    public static final String getSmbHostNameByAddress(int level, String address) {
        try {
            NetbiosAddress[] all = ctx(level).getNameServiceClient().getNbtAllByAddress(address);
            if (all != null) for (NetbiosAddress n : all) {
                String h = n.getHostName();
                if (h != null && !h.isEmpty() && !isValidIpAddress(h)) return h;
            }
        } catch (Exception e) { /* fall through */ }
        try {
            String h = InetAddress.getByName(address).getCanonicalHostName();
            return isValidIpAddress(h) ? null : h;
        } catch (Exception e) {
            return null;
        }
    }

    public static final boolean isNetbiosAddress(int level, String address) {
        try {
            return ctx(level).getNameServiceClient().getNbtAllByAddress(address) != null;
        } catch (Exception e) {
            return false;
        }
    }

    /** Returns {human readable message, nt status hex}. */
    public static final String[] analyzeNtStatusCode(JcifsException e, String url, String user) {
        String host = "", share = "";
        if (url != null) {
            String t = url.replace("smb://", "");
            int i = t.indexOf('/');
            host = i >= 0 ? t.substring(0, i) : t;
            if (i >= 0) {
                String r = t.substring(i + 1);
                int j = r.indexOf('/');
                share = j >= 0 ? r.substring(0, j) : r;
            }
        }
        int st = e.getNtStatus();
        String desc;
        switch (st) {
            case 0xC000006D: desc = "Logon failure (wrong user name or password) user=" + user; break;
            case 0xC000006A: desc = "Wrong password. user=" + user; break;
            case 0xC0000022: desc = "Access denied. user=" + user + ", share=" + share; break;
            case 0xC00000CC: desc = "Share not found: " + share; break;
            case 0xC0000034: desc = "Path or file not found"; break;
            case 0xC000003A: desc = "Path not found"; break;
            case 0xC0000071: desc = "Password expired"; break;
            case 0xC0000072: desc = "Account disabled"; break;
            case 0xC0000234: desc = "Account locked out"; break;
            case 0xC00000BE: case 0xC00000CB: desc = "Network path not found: " + host; break;
            default:
                Throwable c = e.getCause();
                desc = (e.getMessage() != null ? e.getMessage() : "") + (c != null ? " (" + c + ")" : "");
        }
        return new String[]{desc, String.format("0x%08X", st)};
    }
}
