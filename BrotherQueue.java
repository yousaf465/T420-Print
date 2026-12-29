package app.t420.print;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Small IPP client for a trusted, shared CUPS queue. No automatic job retries. */
final class BrotherQueue {
    private static final AtomicInteger ids=new AtomicInteger();
    private final String uri;
    private final URL endpoint;

    BrotherQueue(String host,String queue) throws IOException {
        if(!queue.matches("[A-Za-z0-9_-]{1,100}") ||
           !host.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}"))
            throw new IOException("Enter a private IPv4 address and a simple queue name.");
        InetAddress address=InetAddress.getByName(host);
        if(!address.isSiteLocalAddress() || !address.getHostAddress().equals(host))
            throw new IOException("Use the CUPS server’s private LAN address.");
        String path=host+":631/printers/"+queue;
        uri="ipp://"+path;
        endpoint=new URL("http://"+path);
    }
    private static void attr(DataOutputStream out,int tag,String name,String value) throws IOException {
        out.writeByte(tag);
        out.writeUTF(name); // All request strings are ASCII.
        out.writeUTF(value);
    }
    byte[] header(int id,String type,boolean mono,boolean draft) throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        DataOutputStream out=new DataOutputStream(bytes);
        out.writeShort(0x0101);
        out.writeShort(type==null?11:2);
        out.writeInt(id);
        out.writeByte(1);
        attr(out,71,"attributes-charset","utf-8");
        attr(out,72,"attributes-natural-language","en");
        attr(out,69,"printer-uri",uri);
        attr(out,66,"requesting-user-name","T420");
        if(type==null) {
            attr(out,68,"requested-attributes","printer-make-and-model");
            attr(out,68,"","printer-is-accepting-jobs");
            attr(out,68,"","document-format-supported");
        } else {
            attr(out,66,"job-name","T420 Print");
            attr(out,73,"document-format",type);
            out.writeByte(2);
            attr(out,68,"media","iso_a4_210x297mm");
            attr(out,68,"print-color-mode",mono?"monochrome":"color");
            out.writeByte(35);
            out.writeUTF("print-quality");
            out.writeShort(4);
            out.writeInt(draft?3:4);
        }
        out.writeByte(3);
        return bytes.toByteArray();
    }
    static String parse(InputStream input,int id,boolean job,String format) throws IOException {
        DataInputStream in=new DataInputStream(new BufferedInputStream(input));
        in.readUnsignedShort();
        int code=in.readUnsignedShort();
        if(in.readInt()!=id) throw new IOException("Mismatched IPP reply.");
        if(code>255) throw new IOException("CUPS rejected the request (IPP "+Integer.toHexString(code)+").");
        String name="",model="",number="";
        boolean accepts=true, supported=false, listed=false;
        for(int i=0;i<512;i++) {
            int tag=in.readUnsignedByte();
            if(tag==3) {
                if(job) return "CUPS accepted job "+number+(code==0?".":". Some options may have changed.");
                String key=model.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
                if(!key.contains("brother") || !key.contains("dcpt420w") ||
                   key.contains("driverless") || key.contains("ippeverywhere") || key.contains("airprint"))
                    throw new IOException("Expected a Brother DCP-T420W driver queue. Reported model: "+model);
                if(!accepts) throw new IOException("Queue is not accepting jobs.");
                if(listed && format!=null && !supported) throw new IOException("Queue does not accept "+format);
                return model;
            }
            if(tag<16) { name=""; continue; }
            int len=in.readUnsignedShort();
            if(len>255) throw new IOException("Invalid IPP attribute.");
            if(len>0) { byte[] b=new byte[len]; in.readFully(b); name=new String(b,StandardCharsets.UTF_8); }
            int n=in.readUnsignedShort();
            if(n>8192) throw new IOException("Oversized IPP value.");
            byte[] v=new byte[n]; in.readFully(v);
            String text=new String(v,StandardCharsets.UTF_8);
            if(name.equals("printer-make-and-model")) model=text;
            if(name.equals("printer-is-accepting-jobs") && n==1) accepts=v[0]!=0;
            if(name.equals("document-format-supported")) { listed=true; supported|=text.equals(format); }
            if(name.equals("job-id") && n==4) number="#"+java.nio.ByteBuffer.wrap(v).getInt();
        }
        throw new IOException("Incomplete IPP response.");
    }
    String request(File data,String format,boolean mono,boolean draft) throws IOException {
        int id=ids.incrementAndGet();
        byte[] h=header(id,data==null?null:format,mono,draft);
        HttpURLConnection c=(HttpURLConnection)endpoint.openConnection(Proxy.NO_PROXY);
        try {
            c.setConnectTimeout(6000);
            c.setReadTimeout(45000);
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type","application/ipp");
            c.setFixedLengthStreamingMode(h.length+(data==null?0L:data.length()));
            try(OutputStream out=new BufferedOutputStream(c.getOutputStream())) {
                out.write(h);
                if(data!=null) try(InputStream in=new FileInputStream(data)) {
                    byte[] buf=new byte[65536];
                    int read;
                    while((read=in.read(buf))!=-1) out.write(buf,0,read);
                }
            }
            if(c.getResponseCode()!=200 || c.getContentType()==null ||
               !c.getContentType().startsWith("application/ipp"))
                throw new IOException("Check CUPS sharing and port 631. HTTP "+c.getResponseCode());
            try(InputStream in=c.getInputStream()) { return parse(in,id,data!=null,format); }
        } finally { c.disconnect(); }
    }
}
