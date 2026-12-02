package com.bechir.connect;
public final class WifiQrTest {
 public static void main(String[] args){
  if(!WifiQr.payload("DIRECT-4W-BECHIR CONNECT","7ABCDEF12345").equals("WIFI:T:WPA;S:DIRECT-4W-BECHIR CONNECT;P:7ABCDEF12345;;"))throw new AssertionError("Basic QR");
  if(!WifiQr.payload("a;b\\c","p:q,").equals("WIFI:T:WPA;S:a\\;b\\\\c;P:p\\:q\\,;;"))throw new AssertionError("Escaping");
  try{WifiQr.payload("","test");throw new AssertionError("Missing SSID accepted");}catch(IllegalArgumentException expected){}
  System.out.println("Wi-Fi QR tests passed");
 }
}
