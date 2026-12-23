package com.cfdata.web;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.URL;
import java.io.InputStream;
import java.io.OutputStream;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.SSLParameters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(12, 18, 32);
    private static final int PANEL = Color.rgb(23, 32, 51);
    private static final int TEXT = Color.rgb(238, 243, 250);
    private static final int MUTED = Color.rgb(151, 165, 188);
    private static final int ACCENT = Color.rgb(72, 143, 255);
    private static final int GREEN = Color.rgb(46, 204, 140);
    private static final long NODE_TIMEOUT_MS = 10000L;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService workers = Executors.newFixedThreadPool(8);
    private final List<DnsServer> servers = new ArrayList<>();
    private final List<Result> results = Collections.synchronizedList(new ArrayList<Result>());
    private LinearLayout list;
    private TextView status;
    private TextView best;
    private Button startButton;
    private String selectedCarrier = "全球 DNS";
    private List<DnsServer> activeServers = new ArrayList<>();
    private volatile boolean cancelled = false;
    private volatile boolean running = false;

    private static class DnsServer {
        final String name, ip, region;
        DnsServer(String name, String ip, String region) { this.name=name; this.ip=ip; this.region=region; }
    }
    private static class Result {
        final DnsServer server;
        final int success;
        final long average, median;
        final String security;
        Result(DnsServer s, int ok, long avg, long med, String sec) { server=s; success=ok; average=avg; median=med; security=sec; }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        seedServers();
        buildUi();
    }

    private void seedServers() {
        // 中国大陆公共 DNS
        add("阿里云 DNS","223.5.5.5","中国大陆 · 公共解析"); add("阿里云 DNS","223.6.6.6","中国大陆 · 公共解析");
        add("腾讯云 DNSPod","119.29.29.29","中国大陆"); add("腾讯云 DNSPod","182.254.116.116","中国大陆");
        add("114DNS","114.114.114.114","中国大陆"); add("114DNS","114.114.115.115","中国大陆");
        add("百度 DNS","180.76.76.76","中国大陆");
        add("火山引擎 DNS","180.184.1.1","中国大陆"); add("火山引擎 DNS","180.184.2.2","中国大陆");
        add("CNNIC SDNS","1.2.4.8","中国大陆"); add("CNNIC SDNS","210.2.4.8","中国大陆");
        add("360 安全 DNS","101.226.4.6","中国大陆"); add("360 安全 DNS","218.30.118.6","中国大陆");

        // 湖北省运营商 DNS（候选地址，实际可用性以当前线路测速为准）
        add("湖北联通 DNS","218.104.111.122","中国大陆 · 湖北联通");
        add("湖北联通 DNS","218.104.111.114","中国大陆 · 湖北联通");
        add("湖北联通 DNS","218.106.127.114","中国大陆 · 湖北联通");
        add("湖北联通 DNS","218.106.127.122","中国大陆 · 湖北联通");
        add("湖北电信 DNS","202.103.24.68","中国大陆 · 湖北电信");
        add("湖北电信 DNS","202.103.44.150","中国大陆 · 湖北电信");
        add("湖北电信 DNS","202.103.0.117","中国大陆 · 湖北电信");
        add("湖北移动 DNS","211.137.58.20","中国大陆 · 湖北移动");
        add("湖北移动 DNS","211.137.64.163","中国大陆 · 湖北移动");

        // 全球公共 DNS
        add("Cloudflare","1.1.1.1","全球 Anycast"); add("Cloudflare","1.0.0.1","全球 Anycast");
        add("Google Public DNS","8.8.8.8","全球 Anycast"); add("Google Public DNS","8.8.4.4","全球 Anycast");
        // 安全 DNS：提供恶意域名拦截能力；普通 UDP 测速不代表已验证 DNSSEC 或加密传输
        add("Quad9（安全过滤）","9.9.9.9","全球 Anycast · 恶意域名拦截"); add("Quad9（安全过滤）","149.112.112.112","全球 Anycast · 恶意域名拦截");
        add("OpenDNS","208.67.222.222","全球"); add("OpenDNS","208.67.220.220","全球");
        add("AdGuard DNS（广告过滤）","94.140.14.14","全球 · 广告 / 跟踪器过滤"); add("AdGuard DNS（广告过滤）","94.140.15.15","全球 · 广告 / 跟踪器过滤");
        add("CleanBrowsing","185.228.168.9","全球"); add("CleanBrowsing","185.228.169.9","全球");
        add("DNS0","193.110.81.0","欧洲 / 全球"); add("DNS0","185.253.5.0","欧洲 / 全球");
        add("Mullvad DNS","194.242.2.2","全球"); add("Control D","76.76.2.0","全球");
        add("Control D","76.76.10.0","全球"); add("Verisign","64.6.64.6","全球");
        add("Verisign","64.6.65.6","全球"); add("Comodo Secure DNS","8.26.56.26","全球");
        add("Comodo Secure DNS","8.20.247.20","全球");
    }
    private void add(String n,String ip,String r) { servers.add(new DnsServer(n,ip,r)); }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(18),dp(20),dp(18),dp(28));
        TextView title = text("全球 DNS 优选",27,TEXT,true); body.addView(title);
        TextView sub = text("中国大陆 + 全球公共 DNS · IPv4 自动测速",14,MUTED,false); LinearLayout.LayoutParams sp=lp(); sp.topMargin=dp(5); body.addView(sub,sp);
        LinearLayout summary = panel(); summary.setOrientation(LinearLayout.VERTICAL);
        TextView label=text("当前最快 DNS",13,MUTED,true); summary.addView(label);
        best=text("尚未测速",25,TEXT,true); LinearLayout.LayoutParams bp=lp(); bp.topMargin=dp(8); summary.addView(best,bp);
        TextView hint=text("检测 UDP 延迟，并探测部分服务的 DoH / DoT / DNSSEC 行为。",12,MUTED,false);
        LinearLayout.LayoutParams hp=lp(); hp.topMargin=dp(7); summary.addView(hint,hp);
        LinearLayout.LayoutParams cp=lp(); cp.topMargin=dp(18); body.addView(summary,cp);
        LinearLayout actions=new LinearLayout(this); actions.setOrientation(LinearLayout.HORIZONTAL);
        startButton=button("开始测速",ACCENT); actions.addView(startButton,new LinearLayout.LayoutParams(0,dp(48),1));
        Button copy=button("复制最快 DNS",PANEL); LinearLayout.LayoutParams c2=new LinearLayout.LayoutParams(0,dp(48),1); c2.leftMargin=dp(8); actions.addView(copy,c2);
        Button export=button("分享结果",PANEL); LinearLayout.LayoutParams c3=new LinearLayout.LayoutParams(0,dp(48),1); c3.leftMargin=dp(8); actions.addView(export,c3);
        LinearLayout.LayoutParams ap=lp(); ap.topMargin=dp(14); body.addView(actions,ap);
        TextView filterTitle=text("DNS 分类测速",13,MUTED,true); LinearLayout.LayoutParams ft=lp(); ft.topMargin=dp(16); body.addView(filterTitle,ft);
        LinearLayout filters=new LinearLayout(this); filters.setOrientation(LinearLayout.HORIZONTAL);
        String[] groups={"全球 DNS","湖北联通","湖北电信","湖北移动"};
        for(String group:groups) {
            Button filter=button(group,group.equals(selectedCarrier)?ACCENT:PANEL);
            filter.setTextSize(12);
            LinearLayout.LayoutParams fgp=new LinearLayout.LayoutParams(0,dp(42),1);
            if(filters.getChildCount()>0) fgp.leftMargin=dp(5);
            filters.addView(filter,fgp);
            filter.setOnClickListener(v -> selectCarrier(group,filters));
        }
        LinearLayout.LayoutParams filtersLp=lp(); filtersLp.topMargin=dp(8); body.addView(filters,filtersLp);
        status=text("准备就绪 · 全球 DNS（不含湖北三家运营商）· 每个节点测试 3 次 · 默认按延迟排名",13,MUTED,false);
        LinearLayout.LayoutParams st=lp(); st.topMargin=dp(15); body.addView(status,st);
        TextView heading=text("测速结果",18,TEXT,true); LinearLayout.LayoutParams hh=lp(); hh.topMargin=dp(24); body.addView(heading,hh);
        list=new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL); LinearLayout.LayoutParams ll=lp(); ll.topMargin=dp(10); body.addView(list,ll);
        TextView foot=text("安全检测仅对 Quad9、Cloudflare、AdGuard 配置官方端点；DNSSEC 使用 bogus 域名行为探测。结果受网络环境影响，不等同于安全认证。",12,MUTED,false);
        LinearLayout.LayoutParams fp=lp(); fp.topMargin=dp(18); body.addView(foot,fp);
        scroll.addView(body); root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1)); setContentView(root);
        startButton.setOnClickListener(v -> { if(running){ cancelled=true; status.setText("正在停止…"); } else startTest(); });
        copy.setOnClickListener(v -> copyBest());
        export.setOnClickListener(v -> exportResults());
    }

    private List<DnsServer> getSelectedServers() {
        List<DnsServer> selected=new ArrayList<>();
        for(DnsServer server:servers) {
            if("全球 DNS".equals(selectedCarrier)) { if(!server.region.contains("湖北联通") && !server.region.contains("湖北电信") && !server.region.contains("湖北移动")) selected.add(server); } else if(server.region.contains(selectedCarrier)) selected.add(server);
        }
        return selected;
    }

    private void selectCarrier(String carrier,LinearLayout filters) {
        if(running) {
            Toast.makeText(this,"请先停止当前测速，再切换分类",Toast.LENGTH_SHORT).show();
            return;
        }
        selectedCarrier=carrier;
        String[] groups={"全球 DNS","湖北联通","湖北电信","湖北移动"};
        for(int i=0;i<filters.getChildCount();i++) {
            Button b=(Button)filters.getChildAt(i);
            b.setBackgroundColor(Color.TRANSPARENT);
            GradientDrawable bg=new GradientDrawable();
            bg.setColor(groups[i].equals(selectedCarrier)?ACCENT:PANEL);
            bg.setCornerRadius(dp(13));
            b.setBackground(bg);
        }
        list.removeAllViews();
        results.clear();
        best.setText("尚未测速");
        int count=getSelectedServers().size();
        status.setText("已选择 "+carrier+" · "+count+" 个 DNS 节点，点击开始测速");
        startButton.setText("开始测速");
    }

    private void startTest() {
        cancelled=false; running=true; results.clear(); list.removeAllViews();
        best.setText("测速中…"); startButton.setText("停止测速");
        activeServers = getSelectedServers();
        if(activeServers.isEmpty()) { running=false; startButton.setText("开始测速"); status.setText("当前分类没有 DNS 节点"); return; }
        status.setText("正在测速 "+selectedCarrier+" · "+activeServers.size()+" 个节点…");
        AtomicInteger done=new AtomicInteger(0);
        for(final DnsServer server:activeServers) workers.execute(() -> {
            Result r=testServer(server);
            if(r!=null) results.add(r);
            int count=done.incrementAndGet();
            main.post(() -> {
                status.setText((cancelled?"正在停止 · ":"测速中 · ")+count+"/"+activeServers.size()+" 个节点已完成");
                if(count==activeServers.size()) finishTest();
            });
        });
    }

    private Result testServer(DnsServer server) {
        final long deadline=System.nanoTime()+NODE_TIMEOUT_MS*1000000L;
        List<Long> times=new ArrayList<>(); int ok=0;
        for(int i=0;i<3;i++) {
            if(cancelled || remainingMs(deadline)<=0) break;
            long t=System.nanoTime();
            if(queryDns(server.ip,"example.com",deadline)) { times.add((System.nanoTime()-t)/1000000L); ok++; }
        }
        String security = remainingMs(deadline)>0 && !cancelled ? securityChecks(server,deadline) : "安全检测：超时跳过";
        if(ok==0) return new Result(server,0,-1,-1,security);
        Collections.sort(times); long sum=0; for(long t:times) sum+=t;
        return new Result(server,ok,sum/ok,times.get(times.size()/2),security);
    }

    private long remainingMs(long deadline) {
        return Math.max(0L,(deadline-System.nanoTime())/1000000L);
    }

    private int boundedTimeout(long deadline,int capMs) {
        long left=remainingMs(deadline);
        return (int)Math.max(1L,Math.min((long)capMs,left));
    }

    // 对代表性服务节点执行真实 DoH、DoT 和 DNSSEC 失败域名探测。
    // 结果是当前网络下的连通性/行为探测，不是对整个服务商的安全审计。
    private String securityChecks(DnsServer server,long deadline) {
        String provider=server.name;
        if (!(provider.contains("Quad9") || provider.contains("Cloudflare") || provider.contains("AdGuard"))) {
            return "加密协议：未检测（此节点未配置官方端点） · DNSSEC：未检测";
        }
        String host = provider.contains("Quad9") ? "dns.quad9.net" :
                      provider.contains("AdGuard") ? "dns.adguard-dns.com" : "cloudflare-dns.com";
        String doh = remainingMs(deadline)>0 ? checkDoh(host,deadline) : "超时跳过";
        String dot = remainingMs(deadline)>0 ? checkDot(host,deadline) : "超时跳过";
        String dnssec = remainingMs(deadline)>0 ? probeDnssec(server.ip,deadline) : "超时跳过";
        return "DoH：" + doh + " · DoT：" + dot + " · DNSSEC：" + dnssec;
    }

    private byte[] buildDnsQuery(String domain) throws Exception {
        return makeQuery(domain);
    }

    private String checkDoh(String host,long deadline) {
        HttpsURLConnection conn=null;
        try {
            byte[] q=buildDnsQuery("example.com");
            URL url=new URL("https://"+host+"/dns-query");
            conn=(HttpsURLConnection)url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(boundedTimeout(deadline,2500)); conn.setReadTimeout(boundedTimeout(deadline,2500));
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type","application/dns-message");
            conn.setRequestProperty("Accept","application/dns-message");
            conn.setFixedLengthStreamingMode(q.length);
            OutputStream os=conn.getOutputStream(); os.write(q); os.close();
            int code=conn.getResponseCode();
            if(code!=200) return "不可用(HTTP "+code+")";
            InputStream in=conn.getInputStream();
            byte[] response=readAll(in); in.close();
            if(response.length<12 || (response[2]&0x80)==0) return "响应异常";
            int answers=((response[6]&255)<<8)|(response[7]&255);
            return answers>0 ? "可用" : "无有效答案";
        } catch(Exception e) { return "不可用"; }
        finally { if(conn!=null) conn.disconnect(); }
    }

    private String checkDot(String host,long deadline) {
        SSLSocket socket=null;
        try {
            socket=(SSLSocket)((SSLSocketFactory)SSLSocketFactory.getDefault()).createSocket();
            socket.connect(new java.net.InetSocketAddress(host,853),boundedTimeout(deadline,2500));
            socket.setSoTimeout(boundedTimeout(deadline,2500));
            SSLParameters params=socket.getSSLParameters();
            params.setEndpointIdentificationAlgorithm("HTTPS");
            socket.setSSLParameters(params);
            socket.startHandshake();
            byte[] q=buildDnsQuery("example.com");
            OutputStream out=socket.getOutputStream();
            out.write((q.length>>8)&255); out.write(q.length&255); out.write(q); out.flush();
            InputStream in=socket.getInputStream();
            int hi=in.read(), lo=in.read();
            if(hi<0||lo<0) return "无响应";
            int len=(hi<<8)|lo;
            byte[] response=new byte[len]; int offset=0;
            while(offset<len) { int n=in.read(response,offset,len-offset); if(n<0) break; offset+=n; }
            return offset>=12 && (response[2]&0x80)!=0 ? "可用" : "响应异常";
        } catch(Exception e) { return "不可用"; }
        finally { if(socket!=null) try { socket.close(); } catch(Exception ignored) {} }
    }

    private String probeDnssec(String ip,long deadline) {
        // RFC 4035 常用 bogus 域名探测：验证型解析器通常应返回 SERVFAIL。
        DatagramSocket socket=null;
        try {
            byte[] q=buildDnsQuery("dnssec-failed.org");
            socket=new DatagramSocket(); socket.setSoTimeout(boundedTimeout(deadline,2200));
            socket.send(new DatagramPacket(q,q.length,InetAddress.getByName(ip),53));
            byte[] buf=new byte[1500]; DatagramPacket p=new DatagramPacket(buf,buf.length);
            socket.receive(p);
            if(p.getLength()<12) return "响应异常";
            int flags=((buf[2]&255)<<8)|(buf[3]&255);
            int rcode=flags&15;
            return rcode==2 ? "疑似验证生效(SERVFAIL)" :
                   rcode==0 ? "未拦截，需进一步核验" : "结果不确定(RCODE "+rcode+")";
        } catch(Exception e) { return "无法判定"; }
        finally { if(socket!=null) socket.close(); }
    }

    private byte[] readAll(InputStream in) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] b=new byte[2048]; int n;
        while((n=in.read(b))!=-1) out.write(b,0,n);
        return out.toByteArray();
    }

    private boolean queryDns(String ip,String domain) { return queryDns(ip,domain,System.nanoTime()+1600L*1000000L); }

    private boolean queryDns(String ip,String domain,long deadline) {
        DatagramSocket socket=null;
        try {
            byte[] query=makeQuery(domain);
            socket=new DatagramSocket(); socket.setSoTimeout(boundedTimeout(deadline,1600));
            InetAddress address=InetAddress.getByName(ip);
            socket.send(new DatagramPacket(query,query.length,address,53));
            byte[] buf=new byte[1500]; DatagramPacket response=new DatagramPacket(buf,buf.length);
            socket.receive(response);
            if(response.getLength()<12) return false;
            int id=((buf[0]&255)<<8)|(buf[1]&255);
            int flags=((buf[2]&255)<<8)|(buf[3]&255);
            int answers=((buf[6]&255)<<8)|(buf[7]&255);
            int rcode=flags&15;
            return id==(((query[0]&255)<<8)|(query[1]&255)) && (flags&0x8000)!=0 && rcode==0 && answers>0;
        } catch(Exception e) { return false; }
        finally { if(socket!=null) socket.close(); }
    }

    private byte[] makeQuery(String domain) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        int id=(int)(System.nanoTime()&0xffff);
        out.write((id>>8)&255); out.write(id&255); out.write(1); out.write(0);
        out.write(0); out.write(1); out.write(0); out.write(0); out.write(0); out.write(0); out.write(0); out.write(0);
        for(String part:domain.split("\\.")) { byte[] b=part.getBytes("US-ASCII"); out.write(b.length); out.write(b); }
        out.write(0); out.write(0); out.write(1); out.write(0); out.write(1);
        byte[] packet=out.toByteArray();
        packet[0]=(byte)(id>>8); packet[1]=(byte)id;
        return packet;
    }

    private void finishTest() {
        if(!running) return;
        running=false; startButton.setText("重新测速");
        List<Result> sorted=new ArrayList<>(results);
        Collections.sort(sorted,(a,b)->{
            if(a.success==0 && b.success>0)return 1;
            if(b.success==0 && a.success>0)return -1;
            if(a.success==0) return 0;
            return Long.compare(a.average,b.average);
        });
        list.removeAllViews();
        Result winner=null;
        for(Result r:sorted) {
            addResultCard(r);
            if(winner==null && r.success>0) winner=r;
        }
        if(winner==null) best.setText("暂无可用节点");
        else best.setText(winner.server.ip+"  ·  "+winner.average+" ms");
        status.setText((cancelled?"测速已停止":"测速完成")+" · 成功 "+sorted.stream().filter(r->r.success>0).count()+"/"+activeServers.size()+" · 单节点最长 10 秒，超时自动跳过");
    }

    private void addResultCard(Result r) {
        LinearLayout card=panel(); card.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        TextView name=text(r.server.name,15,TEXT,true); row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
        String metric=r.success==0?"不可用":r.average+" ms";
        TextView value=text(metric,17,r.success==0?MUTED:GREEN,true); row.addView(value);
        card.addView(row);
        TextView detail=text(r.server.ip+"   ·   "+r.server.region,12,MUTED,false); LinearLayout.LayoutParams d=lp(); d.topMargin=dp(7); card.addView(detail,d);
        String stats=r.success==0?"3 次查询均失败":"成功率 "+r.success+"/3   ·   中位数 "+r.median+" ms";
        TextView line=text(stats,12,MUTED,false); LinearLayout.LayoutParams l=lp(); l.topMargin=dp(5); card.addView(line,l);
        TextView secure=text(r.security,11,MUTED,false); LinearLayout.LayoutParams sec=lp(); sec.topMargin=dp(6); card.addView(secure,sec);
        LinearLayout.LayoutParams p=lp(); p.topMargin=dp(8); list.addView(card,p);
    }

    private void exportResults() {
        List<Result> snapshot=new ArrayList<>(results);
        if(snapshot.isEmpty()) { Toast.makeText(this,"请先完成测速",Toast.LENGTH_SHORT).show(); return; }
        Collections.sort(snapshot,(a,b)->{
            if(a.success==0 && b.success>0)return 1;
            if(b.success==0 && a.success>0)return -1;
            if(a.success==0) return 0;
            return Long.compare(a.average,b.average);
        });
        StringBuilder csv=new StringBuilder("排名,DNS 服务商,IPv4,成功次数,平均延迟(ms),中位数(ms)\\n");
        int rank=0;
        for(Result r:snapshot) {
            rank++;
            csv.append(rank).append(",").append(r.server.name).append(",").append(r.server.ip).append(",")
                .append(r.success).append("/3,").append(r.average<0?"":r.average).append(",")
                .append(r.median<0?"":r.median).append("\\n");
        }
        Intent send=new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_SUBJECT,"全球 DNS 优选测速结果");
        send.putExtra(Intent.EXTRA_TEXT,csv.toString());
        startActivity(Intent.createChooser(send,"导出 / 分享 DNS 测速结果"));
    }

    private void copyBest() {
        Result winner=null;
        synchronized(results) { for(Result r:results) if(r.success>0&&(winner==null||r.average<winner.average)) winner=r; }
        if(winner==null) { Toast.makeText(this,"请先完成测速",Toast.LENGTH_SHORT).show(); return; }
        ClipboardManager cm=(ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("Best DNS",winner.server.ip));
        Toast.makeText(this,"已复制 "+winner.server.ip,Toast.LENGTH_SHORT).show();
    }

    private LinearLayout panel() {
        LinearLayout v=new LinearLayout(this); v.setPadding(dp(15),dp(15),dp(15),dp(15));
        GradientDrawable bg=new GradientDrawable(); bg.setColor(PANEL); bg.setCornerRadius(dp(16)); v.setBackground(bg); return v;
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView v=new TextView(this); v.setText(s); v.setTextSize(size); v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return v;
    }
    private Button button(String label,int color) {
        Button b=new Button(this); b.setText(label); b.setTextColor(TEXT); b.setTextSize(14);
        GradientDrawable bg=new GradientDrawable(); bg.setColor(color); bg.setCornerRadius(dp(13)); b.setBackground(bg);
        b.setAllCaps(false); return b;
    }
    private LinearLayout.LayoutParams lp() { return new LinearLayout.LayoutParams(-1,-2); }
    private int dp(int x) { return (int)(x*getResources().getDisplayMetrics().density+0.5f); }

    @Override protected void onDestroy() {
        cancelled=true; workers.shutdownNow(); super.onDestroy();
    }
}
