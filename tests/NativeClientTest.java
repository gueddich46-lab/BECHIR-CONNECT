import com.bechir.connect.LocalServer;
import com.bechir.connect.NativeClient;
import java.net.*;
import java.io.*;
import java.util.*;
public class NativeClientTest {
 public static void main(String[] args)throws Exception {
  for(String invalid:List.of("https://example.com","http://8.8.8.8:80/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa/","http://127.0.0.1:80/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa/","http://192.168.0.1:80/abc/")){
   try{NativeClient.validate(invalid);throw new AssertionError("Accepted invalid QR");}catch(IOException expected){}
  }
  InetAddress ip=null;
  for(NetworkInterface n:Collections.list(NetworkInterface.getNetworkInterfaces()))for(InetAddress a:Collections.list(n.getInetAddresses()))if(a instanceof Inet4Address&&a.isSiteLocalAddress()&&!a.isLoopbackAddress()){ip=a;break;}
  if(ip==null)throw new AssertionError("Private IPv4 required for native transfer test");
  byte[] payload=new byte[1024*1024+7];new Random(42).nextBytes(payload);
  LocalServer.Source source=new LocalServer.Source(){public String name(){return "test مرحبا.bin";}public long size(){return payload.length;}public InputStream open(){return new ByteArrayInputStream(payload);}};
  try(LocalServer server=new LocalServer(ip,List.of(source),null,(n,d,t,c)->{},()->{});NativeClient client=new NativeClient(server.url())){
   List<NativeClient.Item> items=client.list();if(items.size()!=1||!items.get(0).name.equals(source.name())||items.get(0).size!=payload.length)throw new AssertionError("Manifest mismatch");
   ByteArrayOutputStream saved=new ByteArrayOutputStream();client.download(items.get(0),(n,l,in)->in.transferTo(saved),(n,d,t,c)->{});
   if(!Arrays.equals(payload,saved.toByteArray()))throw new AssertionError("Native download mismatch");
   System.out.println("PASS: invalid QR rejection, manifest, native file download");
  }
 }
}
