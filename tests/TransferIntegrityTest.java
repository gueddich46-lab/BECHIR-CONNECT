import com.bechir.connect.LocalServer;
import com.bechir.connect.NativeClient;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class TransferIntegrityTest {
 static LocalServer.Source source(String name,long size,byte[] bytes){return new LocalServer.Source(){public String name(){return name;}public long size(){return size;}public InputStream open(){return new ByteArrayInputStream(bytes);}};}
 public static void main(String[] args)throws Exception{
  byte[] payload=new byte[131071];new Random(81).nextBytes(payload);
  AtomicLong count=new AtomicLong(-1);
  try(LocalServer s=new LocalServer(InetAddress.getByName("127.0.0.1"),List.of(source("unknown.bin",-1,payload)),null,(n,d,t,c)->{},()->{})){
   URL base=new URL(s.url());
   try(NativeClient c=new NativeClient("http://192.168.44.1:1234"+base.getPath(),u->(HttpURLConnection)new URL("http://"+base.getAuthority()+u.getPath()).openConnection())){
    List<NativeClient.Item> items=c.list();ByteArrayOutputStream saved=new ByteArrayOutputStream();
    c.download(items.get(0),(n,l,in)->in.transferTo(saved),(n,d,t,complete)->{if(complete)count.set(d);});
    if(!Arrays.equals(payload,saved.toByteArray())||count.get()!=payload.length)throw new AssertionError("Unknown-length transfer/progress mismatch");
   }
  }
  for(long size:new long[]{payload.length-1,payload.length+1}){
   CountDownLatch failed=new CountDownLatch(1);AtomicBoolean complete=new AtomicBoolean();
   try(LocalServer s=new LocalServer(InetAddress.getByName("127.0.0.1"),List.of(source("changed.bin",size,payload)),null,(n,d,t,c)->{if(c)complete.set(true);},()->{},name->failed.countDown())){
    try(InputStream in=new URL(s.url()+"file/0").openStream()){in.readAllBytes();}catch(IOException expected){}
    if(!failed.await(3,TimeUnit.SECONDS)||complete.get())throw new AssertionError("Changed file incorrectly reported successful");
   }
  }
  System.out.println("PASS unknown-size byte count and changed-file failure");
 }
}
