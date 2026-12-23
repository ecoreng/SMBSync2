package com.sentaroh.jcifs;

import java.util.Map;
import java.util.Properties;

import jcifs.CIFSContext;
import jcifs.config.PropertyConfiguration;
import jcifs.context.BaseContext;
import jcifs.smb.NtlmPasswordAuthenticator;

/** Builds a jcifs-ng CIFSContext. SMB level 1 forces SMB1; all other levels negotiate SMB2/3. */
public class JcifsAuth {
    public static final int JCIFS_FILE_SMB1 = 1;
    public static final int JCIFS_FILE_SMB201 = 2;
    public static final int JCIFS_FILE_SMB211 = 3;
    public static final int JCIFS_FILE_SMB212 = 4;
    public static final int JCIFS_FILE_SMB214 = 5;

    private final int smbLevel;
    private final String domain, user, pass;
    private final CIFSContext context;

    public JcifsAuth(int level, String domain, String user, String pass) {
        this(level, domain, user, pass, false, true, null, null, null);
    }
    public JcifsAuth(int level, String domain, String user, String pass, boolean ipcSigning) {
        this(level, domain, user, pass, ipcSigning, true, null, null, null);
    }
    public JcifsAuth(int level, String domain, String user, String pass, boolean ipcSigning, boolean smb2Negotiation) {
        this(level, domain, user, pass, ipcSigning, smb2Negotiation, null, null, null);
    }
    public JcifsAuth(int level, String domain, String user, String pass, boolean ipcSigning, boolean smb2Negotiation, Properties extra) {
        this(level, domain, user, pass, ipcSigning, smb2Negotiation, extra, null, null);
    }
    public JcifsAuth(int level, String domain, String user, String pass, boolean ipcSigning, String minVer, String maxVer) {
        this(level, domain, user, pass, ipcSigning, true, null, minVer, maxVer);
    }

    private JcifsAuth(int level, String domain, String user, String pass, boolean ipcSigning, boolean smb2Negotiation,
                      Properties extra, String minVer, String maxVer) {
        this.smbLevel = level;
        this.domain = domain == null ? "" : domain;
        this.user = user == null ? "" : user;
        this.pass = pass == null ? "" : pass;

        Properties p = new Properties();
        for (Map.Entry<Object, Object> e : System.getProperties().entrySet()) {
            String k = String.valueOf(e.getKey());
            if (k.startsWith("jcifs.")) p.put(k, e.getValue());
        }
        if (extra != null) p.putAll(extra);
        if (level == JCIFS_FILE_SMB1) {
            p.setProperty("jcifs.smb.client.minVersion", "SMB1");
            p.setProperty("jcifs.smb.client.maxVersion", "SMB1");
            p.setProperty("jcifs.smb.client.disableSMB1", "false");
            p.setProperty("jcifs.smb.client.enableSMB2", "false");
        } else {
            p.setProperty("jcifs.smb.client.minVersion", minVer != null ? minVer : "SMB202");
            p.setProperty("jcifs.smb.client.maxVersion", maxVer != null ? maxVer : "SMB311");
            p.setProperty("jcifs.smb.client.ipcSigningEnforced", String.valueOf(ipcSigning));
            p.setProperty("jcifs.smb.client.useSMB2Negotiation", String.valueOf(smb2Negotiation));
        }
        try {
            CIFSContext base = new BaseContext(new PropertyConfiguration(p));
            this.context = base.withCredentials(new NtlmPasswordAuthenticator(this.domain, this.user, this.pass));
        } catch (jcifs.CIFSException e) {
            throw new IllegalStateException("jcifs init failed: " + e.getMessage(), e);
        }
    }

    public int getSmbLevel() { return smbLevel; }
    public boolean isSmb1() { return smbLevel == JCIFS_FILE_SMB1; }
    public boolean isSmb201() { return smbLevel == JCIFS_FILE_SMB201; }
    public boolean isSmb211() { return smbLevel == JCIFS_FILE_SMB211; }
    public boolean isSmb212() { return smbLevel == JCIFS_FILE_SMB212; }
    public boolean isSmb214() { return smbLevel == JCIFS_FILE_SMB214; }
    public CIFSContext getContext() { return context; }
    public String getDomain() { return domain; }
    public String getUserName() { return user; }
    public String getUserPass() { return pass; }
}
