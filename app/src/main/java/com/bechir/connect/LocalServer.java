package com.bechir.connect;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

/** A bounded, temporary HTTP session. Only explicitly selected files are exposed. */
public final class LocalServer implements Closeable {
 public interface Source { String name(); long size(); InputStream open() throws IOException; }
 public interface Receiver { void save(String name,long length,InputStream in) throws IOException; }
 public interface Progress { void report(String name,long done,long total,boolean complete); }
 private static final long MAX_UPLOAD=4L*1024*1024*1024;
 private final List<Source> files; private final Receiver receiver; private final Progress progress;
 private final java.util.function.Consumer<String> failure;
 private final ServerSocket server; private final String token; private final String host;
 private final Set<Socket> sockets=ConcurrentHashMap.newKeySet();
 private final ThreadPoolExecutor workers=new ThreadPoolExecutor(3,3,0,TimeUnit.SECONDS,new ArrayBlockingQueue<>(6));
 private final ScheduledExecutorService expiry=Executors.newSingleThreadScheduledExecutor();
 private volatile boolean closed;
 public LocalServer(InetAddress ip,List<Source> files,Receiver receiver,Progress progress,Runnable expired) throws IOException {
  this(ip,files,receiver,progress,expired,name->{});
 }
 public LocalServer(InetAddress ip,List<Source> files,Receiver receiver,Progress progress,Runnable expired,java.util.function.Consumer<String> failure) throws IOException {
  this.files=new ArrayList<>(files); this.receiver=receiver; this.progress=progress; this.failure=failure;
  byte[] secret=new byte[24];new SecureRandom().nextBytes(secret);token=Base64.getUrlEncoder().withoutPadding().encodeToString(secret);
  server=new ServerSocket();server.bind(new InetSocketAddress(ip,0));host=ip.getHostAddress()+":"+server.getLocalPort();
  new Thread(this::accept,"connect-accept").start();expiry.schedule(()->{close();expired.run();},30,TimeUnit.MINUTES);
 }
 public String url(){return "http://"+host+"/"+token+"/";}
 private void accept(){while(!closed){try{Socket s=server.accept();s.setSoTimeout(30000);sockets.add(s);if(closed){s.close();sockets.remove(s);break;}try{workers.execute(()->handle(s));}catch(RejectedExecutionException e){sockets.remove(s);s.close();}}catch(IOException e){if(!closed)close();}}}
 private static String line(InputStream in) throws IOException {ByteArrayOutputStream b=new ByteArrayOutputStream();for(int c;(c=in.read())!=-1;){if(c=='\n')return b.toString("ISO-8859-1").replaceFirst("\\r$","");if(b.size()>=8192)throw new IOException("Header too long");b.write(c);}throw new EOFException();}
 private void handle(Socket socket){try(Socket s=socket;InputStream in=new BufferedInputStream(s.getInputStream());OutputStream out=new BufferedOutputStream(s.getOutputStream())){
  String[] req=line(in).split(" ",3);if(req.length!=3)return;Map<String,String> h=new HashMap<>();int count=0;String header;while(!(header=line(in)).isEmpty()){if(++count>40)throw new IOException("Too many headers");int colon=header.indexOf(':');if(colon<=0)throw new IOException("Invalid header");String k=header.substring(0,colon).trim().toLowerCase(Locale.ROOT);if(h.put(k,header.substring(colon+1).trim())!=null)throw new IOException("Duplicate header");}
  String path=req[1],prefix="/"+token+"/";if(!host.equals(h.get("host"))||!path.startsWith(prefix)){reply(out,404,"Not found");return;}String route=path.substring(prefix.length());
  if(req[0].equals("GET")&&route.isEmpty()){byte[] html=page().getBytes(StandardCharsets.UTF_8);headers(out,200,"text/html; charset=utf-8",html.length,"");out.write(html);out.flush();return;}
  if(req[0].equals("GET")&&route.equals("manifest")){StringBuilder list=new StringBuilder("BECHIR-CONNECT/1\n");list.append(receiver!=null?"RECEIVE\n":"SEND\n");for(int i=0;i<files.size();i++){Source f=files.get(i);list.append(i).append('\t').append(f.size()).append('\t').append(URLEncoder.encode(f.name(),"UTF-8")).append('\n');}byte[] bytes=list.toString().getBytes(StandardCharsets.UTF_8);headers(out,200,"text/plain; charset=utf-8",bytes.length,"");out.write(bytes);out.flush();return;}
  if(req[0].equals("GET")&&route.matches("file/[0-9]{1,6}")){int i=Integer.parseInt(route.substring(5));if(i>=files.size()){reply(out,404,"Not found");return;}Source f=files.get(i);try(InputStream src=f.open()){String name=URLEncoder.encode(f.name(),"UTF-8").replace("+","%20");headers(out,200,"application/octet-stream",f.size(),"Content-Disposition: attachment; filename*=UTF-8''"+name+"\r\n");copy(src,out,f.name(),f.size());out.flush();}catch(IOException e){if(!closed)failure.accept(f.name());}return;}
  if(req[0].equals("POST")&&route.equals("upload")&&receiver!=null){if(!("http://"+host).equals(h.get("origin"))||h.containsKey("transfer-encoding")){reply(out,403,"Forbidden");return;}long len;try{len=Long.parseLong(h.getOrDefault("content-length","-1"));}catch(NumberFormatException e){len=-1;}if(len<0||len>MAX_UPLOAD){reply(out,413,"File too large or unknown size");return;}String filename;try{filename=URLDecoder.decode(h.getOrDefault("x-file-name","file"),"UTF-8");}catch(IllegalArgumentException e){reply(out,400,"Invalid filename");return;}filename=filename.replaceAll("[\\p{Cntrl}/\\\\]","_").trim();if(filename.isEmpty()||filename.equals(".")||filename.equals(".."))filename="file";if(filename.length()>150)filename=filename.substring(0,150);final String name=filename;final long total=len;
   InputStream bounded=new FilterInputStream(in){long remain=total,reported=0;public int read(byte[] b,int off,int n)throws IOException{if(remain==0)return -1;int r=super.read(b,off,(int)Math.min(n,remain));if(r<0)throw new EOFException("Incomplete upload");remain-=r;if(total-remain-reported>=256*1024){reported=total-remain;progress.report(name,reported,total,false);}return r;}public int read()throws IOException{byte[] one=new byte[1];return read(one,0,1)<0?-1:one[0]&255;}};
   try{receiver.save(name,total,bounded);progress.report(name,total,total,true);reply(out,200,"OK");}catch(IOException e){if(!closed)failure.accept(name);reply(out,500,"Save failed");}return;}
  reply(out,404,"Not found");
 }catch(IOException|RuntimeException ignored){}finally{sockets.remove(socket);}}
 private void copy(InputStream in,OutputStream out,String name,long total)throws IOException{byte[] b=new byte[65536];long done=0,last=0;int n;while((n=in.read(b))!=-1){if(total>=0&&n>total-done)throw new IOException("File changed after selection");out.write(b,0,n);done+=n;if(done-last>=256*1024){last=done;progress.report(name,done,total,false);}}if(total>=0&&done!=total)throw new EOFException();out.flush();progress.report(name,done,total,true);}
 private static void headers(OutputStream out,int status,String type,long len,String extra)throws IOException {String reason=status==200?"OK":"Error";String h="HTTP/1.1 "+status+" "+reason+"\r\nContent-Type: "+type+"\r\n"+(len>=0?"Content-Length: "+len+"\r\n":"")+"Connection: close\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; form-action 'none'; frame-ancestors 'none'\r\n"+extra+"\r\n";out.write(h.getBytes(StandardCharsets.UTF_8));}
 private static void reply(OutputStream out,int status,String text)throws IOException{byte[] b=text.getBytes(StandardCharsets.UTF_8);headers(out,status,"text/plain; charset=utf-8",b.length,"");out.write(b);out.flush();}
 private static String esc(String s){return s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;").replace("'","&#39;");}
 private String page(){StringBuilder b=new StringBuilder("<!doctype html><html lang='ar' dir='rtl'><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'><title>BECHIR CONNECT</title><style>body{background:#0a1426;color:#e9f4ff;font:16px system-ui;margin:0;padding:24px}main{max-width:640px;margin:auto}h1{color:#63ccff;direction:ltr}section{background:#152942;padding:20px;border-radius:20px;margin:16px 0}a,button{display:block;padding:14px;background:#2364b6;color:white;border:0;border-radius:12px;text-decoration:none;margin:8px 0;overflow-wrap:anywhere}input{max-width:100%}progress{width:100%}</style><main><h1>BECHIR CONNECT</h1><p>اتصال محلي • Connexion locale</p>");if(!files.isEmpty()){b.append("<section><h2>تحميل الملفات / Télécharger</h2>");for(int i=0;i<files.size();i++)b.append("<a download href='file/").append(i).append("'>").append(esc(files.get(i).name())).append("</a>");b.append("</section>");}if(receiver!=null)b.append("<section><h2>إرسال إلى الهاتف / Envoyer au téléphone</h2><input id='files' type='file' multiple><button id='send'>إرسال / Envoyer</button><progress id='p' max='100' value='0'></progress><p id='status'></p></section><script>const send=document.getElementById('send'),p=document.getElementById('p'),status=document.getElementById('status');send.onclick=async()=>{send.disabled=true;try{for(const f of document.getElementById('files').files){p.value=0;status.textContent=f.name;await new Promise((ok,no)=>{const x=new XMLHttpRequest();x.open('POST','upload');x.setRequestHeader('X-File-Name',encodeURIComponent(f.name));x.upload.onprogress=e=>{if(e.lengthComputable)p.value=e.loaded/e.total*100};x.onload=()=>x.status===200?ok():no(Error('Transfer failed'));x.onerror=()=>no(Error('Connection lost'));x.send(f)});p.value=100;status.textContent='✓ '+f.name}}catch(e){status.textContent=e.message}finally{send.disabled=false}};</script>");return b.append("<p>Wi-Fi • No cloud • HTTP local</p></main></html>").toString();}
 public synchronized void close(){if(closed)return;closed=true;try{server.close();}catch(IOException ignored){}for(Socket s:sockets)try{s.close();}catch(IOException ignored){}workers.shutdownNow();expiry.shutdownNow();}
}
