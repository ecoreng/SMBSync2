package com.sentaroh.jcifs;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.MalformedURLException;

import jcifs.smb.SmbFile;

/** Thin wrapper over jcifs-ng SmbFile preserving the API the app was written against. */
public class JcifsFile {
    public static final int JCIFS_FILE_SMB1 = JcifsAuth.JCIFS_FILE_SMB1;
    public static final int JCIFS_FILE_SMB201 = JcifsAuth.JCIFS_FILE_SMB201;
    public static final int JCIFS_FILE_SMB211 = JcifsAuth.JCIFS_FILE_SMB211;
    public static final int JCIFS_FILE_SMB212 = JcifsAuth.JCIFS_FILE_SMB212;
    public static final int JCIFS_FILE_SMB214 = JcifsAuth.JCIFS_FILE_SMB214;

    private final SmbFile file;
    private final JcifsAuth auth;

    public JcifsFile(String url, JcifsAuth auth) throws MalformedURLException, JcifsException {
        this.auth = auth;
        this.file = new SmbFile(url, auth.getContext());
    }

    private JcifsFile(SmbFile f, JcifsAuth auth) {
        this.file = f;
        this.auth = auth;
    }

    public boolean isSmb1File() { return auth.isSmb1(); }
    public boolean isSmb201File() { return auth.isSmb201(); }
    public boolean isSmb211File() { return auth.isSmb211(); }
    public boolean isSmb212File() { return auth.isSmb212(); }
    public boolean isSmb214File() { return auth.isSmb214(); }
    public SmbFile getSmbFile() { return file; }
    public JcifsAuth getAuth() { return auth; }

    public boolean exists() throws JcifsException { try { return file.exists(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public void delete() throws JcifsException { try { file.delete(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public void mkdir() throws JcifsException { try { file.mkdir(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public void mkdirs() throws JcifsException { try { file.mkdirs(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public int getAttributes() throws JcifsException { try { return file.getAttributes(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public InputStream getInputStream() throws JcifsException { try { return file.getInputStream(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public OutputStream getOutputStream() throws JcifsException { try { return file.getOutputStream(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public void close() throws JcifsException { try { file.close(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public void connect() throws JcifsException { try { file.connect(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public void createNew() throws JcifsException { try { file.createNewFile(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public String getName() { return file.getName(); }
    public String getPath() { return file.getPath(); }
    public String getCanonicalPath() { return file.getCanonicalPath(); }
    public String getShare() { return file.getShare(); }
    public int getType() throws JcifsException { try { return file.getType(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public String getUncPath() { return file.getUncPath(); }
    public String getParent() { return file.getParent(); }
    public boolean canRead() throws JcifsException { try { return file.canRead(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public boolean canWrite() throws JcifsException { try { return file.canWrite(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public boolean isDirectory() throws JcifsException { try { return file.isDirectory(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public boolean isFile() throws JcifsException { try { return file.isFile(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public boolean isHidden() throws JcifsException { try { return file.isHidden(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public long length() throws JcifsException { try { return file.length(); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public String[] list() throws JcifsException { try { return file.list(); } catch (Exception e) { throw JcifsException.wrap(e); } }

    public JcifsFile[] listFiles() throws JcifsException {
        try {
            SmbFile[] l = file.listFiles();
            if (l == null) return null;
            JcifsFile[] out = new JcifsFile[l.length];
            for (int i = 0; i < l.length; i++) out[i] = new JcifsFile(l[i], auth);
            return out;
        } catch (Exception e) { throw JcifsException.wrap(e); }
    }

    public void renameTo(JcifsFile dest) throws JcifsException { try { file.renameTo(dest.file); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public void setLastModified(long t) throws JcifsException { try { file.setLastModified(t); } catch (Exception e) { throw JcifsException.wrap(e); } }
    public long getLastModified() throws JcifsException { try { return file.getLastModified(); } catch (Exception e) { throw JcifsException.wrap(e); } }
}
