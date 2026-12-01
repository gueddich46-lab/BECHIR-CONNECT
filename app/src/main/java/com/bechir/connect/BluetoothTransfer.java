package com.bechir.connect;

import android.bluetooth.*;
import java.io.*;
import java.util.*;
import java.security.SecureRandom;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Secure paired-device RFCOMM with a one-use receiver code and explicit receiving mode. */
final class BluetoothTransfer implements Closeable {
 static final UUID SERVICE=UUID.fromString("fd20a8cb-c97b-4b74-9719-3525fb3d9e11");
 private static final int MAGIC=0x42434334;
 private static final long LIMIT=4L*1024*1024*1024;
 interface Events {void progress(String name,long count,long total,boolean done);void finish(boolean ok,String detail);}
 interface Saver {void save(String name,long size,InputStream input)throws IOException;}
 private BluetoothServerSocket listener;private BluetoothSocket socket;
 private final AtomicBoolean closed=new AtomicBoolean();
 private final ScheduledExecutorService timeout=Executors.newSingleThreadScheduledExecutor();
 private final Events events;
 BluetoothTransfer(Events events){this.events=events;timeout.schedule(()->{close();events.finish(false,"Timeout");},15,TimeUnit.MINUTES);}
 static String code(){return String.format(Locale.US,"%06d",new SecureRandom().nextInt(1000000));}
 private synchronized void attach(BluetoothServerSocket s)throws IOException{if(closed.get()){s.close();throw new IOException("Cancelled");}listener=s;}
 private synchronized void attach(BluetoothSocket s)throws IOException{if(closed.get()){s.close();throw new IOException("Cancelled");}socket=s;}
 void receive(BluetoothAdapter adapter,String pin,Saver saver){new Thread(()->{boolean ok=false;String detail="";try{
  BluetoothServerSocket server=adapter.listenUsingRfcommWithServiceRecord("BECHIR CONNECT",SERVICE);attach(server);
  BluetoothSocket s=server.accept(120000);attach(s);server.close();
  if(s.getRemoteDevice().getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException("Pair devices first");
  DataInputStream in=new DataInputStream(new BufferedInputStream(s.getInputStream()));DataOutputStream out=new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));
  if(in.readInt()!=MAGIC||!pin.equals(in.readUTF())){out.writeBoolean(false);out.flush();throw new IOException("Incorrect code");}
  int count=in.readInt();if(count<1||count>100)throw new IOException("Invalid file count");out.writeBoolean(true);out.flush();
  for(int i=0;i<count;i++){String name=clean(in.readUTF());long length=in.readLong();if(length<0||length>LIMIT)throw new IOException("Invalid size");final long total=length;events.progress(name,0,total,false);
   InputStream bounded=new InputStream(){long left=total,last=0;public int read(byte[] b,int off,int n)throws IOException{if(left==0)return -1;int r=in.read(b,off,(int)Math.min(n,left));if(r<0)throw new EOFException();left-=r;if(total-left-last>=262144){last=total-left;events.progress(name,last,total,false);}return r;}public int read()throws IOException{byte[] b=new byte[1];return read(b,0,1)<0?-1:b[0]&255;}};
   saver.save(name,total,bounded);if(bounded.read()!=-1)throw new IOException("Incomplete save");out.writeBoolean(true);out.flush();events.progress(name,total,total,true);}
  ok=true;
 }catch(Exception e){detail=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}finally{boolean cancelled=closed.get();close();if(!cancelled)events.finish(ok,detail);}},"connect-bt-receive").start();}
 void send(BluetoothDevice peer,String pin,List<LocalServer.Source> files){new Thread(()->{boolean ok=false;String detail="";try{
  if(files.isEmpty()||files.size()>100||peer.getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException("Pair devices and select files");
  for(LocalServer.Source f:files)if(f.size()<0||f.size()>LIMIT)throw new IOException("File size unknown or larger than 4 GB");
  BluetoothSocket s=peer.createRfcommSocketToServiceRecord(SERVICE);attach(s);s.connect();
  DataInputStream in=new DataInputStream(new BufferedInputStream(s.getInputStream()));DataOutputStream out=new DataOutputStream(new BufferedOutputStream(s.getOutputStream()));out.writeInt(MAGIC);out.writeUTF(pin);out.writeInt(files.size());out.flush();if(!in.readBoolean())throw new IOException("Incorrect receiver code");
  byte[] buf=new byte[65536];for(LocalServer.Source f:files){String name=clean(f.name());long total=f.size(),done=0,last=0;out.writeUTF(name);out.writeLong(total);events.progress(name,0,total,false);
   try(InputStream src=f.open()){while(done<total){int n=src.read(buf,0,(int)Math.min(buf.length,total-done));if(n<0)throw new EOFException();out.write(buf,0,n);done+=n;if(done-last>=262144){last=done;events.progress(name,done,total,false);}}}
   out.flush();if(!in.readBoolean())throw new IOException("Remote save failed");events.progress(name,total,total,true);}
  ok=true;
 }catch(Exception e){detail=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();}finally{boolean cancelled=closed.get();close();if(!cancelled)events.finish(ok,detail);}},"connect-bt-send").start();}
 private static String clean(String s){s=s.replaceAll("[\\p{Cntrl}/\\\\]","_").trim();if(s.isEmpty()||s.equals(".")||s.equals(".."))s="file";return s.length()>150?s.substring(0,150):s;}
 public synchronized void close(){if(!closed.compareAndSet(false,true))return;try{if(listener!=null)listener.close();}catch(IOException ignored){}try{if(socket!=null)socket.close();}catch(IOException ignored){}timeout.shutdownNow();}
}
