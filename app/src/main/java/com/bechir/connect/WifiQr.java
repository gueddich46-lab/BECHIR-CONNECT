package com.bechir.connect;

final class WifiQr {
 private WifiQr(){}
 static String payload(String ssid,String passphrase){
  if(ssid==null||ssid.isEmpty()||passphrase==null||passphrase.isEmpty())throw new IllegalArgumentException("Wi-Fi credentials missing");
  return "WIFI:T:WPA;S:"+escape(ssid)+";P:"+escape(passphrase)+";;";
 }
 private static String escape(String value){
  StringBuilder out=new StringBuilder();
  for(int i=0;i<value.length();i++){char c=value.charAt(i);if("\\;,:\"".indexOf(c)>=0)out.append('\\');out.append(c);}
  return out.toString();
 }
}
