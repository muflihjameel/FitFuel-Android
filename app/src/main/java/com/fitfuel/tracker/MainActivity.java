package com.fitfuel.tracker;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

public class MainActivity extends Activity {
    private static final String HOME="https://fitfuel.local/index.html";
    private static final int PICK=21, EXPORT=22, PERMISSION=23;
    private WebView web;
    private String pendingExport;
    private boolean ready=false, openWeight=false;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        openWeight=getIntent().getBooleanExtra("weigh_in",false);
        ReminderReceiver.channel(this);
        web=new WebView(this);
        web.setBackgroundColor(Color.rgb(9,14,13));
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(false);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(false); s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        web.addJavascriptInterface(new Bridge(),"FitFuelNative");
        web.setWebViewClient(new WebViewClient(){
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r) {
                if (HOME.equals(r.getUrl().toString()) && "GET".equals(r.getMethod())) {
                    try { return new WebResourceResponse("text/html","UTF-8",getAssets().open("index.html")); } catch(IOException ignored) {}
                }
                return new WebResourceResponse("text/plain","UTF-8",403,"Blocked",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r) {
                if (HOME.equals(r.getUrl().toString())) return false;
                if (r.isForMainFrame() && r.hasGesture() && "https".equals(r.getUrl().getScheme())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW,r.getUrl())); } catch(ActivityNotFoundException ignored) { message("No browser available"); }
                }
                return true;
            }
            @Override public void onPageFinished(WebView v,String url) { if(HOME.equals(url)){ready=true;showWeightIfNeeded();} }
        });
        web.setWebChromeClient(new WebChromeClient(){
        });
        setContentView(web); web.loadUrl(HOME);
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);openWeight=i.getBooleanExtra("weigh_in",false);showWeightIfNeeded();}
    private void showWeightIfNeeded(){if(ready&&openWeight){openWeight=false;getIntent().removeExtra("weigh_in");web.evaluateJavascript("setTab('today');weightDialog()",null);}}
    @Override protected void onResume(){super.onResume();ReminderReceiver.schedule(this);if(ready)web.evaluateJavascript("if(tab==='profile') updateNativeReminderStatus(); if(tab==='today') render();",null);}
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);/* journal already persisted; avoid oversized saved-state bundles */}
    private void message(String text){Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private void updateStatus(){if(ready)web.evaluateJavascript("updateNativeReminderStatus()",null);}
    private void askNotifications(boolean explicit){
        if(ReminderReceiver.allowed(this)){ReminderReceiver.schedule(this);updateStatus();return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            boolean asked=ReminderReceiver.prefs(this).getBoolean("asked",false);
            if(!asked||shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)){
                ReminderReceiver.prefs(this).edit().putBoolean("asked",true).apply();
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSION);return;
            }
        }
        if(explicit){startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}
    }
    @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==PERMISSION){ReminderReceiver.schedule(this);updateStatus();}}
    public final class Bridge {
        @JavascriptInterface public String readJournal(){try{return Store.read(MainActivity.this);}catch(Exception e){return null;}}
        @JavascriptInterface public boolean saveJournal(String json){
            boolean ok=Store.write(MainActivity.this,json);
            if(ok)runOnUiThread(()->{ReminderReceiver.schedule(MainActivity.this);if(Store.nextDue(MainActivity.this)!=null && ReminderReceiver.prefs(MainActivity.this).getBoolean("enabled",true)&&!ReminderReceiver.prefs(MainActivity.this).getBoolean("asked",false))askNotifications(false);});
            return ok;
        }
        @JavascriptInterface public String reminderStatus(){if(!ReminderReceiver.prefs(MainActivity.this).getBoolean("enabled",true))return "Disabled";return ReminderReceiver.allowed(MainActivity.this)?"Enabled · around 8 AM on the due date":"Permission needed";}
        @JavascriptInterface public void enableReminders(){runOnUiThread(()->{ReminderReceiver.prefs(MainActivity.this).edit().putBoolean("enabled",true).apply();askNotifications(true);});}
        @JavascriptInterface public void disableReminders(){runOnUiThread(()->{ReminderReceiver.prefs(MainActivity.this).edit().putBoolean("enabled",false).apply();getSystemService(android.app.NotificationManager.class).cancel(ReminderReceiver.ID);ReminderReceiver.schedule(MainActivity.this);updateStatus();});}
        @JavascriptInterface public void importFile(){runOnUiThread(()->{
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
            i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain","application/octet-stream"});
            try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){message("No file picker available");}
        });}
        @JavascriptInterface public void exportFile(String name,String text,String type){runOnUiThread(()->{
            if(pendingExport!=null){message("Finish the current export first");return;}
            pendingExport=text;
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/calendar".equals(type)?type:"application/json").putExtra(Intent.EXTRA_TITLE,name.replaceAll("[^a-zA-Z0-9._-]","_"));
            try{startActivityForResult(i,EXPORT);}catch(ActivityNotFoundException e){pendingExport=null;message("No file picker available");}
        });}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==PICK&&result==RESULT_OK&&data!=null&&data.getData()!=null){
            try(InputStream in=getContentResolver().openInputStream(data.getData());ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
                if(in==null)throw new IOException();byte[] buf=new byte[8192];int n;
                while((n=in.read(buf))!=-1){if(bytes.size()+n>32*1024*1024)throw new IOException("Backup too large");bytes.write(buf,0,n);}
                String encoded=android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP);
                web.evaluateJavascript("importData({files:[{text:async()=>new TextDecoder().decode(Uint8Array.from(atob('"+encoded+"'),c=>c.charCodeAt(0)))}],value:''})",null);
            }catch(IOException e){message("Could not read backup");}
        }
        if(request==EXPORT){String payload=pendingExport;pendingExport=null;if(result==RESULT_OK&&data!=null&&data.getData()!=null){if(payload==null){message("Export interrupted; please try again");return;}try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"wt")){if(out==null)throw new IOException();out.write(payload.getBytes(StandardCharsets.UTF_8));message("Backup exported");}catch(IOException e){message("Could not write backup");}}}
    }
    @Override public void onBackPressed(){if(ready)web.evaluateJavascript("(function(){const m=document.getElementById('modal');if(m.open){closeModal();return true}if(tab!=='today'){setTab('today');return true}return false})()",v->{if("false".equals(v))finish();});else finish();}
}
