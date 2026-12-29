package app.t420.print;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.*;
import android.print.*;
import android.print.pdf.PrintedPdfDocument;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final int INK=0xff123049, TEAL=0xff00796d, PALE=0xffe2f2f1;
    private LinearLayout body, nav;
    private TextView status;
    private ImageView preview;
    private Button print, prev, next;
    private CheckBox mono;
    private File source;
    private boolean pdf, landscape;
    private int count, index, generation;

    private int dp(int n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private TextView label(String s,int size,int color) {
        TextView t=new TextView(this);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setPadding(0,dp(5),0,dp(5));
        body.addView(t);
        return t;
    }
    private Button action(LinearLayout parent,String s,boolean primary,View.OnClickListener click) {
        Button b=new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextColor(primary?Color.WHITE:INK);
        b.setTextSize(16);
        b.setStateListAnimator(null);
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(primary?TEAL:PALE);
        b.setBackground(bg);
        b.setOnClickListener(click);
        boolean row=parent==nav;
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(row?0:-1,-2,row?1:0);
        lp.setMargins(0,dp(9),row?dp(4):0,0);
        parent.addView(b,lp);
        return b;
    }
    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xfff6f9fb);
        body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22),dp(18),dp(22),dp(24));
        scroll.addView(body);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),
                i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());
            return i;
        });
        setContentView(scroll);
        label("WI-FI PRINTING    /    BROTHER DCP-T420W",12,TEAL).setLetterSpacing(.07f);
        label("T420 Print 2",32,INK).setTypeface(Typeface.DEFAULT_BOLD);
        action(body,"Open PDF or photo",true,v->{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/pdf","image/*"});
            launch(pick,7);
        });
        preview=new ImageView(this);
        preview.setImageResource(R.drawable.printer);
        preview.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        preview.setContentDescription("Document preview");
        body.addView(preview,-1,dp(150));
        status=label("Choose a document or share one to T420 Print.",16,INK);
        status.setGravity(Gravity.CENTER);
        nav=new LinearLayout(this);
        body.addView(nav);
        prev=action(nav,"Previous",false,v->show(index-1));
        next=action(nav,"Next",false,v->show(index+1));
        mono=new CheckBox(this);
        mono.setText("Black and white");
        mono.setTextColor(INK);
        body.addView(mono);
        print=action(body,"Print with Brother plugin",true,v->{
            if(!installed()) installPlugin();
            else new android.app.AlertDialog.Builder(this)
                .setTitle("Select Brother Print Service")
                .setMessage("Choose the DCP-T420W supplied by Brother in Android’s dialog. If duplicate queues appear, temporarily disable Mopria and Default Print Service in settings.")
                .setNeutralButton("Settings",(d,w)->settings())
                .setPositiveButton("Continue",(d,w)->startPrint()).setNegativeButton("Cancel",null).show();
        });
        ready(false);
        label("Brother Android driver",19,INK).setTypeface(Typeface.DEFAULT_BOLD);
        plugin=label("",15,TEAL);
        label("Enable Brother Print Service Plugin on the phone. Connect to the same Wi-Fi as your printer.",15,INK);
        install=action(body,"Install Brother plugin",false,v->installPlugin());
        action(body,"Android printing settings",false,v->settings());
        action(body,"Prepare a colour test page",false,v->prepare(null));
        label("Brother Linux driver",19,INK).setTypeface(Typeface.DEFAULT_BOLD);
        label("Use a shared CUPS queue with Brother’s Linux driver. Enter the server IP, not the printer IP. Jobs travel unencrypted on your LAN.",15,INK);
        host=field("CUPS server IPv4","host","");
        queue=field("Queue name","queue","DCP_T420W");
        draft=new CheckBox(this);
        draft.setText("Request draft quality");
        body.addView(draft);
        report=label("Check the queue before sending a document.",15,TEAL);
        check=action(body,"Check CUPS queue",false,v->cups(false));
        send=action(body,"Print all pages via CUPS",true,v->cups(true));
        send.setVisibility(View.GONE);
        if(Intent.ACTION_SEND.equals(getIntent().getAction())) {
            Object stream=getIntent().getParcelableExtra(Intent.EXTRA_STREAM);
            if(stream instanceof Uri) prepare((Uri)stream);
        }
        worker.execute(()->{
            File[] old=getCacheDir().listFiles();
            if(old!=null) for(File f:old)
                if(f.getName().startsWith("job-") && f.lastModified()<System.currentTimeMillis()-86400000L) f.delete();
        });
    }
    private Button install,check,send;
    private EditText host,queue;
    private CheckBox draft;
    private TextView plugin,report;
    private boolean installed() {
        try { return getPackageManager().getApplicationInfo("com.brother.printservice",0).enabled; }
        catch(android.content.pm.PackageManager.NameNotFoundException e) { return false; }
    }
    @Override protected void onResume() {
        super.onResume();
        boolean found=installed();
        install.setVisibility(found?View.GONE:View.VISIBLE);
        plugin.setText(found?"Plugin installed • confirm it is enabled in settings":"Brother plugin missing or disabled");
    }
    private void settings() { launch(new Intent(Settings.ACTION_PRINT_SETTINGS),8); }
    private void installPlugin() {
        launch(new Intent(Intent.ACTION_VIEW,Uri.parse("https://play.google.com/store/apps/details?id=com.brother.printservice")),8);
    }
    private EditText field(String hint,String key,String fallback) {
        EditText f=new EditText(this);
        f.setSingleLine();
        f.setHint(hint);
        f.setContentDescription(hint);
        f.setText(getPreferences(0).getString(key,fallback));
        body.addView(f);
        return f;
    }
    private void busy(boolean active) {
        host.setEnabled(!active);
        queue.setEnabled(!active);
        check.setEnabled(!active);
        send.setEnabled(!active);
    }
    private void finishQueue(String msg) {
        runOnUiThread(()->{ if(!isDestroyed()) { busy(false); report.setText(msg); } });
    }
    private void cups(boolean printJob) {
        String ip=host.getText().toString().trim(),name=queue.getText().toString().trim();
        final BrotherQueue client;
        try { client=new BrotherQueue(ip,name); }
        catch(IOException e) { report.setText(e.getMessage()); return; }
        int token=generation;
        File original=source;
        boolean bw=mono.isChecked(),fast=draft.isChecked(),document=pdf;
        String format=document?"application/pdf":"image/jpeg";
        busy(true);
        report.setText("Checking queue…");
        worker.execute(()->{
            try {
                String model=client.request(null,printJob?format:null,bw,fast);
                getPreferences(0).edit().putString("host",ip).putString("queue",name).apply();
                if(!printJob) { finishQueue("Queue reports "+model+". Confirm the driver on the server."); return; }
                runOnUiThread(()->{
                    if(isDestroyed()) return;
                    if(token!=generation || isFinishing()) { finishQueue("Selection changed. Try again."); return; }
                    new android.app.AlertDialog.Builder(this).setTitle("Print all pages?")
                        .setMessage(model+"\n"+ip+" / "+name+"\nA4 • "+(fast?"Draft":"Normal")+" • "+(bw?"Monochrome":"Colour")+"\nOne copy. Unencrypted LAN transfer. The driver may adjust options.")
                        .setNegativeButton("Cancel",(d,w)->finishQueue("Cancelled"))
                        .setOnCancelListener(d->finishQueue("Cancelled"))
                        .setPositiveButton("Print",(d,w)->{
                            if(token!=generation) { finishQueue("Selection changed."); return; }
                            report.setText("Sending to CUPS…");
                            worker.execute(()->{
                                File tmp=null;
                                try {
                                    if(!document) {
                                        tmp=File.createTempFile("job-",".jpg",getCacheDir());
                                        Bitmap b=photo(original,3200);
                                        try(FileOutputStream out=new FileOutputStream(tmp)) {
                                            if(!b.compress(Bitmap.CompressFormat.JPEG,94,out)) throw new IOException("Image conversion failed");
                                        } finally { b.recycle(); }
                                    }
                                    finishQueue(client.request(document?original:tmp,format,bw,fast));
                                } catch(Exception e) { finishQueue("Check queue before retrying. "+e.getMessage()); }
                                finally { if(tmp!=null) tmp.delete(); }
                            });
                        }).show();
                });
            } catch(Exception e) { finishQueue("Queue check failed. "+e.getMessage()); }
        });
    }
    private void launch(Intent i,int code) {
        try { startActivityForResult(i,code); }
        catch(ActivityNotFoundException e) { Toast.makeText(this,"No compatible app found",Toast.LENGTH_LONG).show(); }
    }
    @Override protected void onActivityResult(int code,int result,Intent i) {
        super.onActivityResult(code,result,i);
        if(code==7 && result==RESULT_OK && i!=null && i.getData()!=null) prepare(i.getData());
    }
    private void ready(boolean ok) {
        nav.setVisibility(ok && count>1?View.VISIBLE:View.GONE);
        if(send!=null) send.setVisibility(ok?View.VISIBLE:View.GONE);
        print.setVisibility(ok?View.VISIBLE:View.GONE);
        mono.setVisibility(ok?View.VISIBLE:View.GONE);
    }
    private void prepare(Uri uri) {
        int token=++generation;
        ready(false);
        preview.setImageResource(R.drawable.printer);
        status.setText("Preparing preview…");
        File old=source;
        source=null;
        worker.execute(()->{
            if(old!=null) old.delete();
            try {
                File file=File.createTempFile("job-",".bin",getCacheDir());
                if(uri==null) testPage(file);
                else {
                    if(!"content".equals(uri.getScheme())) throw new IOException();
                    try(InputStream in=getContentResolver().openInputStream(uri);
                        OutputStream out=new FileOutputStream(file)) {
                        byte[] buf=new byte[65536];
                        int n;
                        while((n=in.read(buf))!=-1) {
                            if(file.length()+n>104857600L) throw new IOException();
                            out.write(buf,0,n);
                        }
                    }
                }
                boolean document;
                try(InputStream in=new FileInputStream(file)) {
                    document=in.read()=='%' && in.read()=='P' && in.read()=='D' && in.read()=='F';
                }
                runOnUiThread(()->{
                    if(token!=generation || isDestroyed()) { file.delete(); return; }
                    source=file;
                    pdf=document;
                    show(0);
                });
            } catch(Exception e) { failed(token); }
        });
    }
    private void failed(int token) {
        runOnUiThread(()->{
            if(generation==token) {
                ready(false);
                preview.setImageResource(R.drawable.printer);
                status.setText("Cannot open file. Choose an unlocked PDF or photo up to 100 MB.");
            }
        });
    }
    private static Bitmap photo(File f,int bound) throws IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f),(decoder,info,src)->{
            decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
            int w=info.getSize().getWidth(),h=info.getSize().getHeight();
            double ratio=Math.min(1d,(double)bound/Math.max(w,h));
            decoder.setTargetSize(Math.max(1,(int)(w*ratio)),Math.max(1,(int)(h*ratio)));
        });
    }
    private void show(int number) {
        int token=++generation;
        File file=source;
        boolean doc=pdf;
        ready(false);
        status.setText("Loading page…");
        worker.execute(()->{
            try {
                final Bitmap bitmap;
                final int pages;
                if(doc) {
                    try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
                        PdfRenderer r=new PdfRenderer(fd);
                        PdfRenderer.Page p=r.openPage(number)) {
                        pages=r.getPageCount();
                        float scale=1200f/Math.max(p.getWidth(),p.getHeight());
                        bitmap=Bitmap.createBitmap(Math.max(1,Math.round(p.getWidth()*scale)),
                            Math.max(1,Math.round(p.getHeight()*scale)),Bitmap.Config.ARGB_8888);
                        bitmap.eraseColor(Color.WHITE);
                        p.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                    }
                } else { bitmap=photo(file,1200); pages=1; }
                runOnUiThread(()->{
                    if(token!=generation || isDestroyed()) return;
                    count=pages;
                    index=number;
                    landscape=bitmap.getWidth()>bitmap.getHeight();
                    preview.getLayoutParams().height=dp(260);
                    preview.setImageBitmap(bitmap);
                    preview.requestLayout();
                    status.setText(doc?"PDF   •   Page "+(number+1)+" of "+pages:"Photo   •   Fit to paper");
                    prev.setEnabled(number>0);
                    next.setEnabled(number+1<pages);
                    prev.setAlpha(number>0?1f:.45f);
                    next.setAlpha(number+1<pages?1f:.45f);
                    ready(true);
                });
            } catch(Exception e) { failed(token); }
        });
    }
    private void startPrint() {
        PrintAttributes.MediaSize size=PrintAttributes.MediaSize.ISO_A4;
        PrintAttributes a=new PrintAttributes.Builder().setMediaSize(landscape?size.asLandscape():size)
            .setColorMode(mono.isChecked()?PrintAttributes.COLOR_MODE_MONOCHROME:PrintAttributes.COLOR_MODE_COLOR).build();
        getSystemService(PrintManager.class).print("T420 Print",new Job(source,pdf,count),a);
    }
    private class Job extends PrintDocumentAdapter {
        final File file;
        final boolean doc;
        final int pages;
        PrintAttributes attrs;
        Job(File file,boolean doc,int pages) { this.file=file; this.doc=doc; this.pages=pages; }
        @Override public void onLayout(PrintAttributes old,PrintAttributes current,CancellationSignal cancel,
                                      LayoutResultCallback result,Bundle extras) {
            attrs=current;
            if(cancel.isCanceled()) { result.onLayoutCancelled(); return; }
            result.onLayoutFinished(new PrintDocumentInfo.Builder("T420.pdf").setPageCount(pages)
                .setContentType(doc?PrintDocumentInfo.CONTENT_TYPE_DOCUMENT:PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                .build(),!current.equals(old));
        }
        @Override public void onWrite(PageRange[] requested,ParcelFileDescriptor destination,
                                      CancellationSignal cancel,WriteResultCallback result) {
            PrintAttributes settings=attrs;
            worker.execute(()->{
                try(OutputStream out=new ParcelFileDescriptor.AutoCloseOutputStream(destination)) {
                    if(doc) {
                        // Preserve vector text. The spooler selects ranges from the complete PDF.
                        try(InputStream in=new FileInputStream(file)) {
                            byte[] bytes=new byte[65536];
                            int n;
                            while(!cancel.isCanceled() && (n=in.read(bytes))!=-1) out.write(bytes,0,n);
                        }
                    } else if(!cancel.isCanceled()) {
                        PrintedPdfDocument pageDoc=new PrintedPdfDocument(MainActivity.this,settings);
                        try {
                            Bitmap image=photo(file,3200);
                            android.graphics.pdf.PdfDocument.Page page=pageDoc.startPage(0);
                            Matrix fit=new Matrix();
                            fit.setRectToRect(new RectF(0,0,image.getWidth(),image.getHeight()),
                                new RectF(0,0,pageDoc.getPageContentRect().width(),pageDoc.getPageContentRect().height()),
                                Matrix.ScaleToFit.CENTER);
                            Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
                            if(settings.getColorMode()==PrintAttributes.COLOR_MODE_MONOCHROME) {
                                ColorMatrix gray=new ColorMatrix();
                                gray.setSaturation(0);
                                paint.setColorFilter(new ColorMatrixColorFilter(gray));
                            }
                            page.getCanvas().drawBitmap(image,fit,paint);
                            pageDoc.finishPage(page);
                            pageDoc.writeTo(out);
                            image.recycle();
                        } finally { pageDoc.close(); }
                    }
                } catch(Exception e) {
                    if(cancel.isCanceled()) result.onWriteCancelled();
                    else result.onWriteFailed("Could not prepare print job");
                    return;
                }
                if(cancel.isCanceled()) result.onWriteCancelled();
                else result.onWriteFinished(new PageRange[]{PageRange.ALL_PAGES});
            });
        }
    }
    private static void testPage(File file) throws IOException {
        android.graphics.pdf.PdfDocument d=new android.graphics.pdf.PdfDocument();
        try(OutputStream out=new FileOutputStream(file)) {
            android.graphics.pdf.PdfDocument.Page p=d.startPage(new android.graphics.pdf.PdfDocument.PageInfo.Builder(595,842,1).create());
            Canvas c=p.getCanvas();
            Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
            brush.setTextSize(26);
            brush.setColor(INK);
            c.drawText("T420 Print   /   A4 test",48,90,brush);
            brush.setTextSize(14);
            c.drawText("Check each strip for gaps and compare the grey steps.",48,130,brush);
            int[] colors={0xff00b9db,0xffdf0084,0xffffdf00,Color.BLACK};
            for(int i=0;i<4;i++) {
                brush.setColor(colors[i]);
                c.drawRect(48,165+i*45,548,195+i*45,brush);
            }
            for(int i=0;i<10;i++) {
                int g=25*i;
                brush.setColor(Color.rgb(g,g,g));
                c.drawRect(48+i*50,370,98+i*50,430,brush);
            }
            brush.setColor(Color.BLACK);
            for(int i=0;i<5;i++) {
                brush.setTextSize(8+2*i);
                c.drawText((8+2*i)+" pt    ABC abc 0123456789",48,490+i*35,brush);
            }
            d.finishPage(p);
            d.writeTo(out);
        } finally { d.close(); }
    }
    @Override protected void onDestroy() {
        generation++;
        File last=source;
        if(last!=null) worker.execute(last::delete);
        worker.shutdown();
        super.onDestroy();
    }
}

