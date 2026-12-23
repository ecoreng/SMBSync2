package com.sentaroh.jcifs;

import jcifs.smb.SmbException;

/** Exception wrapper kept API-compatible with the former closed-source wrapper. */
public class JcifsException extends Exception {
    private final int ntStatus;
    private final Throwable cause;

    public JcifsException(Throwable t, int ntStatus, Throwable cause) {
        super(t != null ? t.getMessage() : null);
        this.ntStatus = ntStatus;
        this.cause = cause != null ? cause : t;
    }

    public JcifsException(String msg) {
        super(msg);
        this.ntStatus = 0;
        this.cause = null;
    }

    public static JcifsException wrap(Exception e) {
        int st = (e instanceof SmbException) ? ((SmbException) e).getNtStatus() : 0;
        return new JcifsException(e, st, e.getCause());
    }

    public int getNtStatus() { return ntStatus; }

    @Override
    public synchronized Throwable getCause() { return cause; }
}
