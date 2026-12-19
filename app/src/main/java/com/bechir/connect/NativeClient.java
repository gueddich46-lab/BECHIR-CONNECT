package com.bechir.connect;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Native client. Only accepts the local, token-protected Connect protocol. */
public final class NativeClient implements Closeable {
 public static final long LIMIT=4L*1024*1024*1024;
 public static final class Item {public final int index;public final long size;public final String name;Item(int i,long s,String n){index=i;size=s;name=n;}}
 public interface Receiver {void save(String name,long length,InputStream in)throws IOException;}
 public interface Progress {void report(String name,long done,long total,boolean complete);}
 public interface ConnectionFactory { HttpURLConnection open(URL url)throws IOException; }
 private final URL base;private final ConnectionFactory factory;private volatile HttpURLConnection active;private volatile boolean closed;
 public NativeClient(String value)throws IOException {this(value,url->(HttpURLConnection)url.openConnection(Proxy.NO_PROXY));}
 public NativeClient(String value,ConnectionFactory factory)throws IOException {base=validate(value);this.factory=factory;}
 public static URL validate(String value)throws IOException{
  if(value==null||value.length()>180||!value.matches("http://[0-9]{1,3}(\\.[0-9]{1,3}){3}:[0-9]{1,5}/[A-Za-z0-9_-]{32}/"))throw new IOException("Invalid Connect QR");
  URL u=new URL(value);String[] p=u.getHost().split("\\.");int[] ip=new int[4];for(int i=0;i<4;i++){ip[i]=Integer.parseInt(p[i]);if(ip[i]>255||!p[i].equals(Integer.toString(ip[i])))throw new IOException("Invalid IP");}
  if(!(ip[0]==10||ip[0]==172&&ip[1]>=16&&ip[1]<=31||ip[0]==192&&ip[1]==168)||u.getPort()<1||u.getPort()>65535)throw new IOException("Only private Wi-Fi addresses");
  return u;
 }
 private synchronized HttpURLConnection open(String route)throws IOException{if(closed)throw new IOException("Cancelled");HttpURLConnection c=factory.open(new URL(base,route));c.setConnectTimeout(10000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);c.setUseCaches(false);c.setRequestProperty("Accept-Encoding","identity");active=c;return c;}
 private void done(HttpURLConnection c){c.disconnect();if(active==c)active=null;}
 public List<Item> list()throws IOException{HttpURLConnection c=open("manifest");try{if(c.getResponseCode()!=200)throw new IOException("Session unavailable");byte[] bytes;try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1){if(out.size()+n>65536)throw new IOException("Manifest too large");out.write(buf,0,n);}bytes=out.toByteArray();}String[] lines=new String(bytes,StandardCharsets.UTF_8).split("\n");if(lines.length<2||!lines[0].equals("BECHIR-CONNECT/1"))throw new IOException("Invalid session");if(lines[1].equals("RECEIVE"))throw new IOException("Receiver mode: scan the sending phone's QR instead");if(!lines[1].equals("SEND")||lines.length>102)throw new IOException("Invalid manifest");List<Item> result=new ArrayList<>();for(int i=2;i<lines.length;i++){String[] p=lines[i].split("\t",3);if(p.length!=3)throw new IOException("Invalid item");try{int index=Integer.parseInt(p[0]);long size=Long.parseLong(p[1]);if(index!=i-2||size < -1||size>LIMIT)throw new IOException("File exceeds 4 GB or invalid index");String name=URLDecoder.decode(p[2],"UTF-8").replaceAll("[\\p{Cntrl}/\\\\]","_").trim();if(name.isEmpty()||name.equals(".")||name.equals(".."))name="file";if(name.length()>150)name=name.substring(0,150);result.add(new Item(index,size,name));}catch(IllegalArgumentException e){throw new IOException("Invalid file description",e);}}return result;}finally{done(c);}}
 public void download(Item item,Receiver receiver,Progress progress)throws IOException{HttpURLConnection c=open("file/"+item.index);try{if(c.getResponseCode()!=200)throw new IOException("File unavailable");long declared=c.getContentLengthLong();if(declared>LIMIT||item.size>=0&&declared>=0&&declared!=item.size)throw new IOException("Invalid file length");long total=item.size>=0?item.size:declared;final long[] transferred={0};try(InputStream raw=c.getInputStream()){InputStream counted=new FilterInputStream(raw){long count=0,last=0;public int read(byte[] b,int off,int len)throws IOException{if(closed)throw new IOException("Cancelled");int n=super.read(b,off,len);if(n>0){count+=n;transferred[0]=count;if(count>LIMIT||total>=0&&count>total)throw new IOException("File too large");if(count-last>=262144){last=count;progress.report(item.name,count,total,false);}}if(n<0&&total>=0&&count!=total)throw new EOFException("Incomplete transfer");return n;}public int read()throws IOException{byte[] one=new byte[1];return read(one,0,1)<0?-1:one[0]&255;}};receiver.save(item.name,total,counted);}progress.report(item.name,transferred[0],total<0?transferred[0]:total,true);}finally{done(c);}}
 public synchronized void close(){closed=true;HttpURLConnection c=active;if(c!=null)c.disconnect();}
}
