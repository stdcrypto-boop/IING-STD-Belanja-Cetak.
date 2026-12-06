package com.iingstd.belanja;

import android.Manifest;
import android.app.*;
import android.os.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import org.json.*;
import java.io.*;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    private final ArrayList<Item> items = new ArrayList<>();
    private LinearLayout root, list;
    private EditText note;
    private TextView totalLabel, printerLabel;
    private String printerMac = "";
    private final int green = Color.rgb(19, 185, 130), bg = Color.rgb(13, 20, 27), panel = Color.rgb(27, 39, 48);
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    static class Item {
        String name, qty, unit, price;
        boolean done;
        JSONObject json() throws JSONException { JSONObject j = new JSONObject(); j.put("name",name);j.put("qty",qty);j.put("unit",unit);j.put("price",price);j.put("done",done);return j; }
        static Item from(JSONObject j){Item i=new Item();i.name=j.optString("name");i.qty=j.optString("qty","1");i.unit=j.optString("unit","pcs");i.price=j.optString("price","");i.done=j.optBoolean("done");return i;}
    }
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);load();render();}
    private int dp(int n){return (int)(getResources().getDisplayMetrics().density*n+.5f);}
    private GradientDrawable shape(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));return d;}
    private TextView text(String value,int size,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(Color.WHITE);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout.LayoutParams lp(int w,int h,int top){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(top);return p;}
    private Button button(String label){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackground(shape(green));return b;}
    private void render(){
        root=column();root.setBackgroundColor(bg);root.setPadding(dp(16),dp(12),dp(16),dp(12));setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{int top=insets.getSystemWindowInsetTop(),bottom=insets.getSystemWindowInsetBottom();v.setPadding(dp(16),dp(12)+top,dp(16),dp(20)+bottom);return insets;});root.requestApplyInsets();
        TextView title=text("STD Belanja",26,true);title.setTextColor(green);root.addView(title);
        note=new EditText(this);note.setTextColor(Color.WHITE);note.setHintTextColor(0xffb6c5ce);note.setTextSize(19);note.setTypeface(null,Typeface.BOLD);
        note.setGravity(Gravity.TOP|Gravity.LEFT);note.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setSingleLine(false);note.setHorizontallyScrolling(false);note.setPadding(dp(14),dp(12),dp(14),dp(12));note.setBackground(shape(panel));
        note.setHint("Gula 1 Kg\nMinyak sayur 1/2 Kg\nBeras 2 Kg");
        note.setText(getPreferences(0).getString("draft",""));root.addView(note,new LinearLayout.LayoutParams(-1,0,1));
        note.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){getPreferences(0).edit().putString("draft",s.toString()).apply();}
            public void afterTextChanged(android.text.Editable e){}
        });
        printerLabel=text("Printer: "+(printerMac.isEmpty()?"belum dipilih":getPreferences(0).getString("printerName",printerMac)),13,false);root.addView(printerLabel,lp(-1,-2,8));
        LinearLayout tools=new LinearLayout(this);root.addView(tools,lp(-1,-2,6));
        action(tools,"Printer",()->choosePrinter());action(tools,"Preview",()->previewReceipt());action(tools,"Riwayat",()->history());
        LinearLayout actions=new LinearLayout(this);root.addView(actions,lp(-1,-2,6));
        action(actions,"Simpan",()->{if(saveNote())Toast.makeText(this,"Tersimpan",Toast.LENGTH_SHORT).show();});
        action(actions,"Hapus",()->new AlertDialog.Builder(this).setMessage("Kosongkan catatan?").setNegativeButton("Batal",null).setPositiveButton("Hapus",(d,w)->note.setText("")).show());
        Button print=button("CETAK DAFTAR BELANJA");root.addView(print,lp(-1,50,8));print.setOnClickListener(v->printReceipt());
        root.setFocusableInTouchMode(true);root.requestFocus();getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }
    private void action(LinearLayout row,String label,Runnable run){Button b=button(label);b.setTextSize(12);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(44),1);p.setMargins(dp(2),0,dp(2),0);row.addView(b,p);b.setOnClickListener(v->run.run());}
    private String draft(){return note.getText().toString().trim();}
    private JSONArray records(){try{return new JSONArray(getPreferences(0).getString("history","[]"));}catch(Exception e){return new JSONArray();}}
    private boolean saveNote(){return saveNote(draft());}
    private boolean saveNote(String value){if(value.isEmpty()){message("Catatan masih kosong.");return false;}JSONArray old=records(),next=new JSONArray();next.put(value);for(int i=0;i<old.length()&&next.length()<100;i++){String v=old.optString(i);if(!v.equals(value))next.put(v);}getPreferences(0).edit().putString("history",next.toString()).apply();return true;}
    private void history(){JSONArray a=records();if(a.length()==0){message("Belum ada riwayat.");return;}String[] labels=new String[a.length()];for(int i=0;i<a.length();i++){String v=a.optString(i).replace('\n',' ');labels[i]=v.length()>70?v.substring(0,70)+"...":v;}new AlertDialog.Builder(this).setTitle("Riwayat catatan").setItems(labels,(d,w)->{String value=a.optString(w);new AlertDialog.Builder(this).setTitle("Buka catatan?").setMessage("Catatan saat ini akan diganti.").setNegativeButton("Batal",null).setPositiveButton("Buka",(x,y)->note.setText(value)).show();}).setNegativeButton("Tutup",null).show();}
    private void load(){printerMac=getPreferences(0).getString("printerMac","");if(!getPreferences(0).contains("draft")){StringBuilder b=new StringBuilder();try{JSONArray a=new JSONArray(getPreferences(0).getString("items","[]"));for(int i=0;i<a.length();i++){Item item=Item.from(a.getJSONObject(i));if(b.length()>0)b.append('\n');b.append(item.name).append(" ").append(item.qty).append(" ").append(item.unit);}}catch(Exception ignored){}getPreferences(0).edit().putString("draft",b.toString()).apply();}}
    private boolean bluetoothAllowed(){
        if(Build.VERSION.SDK_INT>=31&&checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},20);Toast.makeText(this,"Izinkan Bluetooth, lalu coba lagi",Toast.LENGTH_LONG).show();return false;}return true;
    }
    private void choosePrinter(){
        if(!bluetoothAllowed())return;
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
        if(adapter==null){message("Bluetooth tidak tersedia di HP ini.");return;}
        if(!adapter.isEnabled()){message("Aktifkan Bluetooth dan pasangkan printer lewat Pengaturan HP dahulu.");return;}
        Set<BluetoothDevice> paired;
        try{paired=adapter.getBondedDevices();}catch(SecurityException e){message("Izin Bluetooth diperlukan.");return;}
        if(paired.isEmpty()){message("Belum ada perangkat yang dipasangkan. Pair printer di Pengaturan Bluetooth HP dahulu.");return;}
        ArrayList<BluetoothDevice> devices=new ArrayList<>(paired);devices.sort((a,b)->String.valueOf(a.getName()).compareToIgnoreCase(String.valueOf(b.getName())));
        String[] names=new String[devices.size()];for(int k=0;k<devices.size();k++)names[k]=String.valueOf(devices.get(k).getName())+" ("+devices.get(k).getAddress()+")";
        new AlertDialog.Builder(this).setTitle("Pilih printer yang sudah dipasangkan").setItems(names,(d,which)->{
            BluetoothDevice selected=devices.get(which);printerMac=selected.getAddress();getPreferences(0).edit().putString("printerMac",printerMac).putString("printerName",String.valueOf(selected.getName())).apply();printerLabel.setText("Printer: "+selected.getName());
        }).setNegativeButton("Batal",null).show();
    }
    private String receiptBody(){StringBuilder b=new StringBuilder();for(String line:draft().split("\\r?\\n",-1)){String clean=line.replaceAll("[\\p{Cntrl}]"," ");if(clean.trim().isEmpty()){b.append('\n');continue;}for(String part:wrapReceipt(clean,32))b.append(part).append('\n');}return b.toString();}
    private String receiptTime(){return new SimpleDateFormat("dd-MM-yyyy HH:mm",new Locale("id","ID")).format(new Date());}
    private void previewReceipt(){if(draft().isEmpty()){message("Catatan masih kosong.");return;}TextView t=new TextView(this);t.setTypeface(Typeface.MONOSPACE);t.setTextColor(Color.BLACK);t.setPadding(dp(12),dp(12),dp(12),dp(12));t.setText("              STD\n         DAFTAR BELANJA\n"+receiptTime()+"\n--------------------------------\n"+receiptBody()+"--------------------------------\nTOTAL Rp: __________________\n");ScrollView sc=new ScrollView(this);sc.addView(t);new AlertDialog.Builder(this).setTitle("Pratinjau 58 mm").setView(sc).setNegativeButton("Tutup",null).setPositiveButton("Cetak",(d,w)->printReceipt()).show();}
    private void printReceipt(){
        if(draft().isEmpty()){message("Tulis daftar belanja dahulu.");return;}
        if(printerMac.isEmpty()){choosePrinter();return;}
        if(!bluetoothAllowed())return;
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
        if(adapter==null||!adapter.isEnabled()){message("Aktifkan Bluetooth dahulu.");return;}
        ProgressDialog progress=new ProgressDialog(this);progress.setMessage("Menghubungkan dan mencetak...");progress.setCancelable(false);progress.show();
        final String mac=printerMac;final String printed=draft();final byte[] bytes=receipt();
        new Thread(()->{
            BluetoothSocket socket=null;String error=null;
            try{
                BluetoothDevice device=adapter.getRemoteDevice(mac);
                socket=device.createRfcommSocketToServiceRecord(SPP);
                // Printer is already paired; avoid cancelDiscovery(), which requires BLUETOOTH_SCAN on Android 12+.
                socket.connect();
                OutputStream out=socket.getOutputStream();
                // Small thermal printer buffers need pacing for raster data.
                for(int offset=0;offset<bytes.length;offset+=128){
                    out.write(bytes,offset,Math.min(128,bytes.length-offset));
                    out.flush();
                    Thread.sleep(45);
                }
                Thread.sleep(1800);
            }catch(Exception e){error=e.getClass().getSimpleName()+": "+e.getMessage();}
            finally{if(socket!=null)try{socket.close();}catch(IOException ignored){}}
            final String result=error;runOnUiThread(()->{if(isFinishing())return;progress.dismiss();if(result==null)saveNote(printed);message(result==null?"Data cetak terkirim ke printer. Periksa kertas hasil cetak.":"Gagal mencetak: "+result+". Pastikan printer menyala dan tidak dipakai aplikasi lain.");});
        }).start();
    }
    private byte[] receipt(){
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try{
            out.write(new byte[]{0x1b,0x40,0x1b,0x61,0x01,0x1b,0x45,0x01,0x1d,0x21,0x10});
            write(out,"STD\n");out.write(new byte[]{0x1d,0x21,0x00});write(out,"DAFTAR BELANJA\n");write(out,receiptTime()+"\n");
            out.write(new byte[]{0x1b,0x45,0x00,0x1b,0x61,0x00,0x1b,0x33,24});
            write(out,"--------------------------------\n");out.write(new byte[]{0x1b,0x45,0x01});writeBitmapBody(out,receiptBody());out.write(new byte[]{0x1b,0x45,0x00});write(out,"--------------------------------\n");
            out.write(new byte[]{0x1b,0x45,0x01});write(out,"TOTAL Rp: __________________\n");
            out.write(new byte[]{0x1b,0x45,0x00,0x1b,0x32});write(out,"\n\n\n\n");
        }catch(IOException ignored){}return out.toByteArray();
    }
    // 58 mm ESC/POS: 384 dots, rasterize each line to keep memory bounded.
    private void writeBitmapBody(ByteArrayOutputStream out,String body)throws IOException{
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.BLACK);
        p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
        p.setTextSize(30f);
        p.setStyle(Paint.Style.FILL_AND_STROKE);
        p.setStrokeWidth(0.9f);
        final int width=384, stride=48, height=40;
        ArrayList<String> wrapped=new ArrayList<>();
        for(String original:body.split("\\n",-1)){
            String remaining=original;
            while(p.measureText(remaining)>width-12){
                int end=p.breakText(remaining,true,width-12,null);
                int space=remaining.lastIndexOf(' ',Math.max(0,end-1));
                if(space>0)end=space;
                end=Math.max(1,end);
                wrapped.add(remaining.substring(0,end));
                remaining=remaining.substring(end).trim();
            }
            wrapped.add(remaining);
        }
        String[] lines=wrapped.toArray(new String[0]);
        for(int i=0;i<lines.length-1;i++){
            String line=lines[i];
            p.setTextSize(30f);
            Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
            try{
                Canvas c=new Canvas(bitmap);
                c.drawColor(Color.WHITE);
                c.drawText(line,4,30,p);
                byte[] raster=new byte[stride*height];
                int[] pixels=new int[width*height];
                bitmap.getPixels(pixels,0,width,0,0,width,height);
                for(int y=0;y<height;y++)for(int x=0;x<width;x++)
                    if(Color.red(pixels[y*width+x])<190)
                        raster[y*stride+x/8]|=(byte)(0x80>>(x%8));
                out.write(new byte[]{0x1d,0x76,0x30,0x00,(byte)stride,0,(byte)height,0});
                out.write(raster);
            }finally{bitmap.recycle();}
        }
    }
    private ArrayList<String> wrapReceipt(String value,int max){
        ArrayList<String> lines=new ArrayList<>();
        String remaining=value.trim();
        while(remaining.length()>max){
            int split=remaining.lastIndexOf(' ',max);
            if(split<=0)split=max;
            lines.add(remaining.substring(0,split).trim());
            remaining=remaining.substring(split).trim();
        }
        if(!remaining.isEmpty())lines.add(remaining);
        return lines;
    }
    private String safe(String s){return s.replaceAll("[\\r\n\\t]"," ");}
    private void write(ByteArrayOutputStream out,String s)throws IOException{out.write(s.getBytes(Charset.forName("CP437")));}
    private void message(String msg){new AlertDialog.Builder(this).setMessage(msg).setPositiveButton("OK",null).show();}
}
