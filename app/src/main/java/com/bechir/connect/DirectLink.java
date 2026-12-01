package com.bechir.connect;

import android.content.*;
import android.net.wifi.p2p.*;
import android.os.*;
import java.net.*;
import java.util.*;

final class DirectLink implements AutoCloseable {
 interface Events {void status(String a,String f);void peers(List<WifiP2pDevice> peers);void senderReady(InetAddress ip);void receiverReady();}
 private final Context context;private final WifiP2pManager manager;private final WifiP2pManager.Channel channel;private final Events events;private final Handler handler=new Handler(Looper.getMainLooper());
 private boolean active,hosting,ready,joining,closed,registered,owned;private int generation;
 DirectLink(Context ctx,Events events){context=ctx;this.events=events;manager=(WifiP2pManager)ctx.getSystemService(Context.WIFI_P2P_SERVICE);channel=manager==null?null:manager.initialize(ctx,ctx.getMainLooper(),()->events.status("انقطع اتصال Wi-Fi Direct","Wi-Fi Direct déconnecté"));
 if(channel!=null){IntentFilter filter=new IntentFilter();filter.addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION);filter.addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION);if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);else context.registerReceiver(receiver,filter);registered=true;}}
 boolean available(){return channel!=null;}
 private final BroadcastReceiver receiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(!active||closed)return;if(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION.equals(i.getAction())&&!hosting&&!joining)readPeers();if(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION.equals(i.getAction()))check(generation,0);}};
 private WifiP2pManager.ActionListener listener(Runnable success,String a,String f){return new WifiP2pManager.ActionListener(){public void onSuccess(){if(!closed)success.run();}public void onFailure(int reason){if(!closed)events.status(a+" ("+reason+")",f+" ("+reason+")");}};}
 void host(){if(!available())return;active=true;hosting=true;joining=false;ready=false;int g=++generation;events.status("جارٍ إنشاء اتصال Wi-Fi Direct…","Création du groupe Wi-Fi Direct…");
 manager.requestGroupInfo(channel,group->{if(closed||g!=generation)return;if(group!=null){events.status("يوجد اتصال مباشر سابق. افصله من الإعدادات أولاً.","Groupe existant : déconnectez-le dans les réglages.");return;}manager.createGroup(channel,listener(()->{owned=true;check(g,0);},"تعذر إنشاء الاتصال المباشر","Création du groupe impossible"));});}
 void discover(){if(!available())return;active=true;hosting=false;joining=false;ready=false;++generation;events.status("جارٍ البحث عن الهواتف القريبة…","Recherche des appareils proches…");manager.discoverPeers(channel,listener(this::readPeers,"تعذر البحث؛ فعّل Wi-Fi والموقع عند الحاجة","Recherche impossible : activez Wi-Fi et localisation si nécessaire"));}
 private void readPeers(){if(closed||!active||hosting||joining)return;manager.requestPeers(channel,list->{if(closed||!active||hosting||joining)return;ArrayList<WifiP2pDevice> result=new ArrayList<>(list.getDeviceList());if(result.isEmpty())events.status("لم يظهر هاتف بعد. أعد البحث بعد تشغيل المرسل.","Aucun appareil. Relancez la recherche après l’émetteur.");else events.peers(result);});}
 void join(WifiP2pDevice device){if(closed||!active)return;joining=true;int g=++generation;WifiP2pConfig config=new WifiP2pConfig();config.deviceAddress=device.deviceAddress;config.groupOwnerIntent=0;events.status("وافق على طلب الاتصال في الهاتف الآخر…","Acceptez la connexion sur l’autre téléphone…");manager.connect(channel,config,listener(()->{owned=true;check(g,0);},"تعذر الاتصال بالهاتف","Connexion impossible"));}
 private void check(int g,int attempt){if(closed||!active||g!=generation||ready||!hosting&&!joining)return;manager.requestConnectionInfo(channel,info->{if(closed||g!=generation||ready)return;if(info!=null&&info.groupFormed){if(hosting&&info.isGroupOwner){manager.requestGroupInfo(channel,group->{if(closed||g!=generation||ready)return;InetAddress ip=group==null?null:address(group.getInterface());if(ip!=null){ready=true;events.senderReady(ip);}else retry(g,attempt);});return;}if(!hosting&&!info.isGroupOwner){ready=true;events.receiverReady();return;}}retry(g,attempt);});}
 private void retry(int g,int attempt){if(attempt<35)handler.postDelayed(()->check(g,attempt+1),1000);else events.status("لم يكتمل اتصال Wi-Fi Direct. أعد المحاولة.","Connexion Wi-Fi Direct incomplète. Réessayez.");}
 private InetAddress address(String name){try{NetworkInterface nic=NetworkInterface.getByName(name);if(nic!=null)for(InetAddress a:Collections.list(nic.getInetAddresses()))if(a instanceof Inet4Address&&a.isSiteLocalAddress())return a;}catch(Exception ignored){}return null;}
 public void close(){if(closed)return;closed=true;active=false;generation++;handler.removeCallbacksAndMessages(null);if(registered){try{context.unregisterReceiver(receiver);}catch(Exception ignored){}registered=false;}if(channel!=null){try{manager.stopPeerDiscovery(channel,null);manager.cancelConnect(channel,null);if(owned)manager.removeGroup(channel,null);}catch(Exception ignored){}}}
}
