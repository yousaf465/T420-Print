package app.t420.print;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class QueueTest {
    static String response(String model,boolean active) throws Exception {
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        DataOutputStream d=new DataOutputStream(b);
        d.writeInt(0x01010000); d.writeInt(1); d.writeByte(4);
        d.writeByte(65); d.writeUTF("printer-make-and-model"); d.writeUTF(model);
        d.writeByte(34); d.writeUTF("printer-is-accepting-jobs"); d.writeShort(1); d.writeBoolean(active);
        d.writeByte(3);
        return BrotherQueue.parse(new ByteArrayInputStream(b.toByteArray()),1,false,null);
    }
    interface Attempt { void run() throws Exception; }
    static void rejected(Attempt a) throws Exception {
        try { a.run(); throw new AssertionError(); } catch(IOException ok) {}
    }
    public static void main(String[] args) throws Exception {
        BrotherQueue q=new BrotherQueue("192.168.18.9","DCP_T420W");
        rejected(()->new BrotherQueue("example.com","a"));
        rejected(()->new BrotherQueue("8.8.8.8","a"));
        rejected(()->new BrotherQueue("10.0.0.1","../q"));
        rejected(()->response("Brother DCP-T420W driverless",true));
        rejected(()->response("Other printer",true));
        rejected(()->response("Brother DCP-T420W",false));
        response("Brother DCP-T420W CUPS",true);
        byte[] h=q.header(1,"application/pdf",true,true);
        String s=new String(h,StandardCharsets.ISO_8859_1);
        if(h[3]!=2 || h[h.length-1]!=3 || h[h.length-2]!=3 || !s.contains("monochrome") ||
            !s.contains("application/pdf") || q.header(2,null,false,false)[3]!=11) throw new AssertionError();
        byte[] ok={1,1,0,0,0,0,0,1,2,33,0,6,106,111,98,45,105,100,0,4,0,0,0,42,3};
        if(!BrotherQueue.parse(new ByteArrayInputStream(ok),1,true,null).contains("#42")) throw new AssertionError();
        rejected(()->BrotherQueue.parse(new ByteArrayInputStream(ok),2,true,null));
        System.out.println("Queue tests passed");
    }
}
